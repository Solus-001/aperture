package dev.solus.aperture.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.CodecBadgeTextStyle
import dev.solus.aperture.theme.LocalIsDarkTheme
import dev.solus.aperture.theme.LocalTactileClayEnabled
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.deriveClayExtrusionFor
import dev.solus.aperture.theme.deriveClayHighlightFor
import dev.solus.aperture.theme.tactileClaySurface
import java.util.Locale

/**
 * Visual emphasis level for [CodecBadge] tags.
 */
enum class CodecBadgeStyle {
    /** Standard subtle sculpted badge for cards and lists. */
    STANDARD,

    /** Highlighted primary accent pill (e.g. 4K, HDR, Lossless). */
    ACCENT,

    /** High-contrast dark translucent overlay badge for video thumbnails and player chrome. */
    MEDIA_OVERLAY,
}

/**
 * Crisp precision pill tag displaying format, resolution, or codec metadata
 * (`4K`, `HDR`, `HEVC`, `AV1`, `MKV`, `FLAC`, `OPUS`, `STREAM`, etc.) using tabular monospace numerals.
 * Gains subtle micro-extruded clay sculpting in standard UI when [LocalTactileClayEnabled] is true.
 */
@Composable
fun CodecBadge(
    label: String,
    modifier: Modifier = Modifier,
    style: CodecBadgeStyle = CodecBadgeStyle.STANDARD,
) {
    val extended = MaterialTheme.apertureColors
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val clayEnabled = LocalTactileClayEnabled.current

    val bgColor: Color
    val fgColor: Color
    val borderColor: Color

    when (style) {
        CodecBadgeStyle.STANDARD -> {
            bgColor = extended.codecBadgeBg
            fgColor = extended.codecBadgeFg
            borderColor = extended.cardBorder
        }
        CodecBadgeStyle.ACCENT -> {
            bgColor = scheme.primary.copy(alpha = 0.16f)
            fgColor = scheme.primary
            borderColor = scheme.primary.copy(alpha = 0.36f)
        }
        CodecBadgeStyle.MEDIA_OVERLAY -> {
            bgColor = Color(0xBD0C0D12)
            fgColor = Color(0xFFF4F6FA)
            borderColor = Color(0x38FFFFFF)
        }
    }

    val badgeModifier = if (clayEnabled && style != CodecBadgeStyle.MEDIA_OVERLAY) {
        modifier
            .tactileClaySurface(
                shape = ApertureCornerShapes.Badge,
                containerColor = bgColor,
                extrusionColor = if (style == CodecBadgeStyle.ACCENT) {
                    deriveClayExtrusionFor(scheme.primaryContainer, isDark)
                } else {
                    extended.clayExtrusion
                },
                highlightColor = if (style == CodecBadgeStyle.ACCENT) {
                    deriveClayHighlightFor(scheme.primary, isDark)
                } else {
                    extended.clayHighlight
                },
                shadowColor = Color.Transparent,
                extrusionDepth = 1.5.dp,
                borderColor = if (style == CodecBadgeStyle.ACCENT) borderColor else null,
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    } else {
        modifier
            .clip(ApertureCornerShapes.Badge)
            .background(bgColor)
            .border(width = 0.75.dp, color = borderColor, shape = ApertureCornerShapes.Badge)
            .padding(horizontal = 6.dp, vertical = 2.5.dp)
    }

    Box(
        modifier = badgeModifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(Locale.US),
            style = CodecBadgeTextStyle,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

/**
 * Compact dark glass timecode pill for overlaying media durations onto thumbnails.
 */
@Composable
fun DurationBadge(
    durationText: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(ApertureCornerShapes.Badge)
            .background(Color(0xC70B0C10))
            .border(width = 0.5.dp, color = Color(0x2EFFFFFF), shape = ApertureCornerShapes.Badge)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = durationText,
            style = TabularMonoStyle,
            color = Color(0xFFF5F7FB),
            maxLines = 1,
        )
    }
}

/**
 * Derives a compact human-friendly resolution label (e.g. `4K`, `1440p`, `1080p`, `720p`)
 * from video dimensions, or null when unknown.
 */
fun resolutionBadgeLabel(width: Int, height: Int): String? {
    val maxDim = maxOf(width, height)
    val minDim = minOf(width, height)
    return when {
        maxDim >= 3800 || minDim >= 2100 -> "4K"
        maxDim >= 2500 || minDim >= 1400 -> "1440p"
        maxDim >= 1900 || minDim >= 1050 -> "1080p"
        maxDim >= 1260 || minDim >= 700 -> "720p"
        maxDim > 0 && minDim >= 460 -> "480p"
        else -> null
    }
}

/**
 * Formats milliseconds into crisp cinema tabular timecodes (`MM:SS` or `H:MM:SS`).
 */
fun formatDurationMs(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
