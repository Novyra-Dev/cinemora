package org.cinemora.core.database
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Add one Migration per schema change (bump `version` in CinemoraDatabase, keep exportSchema = true,
 * and commit the generated JSON in app/schemas). Never use destructive fallback: the library is user data.
 */
object Migrations {
    /** 1 -> 2: manual "watched" marks. */
    val M_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `watched` (`ownerType` TEXT NOT NULL, `ownerId` INTEGER NOT NULL, " +
                    "`watchedAt` INTEGER NOT NULL, PRIMARY KEY(`ownerType`, `ownerId`))"
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(M_1_2)
}
