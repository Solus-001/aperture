package dev.solus.aperture.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.solus.aperture.domain.model.AspectRatioMode
import dev.solus.aperture.domain.model.DeinterlaceMode
import dev.solus.aperture.domain.model.HardwareAccelMode
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.ThemeId
import dev.solus.aperture.domain.model.YtDlpInitState
import dev.solus.aperture.domain.model.YtDlpQualityPreset
import dev.solus.aperture.domain.model.YtDlpUpdateChannel
import dev.solus.aperture.domain.preferences.UserPreferences
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayButton
import dev.solus.aperture.theme.TactileClayCard
import dev.solus.aperture.theme.TactileClayChip
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.descriptor
import dev.solus.aperture.theme.staggeredEntrance
import dev.solus.aperture.theme.tactileClayWell
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.SectionHeader
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private val SubtitleColorSwatches = listOf(
    "Pure White" to 0xFFFFFFFFL,
    "Cinema Gold" to 0xFFFDE047L,
    "Electric Cyan" to 0xFF67E8F9L,
    "Soft Mint" to 0xFF86EFACL,
    "Warm Coral" to 0xFFFCA5A5L,
    "Silver" to 0xFFCBD5E1L,
)

private val DoubleTapOptions = listOf(5, 10, 15, 30)
private val SpeedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val NetworkCacheOptions = listOf(500, 1000, 1500, 3000, 5000)

private enum class SettingsPickerDialog {
    HARDWARE_ACCEL,
    DEINTERLACE,
    ASPECT_RATIO,
    DEFAULT_SPEED,
    NETWORK_CACHE,
    SUBTITLE_LANG,
    AUDIO_LANG,
    YTDLP_QUALITY,
}

private enum class ConfirmActionDialog {
    CLEAR_HISTORY,
    CLEAR_CACHE,
    RESET_DEFAULTS,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenThemeStudio: () -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val ytDlpVersion by viewModel.ytDlpVersion.collectAsStateWithLifecycle()
    val ytDlpInitState by viewModel.ytDlpInitState.collectAsStateWithLifecycle()
    val ytDlpUpdateStatus by viewModel.ytDlpUpdateStatus.collectAsStateWithLifecycle()
    val isUpdatingYtDlp by viewModel.isUpdatingYtDlp.collectAsStateWithLifecycle()

    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var activePicker by remember { mutableStateOf<SettingsPickerDialog?>(null) }
    var activeConfirm by remember { mutableStateOf<ConfirmActionDialog?>(null) }

