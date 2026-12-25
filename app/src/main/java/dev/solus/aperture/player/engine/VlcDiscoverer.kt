package dev.solus.aperture.player.engine

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.MediaDiscoverer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.MediaBrowser
import java.util.Locale

data class DiscoveredItem(
    val name: String,
    val uri: String,
    val isDirectory: Boolean,
    val protocol: String,
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
) {
    fun toMediaItem(): MediaItem {
        val inferredType = MediaFormatUtils.inferMediaType(uri)
        return MediaItem(
            id = uri.hashCode().toLong(),
            uri = uri,
            title = name.ifBlank { MediaFormatUtils.extractTitleFromUri(uri) },
            displayName = name.ifBlank { MediaFormatUtils.extractTitleFromUri(uri) },
            durationMs = durationMs.coerceAtLeast(0L),
            codecHint = MediaFormatUtils.inferCodecHint(uri),
            artworkUri = artworkUri,
            mediaType = if (inferredType == MediaType.AUDIO) MediaType.AUDIO else MediaType.STREAM,
        )
    }
}

data class BrowseBreadcrumb(
    val title: String,
    val uri: String,
)

data class DiscovererState(
    val isDiscovering: Boolean = false,
    val isBrowsing: Boolean = false,
    val activeServices: List<String> = emptyList(),
    val lanDevices: List<DiscoveredItem> = emptyList(),
    val currentBrowsePath: String? = null,
    val browseBreadcrumbs: List<BrowseBreadcrumb> = emptyList(),
    val browsedItems: List<DiscoveredItem> = emptyList(),
    val errorMessage: String? = null,
)

/**
 * Discovers LAN media servers (UPnP, SMB, mDNS/Bonjour) using LibVLC's [MediaDiscoverer]
 * and browses remote SMB / FTP / SFTP / UPnP / HTTP directories via [MediaBrowser].
 */
