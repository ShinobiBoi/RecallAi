package com.besha.recallai.core.data.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Read cache of server data (PLAN §5). Auto-migrations keep rows that only exist locally (uploads not on the
 * server yet); anything else falls back to a destructive migration, which is fine because it is re-fetched.
 */
@Database(
    entities = [DocumentEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)], // v2: documents.processedPages
)
internal abstract class RecallDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
}