    val activeThemeDesc = prefs.themeId.descriptor()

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
                top = 12.dp,
                bottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            item(key = "settings_header") {
                Column(modifier = Modifier.staggeredEntrance(0)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Appearance, yt-dlp, LibVLC engine, gestures, equalizer & subtitles",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            // 1. APPEARANCE
            item(key = "section_appearance") {
                Column(
                    modifier = Modifier.staggeredEntrance(1),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = "Appearance", icon = Icons.Rounded.Palette)
                    SettingsGroupCard {
                        ThemeStudioEntryRow(
                            themeName = activeThemeDesc.displayName,
                            themeSubtitle = if (prefs.themeId == ThemeId.MATERIAL_YOU) {
                                "Material You Dynamic • ${prefs.darkModeOption.name.lowercase().replaceFirstChar { it.uppercase() }}"
                            } else {
                                activeThemeDesc.subtitle
                            },
                            amoledBlack = prefs.amoledBlack,
                            tactileClay = prefs.tactileClayEnabled,
                            swatches = listOf(
                                activeThemeDesc.previewBackground,
                                activeThemeDesc.previewPrimary,
                                activeThemeDesc.previewSecondary,
                                activeThemeDesc.previewTertiary,
                            ),
                            onClick = onOpenThemeStudio,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Layers,
                            title = "Tactile Clay Extrusion",
                            subtitle = "Sculpted 3D extruded surfaces, press depression & recessed wells",
                            checked = prefs.tactileClayEnabled,
                            onCheckedChange = viewModel::setTactileClayEnabled,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.SlowMotionVideo,
                            title = "Reduced Motion",
                            subtitle = "Minimize decorative animations & color morphs",
                            checked = prefs.reduceMotion,
                            onCheckedChange = viewModel::setReduceMotion,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Vibration,
                            title = "Haptic Feedback",
                            subtitle = "Subtle tactile ticks on navigation & controls",
                            checked = prefs.hapticsEnabled,
                            onCheckedChange = viewModel::setHapticsEnabled,
                        )
                    }
                }
            }

            // 2. YT-DLP WEB ENGINE
            item(key = "section_ytdlp") {
                Column(
                    modifier = Modifier.staggeredEntrance(2),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = "yt-dlp Engine", icon = Icons.Rounded.CloudDownload)
                    SettingsGroupCard {
                        // Status / Version Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { viewModel.refreshYtDlpVersion() }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(21.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "yt-dlp + FFmpeg Runtime",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = when (ytDlpInitState) {
                                        YtDlpInitState.INITIALIZING -> "Extracting embedded Python & yt-dlp…"
                                        YtDlpInitState.ERROR -> "Initialization failed — tap to retry"
                                        YtDlpInitState.READY -> "Ready • 1,000+ web media extractors"
                                        YtDlpInitState.IDLE -> "Lazy runtime (initializes on first use)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            CodecBadge(
                                label = ytDlpVersion?.takeIf { it.isNotBlank() } ?: "READY",
                                style = CodecBadgeStyle.ACCENT,
                            )
                        }

                        SettingsDivider()

                        SettingsSwitchRow(
                            icon = Icons.Rounded.PlayCircleOutline,
                            title = "Auto-Resolve Web URLs",
                            subtitle = "Automatically resolve YouTube, Vimeo, Twitch & Reddit links when streaming",
                            checked = prefs.ytDlpAutoResolveStreams,
                            onCheckedChange = viewModel::setYtDlpAutoResolveStreams,
                        )

                        SettingsDivider()

                        SettingsValueRow(
                            icon = Icons.Rounded.HighQuality,
                            title = "Preferred Stream & Download Quality",
                            subtitle = "Default resolution cap for yt-dlp playback and offline saves",
                            valueBadge = prefs.ytDlpPreferredQuality.label,
                            onClick = { activePicker = SettingsPickerDialog.YTDLP_QUALITY },
                        )

                        SettingsDivider()

                        // Audio Download Format Selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Audio Download Format",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = "Format extracted via FFmpeg for Audio Only downloads",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactileClayWell(shape = ApertureCornerShapes.Pill)
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                UserPreferences.SUPPORTED_YT_DLP_AUDIO_FORMATS.forEach { fmt ->
                                    TactileClayChip(
                                        label = fmt.uppercase(Locale.US),
                                        selected = prefs.ytDlpAudioFormat.equals(fmt, ignoreCase = true),
                                        onClick = { viewModel.setYtDlpAudioFormat(fmt) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        SettingsDivider()

                        // Update Channel & Update Now Button
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "yt-dlp Update Channel",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = "Keep site extractors up to date without an app reinstall",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactileClayWell(shape = ApertureCornerShapes.Pill)
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                YtDlpUpdateChannel.entries.forEach { channel ->
                                    TactileClayChip(
                                        label = channel.label,
                                        selected = prefs.ytDlpUpdateChannel == channel,
                                        onClick = { viewModel.setYtDlpUpdateChannel(channel) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TactileClayButton(
                                    onClick = {
                                        viewModel.updateYtDlpNow { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    },
                                    text = if (isUpdatingYtDlp) "Updating yt-dlp…" else "Update yt-dlp Now",
                                    icon = Icons.Rounded.SystemUpdate,
                                    enabled = !isUpdatingYtDlp,
                                    extrusionDepth = 3.5.dp,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isUpdatingYtDlp) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.5.dp,
                                        color = scheme.primary,
                                    )
                                }
                            }

                            if (!ytDlpUpdateStatus.isNullOrBlank()) {
                                Text(
                                    text = ytDlpUpdateStatus.orEmpty(),
                                    style = TabularMonoStyle,
                                    color = scheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // 3. VIDEO & ENGINE
            item(key = "section_video_engine") {
                Column(
                    modifier = Modifier.staggeredEntrance(3),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = "Video & LibVLC Engine", icon = Icons.Rounded.Memory)
                    SettingsGroupCard {
                        SettingsValueRow(
                            icon = Icons.Rounded.Memory,
                            title = "Hardware Acceleration",
                            subtitle = prefs.hardwareAccelMode.description,
                            valueBadge = prefs.hardwareAccelMode.label,
                            onClick = { activePicker = SettingsPickerDialog.HARDWARE_ACCEL },
                        )
                        SettingsDivider()
                        SettingsValueRow(
                            icon = Icons.Rounded.Tune,
                            title = "Deinterlacing",
                            subtitle = "Smooth interlaced broadcast, DVD & TS streams",
                            valueBadge = prefs.deinterlaceMode.label,
                            onClick = { activePicker = SettingsPickerDialog.DEINTERLACE },
                        )
                        SettingsDivider()
                        SettingsValueRow(
                            icon = Icons.Rounded.AspectRatio,
                            title = "Default Aspect Ratio",
                            subtitle = "Applied automatically when opening videos",
                            valueBadge = prefs.defaultAspectRatio.label,
                            onClick = { activePicker = SettingsPickerDialog.ASPECT_RATIO },
                        )
                        SettingsDivider()
                        SettingsValueRow(
                            icon = Icons.Rounded.Speed,
                            title = "Default Playback Speed",
                            subtitle = "Initial speed multiplier for new playback",
                            valueBadge = MediaFormatUtils.formatPlaybackSpeed(prefs.defaultPlaybackSpeed),
                            onClick = { activePicker = SettingsPickerDialog.DEFAULT_SPEED },
                        )
                        SettingsDivider()
                        SettingsValueRow(
                            icon = Icons.Rounded.PlayCircleOutline,
                            title = "Network Stream Buffer",
                            subtitle = "LibVLC network caching window for HLS/RTSP/SMB",
                            valueBadge = "${prefs.networkCachingMs} ms",
                            onClick = { activePicker = SettingsPickerDialog.NETWORK_CACHE },
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            title = "Auto-Enter Picture-in-Picture",
                            subtitle = "Continue video in a floating window when leaving app",
                            checked = prefs.autoPipEnabled,
                            onCheckedChange = viewModel::setAutoPipEnabled,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.ScreenRotation,
                            title = "Auto-Rotate Video",
                            subtitle = "Match landscape/portrait orientation to video aspect",
                            checked = prefs.autoRotateVideo,
                            onCheckedChange = viewModel::setAutoRotateVideo,
                        )
                    }
                }
            }

            // 4. GESTURES & CONTROLS
            item(key = "section_gestures") {
                Column(
                    modifier = Modifier.staggeredEntrance(4),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = "Gestures & Controls", icon = Icons.Rounded.TouchApp)
                    SettingsGroupCard {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Brightness6,
                            title = "Brightness Swipe Gesture",
                            subtitle = "Drag vertically on left half of video player",
                            checked = prefs.gestureBrightnessEnabled,
                            onCheckedChange = viewModel::setGestureBrightnessEnabled,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Volume Swipe Gesture",
                            subtitle = "Drag vertically on right half (supports boost)",
                            checked = prefs.gestureVolumeEnabled,
                            onCheckedChange = viewModel::setGestureVolumeEnabled,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Swipe,
                            title = "Horizontal Seek Gesture",
                            subtitle = "Scrub smoothly across the timeline anywhere",
                            checked = prefs.gestureSeekEnabled,
                            onCheckedChange = viewModel::setGestureSeekEnabled,
                        )
                        SettingsDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FastForward,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Double-Tap Seek Duration",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = "Jump backward/forward when double-tapping edges",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactileClayWell(shape = ApertureCornerShapes.Pill)
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DoubleTapOptions.forEach { sec ->
                                    TactileClayChip(
                                        label = "${sec}s",
                                        selected = prefs.doubleTapSeekSeconds == sec,
                                        onClick = { viewModel.setDoubleTapSeekSeconds(sec) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Speed,
                            title = "Long-Press 2× Speed Boost",
                            subtitle = "Hold anywhere on video for temporary 2.0× speed",
                            checked = prefs.longPress2xEnabled,
                            onCheckedChange = viewModel::setLongPress2xEnabled,
                        )
                    }
                }
            }

            // 5. AUDIO & EQUALIZER
            item(key = "section_audio") {
                Column(
                    modifier = Modifier.staggeredEntrance(5),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = "Audio & Equalizer", icon = Icons.Rounded.GraphicEq)
                    SettingsGroupCard {
                        SettingsNavigationRow(
                            icon = Icons.Rounded.Equalizer,
                            title = "10-Band Audio Equalizer",
                            subtitle = if (prefs.eqEnabled) {
                                "Active • Preamp ${String.format(Locale.US, "%+.1f dB", prefs.eqPreampDb)}"
                            } else {
                                "LibVLC built-in presets, custom curves & preamp"
                            },
                            badge = if (prefs.eqEnabled) "ON" else "OFF",
                            badgeAccent = prefs.eqEnabled,
                            onClick = onOpenEqualizer,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Audio Software Boost (up to 200%)",
                            subtitle = "Amplify quiet tracks beyond 100% via LibVLC gain",
                            checked = prefs.audioBoostEnabled,
                            onCheckedChange = viewModel::setAudioBoostEnabled,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Pause on Headset Unplug",
                            subtitle = "Automatically pause when headphones disconnect",
                            checked = prefs.pauseOnHeadsetDisconnect,
                            onCheckedChange = viewModel::setPauseOnHeadsetDisconnect,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Resume on Headset Connect",
                            subtitle = "Resume paused playback when headphones reconnect",
                            checked = prefs.resumeOnHeadsetConnect,
                            onCheckedChange = viewModel::setResumeOnHeadsetConnect,
                        )
                    }
                }
            }

            // 6. SUBTITLES
            item(key = "section_subtitles") {
                Column(
                    modifier = Modifier.staggeredEntrance(6),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = "Subtitles & Tracks", icon = Icons.Rounded.Subtitles)
                    SettingsGroupCard {
                        // Live Subtitle Style Preview
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                                .tactileClayWell(
                                    shape = ApertureCornerShapes.Thumbnail,
                                    wellColor = Color(0xFF14161D),
                                )
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(ApertureCornerShapes.Badge)
                                    .background(Color.Black.copy(alpha = prefs.subtitleBgOpacity))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "Aperture — Precision Subtitles",
                                    color = Color(prefs.subtitleColorInt),
                                    fontSize = prefs.subtitleSizeSp.coerceIn(12, 32).sp,
                                    fontWeight = if (prefs.subtitleBold) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Font Size Slider
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Subtitle Font Size",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = "${prefs.subtitleSizeSp} sp",
                                    style = TabularMonoStyle,
                                    color = scheme.primary,
                                )
                            }
                            Slider(
                                value = prefs.subtitleSizeSp.toFloat(),
                                onValueChange = { viewModel.setSubtitleSizeSp(it.roundToInt()) },
                                valueRange = 12f..36f,
                                steps = 23,
                            )
                        }

                        SettingsDivider()

                        // Text Color Swatches
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Subtitle Text Color",
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SubtitleColorSwatches.forEach { (name, argb) ->
                                    val selected = prefs.subtitleColorArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb.toInt()))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) scheme.primary else extended.cardBorder,
                                                shape = CircleShape,
                                            )
                                            .clickable(role = Role.RadioButton) {
                                                viewModel.setSubtitleColorArgb(argb)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "$name selected",
                                                tint = Color(0xFF111318),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SettingsDivider()

                        // Background Opacity Slider
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Subtitle Background Opacity",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = "${(prefs.subtitleBgOpacity * 100).roundToInt()}%",
                                    style = TabularMonoStyle,
                                    color = scheme.primary,
                                )
                            }
                            Slider(
                                value = prefs.subtitleBgOpacity,
                                onValueChange = viewModel::setSubtitleBgOpacity,
                                valueRange = 0f..1f,
                            )
                        }

                        SettingsDivider()

                        SettingsSwitchRow(
                            icon = Icons.Rounded.FormatBold,
                            title = "Bold Subtitles",
                            subtitle = "Improve legibility over bright cinema scenes",
                            checked = prefs.subtitleBold,
                            onCheckedChange = viewModel::setSubtitleBold,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.ClosedCaption,
                            title = "Auto-Load External Subtitles",
                            subtitle = "Automatically attach matching .srt / .ass / .vtt files",
                            checked = prefs.autoLoadExternalSubs,
                            onCheckedChange = viewModel::setAutoLoadExternalSubs,
                        )
                        SettingsDivider()
                        SettingsValueRow(
                            icon = Icons.Rounded.Language,
                            title = "Preferred Subtitle Language",
                            subtitle = "ISO language code (e.g. en, ja, es) or blank for default",
                            valueBadge = prefs.preferredSubtitleLang.ifBlank { "Auto" },
                            onClick = { activePicker = SettingsPickerDialog.SUBTITLE_LANG },
                        )
                        SettingsDivider()
                        SettingsValueRow(
                            icon = Icons.Rounded.Language,
                            title = "Preferred Audio Language",
                            subtitle = "Auto-select matching multi-track audio language",
                            valueBadge = prefs.preferredAudioLang.ifBlank { "Auto" },
                            onClick = { activePicker = SettingsPickerDialog.AUDIO_LANG },
                        )
                    }
                }
            }

            // 7. LIBRARY & HISTORY
            item(key = "section_library") {
                Column(
                    modifier = Modifier.staggeredEntrance(7),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = "Library & History", icon = Icons.Rounded.History)
                    SettingsGroupCard {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.History,
                            title = "Save Playback History",
                            subtitle = "Track recently played media and Continue Watching",
                            checked = prefs.saveHistoryEnabled,
                            onCheckedChange = viewModel::setSaveHistoryEnabled,
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.PlayCircleOutline,
                            title = "Auto-Resume Playback",
                            subtitle = "Resume videos and podcasts where you left off",
                            checked = prefs.resumePlaybackEnabled,
                            onCheckedChange = viewModel::setResumePlaybackEnabled,
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            title = "Clear Playback History",
                            subtitle = "Remove Continue Watching progress and watch history",
                            onClick = { activeConfirm = ConfirmActionDialog.CLEAR_HISTORY },
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.CleaningServices,
                            title = "Clear Thumbnail Cache",
                            subtitle = "Free cached Coil video frame & artwork storage",
                            onClick = { activeConfirm = ConfirmActionDialog.CLEAR_CACHE },
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.Restore,
                            title = "Reset Settings to Defaults",
                            subtitle = "Restore default preferences without deleting files",
                            isDestructive = true,
                            onClick = { activeConfirm = ConfirmActionDialog.RESET_DEFAULTS },
                        )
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

    // Picker Dialogs
    when (activePicker) {
        SettingsPickerDialog.YTDLP_QUALITY -> {
            SingleChoiceDialog(
                title = "Preferred yt-dlp Quality",
                options = YtDlpQualityPreset.entries,
                selected = prefs.ytDlpPreferredQuality,
                labelOf = { it.label },
                subtitleOf = { preset ->
                    when {
                        preset.isAudioOnly -> "Extract best audio stream directly"
                        preset.maxHeight == null -> "Highest available resolution & bitrate"
                        else -> "Up to ${preset.maxHeight}p video + best audio"
                    }
                },
                onSelect = {
                    viewModel.setYtDlpPreferredQuality(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
        }

        SettingsPickerDialog.HARDWARE_ACCEL -> {
            SingleChoiceDialog(
                title = "Hardware Acceleration",
                options = HardwareAccelMode.entries,
                selected = prefs.hardwareAccelMode,
                labelOf = { it.label },
                subtitleOf = { it.description },
                onSelect = {
                    viewModel.setHardwareAccelMode(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
        }

        SettingsPickerDialog.DEINTERLACE -> {
            SingleChoiceDialog(
                title = "Deinterlacing",
                options = DeinterlaceMode.entries,
                selected = prefs.deinterlaceMode,
                labelOf = { it.label },
                onSelect = {
                    viewModel.setDeinterlaceMode(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
        }

        SettingsPickerDialog.ASPECT_RATIO -> {
            SingleChoiceDialog(
                title = "Default Aspect Ratio",
                options = AspectRatioMode.entries,
                selected = prefs.defaultAspectRatio,
                labelOf = { it.label },
                onSelect = {
                    viewModel.setDefaultAspectRatio(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
        }

        SettingsPickerDialog.DEFAULT_SPEED -> {
            SingleChoiceDialog(
                title = "Default Playback Speed",
                options = SpeedOptions,
                selected = prefs.defaultPlaybackSpeed,
                labelOf = { MediaFormatUtils.formatPlaybackSpeed(it) },
                onSelect = {
                    viewModel.setDefaultPlaybackSpeed(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
        }

        SettingsPickerDialog.NETWORK_CACHE -> {
            SingleChoiceDialog(
                title = "Network Stream Buffer",
                options = NetworkCacheOptions,
                selected = prefs.networkCachingMs,
                labelOf = { "$it ms" },
                subtitleOf = {
                    when (it) {
                        500 -> "Low latency (LAN / local RTSP)"
                        1000 -> "Fast start on stable Wi-Fi"
                        1500 -> "Balanced default for HLS & SMB"
                        3000 -> "Smooth playback on mobile networks"
                        else -> "Maximum resilience on high-jitter streams"
                    }
                },
                onSelect = {
                    viewModel.setNetworkCachingMs(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
        }

        SettingsPickerDialog.SUBTITLE_LANG -> {
            LanguageInputDialog(
                title = "Preferred Subtitle Language",
                initialValue = prefs.preferredSubtitleLang,
                onDismiss = { activePicker = null },
                onSave = {
                    viewModel.setPreferredSubtitleLang(it)
                    activePicker = null
                },
            )
        }

        SettingsPickerDialog.AUDIO_LANG -> {
            LanguageInputDialog(
                title = "Preferred Audio Language",
                initialValue = prefs.preferredAudioLang,
                onDismiss = { activePicker = null },
                onSave = {
                    viewModel.setPreferredAudioLang(it)
                    activePicker = null
                },
            )
        }

        null -> Unit
    }

    // Confirmation Dialogs
    when (activeConfirm) {
        ConfirmActionDialog.CLEAR_HISTORY -> {
            AlertDialog(
                onDismissRequest = { activeConfirm = null },
                title = { Text("Clear Playback History?") },
                text = { Text("This clears Continue Watching progress and your watch history. Local files and playlists are untouched.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            activeConfirm = null
                            viewModel.clearPlaybackHistory {
                                scope.launch { snackbarHostState.showSnackbar("Playback history cleared") }
                            }
                        },
                    ) {
                        Text("Clear", color = scheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeConfirm = null }) { Text("Cancel") }
                },
            )
        }

        ConfirmActionDialog.CLEAR_CACHE -> {
            AlertDialog(
                onDismissRequest = { activeConfirm = null },
                title = { Text("Clear Thumbnail Cache?") },
                text = { Text("Cached video frames and album artwork will be regenerated on demand.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            activeConfirm = null
                            viewModel.clearThumbnailCache {
                                scope.launch { snackbarHostState.showSnackbar("Thumbnail cache cleared") }
                            }
                        },
                    ) {
                        Text("Clear Cache")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeConfirm = null }) { Text("Cancel") }
                },
            )
        }

        ConfirmActionDialog.RESET_DEFAULTS -> {
            AlertDialog(
                onDismissRequest = { activeConfirm = null },
                title = { Text("Reset All Settings?") },
                text = { Text("Reset theme, yt-dlp, engine, gesture, equalizer, and subtitle preferences back to factory defaults?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            activeConfirm = null
                            viewModel.resetToDefaults {
                                scope.launch { snackbarHostState.showSnackbar("Preferences restored to defaults") }
                            }
                        },
                    ) {
                        Text("Reset", color = scheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeConfirm = null }) { Text("Cancel") }
                },
            )
        }

        null -> Unit
    }
}

@Composable
private fun SettingsGroupCard(
    content: @Composable ColumnScope.() -> Unit,
) {
    TactileClayCard(
        modifier = Modifier.fillMaxWidth(),
        extrusionDepth = 4.dp,
        content = content,
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.apertureColors.cardBorder,
        modifier = Modifier.padding(horizontal = 14.dp),
    )
}

@Composable
private fun ThemeStudioEntryRow(
    themeName: String,
    themeSubtitle: String,
    amoledBlack: Boolean,
    tactileClay: Boolean,
    swatches: List<Color>,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(ApertureCornerShapes.Thumbnail)
                .background(scheme.primaryContainer.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Theme Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                CodecBadge(label = themeName, style = CodecBadgeStyle.ACCENT)
                if (tactileClay) {
                    CodecBadge(label = "CLAY", style = CodecBadgeStyle.STANDARD)
                }
                if (amoledBlack) {
                    CodecBadge(label = "OLED", style = CodecBadgeStyle.STANDARD)
                }
            }
            Text(
                text = themeSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                swatches.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(0.75.dp, extended.cardBorder, CircleShape),
                    )
                }
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open Theme Studio",
            tint = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    badgeAccent: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(21.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badge != null) {
            CodecBadge(
                label = badge,
                style = if (badgeAccent) CodecBadgeStyle.ACCENT else CodecBadgeStyle.STANDARD,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsValueRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueBadge: String,
    onClick: () -> Unit,
) {
    SettingsNavigationRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        badge = valueBadge,
        badgeAccent = true,
        onClick = onClick,
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(21.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (isDestructive) scheme.error else scheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) scheme.error else scheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    subtitleOf: ((T) -> String)? = null,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(options.size) { index ->
                    val option = options[index]
                    val isSelected = option == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ApertureCornerShapes.Thumbnail)
                            .clickable(role = Role.RadioButton) { onSelect(option) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelect(option) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = labelOf(option),
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            val sub = subtitleOf?.invoke(option)
                            if (!sub.isNullOrBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun LanguageInputDialog(
    title: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by rememberSaveable { mutableStateOf(initialValue) }
    val quickCodes = listOf("Auto" to "", "English" to "en", "Japanese" to "ja", "Spanish" to "es", "French" to "fr", "German" to "de")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("ISO-639 code (blank = Auto)") },
                    placeholder = { Text("en, ja, es…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickCodes.take(3).forEach { (label, code) ->
                        TactileClayChip(
                            label = label,
                            selected = value.equals(code, ignoreCase = true),
                            onClick = { value = code },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickCodes.drop(3).forEach { (label, code) ->
                        TactileClayChip(
                            label = label,
                            selected = value.equals(code, ignoreCase = true),
                            onClick = { value = code },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.trim()) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
