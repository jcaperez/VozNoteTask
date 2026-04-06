package com.voznote.app.di

import android.content.Context
import androidx.room.Room
import com.voznote.app.data.local.VozNoteDatabase
import com.voznote.app.data.local.dao.CategoryDao
import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.dao.ResourceDao
import com.voznote.app.data.local.dao.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VozNoteDatabase =
        Room.databaseBuilder(
            context,
            VozNoteDatabase::class.java,
            "voznote.db"
        )
            .addMigrations(VozNoteDatabase.MIGRATION_1_2, VozNoteDatabase.MIGRATION_2_3)
            .build()

    @Provides
    fun provideRecordingDao(db: VozNoteDatabase): RecordingDao = db.recordingDao()

    @Provides
    fun provideTaskDao(db: VozNoteDatabase): TaskDao = db.taskDao()

    @Provides
    fun provideCategoryDao(db: VozNoteDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideResourceDao(db: VozNoteDatabase): ResourceDao = db.resourceDao()
}
