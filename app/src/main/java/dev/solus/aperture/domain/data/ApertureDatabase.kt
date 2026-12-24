package dev.solus.aperture.domain.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import dev.solus.aperture.domain.data.dao.BookmarkDao
import dev.solus.aperture.domain.data.dao.CustomEqPresetDao
import dev.solus.aperture.domain.data.dao.FavoriteDao
import dev.solus.aperture.domain.data.dao.NetworkShareDao
import dev.solus.aperture.domain.data.dao.PlaybackHistoryDao
import dev.solus.aperture.domain.data.dao.PlaylistDao
import dev.solus.aperture.domain.data.dao.StreamHistoryDao
import dev.solus.aperture.domain.data.entity.BookmarkEntity
import dev.solus.aperture.domain.data.entity.CustomEqPresetEntity
import dev.solus.aperture.domain.data.entity.FavoriteEntity
import dev.solus.aperture.domain.data.entity.NetworkShareEntity
import dev.solus.aperture.domain.data.entity.PlaybackHistoryEntity
import dev.solus.aperture.domain.data.entity.PlaylistEntity
import dev.solus.aperture.domain.data.entity.PlaylistItemEntity
import dev.solus.aperture.domain.data.entity.StreamHistoryEntity

@Database(
    entities = [
        PlaybackHistoryEntity::class,
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        BookmarkEntity::class,
        NetworkShareEntity::class,
        StreamHistoryEntity::class,
        CustomEqPresetEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ApertureDatabase : RoomDatabase() {
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun networkShareDao(): NetworkShareDao
    abstract fun streamHistoryDao(): StreamHistoryDao
    abstract fun customEqPresetDao(): CustomEqPresetDao

    companion object {
        private const val DB_NAME = "aperture.db"

        fun create(context: Context): ApertureDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ApertureDatabase::class.java,
                DB_NAME,
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
