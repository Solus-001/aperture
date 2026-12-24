package dev.solus.aperture.ui.browse

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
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
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.NetworkProtocol
import dev.solus.aperture.domain.model.NetworkShare
import dev.solus.aperture.domain.model.StreamEntry
import dev.solus.aperture.player.engine.DiscoveredItem
import dev.solus.aperture.player.engine.DiscovererState
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.aperturePressScale
import dev.solus.aperture.theme.staggeredEntrance
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.GlassIconButton
import dev.solus.aperture.ui.components.GlassPillButton
import dev.solus.aperture.ui.components.SectionHeader
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    onPlayStreamUrl: (url: String, title: String?) -> Unit,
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

    // Surface discoverer errors cleanly
    LaunchedEffect(state.discoverer.errorMessage) {
        val err = state.discoverer.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.clearDiscovererError()
    }

    // Intercept system back while drilling inside a remote LAN/SMB directory
    BackHandler(enabled = state.discoverer.currentBrowsePath != null) {
        viewModel.navigateUpDirectory()
    }

    // SAF folder picker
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

    // SAF single file picker (*/*)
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
        onPlayStreamUrl(url, null)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        if (state.discoverer.currentBrowsePath != null) {
            // Remote LAN / SMB / FTP / UPnP Directory Drill-Down View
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
                            text = "Network streams, LAN shares, local folders, favorites & history",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                // 1. OPEN NETWORK STREAM HERO CARD
                item(key = "network_stream_hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                            .clip(ApertureCornerShapes.Card)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        scheme.primaryContainer.copy(alpha = 0.30f),
                                        scheme.surfaceContainer,
                                    ),
                                ),
                            )
                            .border(1.dp, scheme.primary.copy(alpha = 0.36f), ApertureCornerShapes.Card)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(ApertureCornerShapes.Thumbnail)
                                    .background(scheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LiveTv,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Open Network Stream",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = "HTTP, HLS, DASH, RTSP, RTMP, MMS, UDP, SMB, FTP, SFTP",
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
                                    text = "https://example.com/stream.m3u8 or rtsp://…",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            singleLine = true,
                            isError = state.streamUrlError != null,
                            supportingText = state.streamUrlError?.let { err ->
                                { Text(err) }
                            },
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = { launchStreamFromInput() },
                                enabled = state.streamUrlInput.isNotBlank(),
                                shape = ApertureCornerShapes.Pill,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play Stream")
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
                                        onPlay = { onPlayStreamUrl(entry.url, entry.title) },
                                        onTogglePin = { viewModel.toggleStreamPin(entry.id) },
                                        onDelete = { viewModel.deleteStreamEntry(entry.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. LAN DISCOVERY (UPnP / SMB / mDNS)
                item(key = "lan_discovery") {
                    Column(
                        modifier = Modifier.staggeredEntrance(2),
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ApertureCornerShapes.Card)
                                    .background(scheme.surfaceContainer)
                                    .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card)
                                    .padding(16.dp),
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

                // 3. SAVED NETWORK SHARES (SMB / FTP / SFTP / WebDAV / HTTP / RTSP)
                item(key = "network_shares") {
                    Column(
                        modifier = Modifier.staggeredEntrance(3),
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ApertureCornerShapes.Card)
                                    .background(scheme.surfaceContainer)
                                    .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card)
                                    .clickable(role = Role.Button) {
                                        editingShare = null
                                        showShareDialog = true
                                    }
                                    .padding(16.dp),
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

                // 4. LOCAL STORAGE BROWSER (SAF)
                item(key = "local_storage") {
                    Column(
                        modifier = Modifier.staggeredEntrance(4),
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
                            GlassPillButton(
                                onClick = { openFolderLauncher.launch(null) },
                                icon = Icons.Rounded.FolderOpen,
                                text = "Browse Folder",
                                selected = true,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            )
                            GlassPillButton(
                                onClick = { openFileLauncher.launch(arrayOf("*/*")) },
                                icon = Icons.Rounded.InsertDriveFile,
                                text = "Open Any File",
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }

                        AnimatedVisibility(visible = state.safFolder.treeUri != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ApertureCornerShapes.Card)
                                    .background(scheme.surfaceContainer)
                                    .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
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

                // 5. FAVORITES QUICK-ACCESS
                if (state.favorites.isNotEmpty()) {
                    item(key = "favorites_section") {
                        Column(
                            modifier = Modifier.staggeredEntrance(5),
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

                // 6. WATCH HISTORY QUICK-ACCESS
                if (state.watchHistory.isNotEmpty()) {
                    item(key = "history_section") {
                        Column(
                            modifier = Modifier.staggeredEntrance(6),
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
    val extended = MaterialTheme.apertureColors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // Header Bar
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

        // Breadcrumb Trail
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
                    GlassPillButton(
                        onClick = { onJumpBreadcrumb(crumb.uri, crumb.title) },
                        text = crumb.title,
                        selected = idx == discovererState.browseBreadcrumbs.lastIndex,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .clip(ApertureCornerShapes.Card)
                    .background(scheme.surfaceContainer)
                    .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card)
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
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
    val extended = MaterialTheme.apertureColors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ApertureCornerShapes.Thumbnail)
            .background(scheme.surfaceContainerHigh)
            .border(1.dp, extended.cardBorder, ApertureCornerShapes.Thumbnail)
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
    val extended = MaterialTheme.apertureColors
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .aperturePressScale(interactionSource, pressedScale = 0.985f)
            .clip(ApertureCornerShapes.Card)
            .background(scheme.surfaceContainer)
            .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(12.dp),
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

@Composable
private fun NetworkShareCard(
    share: NetworkShare,
    onBrowse: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ApertureCornerShapes.Card)
            .background(scheme.surfaceContainer)
            .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card)
            .clickable(role = Role.Button, onClick = onBrowse)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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

@Composable
private fun QuickMediaChipCard(
    item: MediaItem,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors

    Column(
        modifier = Modifier
            .width(172.dp)
            .clip(ApertureCornerShapes.Card)
            .background(scheme.surfaceContainer)
            .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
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

@Composable
private fun CompactMediaRow(
    item: MediaItem,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ApertureCornerShapes.Thumbnail)
            .background(scheme.surfaceContainer)
            .border(1.dp, extended.cardBorder, ApertureCornerShapes.Thumbnail)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            GlassPillButton(
                                onClick = {
                                    protocol = p
                                    portText = p.defaultPort.toString()
                                },
                                text = p.label,
                                selected = protocol == p,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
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
