package dev.solus.aperture.player.ytdlp

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import com.yausername.youtubedl_android.mapper.VideoInfo
import dev.solus.aperture.domain.data.MediaRepository
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.YtDlpDownloadStatus
import dev.solus.aperture.domain.model.YtDlpDownloadTask
import dev.solus.aperture.domain.model.YtDlpFormatOption
import dev.solus.aperture.domain.model.YtDlpInitState
import dev.solus.aperture.domain.model.YtDlpMediaInfo
import dev.solus.aperture.domain.model.YtDlpQualityPreset
import dev.solus.aperture.domain.model.YtDlpUpdateChannel
import dev.solus.aperture.domain.preferences.PreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ResolvedYtDlpStream(
    val info: YtDlpMediaInfo,
    val selectedFormat: YtDlpFormatOption,
)

/**
 * Full-featured `yt-dlp` + `FFmpeg` media extraction, direct streaming, offline download,
 * and self-update engine backed by `io.github.junkfood02.youtubedl-android`.
 *
 * Strictly lazy: native Python, `yt-dlp`, and `FFmpeg` runtimes are ONLY initialized on
 * [Dispatchers.IO] when first requested — never during app startup or on the main thread.
 */
class YtDlpManager(
    context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
) {
    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private val updateMutex = Mutex()
    private val activeDownloadJobs = ConcurrentHashMap<String, Job>()

    @Volatile
    private var ffmpegReady: Boolean = false

    private val _initState = MutableStateFlow(YtDlpInitState.IDLE)
    val initState: StateFlow<YtDlpInitState> = _initState.asStateFlow()

    private val _ytDlpVersion = MutableStateFlow<String?>(null)
    val ytDlpVersion: StateFlow<String?> = _ytDlpVersion.asStateFlow()

    private val _downloads = MutableStateFlow<List<YtDlpDownloadTask>>(emptyList())
    val downloads: StateFlow<List<YtDlpDownloadTask>> = _downloads.asStateFlow()

    private val _updateStatus = MutableStateFlow<String?>(null)
    val updateStatus: StateFlow<String?> = _updateStatus.asStateFlow()

    private val _isUpdating = MutableStateFlow(false)
    val isUpdating: StateFlow<Boolean> = _isUpdating.asStateFlow()

    /**
     * Lazily initializes `YoutubeDL` and `FFmpeg` runtimes on [Dispatchers.IO].
     * Safe to invoke concurrently; subsequent calls return immediately once ready.
     */
    suspend fun ensureInitialized(): Result<Unit> = withContext(Dispatchers.IO) {
        if (_initState.value == YtDlpInitState.READY) {
            return@withContext Result.success(Unit)
        }
        initMutex.withLock {
            if (_initState.value == YtDlpInitState.READY) {
                return@withLock Result.success(Unit)
            }
            _initState.value = YtDlpInitState.INITIALIZING
            try {
                YoutubeDL.getInstance().init(appContext)
                runCatching {
                    FFmpeg.getInstance().init(appContext)
                    ffmpegReady = true
                }.onFailure { err ->
                    Log.w(TAG, "FFmpeg optional init warning: ${err.localizedMessage}")
                }
                _ytDlpVersion.value = readInstalledVersionLocked()
                _initState.value = YtDlpInitState.READY
                Result.success(Unit)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to initialize yt-dlp runtime", t)
                _initState.value = YtDlpInitState.ERROR
                Result.failure(
                    IllegalStateException(
                        t.localizedMessage ?: "Failed to initialize yt-dlp engine",
                        t,
                    ),
                )
            }
        }
    }

    /**
     * Reads installed `yt-dlp` version asynchronously without blocking the caller.
     */
    fun refreshVersionAsync() {
        scope.launch {
            if (_initState.value == YtDlpInitState.READY) {
                _ytDlpVersion.value = readInstalledVersionLocked()
            } else {
                val quickVersion = runCatching {
                    YoutubeDL.getInstance().versionName(appContext)
                        ?: YoutubeDL.getInstance().version(appContext)
                }.getOrNull()?.takeIf { it.isNotBlank() }
                if (quickVersion != null) {
                    _ytDlpVersion.value = quickVersion
                }
            }
        }
    }

    /**
     * Extracts full metadata and playable direct/DASH/audio format options for any
     * `yt-dlp`-supported web media URL (1,000+ sites: YouTube, Vimeo, Twitch, Reddit, etc.).
     */
    suspend fun extractInfo(url: String): Result<YtDlpMediaInfo> = withContext(Dispatchers.IO) {
        val cleanUrl = MediaFormatUtils.normalizeStreamUrl(url)
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL cannot be empty"))
        }

        ensureInitialized().onFailure { return@withContext Result.failure(it) }

        runCatching {
            val request = YoutubeDLRequest(cleanUrl).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--socket-timeout", 15)
            }
            val rawInfo = YoutubeDL.getInstance().getInfo(request)
            mapVideoInfo(cleanUrl, rawInfo)
        }
    }

    /**
     * Extracts metadata and selects the best matching playable stream option for [quality]
     * so LibVLC can stream immediately (including adaptive DASH audio slave when needed).
     */
    suspend fun resolveDirectPlayable(
        url: String,
        quality: YtDlpQualityPreset,
    ): Result<ResolvedYtDlpStream> = withContext(Dispatchers.IO) {
        extractInfo(url).mapCatching { info ->
            val selected = selectBestFormat(info.formats, quality)
                ?: throw IllegalStateException("No playable stream formats found for ${info.title}")
            ResolvedYtDlpStream(info = info, selectedFormat = selected)
        }
    }

    /**
     * Enqueues a background offline download (video merged via FFmpeg into `Movies/Aperture`
     * or extracted audio into `Music/Aperture`) with real-time progress and MediaStore indexing.
     */
    fun enqueueDownload(
        info: YtDlpMediaInfo,
        quality: YtDlpQualityPreset,
        audioOnly: Boolean,
    ): String {
        val taskId = UUID.randomUUID().toString()
        val effectiveAudioOnly = audioOnly || quality.isAudioOnly
        val task = YtDlpDownloadTask(
            id = taskId,
            sourceUrl = info.sourceUrl,
            title = info.title.ifBlank { MediaFormatUtils.extractTitleFromUri(info.sourceUrl) },
            thumbnailUrl = info.thumbnailUrl,
            qualityLabel = if (effectiveAudioOnly) "Audio" else quality.label,
            isAudioOnly = effectiveAudioOnly,
            status = YtDlpDownloadStatus.QUEUED,
            statusLine = "Queued…",
        )
        _downloads.update { list -> listOf(task) + list }

        val job = scope.launch {
            runDownloadTask(
                taskId = taskId,
                info = info,
                quality = quality,
                audioOnly = effectiveAudioOnly,
            )
        }
        activeDownloadJobs[taskId] = job
        return taskId
    }

    /**
     * Cancels an active download task and terminates the underlying `yt-dlp` subprocess.
     */
    fun cancelDownload(taskId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(taskId) }
        activeDownloadJobs.remove(taskId)?.cancel()
        updateTask(taskId) {
            if (it.status.isTerminal) {
                it
            } else {
                it.copy(
                    status = YtDlpDownloadStatus.CANCELED,
                    statusLine = "Canceled",
                    etaSeconds = -1L,
                )
            }
        }
    }

    fun removeDownload(taskId: String) {
        if (activeDownloadJobs.containsKey(taskId)) {
            cancelDownload(taskId)
        }
        _downloads.update { list -> list.filterNot { it.id == taskId } }
    }

    fun clearCompletedDownloads() {
        _downloads.update { list -> list.filter { !it.status.isTerminal } }
    }

    /**
     * Updates the bundled `yt-dlp` binary in-place on [Dispatchers.IO] from the chosen channel.
     */
    suspend fun updateYtDlp(channel: YtDlpUpdateChannel): Result<String> = withContext(Dispatchers.IO) {
        updateMutex.withLock {
            _isUpdating.value = true
            _updateStatus.value = "Checking ${channel.label} channel…"
            try {
                ensureInitialized().getOrThrow()
                val nativeChannel = when (channel) {
                    YtDlpUpdateChannel.STABLE -> YoutubeDL.UpdateChannel._STABLE
                    YtDlpUpdateChannel.NIGHTLY -> YoutubeDL.UpdateChannel._NIGHTLY
                }
                val status = YoutubeDL.getInstance().updateYoutubeDL(appContext, nativeChannel)
                val updatedVer = readInstalledVersionLocked()
                _ytDlpVersion.value = updatedVer
                val message = when (status) {
                    YoutubeDL.UpdateStatus.DONE ->
                        "Updated yt-dlp to ${updatedVer ?: "latest"} (${channel.label})"
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE ->
                        "yt-dlp ${updatedVer.orEmpty()} is already up to date".trim()
                    null -> "Update check completed"
                }
                _updateStatus.value = message
                Result.success(message)
            } catch (t: Throwable) {
                val errMsg = t.localizedMessage ?: "yt-dlp update failed"
                _updateStatus.value = errMsg
                Result.failure(IllegalStateException(errMsg, t))
            } finally {
                _isUpdating.value = false
            }
        }
    }

    fun clearUpdateStatus() {
        _updateStatus.value = null
    }

    // --- Internal Download Pipeline ---

    private suspend fun runDownloadTask(
        taskId: String,
        info: YtDlpMediaInfo,
        quality: YtDlpQualityPreset,
        audioOnly: Boolean,
    ) {
        val stagingDir = File(appContext.cacheDir, "ytdlp_staging/$taskId").apply { mkdirs() }
        try {
            updateTask(taskId) {
                it.copy(
                    status = YtDlpDownloadStatus.INITIALIZING,
                    statusLine = "Initializing yt-dlp…",
                )
            }
            ensureInitialized().getOrThrow()

            val prefs = preferencesRepository.currentPreferences()
            val audioExt = prefs.ytDlpAudioFormat
                .lowercase(Locale.US)
                .takeIf { it in setOf("m4a", "mp3", "opus") } ?: "m4a"
            val baseName = sanitizeFileName(info.title.ifBlank { "aperture_media_${System.currentTimeMillis()}" })
            val outputTemplate = File(stagingDir, "$baseName.%(ext)s").absolutePath

            val request = YoutubeDLRequest(info.sourceUrl).apply {
                addOption("--no-mtime")
                addOption("--no-playlist")
                addOption("--newline")
                addOption("-o", outputTemplate)
                if (audioOnly) {
                    addOption("-f", buildFormatSelector(quality, audioOnly = true))
                    if (ffmpegReady) {
                        addOption("-x")
                        addOption("--audio-format", audioExt)
                        addOption("--audio-quality", "0")
                    }
                } else {
                    addOption("-f", buildFormatSelector(quality, audioOnly = false))
                    if (ffmpegReady) {
                        addOption("--merge-output-format", "mp4")
                    }
                }
            }

            updateTask(taskId) {
                it.copy(
                    status = YtDlpDownloadStatus.DOWNLOADING,
                    statusLine = "Starting download…",
                )
            }

            YoutubeDL.getInstance().execute(request, taskId) { progress, etaInSeconds, line ->
                val trimmedLine = line.trim()
                val isMerging = trimmedLine.contains("[Merger]", ignoreCase = true) ||
                    trimmedLine.contains("[ExtractAudio]", ignoreCase = true) ||
                    trimmedLine.contains("[Fixup", ignoreCase = true)
                updateTask(taskId) { current ->
                    if (current.status == YtDlpDownloadStatus.CANCELED) {
                        current
                    } else {
                        current.copy(
                            status = if (isMerging) YtDlpDownloadStatus.MERGING else YtDlpDownloadStatus.DOWNLOADING,
                            progressPercent = if (progress >= 0f) progress.coerceIn(0f, 100f) else current.progressPercent,
                            etaSeconds = etaInSeconds,
                            statusLine = when {
                                isMerging -> "Finalizing & muxing with FFmpeg…"
                                trimmedLine.isNotEmpty() -> trimmedLine.take(90)
                                else -> current.statusLine
                            },
                        )
                    }
                }
            }

            val producedFile = findDownloadedMediaFile(stagingDir)
                ?: throw IllegalStateException("Download finished but no output file was created")

            updateTask(taskId) {
                it.copy(
                    status = YtDlpDownloadStatus.MERGING,
                    progressPercent = 99f,
                    statusLine = "Saving to library…",
                )
            }

            val savedUriString = publishToPublicMediaLibrary(
                sourceFile = producedFile,
                isAudio = audioOnly,
            )

            updateTask(taskId) {
                it.copy(
                    status = YtDlpDownloadStatus.COMPLETED,
                    progressPercent = 100f,
                    etaSeconds = 0L,
                    statusLine = "Saved to ${if (audioOnly) "Music/Aperture" else "Movies/Aperture"}",
                    outputPath = savedUriString,
                    errorMessage = null,
                )
            }

            runCatching { mediaRepository.refreshAll() }
        } catch (ce: CancellationException) {
            updateTask(taskId) {
                it.copy(status = YtDlpDownloadStatus.CANCELED, statusLine = "Canceled", etaSeconds = -1L)
            }
            throw ce
        } catch (canceled: YoutubeDL.CanceledException) {
            updateTask(taskId) {
                it.copy(status = YtDlpDownloadStatus.CANCELED, statusLine = "Canceled", etaSeconds = -1L)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "yt-dlp download failed for task $taskId", t)
            val errMsg = t.localizedMessage ?: "Download failed"
            updateTask(taskId) {
                if (it.status == YtDlpDownloadStatus.CANCELED) {
                    it
                } else {
                    it.copy(
                        status = YtDlpDownloadStatus.FAILED,
                        etaSeconds = -1L,
                        statusLine = "Failed",
                        errorMessage = errMsg,
                    )
                }
            }
        } finally {
            activeDownloadJobs.remove(taskId)
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    private fun findDownloadedMediaFile(stagingDir: File): File? {
        val ignoredExtensions = setOf("part", "ytdl", "temp", "tmp", "json", "description", "jpg", "webp", "png")
        return stagingDir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.length() > 0L && it.extension.lowercase(Locale.US) !in ignoredExtensions }
            .maxByOrNull { it.length() }
    }

    private fun publishToPublicMediaLibrary(
        sourceFile: File,
        isAudio: Boolean,
    ): String {
        val ext = sourceFile.extension.lowercase(Locale.US).ifBlank { if (isAudio) "m4a" else "mp4" }
        val mimeType = mimeTypeForExtension(ext, isAudio)
        val displayName = "${sanitizeFileName(sourceFile.nameWithoutExtension)}.$ext"
        val subFolder = if (isAudio) {
            "${Environment.DIRECTORY_MUSIC}/Aperture"
        } else {
            "${Environment.DIRECTORY_MOVIES}/Aperture"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isAudio) {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, subFolder)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = appContext.contentResolver
            val targetUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Unable to create MediaStore entry for $displayName")
            try {
                resolver.openOutputStream(targetUri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Unable to open MediaStore output stream")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(targetUri, values, null, null)
                return targetUri.toString()
            } catch (t: Throwable) {
                runCatching { resolver.delete(targetUri, null, null) }
                throw t
            }
        } else {
            val baseDir = appContext.getExternalFilesDir(
                if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES,
            ) ?: appContext.filesDir
            val targetDir = File(baseDir, "Aperture").apply { mkdirs() }
            var destFile = File(targetDir, displayName)
            var suffix = 1
            while (destFile.exists()) {
                destFile = File(targetDir, "${sourceFile.nameWithoutExtension}_$suffix.$ext")
                suffix++
            }
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output -> input.copyTo(output) }
            }
            MediaScannerConnection.scanFile(
                appContext,
                arrayOf(destFile.absolutePath),
                arrayOf(mimeType),
                null,
            )
            return Uri.fromFile(destFile).toString()
        }
    }

    // --- Internal Metadata & Format Mapping ---

    private fun mapVideoInfo(sourceUrl: String, raw: VideoInfo): YtDlpMediaInfo {
        val rawHeaders = raw.httpHeaders.orEmpty()
        val rawFormats = raw.formats.orEmpty()

        // Find the best audio-only stream to pair with adaptive video-only DASH formats
        val bestAudioFormat = rawFormats
            .filter { f ->
                val url = f.url?.trim().orEmpty()
                url.isNotEmpty() && isAudioOnlyFormat(f)
            }
            .sortedWith(
                compareByDescending<VideoFormat> { it.ext.equals("m4a", ignoreCase = true) || it.ext.equals("mp4", ignoreCase = true) }
                    .thenByDescending { it.abr }
                    .thenByDescending { it.tbr },
            )
            .firstOrNull()

        val bestAudioUrl = bestAudioFormat?.url?.trim()?.takeIf { it.isNotEmpty() }

        val mappedVideoOptions = mutableListOf<YtDlpFormatOption>()
        val mappedAudioOptions = mutableListOf<YtDlpFormatOption>()

        rawFormats.forEach { fmt ->
            val streamUrl = fmt.url?.trim()?.takeIf { it.isNotEmpty() }
                ?: fmt.manifestUrl?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@forEach

            val vcodec = fmt.vcodec?.trim().orEmpty()
            val acodec = fmt.acodec?.trim().orEmpty()
            val hasVideo = vcodec.isNotEmpty() && !vcodec.equals("none", ignoreCase = true)
            val hasAudio = acodec.isNotEmpty() && !acodec.equals("none", ignoreCase = true)
            val ext = fmt.ext?.trim().orEmpty()
            val headers = fmt.httpHeaders?.takeIf { it.isNotEmpty() } ?: rawHeaders
            val sizeBytes = fmt.fileSize.takeIf { it > 0L } ?: fmt.fileSizeApproximate.coerceAtLeast(0L)

            if (hasVideo || fmt.height > 0) {
                val isDashVideoOnly = !hasAudio
                val companionAudio = if (isDashVideoOnly) bestAudioUrl else null
                // Skip video-only DASH if no companion audio exists at all and combined streams exist
                val formatNote = fmt.formatNote?.trim().orEmpty()
                val resLabel = when {
                    fmt.height >= 2160 -> "4K (${fmt.height}p)"
                    fmt.height > 0 -> "${fmt.height}p"
                    formatNote.isNotEmpty() -> formatNote
                    else -> ext.uppercase(Locale.US).ifBlank { "Video" }
                }
                val fpsSuffix = if (fmt.fps >= 48) " ${fmt.fps}fps" else ""
                val extTag = ext.uppercase(Locale.US).takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                val label = "$resLabel$fpsSuffix$extTag"

                mappedVideoOptions += YtDlpFormatOption(
                    formatId = fmt.formatId.orEmpty().ifBlank { streamUrl.hashCode().toString() },
                    label = label,
                    ext = ext,
                    width = fmt.width.coerceAtLeast(0),
                    height = fmt.height.coerceAtLeast(0),
                    fps = fmt.fps.coerceAtLeast(0),
                    vcodec = vcodec,
                    acodec = if (hasAudio) acodec else (bestAudioFormat?.acodec.orEmpty()),
                    fileSizeBytes = sizeBytes + if (isDashVideoOnly) (bestAudioFormat?.fileSize?.coerceAtLeast(0L) ?: 0L) else 0L,
                    streamUrl = streamUrl,
                    companionAudioUrl = companionAudio,
                    httpHeaders = headers,
                    isAudioOnly = false,
                    isAdaptiveDash = isDashVideoOnly && companionAudio != null,
                )
            } else if (hasAudio) {
                val abrTag = fmt.abr.takeIf { it > 0 } ?: fmt.tbr.takeIf { it > 0 } ?: 0
                val label = buildString {
                    append("Audio")
                    if (abrTag > 0) append(" ${abrTag}kbps")
                    if (ext.isNotBlank()) append(" • ${ext.uppercase(Locale.US)}")
                }
                mappedAudioOptions += YtDlpFormatOption(
                    formatId = fmt.formatId.orEmpty().ifBlank { streamUrl.hashCode().toString() },
                    label = label,
                    ext = ext,
                    vcodec = "none",
                    acodec = acodec,
                    fileSizeBytes = sizeBytes,
                    streamUrl = streamUrl,
                    companionAudioUrl = null,
                    httpHeaders = headers,
                    isAudioOnly = true,
                    isAdaptiveDash = false,
                )
            }
        }

        // Deduplicate video formats by (height, fps >= 50) keeping highest quality & preferring combined/mp4
        val deduplicatedVideos = mappedVideoOptions
            .filter { !it.isAdaptiveDash || !it.companionAudioUrl.isNullOrBlank() || mappedVideoOptions.none { o -> !o.isAdaptiveDash } }
            .groupBy { opt -> opt.height to (opt.fps >= 50) }
            .values
            .map { group ->
                group.sortedWith(
                    compareBy<YtDlpFormatOption> { it.isAdaptiveDash } // prefer muxed when same res
                        .thenByDescending { it.ext.equals("mp4", ignoreCase = true) }
                        .thenByDescending { it.fileSizeBytes },
                ).first()
            }
            .sortedWith(
                compareByDescending<YtDlpFormatOption> { it.height }
                    .thenByDescending { it.fps },
            )

        // Keep top 2 distinct audio-only streams (e.g., M4A + Opus/WebM)
        val deduplicatedAudios = mappedAudioOptions
            .sortedWith(
                compareByDescending<YtDlpFormatOption> { it.ext.equals("m4a", ignoreCase = true) }
                    .thenByDescending { it.fileSizeBytes },
            )
            .distinctBy { it.ext.lowercase(Locale.US) }
            .take(2)

        val finalFormats = buildList {
            addAll(deduplicatedVideos)
            addAll(deduplicatedAudios)
            // Fallback to top-level VideoInfo.url / manifestUrl if formats list was empty
            if (isEmpty()) {
                val directUrl = raw.url?.trim()?.takeIf { it.isNotEmpty() }
                    ?: raw.manifestUrl?.trim()?.takeIf { it.isNotEmpty() }
                if (directUrl != null) {
                    val ext = raw.ext.orEmpty()
                    add(
                        YtDlpFormatOption(
                            formatId = raw.formatId.orEmpty().ifBlank { "best" },
                            label = if (raw.height > 0) "${raw.height}p" else "Best Stream",
                            ext = ext,
                            width = raw.width.coerceAtLeast(0),
                            height = raw.height.coerceAtLeast(0),
                            fileSizeBytes = raw.fileSize.takeIf { it > 0L } ?: raw.fileSizeApproximate.coerceAtLeast(0L),
                            streamUrl = directUrl,
                            httpHeaders = rawHeaders,
                            isAudioOnly = false,
                            isAdaptiveDash = false,
                        ),
                    )
                }
            }
        }

        val bestThumbnail = raw.thumbnail?.takeIf { it.isNotBlank() }
            ?: raw.thumbnails?.lastOrNull()?.url?.takeIf { it.isNotBlank() }

        return YtDlpMediaInfo(
            sourceUrl = raw.webpageUrl?.takeIf { it.isNotBlank() } ?: sourceUrl,
            id = raw.id.orEmpty(),
            title = raw.title?.takeIf { it.isNotBlank() }
                ?: raw.fulltitle?.takeIf { it.isNotBlank() }
                ?: MediaFormatUtils.extractTitleFromUri(sourceUrl),
            uploader = raw.uploader.orEmpty(),
            durationSec = raw.duration.coerceAtLeast(0),
            thumbnailUrl = bestThumbnail,
            extractor = raw.extractorKey?.takeIf { it.isNotBlank() } ?: raw.extractor.orEmpty(),
            description = raw.description.orEmpty().take(500),
            formats = finalFormats,
            subtitleUrls = emptyMap(),
        )
    }

    private fun isAudioOnlyFormat(fmt: VideoFormat): Boolean {
        val vcodec = fmt.vcodec?.trim().orEmpty()
        val acodec = fmt.acodec?.trim().orEmpty()
        val noVideo = vcodec.isEmpty() || vcodec.equals("none", ignoreCase = true)
        val hasAudio = acodec.isNotEmpty() && !acodec.equals("none", ignoreCase = true)
        return noVideo && hasAudio && fmt.height <= 0
    }

    private fun readInstalledVersionLocked(): String? = runCatching {
        YoutubeDL.getInstance().versionName(appContext)?.takeIf { it.isNotBlank() }
            ?: YoutubeDL.getInstance().version(appContext)?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun updateTask(taskId: String, transform: (YtDlpDownloadTask) -> YtDlpDownloadTask) {
        _downloads.update { list ->
            list.map { task -> if (task.id == taskId) transform(task) else task }
        }
    }

    companion object {
        private const val TAG = "YtDlpManager"

        /**
         * Builds the `yt-dlp -f` format selector string for offline downloads.
         */
        fun buildFormatSelector(
            quality: YtDlpQualityPreset,
            audioOnly: Boolean,
        ): String {
            if (audioOnly || quality.isAudioOnly) {
                return "bestaudio[ext=m4a]/bestaudio/best"
            }
            val maxH = quality.maxHeight
            return if (maxH != null) {
                "bestvideo[height<=$maxH][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=$maxH]+bestaudio/best[height<=$maxH]/best"
            } else {
                "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best"
            }
        }

        /**
         * Selects the best matching [YtDlpFormatOption] from [formats] for [quality].
         * Pure Kotlin helper suitable for unit testing.
         */
        fun selectBestFormat(
            formats: List<YtDlpFormatOption>,
            quality: YtDlpQualityPreset,
        ): YtDlpFormatOption? {
            if (formats.isEmpty()) return null
            if (quality.isAudioOnly) {
                return formats
                    .filter { it.isAudioOnly }
                    .maxByOrNull { it.fileSizeBytes }
                    ?: formats.firstOrNull()
            }

            val videoFormats = formats.filterNot { it.isAudioOnly }
            if (videoFormats.isEmpty()) return formats.firstOrNull()

            val maxHeight = quality.maxHeight
            val candidates = if (maxHeight != null) {
                videoFormats.filter { it.height in 1..maxHeight }.ifEmpty {
                    // Fallback to lowest available video format if all exceed maxHeight
                    listOf(videoFormats.minBy { it.height.takeIf { h -> h > 0 } ?: Int.MAX_VALUE })
                }
            } else {
                videoFormats
            }

            return candidates.sortedWith(
                compareByDescending<YtDlpFormatOption> { it.height }
                    .thenBy { it.isAdaptiveDash }
                    .thenByDescending { it.fps },
            ).firstOrNull()
        }

        fun sanitizeFileName(raw: String): String {
            val cleaned = raw
                .replace(Regex("""[\\/:*?"<>|\r\n\t]+"""), "_")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .trim('.')
            return cleaned.take(90).ifBlank { "aperture_download" }
        }

        private fun mimeTypeForExtension(ext: String, isAudio: Boolean): String = when (ext.lowercase(Locale.US)) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> if (isAudio) "audio/webm" else "video/webm"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "opus" -> "audio/opus"
            "ogg", "oga" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            else -> if (isAudio) "audio/*" else "video/*"
        }
    }
}
