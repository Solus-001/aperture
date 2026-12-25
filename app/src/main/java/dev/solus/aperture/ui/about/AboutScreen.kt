package dev.solus.aperture.ui.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.solus.aperture.BuildConfig
import dev.solus.aperture.domain.model.ThemeId
import dev.solus.aperture.theme.AllBuiltInThemes
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayButton
import dev.solus.aperture.theme.TactileClayCard
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.descriptor
import dev.solus.aperture.theme.staggeredEntrance
import dev.solus.aperture.theme.tactileClayWell
import dev.solus.aperture.ui.components.ApertureLogo
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.GlassPillButton
import dev.solus.aperture.ui.components.SectionHeader
import kotlinx.coroutines.launch

object ApertureLinks {
    const val CREATOR_DISPLAY_NAME = "Solus D. Monkey"
    const val CREATOR_HANDLE = "Solus-001"
    const val CREATOR_GITHUB_URL = "https://github.com/Solus-001"

    const val REPO_FULL_NAME = "Solus-001/aperture"
    const val REPO_GITHUB_URL = "https://github.com/Solus-001/aperture"
    const val REPO_ISSUES_URL = "https://github.com/Solus-001/aperture/issues"
    const val REPO_RELEASES_URL = "https://github.com/Solus-001/aperture/releases"
}

@Immutable
private data class OpenSourceCredit(
    val name: String,
    val license: String,
    val role: String,
    val url: String,
)

private val OpenSourceCredits = listOf(
    OpenSourceCredit(
        name = "LibVLC / VideoLAN",
        license = "LGPLv2.1+",
        role = "Universal multimedia decoding engine, hardware acceleration, 10-band equalizer, LAN discovery & streaming protocols",
        url = "https://www.videolan.org/vlc/libvlc.html",
    ),
    OpenSourceCredit(
        name = "yt-dlp",
        license = "Unlicense",
        role = "Web media extractor supporting 1,000+ sites with adaptive resolution picking, direct LibVLC streaming & offline downloads",
        url = "https://github.com/yt-dlp/yt-dlp",
    ),
    OpenSourceCredit(
        name = "youtubedl-android (JunkFood02)",
        license = "GPL-3.0",
        role = "Embedded Android Python, QuickJS & yt-dlp runtime wrapper with self-updating engine support",
        url = "https://github.com/JunkFood02/youtubedl-android",
    ),
    OpenSourceCredit(
        name = "FFmpeg",
        license = "LGPL / GPL",
        role = "High-speed DASH video+audio muxing and lossless/MP3/M4A/OPUS audio extraction for offline downloads",
        url = "https://ffmpeg.org/",
    ),
    OpenSourceCredit(
        name = "Jetpack Compose & Material 3",
        license = "Apache-2.0",
        role = "Declarative UI toolkit, Tactile Extrusion Claymorphism primitives, spring motion & Material You dynamic color",
        url = "https://developer.android.com/jetpack/compose",
    ),
    OpenSourceCredit(
        name = "AndroidX Room & DataStore",
        license = "Apache-2.0",
        role = "Local playback history, favorites, playlists, bookmarks, network shares & preference persistence",
        url = "https://developer.android.com/jetpack/androidx/releases/room",
    ),
    OpenSourceCredit(
        name = "Coil & Coil Video",
        license = "Apache-2.0",
        role = "Asynchronous artwork loading and native video frame thumbnail extraction",
        url = "https://coil-kt.github.io/coil/",
    ),
    OpenSourceCredit(
        name = "Kotlin Coroutines",
        license = "Apache-2.0",
        role = "Structured concurrency and reactive Flow pipelines",
        url = "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    OpenSourceCredit(
        name = "Community Color Palettes",
        license = "MIT / Open",
        role = "Gruvbox, Catppuccin, Tokyo Night, Rosé Pine, Nord, Dracula, Kanagawa Wave & Everforest",
        url = "https://github.com/Solus-001/aperture",
    ),
)

private val VideoCodecShowcase = listOf(
    "MKV", "MP4", "WEBM", "AVI", "MOV", "TS", "VOB", "RMVB",
    "FLV", "WMV", "AV1", "HEVC", "H.264", "VP9", "MPEG-2",
)

private val AudioCodecShowcase = listOf(
    "FLAC", "OPUS", "ALAC", "AAC", "MP3", "OGG", "WAV", "AC3", "EAC3", "DTS", "DSD",
)

