package com.besha.recallai.core.data.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.besha.recallai.core.data.database.DocumentDao
import com.besha.recallai.core.data.database.RecallDatabase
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

    /** Initialised on demand with the HiltWorkerFactory from RecallApplication. */
    @Provides
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager = WorkManager.getInstance(context)
}