class VlcDiscoverer(
    private val context: Context,
) {
    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var libVlc: LibVLC? = null
    private var discoveryBrowser: MediaBrowser? = null
    private var directoryBrowser: MediaBrowser? = null

    private val _state = MutableStateFlow(DiscovererState())
    val state: StateFlow<DiscovererState> = _state.asStateFlow()

    private val discoveredMap = LinkedHashMap<String, DiscoveredItem>()
    private val browsedMap = LinkedHashMap<String, DiscoveredItem>()

    private fun ensureLibVlc(): LibVLC {
        val existing = libVlc
        if (existing != null && !existing.isReleased) return existing
        if (!LibVlcNativeLoader.ensureLoaded()) {
            throw IllegalStateException(
                LibVlcNativeLoader.errorMessage ?: "LibVLC native library could not be loaded",
            )
        }
        val created = LibVLC(
            appContext,
            arrayListOf(
                "--no-drop-late-frames",
                "--no-skip-frames",
                "--network-caching=1500",
                "--smb-force-v1",
            ),
        )
        libVlc = created
        return created
    }

    /**
     * Queries available LibVLC LAN discovery modules (`upnp`, `microdns`, `smb`, etc.)
     * and starts active LAN share discovery.
     */
    fun startLanDiscovery() {
        mainHandler.post {
            runCatching {
                val vlc = ensureLibVlc()
                val lanDescriptions = MediaDiscoverer.list(
                    vlc,
                    MediaDiscoverer.Description.Category.Lan,
                ).orEmpty()
                val serviceNames = lanDescriptions.mapNotNull { desc ->
                    desc.longName?.takeIf { it.isNotBlank() } ?: desc.name
                }.distinct()

                releaseDiscoveryBrowserLocked()
                discoveredMap.clear()

                _state.update {
                    it.copy(
                        isDiscovering = true,
                        activeServices = serviceNames,
                        lanDevices = emptyList(),
                        errorMessage = null,
                    )
                }

                val browser = MediaBrowser(
                    vlc,
                    object : MediaBrowser.EventListener {
                        override fun onMediaAdded(index: Int, media: IMedia) {
                            val item = media.toDiscoveredItem(defaultDirectory = true)
                            discoveredMap[item.uri] = item
                            _state.update { current ->
                                current.copy(lanDevices = discoveredMap.values.toList())
                            }
                        }

                        override fun onMediaRemoved(index: Int, media: IMedia) {
                            val uri = media.uri?.toString() ?: return
                            discoveredMap.remove(uri)
                            _state.update { current ->
                                current.copy(lanDevices = discoveredMap.values.toList())
                            }
                        }

                        override fun onBrowseEnd() {
                            _state.update { it.copy(isDiscovering = false) }
                        }
                    },
                    mainHandler,
                )
                discoveryBrowser = browser
                browser.discoverNetworkShares()

                // Discovery stays open for live LAN broadcasts; clear spinner after an initial sweep
                mainHandler.postDelayed({
                    _state.update { current ->
                        if (current.isDiscovering) current.copy(isDiscovering = false) else current
                    }
                }, 4_500L)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isDiscovering = false,
                        errorMessage = err.localizedMessage ?: "Unable to start LAN discovery",
                    )
                }
            }
        }
    }

    fun stopLanDiscovery() {
        mainHandler.post {
            releaseDiscoveryBrowserLocked()
            _state.update { it.copy(isDiscovering = false) }
        }
    }

    /**
     * Browses a remote network share or directory URI (`smb://`, `ftp://`, `sftp://`, `upnp://`, `http://`).
     */
    fun browseUrl(
        uri: String,
        title: String = MediaFormatUtils.extractTitleFromUri(uri),
        resetBreadcrumbs: Boolean = false,
    ) {
        val cleanUri = uri.trim()
        if (cleanUri.isEmpty()) return

        mainHandler.post {
            runCatching {
                val vlc = ensureLibVlc()
                releaseDirectoryBrowserLocked()
                browsedMap.clear()

                val nextBreadcrumbs = if (resetBreadcrumbs) {
                    listOf(BrowseBreadcrumb(title = title.ifBlank { cleanUri }, uri = cleanUri))
                } else {
                    val existing = _state.value.browseBreadcrumbs
                    val existingIdx = existing.indexOfFirst { it.uri == cleanUri }
                    if (existingIdx >= 0) {
                        existing.take(existingIdx + 1)
                    } else {
                        existing + BrowseBreadcrumb(title = title.ifBlank { cleanUri }, uri = cleanUri)
                    }
                }

                _state.update {
                    it.copy(
                        isBrowsing = true,
                        currentBrowsePath = cleanUri,
                        browseBreadcrumbs = nextBreadcrumbs,
                        browsedItems = emptyList(),
                        errorMessage = null,
                    )
                }

                val browser = MediaBrowser(
                    vlc,
                    object : MediaBrowser.EventListener {
                        override fun onMediaAdded(index: Int, media: IMedia) {
                            val item = media.toDiscoveredItem(defaultDirectory = false)
                            browsedMap[item.uri] = item
                            val sorted = browsedMap.values.sortedWith(
                                compareByDescending<DiscoveredItem> { it.isDirectory }
                                    .thenBy { it.name.lowercase(Locale.US) },
                            )
                            _state.update { current -> current.copy(browsedItems = sorted) }
                        }

                        override fun onMediaRemoved(index: Int, media: IMedia) {
                            val removedUri = media.uri?.toString() ?: return
                            browsedMap.remove(removedUri)
                            _state.update { current ->
                                current.copy(browsedItems = browsedMap.values.toList())
                            }
                        }

                        override fun onBrowseEnd() {
                            _state.update { it.copy(isBrowsing = false) }
                        }
                    },
                    mainHandler,
                )
                directoryBrowser = browser
                browser.browse(
                    Uri.parse(cleanUri),
                    MediaBrowser.Flag.Interact or MediaBrowser.Flag.NoSlavesAutodetect,
                )
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isBrowsing = false,
                        errorMessage = err.localizedMessage ?: "Failed to browse $cleanUri",
                    )
                }
            }
        }
    }

    /**
     * Navigates up one directory in the remote browser breadcrumb stack.
     * Returns `true` if handled internally, or `false` if already closed.
     */
    fun navigateUp(): Boolean {
        val crumbs = _state.value.browseBreadcrumbs
        if (crumbs.isEmpty()) return false
        return if (crumbs.size <= 1) {
            closeBrowser()
            true
        } else {
            val parent = crumbs[crumbs.lastIndex - 1]
            browseUrl(uri = parent.uri, title = parent.title, resetBreadcrumbs = false)
            true
        }
    }

    fun closeBrowser() {
        mainHandler.post {
            releaseDirectoryBrowserLocked()
            browsedMap.clear()
            _state.update {
                it.copy(
                    isBrowsing = false,
                    currentBrowsePath = null,
                    browseBreadcrumbs = emptyList(),
                    browsedItems = emptyList(),
                )
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        mainHandler.post {
            releaseDiscoveryBrowserLocked()
            releaseDirectoryBrowserLocked()
            runCatching {
                libVlc?.let { if (!it.isReleased) it.release() }
            }
            libVlc = null
            discoveredMap.clear()
            browsedMap.clear()
            _state.value = DiscovererState()
        }
    }

    private fun releaseDiscoveryBrowserLocked() {
        runCatching { discoveryBrowser?.release() }
        discoveryBrowser = null
    }

    private fun releaseDirectoryBrowserLocked() {
        runCatching { directoryBrowser?.release() }
        directoryBrowser = null
    }

    private fun IMedia.toDiscoveredItem(defaultDirectory: Boolean): DiscoveredItem {
        val rawUri = uri?.toString().orEmpty()
        val metaTitle = runCatching { getMeta(IMedia.Meta.Title) }.getOrNull()
        val artwork = runCatching { getMeta(IMedia.Meta.ArtworkURL) }.getOrNull()
        val isDir = type == IMedia.Type.Directory || (defaultDirectory && type != IMedia.Type.File)
        val scheme = MediaFormatUtils.extractScheme(rawUri)?.uppercase(Locale.US) ?: "LAN"
        val displayTitle = metaTitle?.takeIf { it.isNotBlank() }
            ?: MediaFormatUtils.extractTitleFromUri(rawUri).ifBlank { rawUri }
        return DiscoveredItem(
            name = displayTitle,
            uri = rawUri,
            isDirectory = isDir,
            protocol = scheme,
            durationMs = duration.coerceAtLeast(0L),
            artworkUri = artwork?.takeIf { it.isNotBlank() },
        )
    }
}
