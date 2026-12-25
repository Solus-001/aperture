package dev.solus.aperture.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.ApertureMotion
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.LocalTactileClayEnabled
import dev.solus.aperture.theme.TactileClayIconButton
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.tactileClayWell

/**
 * Tactile sculpted concave search well with animated focus rim, extruded clear button,
 * and an optional [trailingActions] slot for sort, view-mode, or filter toggles.
 */
@Composable
fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search library…",
    onSearchSubmit: (() -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val reduceMotion = LocalReduceMotion.current
    val clayEnabled = LocalTactileClayEnabled.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var isFocused by remember { mutableStateOf(false) }

    val focusBorderColor by animateColorAsState(
        targetValue = if (isFocused) scheme.primary.copy(alpha = 0.78f) else extended.cardBorder,
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "search_border",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isFocused) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "search_icon",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leadingContent != null) {
            leadingContent()
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 46.dp)
                .tactileClayWell(
                    shape = ApertureCornerShapes.Pill,
                    wellColor = if (clayEnabled) extended.clayWellBg else scheme.surfaceContainerHigh,
                    innerShadowColor = extended.clayWellShadow,
                    highlightColor = extended.clayHighlight,
                    borderColor = if (isFocused || !clayEnabled) focusBorderColor else null,
                )
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            onSearchSubmit?.invoke()
                        },
                    ),
                )
            }

            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
            ) {
                TactileClayIconButton(
                    onClick = { onQueryChange("") },
                    icon = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    size = 30.dp,
                    iconSize = 16.dp,
                    extrusionDepth = 2.dp,
                    containerColor = scheme.surfaceContainerHighest,
                    contentColor = scheme.onSurfaceVariant,
                )
            }
        }

        if (trailingActions != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = trailingActions,
            )
        }
    }
}
