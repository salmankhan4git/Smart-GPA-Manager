package com.salman.gpamanager.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.salman.gpamanager.data.local.dao.AcademicDao
import com.salman.gpamanager.data.local.dao.UserDao
import com.salman.gpamanager.data.local.entity.BackupSnapshotEntity
import com.salman.gpamanager.data.local.entity.GpaGoalEntity
import com.salman.gpamanager.data.local.entity.SemesterEntity
import com.salman.gpamanager.data.local.entity.SubjectEntity
import com.salman.gpamanager.data.local.entity.UserEntity
import com.salman.gpamanager.domain.model.MarksEntryMode

class RoomConverters {
    @TypeConverter
    fun fromMarksEntryMode(mode: MarksEntryMode): String = mode.name

    @TypeConverter
    fun toMarksEntryMode(value: String): MarksEntryMode =
        runCatching { MarksEntryMode.valueOf(value) }.getOrDefault(MarksEntryMode.DIRECT_TOTAL)
}

@Database(
    entities = [
        UserEntity::class,
        SemesterEntity::class,
        SubjectEntity::class,
        GpaGoalEntity::class,
        BackupSnapshotEntity::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class SmartGpaDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun academicDao(): AcademicDao

    companion object {
        @Volatile
        private var INSTANCE: SmartGpaDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Rebuild users table: drop linkedSpreadsheetId/Url, add Firebase, guest, scale & PIN fields
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `users_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `firebaseUid` TEXT,
                        `isGuest` INTEGER NOT NULL DEFAULT 0,
                        `fullName` TEXT NOT NULL,
                        `rollNumber` TEXT NOT NULL,
                        `gmail` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL DEFAULT '',
                        `passwordSalt` TEXT NOT NULL DEFAULT '',
                        `gpaScaleJson` TEXT,
                        `scalePinHash` TEXT,
                        `scalePinSalt` TEXT,
                        `lastSyncedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `users_new` (`id`, `firebaseUid`, `isGuest`, `fullName`, `rollNumber`, `gmail`, `passwordHash`, `passwordSalt`, `gpaScaleJson`, `scalePinHash`, `scalePinSalt`, `lastSyncedAt`, `createdAt`)
                    SELECT `id`, NULL, 0, `fullName`, `rollNumber`, `gmail`, `passwordHash`, `passwordSalt`, NULL, NULL, NULL, `lastSyncedAt`, `createdAt`
                    FROM `users`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `users`")
                db.execSQL("ALTER TABLE `users_new` RENAME TO `users`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_users_gmail` ON `users` (`gmail`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_firebaseUid` ON `users` (`firebaseUid`)")

                // Rebuild subjects table: remove `code` column while preserving all existing rows
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subjects_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `userId` INTEGER NOT NULL,
                        `semesterId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `creditHours` REAL NOT NULL,
                        `entryMode` TEXT NOT NULL,
                        `sessionalMarks` REAL,
                        `midtermMarks` REAL,
                        `finalMarks` REAL,
                        `directTotalMarks` REAL,
                        `maxSessionalMarks` REAL NOT NULL,
                        `maxMidtermMarks` REAL NOT NULL,
                        `maxFinalMarks` REAL NOT NULL,
                        `maxTotalMarks` REAL NOT NULL,
                        `isResultFinalized` INTEGER NOT NULL,
                        `totalMarks` REAL NOT NULL,
                        `calculatedGpa` REAL NOT NULL,
                        `gradeLetter` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`semesterId`) REFERENCES `semesters`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `subjects_new` (`id`, `userId`, `semesterId`, `name`, `creditHours`, `entryMode`, `sessionalMarks`, `midtermMarks`, `finalMarks`, `directTotalMarks`, `maxSessionalMarks`, `maxMidtermMarks`, `maxFinalMarks`, `maxTotalMarks`, `isResultFinalized`, `totalMarks`, `calculatedGpa`, `gradeLetter`, `updatedAt`)
                    SELECT `id`, `userId`, `semesterId`, `name`, `creditHours`, `entryMode`, `sessionalMarks`, `midtermMarks`, `finalMarks`, `directTotalMarks`, `maxSessionalMarks`, `maxMidtermMarks`, `maxFinalMarks`, `maxTotalMarks`, `isResultFinalized`, `totalMarks`, `calculatedGpa`, `gradeLetter`, `updatedAt`
                    FROM `subjects`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `subjects`")
                db.execSQL("ALTER TABLE `subjects_new` RENAME TO `subjects`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subjects_userId` ON `subjects` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subjects_semesterId` ON `subjects` (`semesterId`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `semesters` ADD COLUMN `countInCgpa` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `users` ADD COLUMN `fatherName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `cnicNumber` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `department` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `session` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `degreeName` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `users` ADD COLUMN `universityName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `location` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `users` ADD COLUMN `totalDegreeCredits` INTEGER")
            }
        }

        fun getInstance(context: Context): SmartGpaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartGpaDatabase::class.java,
                    "smart_gpa_manager.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
