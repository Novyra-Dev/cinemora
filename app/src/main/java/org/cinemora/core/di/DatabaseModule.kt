package org.cinemora.core.di
import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.cinemora.core.database.CinemoraDatabase
import org.cinemora.core.database.Migrations
import javax.inject.Singleton

@Module @InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun db(@ApplicationContext c: Context) = Room.databaseBuilder(c, CinemoraDatabase::class.java, "cinemora.db")
        .addMigrations(*Migrations.ALL).build()
    @Provides fun mediaDao(db: CinemoraDatabase) = db.mediaDao()
    @Provides fun progressDao(db: CinemoraDatabase) = db.watchProgressDao()
    @Provides fun sourceDao(db: CinemoraDatabase) = db.mediaSourceDao()
    @Provides fun seriesDao(db: CinemoraDatabase) = db.seriesDao()
    @Provides fun listsDao(db: CinemoraDatabase) = db.listsDao()
    @Provides fun homeDao(db: CinemoraDatabase) = db.homeDao()
    @Provides fun backupDao(db: CinemoraDatabase) = db.backupDao()
    @Provides fun watchedDao(db: CinemoraDatabase) = db.watchedDao()
    @Provides fun filterDao(db: CinemoraDatabase) = db.filterDao()
}
