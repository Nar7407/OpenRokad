package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.PreferencesManager
import com.example.data.local.RokadDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideRokadDatabase(@ApplicationContext context: Context): RokadDatabase {
        return Room.databaseBuilder(
            context,
            RokadDatabase::class.java,
            RokadDatabase.DATABASE_NAME
        )
            .addMigrations(
                RokadDatabase.MIGRATION_3_4,
                RokadDatabase.MIGRATION_4_5,
                RokadDatabase.MIGRATION_5_6,
                RokadDatabase.MIGRATION_6_7,
                RokadDatabase.MIGRATION_7_8,
                RokadDatabase.MIGRATION_8_9
            )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    @Provides
    @Singleton
    fun providePreferencesManager(@ApplicationContext context: Context): PreferencesManager {
        return PreferencesManager(context)
    }

    @Provides
    @Singleton
    fun provideJson(): Json {
        return Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
