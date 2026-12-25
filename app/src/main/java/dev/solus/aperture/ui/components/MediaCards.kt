package dev.solus.aperture.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import dev.solus.aperture.domain.model.AudioAlbum
import dev.solus.aperture.domain.model.AudioArtist
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.VideoFolder
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.ApertureMotion
import dev.solus.aperture.theme.LocalHapticsEnabled
import dev.solus.aperture.theme.LocalIsDarkTheme
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.LocalTactileClayEnabled
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.aperturePressScale
import dev.solus.aperture.theme.deriveClayExtrusionFor
import dev.solus.aperture.theme.deriveClayHighlightFor
import dev.solus.aperture.theme.tactileClaySurface
import java.util.Locale

/**
 * Wide cinema card for the "Continue Watching" horizontal rail.
 * Displays a tactile extruded clay card with video frame thumbnail, remaining time pill,
 * codec/resolution chips, watched progress bar, and crisp title/folder caption.
 */
@Composable
fun ContinueWatchingCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMoreClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current
    val clayEnabled = LocalTactileClayEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Column(
        modifier = modifier
            .width(244.dp)
            .then(
                if (!clayEnabled) {
                    Modifier.aperturePressScale(interactionSource, pressedScale = 0.965f)
                } else {
                    Modifier
                },
            )
            .tactileClaySurface(
                shape = ApertureCornerShapes.Card,
                containerColor = scheme.surfaceContainer,
                extrusionColor = extended.clayExtrusion,
                highlightColor = extended.clayHighlight,
                shadowColor = extended.clayShadow,
                extrusionDepth = 4.5.dp,
                pressed = isPressed,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(scheme.surfaceContainerHighest),
        ) {
            MediaThumbnailImage(
                uri = item.artworkUri ?: item.uri,
                isVideo = item.artworkUri.isNullOrBlank() && item.mediaType == MediaType.VIDEO,
                fallbackIcon = Icons.Rounded.Videocam,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
            )

            // Cinematic top & bottom readability gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x73000000),
                            0.35f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1f to Color(0xCC000000),
                        ),
                    ),
            )

            // Top badges: resolution + codec
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                item.resolutionBadge?.let { res ->
                    CodecBadge(label = res, style = CodecBadgeStyle.MEDIA_OVERLAY)
                }
                if (item.codecHint.isNotBlank()) {
                    CodecBadge(label = item.codecHint, style = CodecBadgeStyle.MEDIA_OVERLAY)
                }
            }

            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Center-bottom extruded play glyph + remaining time badge
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .tactileClaySurface(
                            shape = CircleShape,
                            containerColor = scheme.primary,
                            extrusionColor = deriveClayExtrusionFor(scheme.primary, isDark),
                            highlightColor = deriveClayHighlightFor(scheme.primary, isDark),
                            shadowColor = Color.Black.copy(alpha = 0.45f),
                            extrusionDepth = 2.5.dp,
                        )
                        .size(30.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                val remainingLabel = if (item.remainingMs > 0L) {
                    "${MediaFormatUtils.formatDuration(item.remainingMs)} left"
                } else {
                    MediaFormatUtils.formatDuration(item.durationMs)
                }
                DurationBadge(durationText = remainingLabel)
            }

            // Watched progress bar flush along bottom edge
            MediaProgressStrip(
                progress = item.progressFraction,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val metaText = buildString {
                if (item.folderName.isNotBlank()) append(item.folderName)
                if (item.durationMs > 0L) {
                    if (isNotEmpty()) append(" • ")
                    append("${(item.progressFraction * 100).toInt()}%")
                }
            }
            if (metaText.isNotEmpty()) {
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 2-column grid video card with tactile extruded clay depth, Coil frame thumbnail,
 * resolution/codec badges, duration pill, watched progress strip, favorite heart, and overflow menu.
 */
@Composable
fun VideoGridCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val clayEnabled = LocalTactileClayEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!clayEnabled) {
                    Modifier.aperturePressScale(interactionSource, pressedScale = 0.965f)
                } else {
                    Modifier
                },
            )
            .tactileClaySurface(
                shape = ApertureCornerShapes.Card,
                containerColor = scheme.surfaceContainer,
                extrusionColor = extended.clayExtrusion,
                highlightColor = extended.clayHighlight,
                shadowColor = extended.clayShadow,
                extrusionDepth = 4.dp,
                pressed = isPressed,
                borderColor = if (isPlaying) scheme.primary else null,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(scheme.surfaceContainerHighest),
        ) {
            MediaThumbnailImage(
                uri = item.artworkUri ?: item.uri,
                isVideo = item.artworkUri.isNullOrBlank() && item.mediaType == MediaType.VIDEO,
                fallbackIcon = Icons.Rounded.Videocam,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x52000000),
                            0.45f to Color.Transparent,
                            1f to Color(0xA6000000),
                        ),
                    ),
            )

            // Top-left resolution / codec chip
            val badgeText = item.resolutionBadge ?: item.codecHint.takeIf { it.isNotBlank() }
            if (badgeText != null) {
                CodecBadge(
                    label = badgeText,
                    style = CodecBadgeStyle.MEDIA_OVERLAY,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp),
                )
            }

            // Top-right favorite heart indicator or toggle
            if (item.isFavorite || onFavoriteClick != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0x8C0B0C10))
                        .then(
                            if (onFavoriteClick != null) {
                                Modifier.clickable(role = Role.Button, onClick = onFavoriteClick)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (item.isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (item.isFavorite) extended.favoriteHeart else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(7.dp)
                        .clip(ApertureCornerShapes.Badge)
                        .background(Color(0xC20B0C10))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    AnimatedEqBars(isPlaying = true, width = 14.dp, height = 11.dp)
                }
            }

            if (item.durationMs > 0L) {
                DurationBadge(
                    durationText = MediaFormatUtils.formatDuration(item.durationMs),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp),
                )
            }

            if (item.progressFraction > 0.01f) {
                MediaProgressStrip(
                    progress = item.progressFraction,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 9.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPlaying) scheme.primary else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (item.codecHint.isNotBlank() && item.resolutionBadge != null) {
                        CodecBadge(label = item.codecHint, style = CodecBadgeStyle.STANDARD)
                    }
                    val secondaryInfo = when {
                        item.sizeBytes > 0L -> MediaFormatUtils.formatFileSize(item.sizeBytes)
                        item.folderName.isNotBlank() -> item.folderName
                        else -> ""
                    }
                    if (secondaryInfo.isNotEmpty()) {
                        Text(
                            text = secondaryInfo,
                            style = TabularMonoStyle,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Compact horizontal video list row with tactile extruded clay surface, crisp 16:9 thumbnail,
 * codec/resolution chips, watched progress bar, favorite toggle, and overflow menu.
 */
@Composable
fun VideoListRow(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val clayEnabled = LocalTactileClayEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val containerColor = if (isPlaying) {
        scheme.primaryContainer.copy(alpha = 0.34f)
    } else {
        scheme.surfaceContainer
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!clayEnabled) {
                    Modifier.aperturePressScale(interactionSource, pressedScale = 0.985f)
                } else {
                    Modifier
                },
            )
            .tactileClaySurface(
                shape = ApertureCornerShapes.Card,
                containerColor = containerColor,
                extrusionColor = extended.clayExtrusion,
                highlightColor = extended.clayHighlight,
                shadowColor = extended.clayShadow,
                extrusionDepth = 3.5.dp,
                pressed = isPressed,
                borderColor = if (isPlaying) scheme.primary.copy(alpha = 0.72f) else null,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(116.dp)
                .aspectRatio(16f / 9f)
                .clip(ApertureCornerShapes.Thumbnail)
                .background(scheme.surfaceContainerHighest),
        ) {
            MediaThumbnailImage(
                uri = item.artworkUri ?: item.uri,
                isVideo = item.artworkUri.isNullOrBlank() && item.mediaType == MediaType.VIDEO,
                fallbackIcon = Icons.Rounded.Videocam,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
            )
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(ApertureCornerShapes.Badge)
                        .background(Color(0xC20B0C10))
                        .padding(horizontal = 5.dp, vertical = 3.dp),
                ) {
                    AnimatedEqBars(isPlaying = true, width = 12.dp, height = 10.dp)
                }
            }
            if (item.durationMs > 0L) {
                DurationBadge(
                    durationText = MediaFormatUtils.formatDuration(item.durationMs),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp),
                )
            }
            if (item.progressFraction > 0.01f) {
                MediaProgressStrip(
                    progress = item.progressFraction,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isPlaying) scheme.primary else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                item.resolutionBadge?.let { res ->
                    CodecBadge(label = res, style = CodecBadgeStyle.ACCENT)
                }
                if (item.codecHint.isNotBlank()) {
                    CodecBadge(label = item.codecHint, style = CodecBadgeStyle.STANDARD)
                }
            }
            val metaLine = buildString {
                if (item.folderName.isNotBlank()) append(item.folderName)
                if (item.sizeBytes > 0L) {
                    if (isNotEmpty()) append(" • ")
                    append(MediaFormatUtils.formatFileSize(item.sizeBytes))
                }
            }
            if (metaLine.isNotEmpty()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onFavoriteClick != null) {
                IconButton(
                    onClick = onFavoriteClick,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (item.isFavorite) "Remove favorite" else "Favorite",
                        tint = if (item.isFavorite) extended.favoriteHeart else scheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

/**
 * Tactile extruded video folder card displaying preview frame, folder title, item count pill,
 * aggregate duration and disk size.
 */
@Composable
fun FolderCard(
    folder: VideoFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val clayEnabled = LocalTactileClayEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!clayEnabled) {
                    Modifier.aperturePressScale(interactionSource, pressedScale = 0.98f)
                } else {
                    Modifier
                },
            )
            .tactileClaySurface(
                shape = ApertureCornerShapes.Card,
                containerColor = scheme.surfaceContainer,
                extrusionColor = extended.clayExtrusion,
                highlightColor = extended.clayHighlight,
                shadowColor = extended.clayShadow,
                extrusionDepth = 3.5.dp,
                pressed = isPressed,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(ApertureCornerShapes.Thumbnail)
                .background(scheme.primaryContainer.copy(alpha = 0.45f))
                .border(width = 0.75.dp, color = extended.cardBorder, shape = ApertureCornerShapes.Thumbnail),
            contentAlignment = Alignment.Center,
        ) {
            if (!folder.thumbnailUri.isNullOrBlank()) {
                MediaThumbnailImage(
                    uri = folder.thumbnailUri,
                    isVideo = true,
                    fallbackIcon = Icons.Rounded.Folder,
                    contentDescription = folder.name,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xC70C0D12)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                CodecBadge(
                    label = "${folder.itemCount} ${if (folder.itemCount == 1) "VIDEO" else "VIDEOS"}",
                    style = CodecBadgeStyle.STANDARD,
                )
            }
            val stats = buildString {
                if (folder.totalDurationMs > 0L) {
                    append(MediaFormatUtils.formatDuration(folder.totalDurationMs))
                }
                if (folder.totalSizeBytes > 0L) {
                    if (isNotEmpty()) append(" • ")
                    append(MediaFormatUtils.formatFileSize(folder.totalSizeBytes))
                }
            }
            if (stats.isNotEmpty()) {
                Text(
                    text = stats,
                    style = TabularMonoStyle,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (folder.path.isNotBlank()) {
                Text(
                    text = folder.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Tactile extruded audiophile track row with artwork, animated EQ indicator for active playback,
 * format/codec pill (`FLAC`, `OPUS`, `MP3`, `AAC`), tabular duration, favorite heart, and overflow menu.
 */
@Composable
fun AudioTrackRow(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    isCurrentTrack: Boolean = isPlaying,
    onFavoriteClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val reduceMotion = LocalReduceMotion.current
    val clayEnabled = LocalTactileClayEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val rowBg by animateColorAsState(
        targetValue = if (isCurrentTrack) {
            scheme.primaryContainer.copy(alpha = 0.34f)
        } else {
            scheme.surfaceContainer
        },
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "audio_row_bg",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!clayEnabled) {
                    Modifier.aperturePressScale(interactionSource, pressedScale = 0.985f)
                } else {
                    Modifier
                },
            )
            .tactileClaySurface(
                shape = ApertureCornerShapes.Card,
                containerColor = rowBg,
                extrusionColor = extended.clayExtrusion,
                highlightColor = extended.clayHighlight,
                shadowColor = extended.clayShadow,
                extrusionDepth = 3.5.dp,
                pressed = isPressed,
                borderColor = if (isCurrentTrack) scheme.primary.copy(alpha = 0.62f) else null,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(ApertureCornerShapes.Thumbnail)
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            MediaThumbnailImage(
                uri = item.artworkUri,
                isVideo = false,
                fallbackIcon = Icons.Rounded.MusicNote,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
            )
            if (isCurrentTrack) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x990A0B10)),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedEqBars(isPlaying = isPlaying, width = 18.dp, height = 14.dp)
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (isCurrentTrack) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOfNotNull(
                item.artist?.takeIf { it.isNotBlank() },
                item.album?.takeIf { it.isNotBlank() },
            ).joinToString(" • ").ifBlank { "Unknown Artist" }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.codecHint.isNotBlank()) {
                    val isLossless = item.codecHint.uppercase(Locale.US) in setOf("FLAC", "ALAC", "WAV", "DSD", "APE")
                    CodecBadge(
                        label = item.codecHint,
                        style = if (isLossless) CodecBadgeStyle.ACCENT else CodecBadgeStyle.STANDARD,
                    )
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

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onFavoriteClick != null) {
                IconButton(
                    onClick = onFavoriteClick,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (item.isFavorite) "Remove favorite" else "Favorite",
                        tint = if (item.isFavorite) extended.favoriteHeart else scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Tactile extruded square album artwork card for the Audio Albums grid.
 */
@Composable
fun AlbumGridCard(
    album: AudioAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val clayEnabled = LocalTactileClayEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!clayEnabled) {
                    Modifier.aperturePressScale(interactionSource, pressedScale = 0.965f)
                } else {
                    Modifier
                },
            )
            .tactileClaySurface(
                shape = ApertureCornerShapes.Card,
                containerColor = scheme.surfaceContainer,
                extrusionColor = extended.clayExtrusion,
                highlightColor = extended.clayHighlight,
                shadowColor = extended.clayShadow,
                extrusionDepth = 4.dp,
                pressed = isPressed,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(scheme.surfaceContainerHigh),
        ) {
            MediaThumbnailImage(
                uri = album.artworkUri,
                isVideo = false,
                fallbackIcon = Icons.Rounded.Album,
                contentDescription = album.name,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1f to Color(0x9E000000),
                        ),
                    ),
            )
            CodecBadge(
                label = "${album.trackCount} ${if (album.trackCount == 1) "TRACK" else "TRACKS"}",
                style = CodecBadgeStyle.MEDIA_OVERLAY,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = album.artist.ifBlank { "Unknown Artist" },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Tactile extruded artist row with circular avatar artwork, album & track counts, and navigation chevron.
 */
@Composable
fun ArtistRow(
    artist: AudioArtist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val clayEnabled = LocalTactileClayEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!clayEnabled) {
                    Modifier.aperturePressScale(interactionSource, pressedScale = 0.985f)
                } else {
                    Modifier
                },
            )
            .tactileClaySurface(
                shape = ApertureCornerShapes.Card,
                containerColor = scheme.surfaceContainer,
                extrusionColor = extended.clayExtrusion,
                highlightColor = extended.clayHighlight,
                shadowColor = extended.clayShadow,
                extrusionDepth = 3.5.dp,
                pressed = isPressed,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(scheme.primaryContainer.copy(alpha = 0.55f))
                .border(width = 1.dp, color = extended.cardBorder, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            MediaThumbnailImage(
                uri = artist.artworkUri,
                isVideo = false,
                fallbackIcon = Icons.Rounded.Person,
                contentDescription = artist.name,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val albumLabel = if (artist.albumCount == 1) "1 album" else "${artist.albumCount} albums"
            val trackLabel = if (artist.trackCount == 1) "1 track" else "${artist.trackCount} tracks"
            Text(
                text = "$albumLabel • $trackLabel",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
private fun MediaProgressStrip(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val extended = MaterialTheme.apertureColors
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(3.5.dp)
            .background(extended.seekbarTrack),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(3.5.dp)
                .background(extended.seekbarActive),
        )
    }
}

@Composable
private fun MediaThumbnailImage(
    uri: String?,
    isVideo: Boolean,
    fallbackIcon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    if (uri.isNullOrBlank()) {
        ThumbnailPlaceholder(icon = fallbackIcon, modifier = modifier)
        return
    }

    val request = remember(uri, isVideo) {
        ImageRequest.Builder(context)
            .data(uri)
            .crossfade(true)
            .apply {
                if (isVideo) {
                    videoFrameMillis(2_500L)
                }
            }
            .build()
    }

    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        error = {
            ThumbnailPlaceholder(icon = fallbackIcon, modifier = Modifier.fillMaxSize())
        },
    )
}

@Composable
private fun ThumbnailPlaceholder(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    scheme.surfaceContainerHigh,
                    scheme.primaryContainer.copy(alpha = 0.35f),
                ),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary.copy(alpha = 0.72f),
            modifier = Modifier.size(24.dp),
        )
    }
}
