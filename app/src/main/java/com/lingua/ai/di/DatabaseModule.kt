package com.lingua.ai.di

import android.content.Context
import androidx.room.Room
import com.lingua.ai.data.local.db.LinguaDao
import com.lingua.ai.data.local.db.LinguaDatabase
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
    fun provideLinguaDatabase(
        @ApplicationContext context: Context
    ): LinguaDatabase {
        return Room.databaseBuilder(
            context,
            LinguaDatabase::class.java,
            "lingua_ai.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideLinguaDao(database: LinguaDatabase): LinguaDao {
        return database.linguaDao()
    }
}