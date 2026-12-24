package dev.solus.aperture.domain.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playback_history")
data class PlaybackHistoryEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String? = null,
    val mediaType: String,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val playCount: Int = 1,
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val artworkUri: String? = null,
    val codecHint: String = "",
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String? = null,
    val mediaType: String,
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val codecHint: String = "",
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["playlistId", "mediaUri"], unique = true),
    ],
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val mediaUri: String,
    val title: String,
    val artist: String? = null,
    val mediaType: String,
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val codecHint: String = "",
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["mediaUri"])],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaUri: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "network_shares")
data class NetworkShareEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val path: String = "",
    val username: String = "",
    val password: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "stream_history",
    indices = [Index(value = ["url"], unique = true)],
)
data class StreamHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val title: String,
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
)

@Entity(
    tableName = "custom_eq_presets",
    indices = [Index(value = ["name"], unique = true)],
)
data class CustomEqPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val preampDb: Float = 0f,
    val bandLevelsSerialized: String,
)
