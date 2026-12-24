package dev.solus.aperture.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.solus.aperture.player.engine.PlayerController
import dev.solus.aperture.player.ui.EqualizerPanel
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.GlassIconButton
import dev.solus.aperture.ui.components.SectionHeader

/**
 * Full-screen Equalizer & Audio Craft workbench hosting LibVLC's interactive 10-band
 * [EqualizerPanel] alongside software audio boost (up to 200%) and headset behavior controls.
 */
@Composable
fun EqualizerScreen(
    playerController: PlayerController,
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 28.dp,
) {
    val eqState by playerController.equalizer.state.collectAsStateWithLifecycle()
    val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding(),
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onNavigateBack,
                size = 40.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Equalizer & Audio",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "LibVLC 10-band DSP, software boost & headset rules",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CodecBadge(
                label = if (eqState.enabled) "EQ ON" else "EQ OFF",
                style = if (eqState.enabled) CodecBadgeStyle.ACCENT else CodecBadgeStyle.STANDARD,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Interactive 10-band LibVLC Equalizer Panel
            item(key = "eq_panel") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ApertureCornerShapes.Card)
                        .background(scheme.surfaceContainer)
                        .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card)
                        .padding(14.dp),
                ) {
                    EqualizerPanel(
                        eqState = eqState,
                        onToggleEnabled = playerController.equalizer::setEnabled,
                        onSelectBuiltInPreset = playerController.equalizer::selectBuiltInPreset,
                        onSelectCustomPreset = playerController.equalizer::applyCustomPreset,
                        onDeleteCustomPreset = playerController.equalizer::deleteCustomPreset,
                        onSaveCustomPreset = playerController.equalizer::saveCustomPreset,
                        onSetPreamp = playerController.equalizer::setPreamp,
                        onSetBandLevel = playerController.equalizer::setBandLevel,
                        onResetFlat = playerController.equalizer::resetFlat,
                    )
                }
            }

            // Audio Boost & Headset Controls
            item(key = "audio_rules") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Output & Headset Behavior",
                        icon = Icons.Rounded.GraphicEq,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ApertureCornerShapes.Card)
                            .background(scheme.surfaceContainer)
                            .border(1.dp, extended.cardBorder, ApertureCornerShapes.Card),
                    ) {
                        EqToggleRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Audio Boost (up to 200%)",
                            subtitle = "Enable LibVLC software amplification above 100% volume",
                            checked = prefs.audioBoostEnabled,
                            onCheckedChange = settingsViewModel::setAudioBoostEnabled,
                        )
                        HorizontalDivider(
                            color = extended.cardBorder,
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                        EqToggleRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Pause on Headset Unplug",
                            subtitle = "Immediately pause playback when headphones or Bluetooth disconnect",
                            checked = prefs.pauseOnHeadsetDisconnect,
                            onCheckedChange = settingsViewModel::setPauseOnHeadsetDisconnect,
                        )
                        HorizontalDivider(
                            color = extended.cardBorder,
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                        EqToggleRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Resume on Headset Connect",
                            subtitle = "Resume playback automatically when headphones reconnect",
                            checked = prefs.resumeOnHeadsetConnect,
                            onCheckedChange = settingsViewModel::setResumeOnHeadsetConnect,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EqToggleRow(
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
            .padding(horizontal = 14.dp, vertical = 12.dp),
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
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
