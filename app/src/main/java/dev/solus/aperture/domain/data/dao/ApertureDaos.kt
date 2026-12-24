package dev.solus.aperture.domain.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import dev.solus.aperture.domain.data.entity.BookmarkEntity
import dev.solus.aperture.domain.data.entity.CustomEqPresetEntity
import dev.solus.aperture.domain.data.entity.FavoriteEntity
import dev.solus.aperture.domain.data.entity.NetworkShareEntity
import dev.solus.aperture.domain.data.entity.PlaybackHistoryEntity
import dev.solus.aperture.domain.data.entity.PlaylistEntity
import dev.solus.aperture.domain.data.entity.PlaylistItemEntity
import dev.solus.aperture.domain.data.entity.StreamHistoryEntity
import kotlinx.coroutines.flow.Flow

data class PlaylistSummaryRow(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val itemCount: Int,
    val artworkUri: String?,
)

@Dao
interface PlaybackHistoryDao {
    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC")
    fun observeAll(): Flow<List<PlaybackHistoryEntity>>

    @Query(
        """
        SELECT * FROM playback_history
        WHERE lastPositionMs > 3000
          AND (durationMs <= 0 OR (lastPositionMs * 100 / durationMs) < 95)
        ORDER BY lastPlayedAt DESC
        LIMIT 20
        """,
    )
    fun observeContinueWatching(): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): PlaybackHistoryEntity?

    @Upsert
    suspend fun upsert(entity: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("DELETE FROM playback_history")
    suspend fun clearAll()
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT uri FROM favorites")
    fun observeFavoriteUris(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE uri = :uri)")
    fun observeIsFavorite(uri: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE uri = :uri)")
    suspend fun isFavorite(uri: String): Boolean

    @Upsert
    suspend fun upsert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("DELETE FROM favorites")
    suspend fun clearAll()
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.createdAt,
               COUNT(pi.id) AS itemCount,
               (SELECT artworkUri FROM playlist_items WHERE playlistId = p.id AND artworkUri IS NOT NULL ORDER BY position ASC LIMIT 1) AS artworkUri
        FROM playlists p
        LEFT JOIN playlist_items pi ON p.id = pi.playlistId
        GROUP BY p.id
        ORDER BY p.createdAt DESC
        """,
    )
    fun observePlaylistsWithCount(): Flow<List<PlaylistSummaryRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY position ASC, addedAt ASC")
    fun observeItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItem(item: PlaylistItemEntity): Long

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaUri = :mediaUri")
    suspend fun deleteItem(playlistId: Long, mediaUri: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE mediaUri = :mediaUri ORDER BY positionMs ASC")
    fun observeForMedia(mediaUri: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteById(bookmarkId: Long)

    @Query("DELETE FROM bookmarks WHERE mediaUri = :mediaUri")
    suspend fun deleteForMedia(mediaUri: String)
}

@Dao
interface NetworkShareDao {
    @Query("SELECT * FROM network_shares ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NetworkShareEntity>>

    @Query("SELECT * FROM network_shares WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NetworkShareEntity?

    @Upsert
    suspend fun upsert(share: NetworkShareEntity): Long

    @Query("DELETE FROM network_shares WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface StreamHistoryDao {
    @Query("SELECT * FROM stream_history ORDER BY isPinned DESC, lastPlayedAt DESC")
    fun observeAll(): Flow<List<StreamHistoryEntity>>

    @Query("SELECT * FROM stream_history WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): StreamHistoryEntity?

    @Upsert
    suspend fun upsert(entry: StreamHistoryEntity): Long

    @Query("UPDATE stream_history SET isPinned = NOT isPinned WHERE id = :id")
    suspend fun togglePin(id: Long)

    @Query("DELETE FROM stream_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM stream_history")
    suspend fun clearAll()
}

@Dao
interface CustomEqPresetDao {
    @Query("SELECT * FROM custom_eq_presets ORDER BY name ASC")
    fun observeAll(): Flow<List<CustomEqPresetEntity>>

    @Upsert
    suspend fun upsert(preset: CustomEqPresetEntity): Long

    @Query("DELETE FROM custom_eq_presets WHERE id = :id")
    suspend fun deleteById(id: Long)
}
