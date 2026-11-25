package com.besha.recallai.core.data.database

import androidx.room.Database
import androidx.room.RoomDatabase

/** Read cache of server data (PLAN §5). Destructive migrations are fine: everything is re-fetched. */
@Database(entities = [DocumentEntity::class], version = 1, exportSchema = true)
internal abstract class RecallDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
}
