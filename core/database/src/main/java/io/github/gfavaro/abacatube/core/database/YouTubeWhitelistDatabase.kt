package io.github.gfavaro.abacatube.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.gfavaro.abacatube.core.database.dao.CachedChannelVideoDao
import io.github.gfavaro.abacatube.core.database.dao.KidProfileDao
import io.github.gfavaro.abacatube.core.database.dao.ParentAccountDao
import io.github.gfavaro.abacatube.core.database.dao.WatchHistoryDao
import io.github.gfavaro.abacatube.core.database.dao.WhitelistItemDao
import io.github.gfavaro.abacatube.core.database.entity.CachedChannelVideoEntity
import io.github.gfavaro.abacatube.core.database.entity.KidProfileEntity
import io.github.gfavaro.abacatube.core.database.entity.ParentAccountEntity
import io.github.gfavaro.abacatube.core.database.entity.WatchHistoryEntity
import io.github.gfavaro.abacatube.core.database.entity.WhitelistItemEntity

@Database(
    entities = [
        ParentAccountEntity::class,
        KidProfileEntity::class,
        WhitelistItemEntity::class,
        WatchHistoryEntity::class,
        CachedChannelVideoEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class YouTubeWhitelistDatabase : RoomDatabase() {
    abstract fun parentAccountDao(): ParentAccountDao
    abstract fun kidProfileDao(): KidProfileDao
    abstract fun whitelistItemDao(): WhitelistItemDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun cachedChannelVideoDao(): CachedChannelVideoDao
}
