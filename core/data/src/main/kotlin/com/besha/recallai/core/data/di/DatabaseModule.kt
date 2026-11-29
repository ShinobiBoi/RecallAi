package com.besha.recallai.core.data.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.besha.recallai.core.data.database.ChatDao
import com.besha.recallai.core.data.database.CollectionDao
import com.besha.recallai.core.data.database.DocumentDao
import com.besha.recallai.core.data.database.RecallDatabase
import com.besha.recallai.core.data.database.RecentSearchDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RecallDatabase =
        Room.databaseBuilder(context, RecallDatabase::class.java, "recall.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideDocumentDao(database: RecallDatabase): DocumentDao = database.documentDao()

    @Provides
    fun provideRecentSearchDao(database: RecallDatabase): RecentSearchDao = database.recentSearchDao()

    @Provides
    fun provideChatDao(database: RecallDatabase): ChatDao = database.chatDao()

    @Provides
    fun provideCollectionDao(database: RecallDatabase): CollectionDao = database.collectionDao()

    /** Initialised on demand with the HiltWorkerFactory from RecallApplication. */
    @Provides
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager = WorkManager.getInstance(context)
}
