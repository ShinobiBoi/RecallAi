package com.besha.recallai.core.data.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Read cache of server data (PLAN §5). Auto-migrations keep rows that only exist locally (uploads not on the
 * server yet); anything else falls back to a destructive migration, which is fine because it is re-fetched.
 */
@Database(
    entities = [DocumentEntity::class, RecentSearchEntity::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // v2: documents.processedPages
        AutoMigration(from = 2, to = 3), // v3: documents.summaryJson, summaryError, chunkCount
        AutoMigration(from = 3, to = 4), // v4: recent_searches (M5)
    ],
)
internal abstract class RecallDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun recentSearchDao(): RecentSearchDao
}
