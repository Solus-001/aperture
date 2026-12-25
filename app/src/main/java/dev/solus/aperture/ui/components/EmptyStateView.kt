package dev.solus.aperture.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.solus.aperture.theme.TactileClayButton
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.tactileClaySurface

/**
 * Centered editorial empty-state view featuring a sculpted tactile clay medallion emblem,
 * clear messaging, and optional extruded clay primary / secondary calls to action.
 */
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    showApertureEmblem: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .tactileClaySurface(
                    shape = CircleShape,
                    containerColor = scheme.surfaceContainerHigh,
                    extrusionColor = extended.clayExtrusion,
                    highlightColor = extended.clayHighlight,
                    shadowColor = extended.clayShadow,
                    extrusionDepth = 5.dp,
                )
                .size(86.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            extended.accentGlow.copy(alpha = 0.55f),
                            Color.Transparent,
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (showApertureEmblem) {
                ApertureLogo(size = 52.dp, animated = true)
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if ((actionLabel != null && onAction != null) ||
            (secondaryActionLabel != null && onSecondaryAction != null)
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (actionLabel != null && onAction != null) {
                    TactileClayButton(
                        onClick = onAction,
                        text = actionLabel,
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary,
                        extrusionDepth = 4.dp,
                    )
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    TactileClayButton(
                        onClick = onSecondaryAction,
                        text = secondaryActionLabel,
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.primary,
                        extrusionDepth = 3.dp,
                    )
                }
            }
        }
    }
}