private val StreamAndSubShowcase = listOf(
    "YT-DLP", "HLS", "DASH", "RTSP", "RTMP", "SMB", "UPnP", "FTP", "SFTP", "ASS/SSA", "SRT", "VTT", "PGS",
)

/**
 * Signature About screen for Aperture showcasing the animated iris logo, live LibVLC & yt-dlp
 * engine details, creator GitHub profile (`Solus-001`), repository (`Solus-001/aperture`) with
 * one-tap open/copy/Issues/Releases links, theme highlight, optional crash-report helper,
 * codec showcase, and licenses sheet — rendered in Tactile Extrusion Claymorphism.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    activeThemeId: ThemeId,
    libVlcVersion: String,
    onOpenThemeStudio: () -> Unit,
    modifier: Modifier = Modifier,
    ytDlpVersion: String? = null,
    lastCrashLog: String? = null,
    onClearCrashLog: () -> Unit = {},
    bottomContentPadding: Dp = 112.dp,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showLicensesSheet by rememberSaveable { mutableStateOf(false) }
    var expandCodecs by rememberSaveable { mutableStateOf(true) }
    var irisTapCount by rememberSaveable { mutableIntStateOf(0) }
    var crashDismissed by rememberSaveable { mutableStateOf(false) }

    val resolvedVlcVersion = libVlcVersion.ifBlank { "3.6.5" }
    val activeDescriptor = activeThemeId.descriptor()

    fun openExternalUrl(url: String, label: String) {
        val opened = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
        if (!opened) {
            scope.launch {
                snackbarHostState.showSnackbar("No browser found to open $label")
            }
        }
    }

    fun copyText(text: String, label: String, showFullValue: Boolean = true) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch {
            val message = if (showFullValue) "Copied $label: $text" else "Copied $label to clipboard"
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero Header Card
            item(key = "hero") {
                TactileClayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(0),
                    containerColor = scheme.surfaceContainerHigh,
                    extrusionDepth = 5.dp,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(108.dp)
                                .tactileClayWell(shape = CircleShape)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            extended.accentGlow.copy(alpha = 0.65f),
                                            scheme.surfaceContainerLowest,
                                        ),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            ApertureLogo(
                                size = 78.dp,
                                animated = true,
                                tapToSpin = true,
                                onClick = { irisTapCount += 1 },
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Aperture",
                            style = MaterialTheme.typography.headlineLarge,
                            color = scheme.onSurface,
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Universal Media Player • LibVLC + yt-dlp • Tactile Clay UI",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CodecBadge(
                                label = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = CodecBadgeStyle.ACCENT,
                            )
                            CodecBadge(
                                label = "LIBVLC $resolvedVlcVersion",
                                style = CodecBadgeStyle.STANDARD,
                            )
                            CodecBadge(
                                label = if (!ytDlpVersion.isNullOrBlank()) "YT-DLP $ytDlpVersion" else "YT-DLP + FFMPEG",
                                style = CodecBadgeStyle.STANDARD,
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        TactileClayButton(
                            onClick = onOpenThemeStudio,
                            icon = Icons.Rounded.AutoAwesome,
                            text = "Material You + 15 Handcrafted Themes",
                            extrusionDepth = 4.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        )

                        if (irisTapCount >= 3) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Shutter clicks: $irisTapCount • f/1.4 wide open",
                                style = TabularMonoStyle,
                                color = scheme.primary.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }

            // Optional Last Crash Report Helper (only shown when filesDir/last_crash.txt exists)
            if (!lastCrashLog.isNullOrBlank() && !crashDismissed) {
                item(key = "last_crash_card") {
                    TactileClayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1),
                        containerColor = scheme.errorContainer.copy(alpha = 0.28f),
                        borderColor = scheme.error.copy(alpha = 0.45f),
                        extrusionDepth = 3.5.dp,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BugReport,
                                    contentDescription = null,
                                    tint = scheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Previous Crash Report Available",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = "Copy diagnostics to share on GitHub Issues.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TactileClayButton(
                                    onClick = { copyText(lastCrashLog, "crash report", showFullValue = false) },
                                    icon = Icons.Rounded.ContentCopy,
                                    text = "Copy Last Crash Report",
                                    containerColor = scheme.error,
                                    contentColor = scheme.onError,
                                    extrusionDepth = 3.dp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                )
                                GlassPillButton(
                                    onClick = {
                                        onClearCrashLog()
                                        crashDismissed = true
                                        scope.launch { snackbarHostState.showSnackbar("Cleared saved crash log") }
                                    },
                                    icon = Icons.Rounded.DeleteOutline,
                                    text = "Clear",
                                )
                            }
                        }
                    }
                }
            }

            // Creator & Repository Section
            item(key = "github_section_header") {
                SectionHeader(
                    title = "Developer & Source",
                    subtitle = "Open-source on GitHub",
                    icon = Icons.Rounded.Code,
                    modifier = Modifier.staggeredEntrance(1),
                )
            }

            // Creator GitHub Profile Card (Solus-001)
            item(key = "creator_card") {
                GitHubProfileCard(
                    displayName = ApertureLinks.CREATOR_DISPLAY_NAME,
                    handle = "@${ApertureLinks.CREATOR_HANDLE}",
                    url = ApertureLinks.CREATOR_GITHUB_URL,
                    onOpen = { openExternalUrl(ApertureLinks.CREATOR_GITHUB_URL, "GitHub Profile") },
                    onCopy = { copyText(ApertureLinks.CREATOR_GITHUB_URL, "GitHub profile") },
                    modifier = Modifier.staggeredEntrance(2),
                )
            }

            // Repository Card (Solus-001/aperture)
            item(key = "repo_card") {
                GitHubRepositoryCard(
                    repoFullName = ApertureLinks.REPO_FULL_NAME,
                    repoUrl = ApertureLinks.REPO_GITHUB_URL,
                    onOpenRepo = { openExternalUrl(ApertureLinks.REPO_GITHUB_URL, "Aperture Repository") },
                    onCopyRepo = { copyText(ApertureLinks.REPO_GITHUB_URL, "repository URL") },
                    onOpenIssues = { openExternalUrl(ApertureLinks.REPO_ISSUES_URL, "Issues") },
                    onOpenReleases = { openExternalUrl(ApertureLinks.REPO_RELEASES_URL, "Releases") },
                    modifier = Modifier.staggeredEntrance(3),
                )
            }

            // Active Theme & Palette Showcase
            item(key = "theme_showcase") {
                ThemeShowcaseCard(
                    activeThemeName = activeDescriptor.displayName,
                    activeThemeSubtitle = activeDescriptor.subtitle,
                    onOpenThemeStudio = onOpenThemeStudio,
                    modifier = Modifier.staggeredEntrance(4),
                )
            }

            // Native LibVLC + yt-dlp Engine & Supported Formats Showcase
            item(key = "engine_showcase") {
                TactileClayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(5),
                    extrusionDepth = 4.dp,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { expandCodecs = !expandCodecs },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(ApertureCornerShapes.Thumbnail)
                                        .background(scheme.primaryContainer.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Memory,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "LibVLC + yt-dlp + FFmpeg",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = "LibVLC $resolvedVlcVersion • Universal Decoding & Web Extraction",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Icon(
                                imageVector = if (expandCodecs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (expandCodecs) "Collapse codecs" else "Expand codecs",
                                tint = scheme.onSurfaceVariant,
                            )
                        }

                        AnimatedVisibility(
                            visible = expandCodecs,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HorizontalDivider(color = extended.cardBorder)
                                FormatChipGroup(
                                    title = "Video & Containers",
                                    chips = VideoCodecShowcase,
                                    accentFirstCount = 4,
                                )
                                FormatChipGroup(
                                    title = "Audio & Lossless",
                                    chips = AudioCodecShowcase,
                                    accentFirstCount = 3,
                                )
                                FormatChipGroup(
                                    title = "Web, Streams, LAN & Subtitles",
                                    chips = StreamAndSubShowcase,
                                    accentFirstCount = 3,
                                )
                            }
                        }
                    }
                }
            }

            // Open-Source Licenses & Credits Row Card
            item(key = "licenses_card") {
                TactileClayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(6),
                    extrusionDepth = 4.dp,
                    onClick = { showLicensesSheet = true },
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(ApertureCornerShapes.Thumbnail)
                                .background(scheme.secondaryContainer.copy(alpha = 0.7f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Gavel,
                                contentDescription = null,
                                tint = scheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Open-Source Licenses & Credits",
                                style = MaterialTheme.typography.titleMedium,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "LibVLC (LGPLv2.1), yt-dlp, youtubedl-android, FFmpeg, Compose, Room & Coil",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Subtle Footer Signature
            item(key = "footer") {
                Text(
                    text = "Built with precision by ${ApertureLinks.CREATOR_HANDLE} • ${BuildConfig.APPLICATION_ID}",
                    style = TabularMonoStyle,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomContentPadding),
        )
    }

    if (showLicensesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLicensesSheet = false },
            sheetState = sheetState,
            containerColor = scheme.surfaceContainerLow,
            shape = ApertureCornerShapes.Sheet,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Gavel,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Open-Source Licenses & Credits",
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onSurface,
                        )
                    }
                }

                item {
                    Text(
                        text = "Aperture stands on the shoulders of world-class open-source multimedia and Android libraries.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }

                items(OpenSourceCredits.size) { index ->
                    val credit = OpenSourceCredits[index]
                    TactileClayCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ApertureCornerShapes.Thumbnail,
                        extrusionDepth = 3.dp,
                        onClick = { openExternalUrl(credit.url, credit.name) },
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = credit.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                                CodecBadge(label = credit.license, style = CodecBadgeStyle.ACCENT)
                            }
                            Text(
                                text = credit.role,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GitHubProfileCard(
    displayName: String,
    handle: String,
    url: String,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme

    TactileClayCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = scheme.surfaceContainerHigh,
        borderColor = scheme.primary.copy(alpha = 0.34f),
        extrusionDepth = 4.5.dp,
        onClick = onOpen,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .tactileClayWell(shape = CircleShape)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Creator",
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = "$handle • Creator & Maintainer",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Text(
                        text = url,
                        style = TabularMonoStyle,
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy GitHub profile URL",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TactileClayButton(
                    onClick = onOpen,
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    text = "View GitHub Profile",
                    extrusionDepth = 3.5.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                )
                GlassPillButton(
                    onClick = onCopy,
                    icon = Icons.Rounded.ContentCopy,
                    text = "Copy URL",
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GitHubRepositoryCard(
    repoFullName: String,
    repoUrl: String,
    onOpenRepo: () -> Unit,
    onCopyRepo: () -> Unit,
    onOpenIssues: () -> Unit,
    onOpenReleases: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme

    TactileClayCard(
        modifier = modifier.fillMaxWidth(),
        extrusionDepth = 4.dp,
        onClick = onOpenRepo,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ApertureCornerShapes.Thumbnail)
                        .background(scheme.tertiaryContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = scheme.onTertiaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = repoFullName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        CodecBadge(label = "PUBLIC", style = CodecBadgeStyle.STANDARD)
                    }
                    Text(
                        text = repoUrl,
                        style = TabularMonoStyle,
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(onClick = onCopyRepo) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy repository URL",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            Text(
                text = "Source code, issue tracker, and per-ABI ARM64 & ARMv7 release builds for Aperture on GitHub.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TactileClayButton(
                    onClick = onOpenRepo,
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    text = "Open Repo",
                    extrusionDepth = 3.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                )
                GlassPillButton(
                    onClick = onOpenIssues,
                    icon = Icons.Rounded.BugReport,
                    text = "Issues",
                )
                GlassPillButton(
                    onClick = onOpenReleases,
                    icon = Icons.Rounded.NewReleases,
                    text = "Releases",
                )
                GlassPillButton(
                    onClick = onCopyRepo,
                    icon = Icons.Rounded.ContentCopy,
                    text = "Copy",
                )
            }
        }
    }
}

@Composable
private fun ThemeShowcaseCard(
    activeThemeName: String,
    activeThemeSubtitle: String,
    onOpenThemeStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme

    TactileClayCard(
        modifier = modifier.fillMaxWidth(),
        extrusionDepth = 4.dp,
        onClick = onOpenThemeStudio,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(ApertureCornerShapes.Thumbnail)
                        .background(scheme.primaryContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Active Theme: $activeThemeName",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeThemeSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open Theme Studio",
                    tint = scheme.onSurfaceVariant,
                )
            }

            // Miniature palette dots across built-in themes inside a recessed clay well
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactileClayWell(shape = ApertureCornerShapes.Pill)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AllBuiltInThemes.take(10).forEach { theme ->
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(theme.previewPrimary)
                            .border(1.dp, theme.previewBackground, CircleShape),
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "+5 more",
                    style = TabularMonoStyle,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormatChipGroup(
    title: String,
    chips: List<String>,
    accentFirstCount: Int = 0,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            chips.forEachIndexed { index, label ->
                CodecBadge(
                    label = label,
                    style = if (index < accentFirstCount) CodecBadgeStyle.ACCENT else CodecBadgeStyle.STANDARD,
                )
            }
        }
    }
}
