package dev.solus.aperture.domain.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import dev.solus.aperture.domain.model.AudioAlbum
import dev.solus.aperture.domain.model.AudioArtist
import dev.solus.aperture.domain.model.AudioGenre
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.SortOrder
import dev.solus.aperture.domain.model.VideoFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaLibraryScanner(
    private val context: Context,
) {
    private val albumArtBaseUri: Uri = Uri.parse("content://media/external/audio/albumart")

    suspend fun scanVideos(): List<MediaItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val durationCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    val displayName = nameCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val rawTitle = titleCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val title = rawTitle.ifBlank { MediaFormatUtils.extractTitleFromUri(displayName.ifBlank { contentUri }) }
                    val mimeType = mimeCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val durationMs = durationCol.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val sizeBytes = sizeCol.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val dateAdded = dateCol.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val width = widthCol.takeIf { it >= 0 }?.let { cursor.getInt(it) } ?: 0
                    val height = heightCol.takeIf { it >= 0 }?.let { cursor.getInt(it) } ?: 0
                    val rawPath = pathCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val folderPath = normalizeFolderPath(rawPath)
                    val folderName = bucketCol.takeIf { it >= 0 }?.let { cursor.getString(it) }
                        ?.takeIf { it.isNotBlank() }
                        ?: folderPath.trimEnd('/').substringAfterLast('/').ifBlank { "Internal Storage" }

                    result.add(
                        MediaItem(
                            id = id,
                            uri = contentUri,
                            title = title,
                            displayName = displayName.ifBlank { title },
                            folderName = folderName,
                            folderPath = folderPath.ifBlank { folderName },
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            dateAddedSec = dateAdded,
                            mimeType = mimeType,
                            width = width,
                            height = height,
                            codecHint = MediaFormatUtils.inferCodecHint(displayName.ifBlank { contentUri }, mimeType),
                            artworkUri = contentUri,
                            mediaType = MediaType.VIDEO,
                        ),
                    )
                }
            }
        }
        result
    }

    suspend fun scanAudio(): List<MediaItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 10000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else {
                    -1
                }
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    val displayName = nameCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val rawTitle = titleCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val title = rawTitle.ifBlank { MediaFormatUtils.extractTitleFromUri(displayName.ifBlank { contentUri }) }
                    val rawArtist = artistCol.takeIf { it >= 0 }?.let { cursor.getString(it) }
                    val artist = rawArtist?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                    val rawAlbum = albumCol.takeIf { it >= 0 }?.let { cursor.getString(it) }
                    val album = rawAlbum?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album"
                    val albumId = albumIdCol.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: -1L
                    val artworkUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                    } else {
                        null
                    }
                    val genre = genreCol.takeIf { it >= 0 }?.let { cursor.getString(it) }
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unspecified"
                    val mimeType = mimeCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val durationMs = durationCol.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val sizeBytes = sizeCol.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val dateAdded = dateCol.takeIf { it >= 0 }?.let { cursor.getLong(it) } ?: 0L
                    val rawPath = pathCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty()
                    val folderPath = normalizeFolderPath(rawPath)
                    val folderName = folderPath.trimEnd('/').substringAfterLast('/').ifBlank { "Music" }

                    result.add(
                        MediaItem(
                            id = id,
                            uri = contentUri,
                            title = title,
                            displayName = displayName.ifBlank { title },
                            artist = artist,
                            album = album,
                            genre = genre,
                            folderName = folderName,
                            folderPath = folderPath.ifBlank { folderName },
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            dateAddedSec = dateAdded,
                            mimeType = mimeType,
                            codecHint = MediaFormatUtils.inferCodecHint(displayName.ifBlank { contentUri }, mimeType),
                            artworkUri = artworkUri,
                            mediaType = MediaType.AUDIO,
                        ),
                    )
                }
            }
        }
        result
    }

    suspend fun resolveUriToMediaItem(uri: Uri): MediaItem = withContext(Dispatchers.IO) {
        val uriString = uri.toString()
        val scheme = uri.scheme?.lowercase().orEmpty()

        if (scheme == "content") {
            var displayName = ""
            var sizeBytes = 0L
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()

            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx).orEmpty()
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }

            if (displayName.isBlank()) {
                displayName = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull().orEmpty()
            }

            val title = MediaFormatUtils.extractTitleFromUri(displayName.ifBlank { uriString })
            val mediaType = MediaFormatUtils.inferMediaType(displayName.ifBlank { uriString }, mimeType)
            val codecHint = MediaFormatUtils.inferCodecHint(displayName.ifBlank { uriString }, mimeType)
            return@withContext MediaItem(
                id = uriString.hashCode().toLong(),
                uri = uriString,
                title = title,
                displayName = displayName.ifBlank { title },
                sizeBytes = sizeBytes,
                mimeType = mimeType,
                codecHint = codecHint,
                artworkUri = if (mediaType == MediaType.VIDEO) uriString else null,
                mediaType = mediaType,
            )
        }

        if (scheme == "file") {
            val file = File(uri.path.orEmpty())
            val displayName = file.name.ifBlank { MediaFormatUtils.extractTitleFromUri(uriString) }
            val mediaType = MediaFormatUtils.inferMediaType(displayName)
            return@withContext MediaItem(
                id = uriString.hashCode().toLong(),
                uri = uriString,
                title = MediaFormatUtils.extractTitleFromUri(displayName),
                displayName = displayName,
                folderName = file.parentFile?.name.orEmpty(),
                folderPath = file.parent.orEmpty(),
                sizeBytes = if (file.exists()) file.length() else 0L,
                codecHint = MediaFormatUtils.inferCodecHint(displayName),
                artworkUri = if (mediaType == MediaType.VIDEO) uriString else null,
                mediaType = mediaType,
            )
        }

        val title = MediaFormatUtils.extractTitleFromUri(uriString)
        val mediaType = MediaFormatUtils.inferMediaType(uriString)
        MediaItem(
            id = uriString.hashCode().toLong(),
            uri = uriString,
            title = title,
            displayName = title,
            codecHint = MediaFormatUtils.inferCodecHint(uriString),
            mediaType = if (MediaFormatUtils.isValidStreamUrl(uriString)) MediaType.STREAM else mediaType,
        )
    }

    suspend fun listSafDirectory(treeUri: Uri): List<MediaItem> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val folderName = root.name.orEmpty().ifBlank { "Selected Folder" }
        root.listFiles()
            .filter { it.isFile && it.canRead() }
            .mapNotNull { doc ->
                val name = doc.name.orEmpty()
                val mime = doc.type.orEmpty()
                val ext = MediaFormatUtils.extractExtension(name)
                val isPlayable = mime.startsWith("video/") ||
                    mime.startsWith("audio/") ||
                    ext in PLAYABLE_EXTENSIONS
                if (!isPlayable) return@mapNotNull null

                val mediaType = MediaFormatUtils.inferMediaType(name, mime)
                val docUri = doc.uri.toString()
                MediaItem(
                    id = docUri.hashCode().toLong(),
                    uri = docUri,
                    title = MediaFormatUtils.extractTitleFromUri(name),
                    displayName = name,
                    folderName = folderName,
                    folderPath = treeUri.toString(),
                    sizeBytes = doc.length(),
                    dateAddedSec = doc.lastModified() / 1000L,
                    mimeType = mime,
                    codecHint = MediaFormatUtils.inferCodecHint(name, mime),
                    artworkUri = if (mediaType == MediaType.VIDEO) docUri else null,
                    mediaType = mediaType,
                )
            }
            .sortedBy { it.title.lowercase() }
    }

    fun groupVideoFolders(videos: List<MediaItem>): List<VideoFolder> =
        videos.groupBy { it.folderPath.ifBlank { it.folderName.ifBlank { "Storage" } } }
            .map { (path, items) ->
                val sorted = items.sortedByDescending { it.dateAddedSec }
                VideoFolder(
                    name = sorted.first().folderName.ifBlank { path.substringAfterLast('/') },
                    path = path,
                    itemCount = sorted.size,
                    totalDurationMs = sorted.sumOf { it.durationMs },
                    totalSizeBytes = sorted.sumOf { it.sizeBytes },
                    thumbnailUri = sorted.firstOrNull()?.artworkUri ?: sorted.firstOrNull()?.uri,
                    items = sorted,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun groupAudioAlbums(tracks: List<MediaItem>): List<AudioAlbum> =
        tracks.groupBy { (it.album ?: "Unknown Album") to (it.artist ?: "Unknown Artist") }
            .map { (key, items) ->
                val (albumName, artistName) = key
                AudioAlbum(
                    id = "$albumName::$artistName".hashCode().toLong(),
                    name = albumName,
                    artist = artistName,
                    trackCount = items.size,
                    totalDurationMs = items.sumOf { it.durationMs },
                    artworkUri = items.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                    items = items,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun groupAudioArtists(tracks: List<MediaItem>): List<AudioArtist> =
        tracks.groupBy { it.artist ?: "Unknown Artist" }
            .map { (artistName, items) ->
                AudioArtist(
                    name = artistName,
                    albumCount = items.mapNotNull { it.album }.distinct().size,
                    trackCount = items.size,
                    artworkUri = items.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                    items = items,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun groupAudioGenres(tracks: List<MediaItem>): List<AudioGenre> =
        tracks.groupBy { it.genre ?: "Unspecified" }
            .map { (genreName, items) ->
                AudioGenre(
                    name = genreName,
                    trackCount = items.size,
                    totalDurationMs = items.sumOf { it.durationMs },
                    items = items,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun sortItems(items: List<MediaItem>, sortOrder: SortOrder): List<MediaItem> =
        when (sortOrder) {
            SortOrder.NAME_ASC -> items.sortedBy { it.title.lowercase() }
            SortOrder.NAME_DESC -> items.sortedByDescending { it.title.lowercase() }
            SortOrder.DATE_DESC -> items.sortedByDescending { it.dateAddedSec }
            SortOrder.DATE_ASC -> items.sortedBy { it.dateAddedSec }
            SortOrder.DURATION_DESC -> items.sortedByDescending { it.durationMs }
            SortOrder.SIZE_DESC -> items.sortedByDescending { it.sizeBytes }
        }

    private fun normalizeFolderPath(rawPath: String): String {
        if (rawPath.isBlank()) return ""
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            rawPath.trimEnd('/')
        } else {
            File(rawPath).parent.orEmpty()
        }
    }

    companion object {
        private val PLAYABLE_EXTENSIONS = setOf(
            "mkv", "mp4", "m4v", "webm", "avi", "flv", "wmv", "mov", "ts", "m2ts",
            "mts", "vob", "mpg", "mpeg", "3gp", "ogv", "rmvb", "rm", "asf", "f4v",
            "flac", "opus", "alac", "mp3", "aac", "m4a", "ogg", "oga", "wav",
            "ac3", "eac3", "dts", "wma", "ape", "wv", "dsf", "mka", "m3u8", "m3u",
        )
    }
}
