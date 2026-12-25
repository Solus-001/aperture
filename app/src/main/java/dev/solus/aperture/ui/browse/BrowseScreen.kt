package dev.solus.aperture.ui.browse

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.NetworkProtocol
import dev.solus.aperture.domain.model.NetworkShare
import dev.solus.aperture.domain.model.StreamEntry
import dev.solus.aperture.domain.model.YtDlpDownloadStatus
import dev.solus.aperture.domain.model.YtDlpDownloadTask
import dev.solus.aperture.domain.model.YtDlpFormatOption
import dev.solus.aperture.domain.model.YtDlpMediaInfo
import dev.solus.aperture.domain.model.YtDlpQualityPreset
import dev.solus.aperture.player.engine.DiscoveredItem
import dev.solus.aperture.player.engine.DiscovererState
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayButton
import dev.solus.aperture.theme.TactileClayCard
import dev.solus.aperture.theme.TactileClayChip
import dev.solus.aperture.theme.TactileClayIconButton
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.staggeredEntrance
import dev.solus.aperture.theme.tactileClayWell
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.DurationBadge
import dev.solus.aperture.ui.components.GlassIconButton
import dev.solus.aperture.ui.components.GlassPillButton
import dev.solus.aperture.ui.components.SectionHeader
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    onPlayStreamUrl: (url: String, title: String?) -> Unit,
    onPlayYtDlpStream: (info: YtDlpMediaInfo, option: YtDlpFormatOption, audioOnly: Boolean) -> Unit,
    onPlayMediaItem: (item: MediaItem, queue: List<MediaItem>) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val keyboardController = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showShareDialog by remember { mutableStateOf(false) }
    var editingShare by remember { mutableStateOf<NetworkShare?>(null) }
    var deleteShareTarget by remember { mutableStateOf<NetworkShare?>(null) }

    LaunchedEffect(state.discoverer.errorMessage) {
        val err = state.discoverer.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.clearDiscovererError()
    }

    LaunchedEffect(state.ytDlp.errorMessage) {
        val err = state.ytDlp.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.clearYtDlpError()
    }

    BackHandler(enabled = state.discoverer.currentBrowsePath != null) {
        viewModel.navigateUpDirectory()
    }

    val openFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val label = DocumentFile.fromTreeUri(context, treeUri)?.name
                ?: treeUri.lastPathSegment
                ?: "Selected Folder"
            viewModel.loadSafDirectory(treeUri, label)
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.resolveLocalUri(uri) { item ->
                onPlayMediaItem(item, listOf(item))
            }
        }
    }

    fun launchStreamFromInput() {
        val url = viewModel.validateAndPrepareStreamUrl() ?: return
        keyboardController?.hide()
        viewModel.resolveDirectStreamForPlayback(
            rawUrl = url,
            onResolved = { resolved ->
                onPlayYtDlpStream(
                    resolved.info,
                    resolved.selectedFormat,
                    resolved.selectedFormat.isAudioOnly,
                )
            },
            onFallbackDirectUrl = { directUrl ->
                onPlayStreamUrl(directUrl, null)
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        if (state.discoverer.currentBrowsePath != null) {
            RemoteDirectoryBrowserView(
                discovererState = state.discoverer,
                onNavigateUp = { viewModel.navigateUpDirectory() },
                onClose = viewModel::closeRemoteBrowser,
                onJumpBreadcrumb = viewModel::jumpToBreadcrumb,
                onOpenDirectory = viewModel::browseDirectory,
                onPlayItem = { item ->
                    val playableSiblings = state.discoverer.browsedItems
                        .filter { !it.isDirectory }
                        .map { it.toMediaItem() }
                    val clickedMedia = item.toMediaItem()
                    val queue = playableSiblings.ifEmpty { listOf(clickedMedia) }
                    onPlayMediaItem(clickedMedia, queue)
                },
                bottomContentPadding = bottomContentPadding,
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Screen Title
                item(key = "browse_title") {
                    Column(modifier = Modifier.staggeredEntrance(0)) {
                        Text(
                            text = "Browse",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "yt-dlp web videos, direct streams, LAN shares, local SAF & history",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                // 1. OPEN NETWORK STREAM & YT-DLP HERO CARD
                item(key = "network_stream_hero") {
                    TactileClayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1),
                        containerColor = scheme.surfaceContainerHigh,
                        borderColor = scheme.primary.copy(alpha = 0.34f),
                        extrusionDepth = 5.dp,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(ApertureCornerShapes.Thumbnail)
                                        .background(scheme.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (state.isYtDlpDetected) Icons.Rounded.AutoAwesome else Icons.Rounded.LiveTv,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Stream & yt-dlp Resolver",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = scheme.onSurface,
                                        )
                                        CodecBadge(
                                            label = if (state.isYtDlpDetected) "YT-DLP LINK" else "VLC + YT-DLP",
                                            style = CodecBadgeStyle.ACCENT,
                                        )
                                    }
                                    Text(
                                        text = "YouTube, Vimeo, Twitch, Reddit, HLS, DASH, RTSP, SMB, FTP",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = state.streamUrlInput,
                                onValueChange = viewModel::updateStreamInput,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(
                                        text = "Paste YouTube, web link, or https://…/stream.m3u8",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                singleLine = true,
                                isError = state.streamUrlError != null,
                                supportingText = state.streamUrlError?.let { err -> { Text(err) } },
                                trailingIcon = if (state.streamUrlInput.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { viewModel.updateStreamInput("") }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear URL")
                                        }
                                    }
                                } else {
                                    null
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go,
                                ),
                                keyboardActions = KeyboardActions(onGo = { launchStreamFromInput() }),
                                shape = ApertureCornerShapes.Thumbnail,
                            )

                            // Smart Detection Banner when a yt-dlp link is recognized
                            AnimatedVisibility(visible = state.isYtDlpDetected) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tactileClayWell(shape = ApertureCornerShapes.Thumbnail)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Web media link detected — pick resolution, stream in LibVLC, or download offline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurface,
                                    )
                                }
                            }

                            // Primary Actions: Stream + Resolve / Quality Picker (yt-dlp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TactileClayButton(
                                    onClick = { launchStreamFromInput() },
                                    icon = Icons.Rounded.PlayArrow,
                                    text = if (state.ytDlp.isResolving) "Resolving…" else "Stream",
                                    enabled = state.streamUrlInput.isNotBlank() && !state.ytDlp.isResolving,
                                    extrusionDepth = 3.5.dp,
                                    modifier = Modifier.weight(1f),
                                )
                                TactileClayButton(
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.resolveWithYtDlp()
                                    },
                                    icon = Icons.Rounded.HighQuality,
                                    text = "Quality / DL",
                                    containerColor = if (state.isYtDlpDetected) {
                                        scheme.secondary
                                    } else {
                                        scheme.surfaceContainer
                                    },
                                    contentColor = if (state.isYtDlpDetected) {
                                        scheme.onSecondary
                                    } else {
                                        scheme.onSurface
                                    },
                                    enabled = state.streamUrlInput.isNotBlank() && !state.ytDlp.isResolving,
                                    extrusionDepth = 3.5.dp,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            AnimatedVisibility(visible = state.ytDlp.isResolving) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tactileClayWell(shape = ApertureCornerShapes.Thumbnail)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = scheme.primary,
                                    )
                                    Text(
                                        text = "Extracting formats & streams via yt-dlp…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Sample Public Test Streams Quick Chips
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Quick Test Streams",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SamplePublicStreams.forEach { sample ->
                                        GlassPillButton(
                                            onClick = {
                                                viewModel.updateStreamInput(sample.url)
                                                onPlayStreamUrl(sample.url, sample.title)
                                            },
                                            icon = Icons.Rounded.PlayArrow,
                                            text = "${sample.title} (${sample.badge})",
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }

                            // Recent Stream History
                            if (state.streamHistory.isNotEmpty()) {
                                HorizontalDivider(color = extended.cardBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Recent Streams",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = viewModel::clearStreamHistory) {
                                        Text("Clear", style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.streamHistory.take(6).forEach { entry ->
                                        StreamHistoryRow(
                                            entry = entry,
                                            onPlay = {
                                                viewModel.resolveDirectStreamForPlayback(
                                                    rawUrl = entry.url,
                                                    onResolved = { resolved ->
                                                        onPlayYtDlpStream(
                                                            resolved.info,
                                                            resolved.selectedFormat,
                                                            resolved.selectedFormat.isAudioOnly,
                                                        )
                                                    },
                                                    onFallbackDirectUrl = { directUrl ->
                                                        onPlayStreamUrl(directUrl, entry.title)
                                                    },
                                                )
                                            },
                                            onTogglePin = { viewModel.toggleStreamPin(entry.id) },
                                            onDelete = { viewModel.deleteStreamEntry(entry.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. LIVE YT-DLP DOWNLOADS QUEUE
                if (state.ytDlp.downloads.isNotEmpty()) {
                    item(key = "ytdlp_downloads_queue") {
                        Column(
                            modifier = Modifier.staggeredEntrance(2),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val hasTerminal = state.ytDlp.downloads.any { it.status.isTerminal }
                            SectionHeader(
                                title = "yt-dlp Downloads",
                                subtitle = "Saved into Movies/Aperture & Music/Aperture",
                                count = state.ytDlp.downloads.size,
                                icon = Icons.Rounded.CloudDownload,
                                trailingContent = if (hasTerminal) {
                                    {
                                        TextButton(onClick = viewModel::clearCompletedDownloads) {
                                            Text("Clear Finished", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                } else {
                                    null
                                },
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                state.ytDlp.downloads.forEach { task ->
                                    YtDlpDownloadCard(
                                        task = task,
                                        onPlay = {
                                            viewModel.resolveCompletedDownload(task) { item ->
                                                onPlayMediaItem(item, listOf(item))
                                            }
                                        },
                                        onCancel = { viewModel.cancelYtDlpDownload(task.id) },
                                        onRemove = { viewModel.removeYtDlpDownload(task.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. LAN DISCOVERY (UPnP / SMB / mDNS)
                item(key = "lan_discovery") {
                    Column(
                        modifier = Modifier.staggeredEntrance(3),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SectionHeader(
                            title = "Local Network (LAN)",
                            subtitle = if (state.discoverer.activeServices.isNotEmpty()) {
                                state.discoverer.activeServices.joinToString(" • ")
                            } else {
                                "UPnP / DLNA, SMB & mDNS discovery"
                            },
                            count = state.discoverer.lanDevices.size.takeIf { it > 0 },
                            icon = Icons.Rounded.Lan,
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (state.discoverer.isDiscovering) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = scheme.primary,
                                        )
                                    }
                                    GlassPillButton(
                                        onClick = {
                                            if (state.discoverer.isDiscovering) {
                                                viewModel.stopLanDiscovery()
                                            } else {
                                                viewModel.startLanDiscovery()
                                            }
                                        },
                                        icon = Icons.Rounded.Refresh,
                                        text = if (state.discoverer.isDiscovering) "Stop" else "Scan LAN",
                                        selected = state.discoverer.isDiscovering,
                                    )
                                }
                            },
                        )

                        if (state.discoverer.lanDevices.isEmpty()) {
                            TactileClayCard(
                                modifier = Modifier.fillMaxWidth(),
                                extrusionDepth = 3.5.dp,
                                contentPadding = PaddingValues(16.dp),
                            ) {
                                Text(
                                    text = if (state.discoverer.isDiscovering) {
                                        "Scanning your Wi-Fi network for SMB, UPnP / DLNA, and mDNS media servers…"
                                    } else {
                                        "Tap \"Scan LAN\" to discover NAS drives, Plex/Jellyfin DLNA servers, and Windows/Samba shares on your Wi-Fi."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.discoverer.lanDevices.forEach { device ->
                                    DiscoveredItemCard(
                                        item = device,
                                        onClick = {
                                            if (device.isDirectory) {
                                                viewModel.browseLanDevice(device)
                                            } else {
                                                val media = device.toMediaItem()
                                                onPlayMediaItem(media, listOf(media))
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. SAVED NETWORK SHARES (SMB / FTP / SFTP / WebDAV / HTTP / RTSP)
                item(key = "network_shares") {
                    Column(
                        modifier = Modifier.staggeredEntrance(4),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SectionHeader(
                            title = "Saved Network Shares",
                            subtitle = "SMB, FTP, SFTP, WebDAV & RTSP servers",
                            count = state.networkShares.size.takeIf { it > 0 },
                            icon = Icons.Rounded.Dns,
                            trailingContent = {
                                GlassPillButton(
                                    onClick = {
                                        editingShare = null
                                        showShareDialog = true
                                    },
                                    icon = Icons.Rounded.Add,
                                    text = "Add Server",
                                    selected = true,
                                )
                            },
                        )

                        if (state.networkShares.isEmpty()) {
                            TactileClayCard(
                                modifier = Modifier.fillMaxWidth(),
                                extrusionDepth = 3.5.dp,
                                onClick = {
                                    editingShare = null
                                    showShareDialog = true
                                },
                                contentPadding = PaddingValues(16.dp),
                            ) {
                                Text(
                                    text = "No saved servers yet. Tap \"Add Server\" to bookmark SMB/NAS folders, FTP/SFTP hosts, WebDAV mounts, or RTSP cameras.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.networkShares.forEach { share ->
                                    NetworkShareCard(
                                        share = share,
                                        onBrowse = { viewModel.browseNetworkShare(share) },
                                        onPlay = { onPlayStreamUrl(share.toVlcUrl(), share.name) },
                                        onEdit = {
                                            editingShare = share
                                            showShareDialog = true
                                        },
                                        onDelete = { deleteShareTarget = share },
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. LOCAL STORAGE BROWSER (SAF)
                item(key = "local_storage") {
                    Column(
                        modifier = Modifier.staggeredEntrance(5),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SectionHeader(
                            title = "Local Storage & SAF",
                            subtitle = "Browse SD cards, USB OTG & any local folder",
                            icon = Icons.Rounded.SdStorage,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TactileClayButton(
                                onClick = { openFolderLauncher.launch(null) },
                                icon = Icons.Rounded.FolderOpen,
                                text = "Browse Folder",
                                extrusionDepth = 3.5.dp,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            )
                            TactileClayButton(
                                onClick = { openFileLauncher.launch(arrayOf("*/*")) },
                                icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                                text = "Open Any File",
                                containerColor = scheme.surfaceContainerHigh,
                                contentColor = scheme.onSurface,
                                extrusionDepth = 3.5.dp,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }

                        AnimatedVisibility(visible = state.safFolder.treeUri != null) {
                            TactileClayCard(
                                modifier = Modifier.fillMaxWidth(),
                                extrusionDepth = 3.5.dp,
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Folder,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                            )
                                            Text(
                                                text = state.safFolder.folderLabel,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = scheme.onSurface,
                                            )
                                        }
                                        IconButton(
                                            onClick = viewModel::clearSafDirectory,
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Close folder",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    if (state.safFolder.isLoading) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                            Text(
                                                text = "Scanning folder…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = scheme.onSurfaceVariant,
                                            )
                                        }
                                    } else if (state.safFolder.items.isEmpty()) {
                                        Text(
                                            text = "No media files found in this folder.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    } else {
                                        state.safFolder.items.forEach { item ->
                                            CompactMediaRow(
                                                item = item,
                                                onClick = { onPlayMediaItem(item, state.safFolder.items) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. FAVORITES QUICK-ACCESS
                if (state.favorites.isNotEmpty()) {
                    item(key = "favorites_section") {
                        Column(
                            modifier = Modifier.staggeredEntrance(6),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(
                                title = "Favorites",
                                count = state.favorites.size,
                                icon = Icons.Rounded.Favorite,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(items = state.favorites, key = { "fav_${it.uri}" }) { item ->
                                    QuickMediaChipCard(
                                        item = item,
                                        onClick = { onPlayMediaItem(item, state.favorites) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 7. WATCH HISTORY QUICK-ACCESS
                if (state.watchHistory.isNotEmpty()) {
                    item(key = "history_section") {
                        Column(
                            modifier = Modifier.staggeredEntrance(7),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(
                                title = "Watch & Listen History",
                                count = state.watchHistory.size,
                                icon = Icons.Rounded.History,
                                trailingContent = {
                                    TextButton(onClick = {
                                        viewModel.clearWatchHistory()
                                        scope.launch { snackbarHostState.showSnackbar("History cleared") }
                                    }) {
                                        Text("Clear All", style = MaterialTheme.typography.labelMedium)
                                    }
                                },
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.watchHistory.take(8).forEach { item ->
                                    CompactMediaRow(
                                        item = item,
                                        onClick = { onPlayMediaItem(item, listOf(item)) },
                                        onRemove = { viewModel.removeHistoryItem(item.uri) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomContentPadding),
        )
    }

    // Sculpted yt-dlp Format & Quality Picker Modal Sheet
    state.ytDlp.resolvedInfo?.let { info ->
        YtDlpFormatSheet(
            info = info,
            defaultQuality = state.ytDlp.preferredQuality,
            selectFormatForPreset = { preset -> viewModel.selectFormatForPreset(info, preset) },
            onDismiss = viewModel::dismissYtDlpSheet,
            onStreamNow = { preset ->
                val option = viewModel.selectFormatForPreset(info, preset)
                if (option != null) {
                    viewModel.dismissYtDlpSheet()
                    onPlayYtDlpStream(info, option, preset.isAudioOnly || option.isAudioOnly)
                } else {
                    scope.launch { snackbarHostState.showSnackbar("No playable stream found for ${preset.label}") }
                }
            },
            onPlayAsAudio = {
                val audioOption = viewModel.selectFormatForPreset(info, YtDlpQualityPreset.AUDIO_ONLY)
                    ?: viewModel.selectFormatForPreset(info, YtDlpQualityPreset.BEST)
                if (audioOption != null) {
                    viewModel.dismissYtDlpSheet()
                    onPlayYtDlpStream(info, audioOption, true)
                } else {
                    scope.launch { snackbarHostState.showSnackbar("No audio stream available for this link") }
                }
            },
            onDownloadOffline = { preset ->
                viewModel.enqueueYtDlpDownload(info, preset, audioOnly = preset.isAudioOnly)
                scope.launch { snackbarHostState.showSnackbar("Queued download: ${info.title} (${preset.label})") }
            },
        )
    }

    if (showShareDialog) {
        NetworkShareEditorDialog(
            initial = editingShare,
            onDismiss = {
                showShareDialog = false
                editingShare = null
            },
            onSave = { share ->
                viewModel.saveNetworkShare(share)
                showShareDialog = false
                editingShare = null
                scope.launch { snackbarHostState.showSnackbar("Saved \"${share.name.ifBlank { share.host }}\"") }
            },
        )
    }

    deleteShareTarget?.let { share ->
        AlertDialog(
            onDismissRequest = { deleteShareTarget = null },
            title = { Text("Remove Network Share?") },
            text = { Text("Remove \"${share.name}\" (${share.host}) from saved servers?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteNetworkShare(share.id)
                        deleteShareTarget = null
                    },
                ) {
                    Text("Remove", color = scheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteShareTarget = null }) { Text("Cancel") }
            },
        )
    }
}

/**
 * Sculpted Tactile Clay modal sheet for picking `yt-dlp` stream/download quality (`Best`,
 * `2160p`, `1440p`, `1080p`, `720p`, `480p`, `360p`, `Audio Only`), streaming directly in
 * LibVLC, playing as audio, or queueing an offline FFmpeg-merged download.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YtDlpFormatSheet(
    info: YtDlpMediaInfo,
    defaultQuality: YtDlpQualityPreset,
    selectFormatForPreset: (YtDlpQualityPreset) -> YtDlpFormatOption?,
    onDismiss: () -> Unit,
    onStreamNow: (YtDlpQualityPreset) -> Unit,
    onPlayAsAudio: () -> Unit,
    onDownloadOffline: (YtDlpQualityPreset) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedQuality by rememberSaveable(info.sourceUrl) { mutableStateOf(defaultQuality) }
    val matchedOption = remember(info, selectedQuality) { selectFormatForPreset(selectedQuality) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = ApertureCornerShapes.Sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Thumbnail + Title Header Card
            TactileClayCard(
                modifier = Modifier.fillMaxWidth(),
                extrusionDepth = 4.dp,
                contentPadding = PaddingValues(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(116.dp)
                            .aspectRatio(16f / 9f)
                            .clip(ApertureCornerShapes.Thumbnail)
                            .background(scheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!info.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = info.thumbnailUrl,
                                contentDescription = info.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = scheme.primary,
                            )
                        }
                        if (info.durationMs > 0L) {
                            DurationBadge(
                                durationText = MediaFormatUtils.formatDuration(info.durationMs),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = info.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (info.uploader.isNotBlank()) {
                            Text(
                                text = info.uploader,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (info.extractor.isNotBlank()) {
                                CodecBadge(label = info.extractor, style = CodecBadgeStyle.ACCENT)
                            }
                            if (info.formats.isNotEmpty()) {
                                CodecBadge(label = "${info.formats.size} FORMATS", style = CodecBadgeStyle.STANDARD)
                            }
                        }
                    }
                }
            }

            // Quality Selector Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select Quality",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    YtDlpQualityPreset.entries.forEach { preset ->
                        TactileClayChip(
                            label = preset.label,
                            selected = selectedQuality == preset,
                            onClick = { selectedQuality = preset },
                        )
                    }
                }
            }

            // Matched Format Details Well
            matchedOption?.let { opt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactileClayWell(shape = ApertureCornerShapes.Thumbnail)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = opt.label.ifBlank { selectedQuality.label },
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val detail = buildString {
                            if (opt.ext.isNotBlank()) append(opt.ext.uppercase())
                            if (opt.fps > 0) {
                                if (isNotEmpty()) append(" • ")
                                append("${opt.fps}fps")
                            }
                            if (opt.isAdaptiveDash) {
                                if (isNotEmpty()) append(" • ")
                                append("DASH")
                            }
                            if (opt.fileSizeBytes > 0L) {
                                if (isNotEmpty()) append(" • ")
                                append(MediaFormatUtils.formatFileSize(opt.fileSizeBytes))
                            }
                        }
                        if (detail.isNotEmpty()) {
                            Text(
                                text = detail,
                                style = TabularMonoStyle,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (opt.vcodec.isNotBlank() && opt.vcodec != "none") {
                        CodecBadge(label = opt.vcodec.substringBefore('.').take(6), style = CodecBadgeStyle.STANDARD)
                    }
                }
            }

            // Action Buttons: Stream Now, Play as Audio, Download Offline
            TactileClayButton(
                onClick = { onStreamNow(selectedQuality) },
                icon = Icons.Rounded.PlayArrow,
                text = if (selectedQuality.isAudioOnly) "Stream Audio Now" else "Stream Now (${selectedQuality.label})",
                extrusionDepth = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TactileClayButton(
                    onClick = onPlayAsAudio,
                    icon = Icons.Rounded.Headphones,
                    text = "Play as Audio",
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                    extrusionDepth = 3.5.dp,
                    modifier = Modifier.weight(1f),
                )
                TactileClayButton(
                    onClick = { onDownloadOffline(selectedQuality) },
                    icon = Icons.Rounded.Download,
                    text = "Download Offline",
                    containerColor = scheme.secondary,
                    contentColor = scheme.onSecondary,
                    extrusionDepth = 3.5.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun YtDlpDownloadCard(
    task: YtDlpDownloadTask,
    onPlay: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val canPlay = task.status == YtDlpDownloadStatus.COMPLETED && !task.outputPath.isNullOrBlank()

    TactileClayCard(
        modifier = Modifier.fillMaxWidth(),
        extrusionDepth = 4.dp,
        borderColor = when (task.status) {
            YtDlpDownloadStatus.COMPLETED -> scheme.primary.copy(alpha = 0.40f)
            YtDlpDownloadStatus.FAILED -> scheme.error.copy(alpha = 0.45f)
            else -> null
        },
        onClick = if (canPlay) onPlay else null,
        contentPadding = PaddingValues(13.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(ApertureCornerShapes.Thumbnail)
                        .background(scheme.primaryContainer.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when (task.status) {
                            YtDlpDownloadStatus.COMPLETED -> Icons.Rounded.CheckCircle
                            YtDlpDownloadStatus.FAILED -> Icons.Rounded.ErrorOutline
                            else -> if (task.isAudioOnly) Icons.Rounded.MusicNote else Icons.Rounded.CloudDownload
                        },
                        contentDescription = null,
                        tint = if (task.status == YtDlpDownloadStatus.FAILED) scheme.error else scheme.primary,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CodecBadge(
                            label = task.status.label,
                            style = if (task.status == YtDlpDownloadStatus.COMPLETED || task.status.isInProgress) {
                                CodecBadgeStyle.ACCENT
                            } else {
                                CodecBadgeStyle.STANDARD
                            },
                        )
                        CodecBadge(label = task.qualityLabel, style = CodecBadgeStyle.STANDARD)
                        if (task.status == YtDlpDownloadStatus.DOWNLOADING && task.etaSeconds >= 0L) {
                            Text(
                                text = "ETA ${MediaFormatUtils.formatDuration(task.etaSeconds * 1000L)}",
                                style = TabularMonoStyle,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (task.status.isInProgress) {
                    TactileClayIconButton(
                        onClick = onCancel,
                        icon = Icons.Rounded.Stop,
                        contentDescription = "Cancel download",
                        size = 36.dp,
                        iconSize = 18.dp,
                    )
                } else {
                    if (canPlay) {
                        TactileClayIconButton(
                            onClick = onPlay,
                            icon = Icons.Rounded.PlayArrow,
                            contentDescription = "Play downloaded file",
                            selected = true,
                            size = 36.dp,
                            iconSize = 18.dp,
                        )
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove task",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (task.status.isInProgress) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val progress = (task.progressPercent / 100f).coerceIn(0f, 1f)
                    if (task.status == YtDlpDownloadStatus.DOWNLOADING && task.progressPercent > 0f) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(ApertureCornerShapes.Pill),
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(ApertureCornerShapes.Pill),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = task.statusLine.ifBlank { task.status.label },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (task.progressPercent > 0f) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${task.progressPercent.roundToInt()}%",
                                style = TabularMonoStyle,
                                color = scheme.primary,
                            )
                        }
                    }
                }
            } else if (!task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (canPlay) {
                Text(
                    text = "Saved offline — tap card to play in Aperture",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.primary,
                )
            }
        }
    }
}

@Composable
private fun RemoteDirectoryBrowserView(
    discovererState: DiscovererState,
    onNavigateUp: () -> Unit,
    onClose: () -> Unit,
    onJumpBreadcrumb: (uri: String, title: String) -> Unit,
    onOpenDirectory: (DiscoveredItem) -> Unit,
    onPlayItem: (DiscoveredItem) -> Unit,
    bottomContentPadding: Dp,
) {
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Up one level",
                onClick = onNavigateUp,
                size = 40.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = discovererState.browseBreadcrumbs.lastOrNull()?.title ?: "Remote Folder",
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = discovererState.currentBrowsePath.orEmpty(),
                    style = TabularMonoStyle,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close remote browser",
                onClick = onClose,
                size = 38.dp,
            )
        }

        if (discovererState.browseBreadcrumbs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                discovererState.browseBreadcrumbs.forEachIndexed { idx, crumb ->
                    TactileClayChip(
                        label = crumb.title,
                        selected = idx == discovererState.browseBreadcrumbs.lastIndex,
                        onClick = { onJumpBreadcrumb(crumb.uri, crumb.title) },
                    )
                    if (idx < discovererState.browseBreadcrumbs.lastIndex) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        if (discovererState.isBrowsing && discovererState.browsedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomContentPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = scheme.primary)
                    Text(
                        text = "Listing remote directory…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        } else if (discovererState.browsedItems.isEmpty()) {
            TactileClayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentPadding = PaddingValues(20.dp),
            ) {
                Text(
                    text = "This remote directory is empty or requires credentials.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = discovererState.browsedItems,
                    key = { "remote_${it.uri}" },
                ) { item ->
                    DiscoveredItemCard(
                        item = item,
                        onClick = {
                            if (item.isDirectory) onOpenDirectory(item) else onPlayItem(item)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamHistoryRow(
    entry: StreamEntry,
    onPlay: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactileClayWell(shape = ApertureCornerShapes.Thumbnail)
            .clickable(role = Role.Button, onClick = onPlay)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.url,
                style = TabularMonoStyle,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = if (entry.isPinned) "Unpin stream" else "Pin stream",
                tint = if (entry.isPinned) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(17.dp),
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = "Delete stream entry",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun DiscoveredItemCard(
    item: DiscoveredItem,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    TactileClayCard(
        modifier = Modifier.fillMaxWidth(),
        extrusionDepth = 3.5.dp,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(ApertureCornerShapes.Thumbnail)
                    .background(scheme.primaryContainer.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (item.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(21.dp),
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    CodecBadge(label = item.protocol, style = CodecBadgeStyle.STANDARD)
                }
                Text(
                    text = item.uri,
                    style = TabularMonoStyle,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = if (item.isDirectory) {
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight
                } else {
                    Icons.Rounded.PlayArrow
                },
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NetworkShareCard(
    share: NetworkShare,
    onBrowse: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    TactileClayCard(
        modifier = Modifier.fillMaxWidth(),
        extrusionDepth = 4.dp,
        onClick = onBrowse,
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(ApertureCornerShapes.Thumbnail)
                        .background(scheme.secondaryContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = share.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        CodecBadge(label = share.protocol.label, style = CodecBadgeStyle.ACCENT)
                    }
                    Text(
                        text = buildString {
                            append(share.host)
                            if (share.port > 0 && share.port != share.protocol.defaultPort) {
                                append(":${share.port}")
                            }
                            if (share.path.isNotBlank()) {
                                if (!share.path.startsWith("/")) append("/")
                                append(share.path)
                            }
                        },
                        style = TabularMonoStyle,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit share", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete share", modifier = Modifier.size(18.dp))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPillButton(
                    onClick = onBrowse,
                    icon = Icons.Rounded.FolderOpen,
                    text = "Browse",
                    selected = true,
                )
                GlassPillButton(
                    onClick = onPlay,
                    icon = Icons.Rounded.PlayArrow,
                    text = "Play URL",
                )
            }
        }
    }
}

@Composable
private fun QuickMediaChipCard(
    item: MediaItem,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    TactileClayCard(
        modifier = Modifier.width(172.dp),
        extrusionDepth = 3.5.dp,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (item.mediaType == MediaType.AUDIO) Icons.Rounded.MusicNote else Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                if (item.codecHint.isNotBlank()) {
                    CodecBadge(label = item.codecHint, style = CodecBadgeStyle.STANDARD)
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.durationMs > 0L) {
                Text(
                    text = MediaFormatUtils.formatDuration(item.durationMs),
                    style = TabularMonoStyle,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CompactMediaRow(
    item: MediaItem,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme

    TactileClayCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ApertureCornerShapes.Thumbnail,
        extrusionDepth = 3.dp,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (item.mediaType == MediaType.AUDIO) Icons.Rounded.MusicNote else Icons.Rounded.Movie,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.codecHint.isNotBlank()) {
                        CodecBadge(label = item.codecHint, style = CodecBadgeStyle.STANDARD)
                    }
                    if (item.durationMs > 0L) {
                        Text(
                            text = MediaFormatUtils.formatDuration(item.durationMs),
                            style = TabularMonoStyle,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove from history",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NetworkShareEditorDialog(
    initial: NetworkShare?,
    onDismiss: () -> Unit,
    onSave: (NetworkShare) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var protocol by rememberSaveable { mutableStateOf(initial?.protocol ?: NetworkProtocol.SMB) }
    var host by rememberSaveable { mutableStateOf(initial?.host.orEmpty()) }
    var portText by rememberSaveable {
        mutableStateOf((initial?.port ?: protocol.defaultPort).toString())
    }
    var path by rememberSaveable { mutableStateOf(initial?.path.orEmpty()) }
    var username by rememberSaveable { mutableStateOf(initial?.username.orEmpty()) }
    var password by rememberSaveable { mutableStateOf(initial?.password.orEmpty()) }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Add Network Share" else "Edit Network Share",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NetworkProtocol.entries.forEach { p ->
                            TactileClayChip(
                                label = p.label,
                                selected = protocol == p,
                                onClick = {
                                    protocol = p
                                    portText = p.defaultPort.toString()
                                },
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display Name") },
                        placeholder = { Text("Home NAS") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text("Host / IP") },
                            placeholder = { Text("192.168.1.10") },
                            singleLine = true,
                            modifier = Modifier.weight(1.7f),
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter(Char::isDigit) },
                            label = { Text("Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.9f),
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = path,
                        onValueChange = { path = it },
                        label = { Text("Share Path (optional)") },
                        placeholder = { Text("/Movies") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (optional)") },
                        singleLine = true,
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedPort = portText.toIntOrNull() ?: protocol.defaultPort
                    onSave(
                        NetworkShare(
                            id = initial?.id ?: 0L,
                            name = name.trim().ifBlank { host.trim() },
                            protocol = protocol,
                            host = host.trim(),
                            port = parsedPort,
                            path = path.trim(),
                            username = username.trim(),
                            password = password,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                        ),
                    )
                },
                enabled = host.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
