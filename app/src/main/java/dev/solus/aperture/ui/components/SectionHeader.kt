package dev.solus.aperture.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.LocalTactileClayEnabled
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.tactileClaySurface
import dev.solus.aperture.theme.tactileClayWell

/**
 * Cinema-editorial section header featuring a vertical theme accent bar or sculpted clay icon badge,
 * optional recessed tabular count well, optional subtitle, and trailing tactile action pill.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    count: Int? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val clayEnabled = LocalTactileClayEnabled.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (icon != null) {
                Box(
                    modifier = if (clayEnabled) {
                        Modifier
                            .tactileClaySurface(
                                shape = ApertureCornerShapes.Badge,
                                containerColor = scheme.surfaceContainerHigh,
                                extrusionColor = extended.clayExtrusion,
                                highlightColor = extended.clayHighlight,
                                extrusionDepth = 2.dp,
                            )
                            .size(28.dp)
                    } else {
                        Modifier.size(22.dp)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(if (clayEnabled) 16.dp else 19.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(18.dp)
                        .clip(ApertureCornerShapes.Pill)
                        .background(scheme.primary),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (count != null) {
                        Box(
                            modifier = Modifier
                                .tactileClayWell(
                                    shape = ApertureCornerShapes.Pill,
                                    wellColor = if (clayEnabled) extended.clayWellBg else scheme.surfaceContainerHigh,
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = count.toString(),
                                style = TabularMonoStyle,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (trailingContent != null) {
            trailingContent()
        } else if (actionLabel != null && onActionClick != null) {
            val actionInteraction = remember { MutableInteractionSource() }
            val actionPressed by actionInteraction.collectIsPressedAsState()
            Row(
                modifier = Modifier
                    .then(
                        if (clayEnabled) {
                            Modifier.tactileClaySurface(
                                shape = ApertureCornerShapes.Pill,
                                containerColor = scheme.surfaceContainerHigh,
                                extrusionColor = extended.clayExtrusion,
                                highlightColor = extended.clayHighlight,
                                extrusionDepth = 2.dp,
                                pressed = actionPressed,
                            )
                        } else {
                            Modifier.clip(ApertureCornerShapes.Pill)
                        },
                    )
                    .clickable(
                        interactionSource = actionInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onActionClick,
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
