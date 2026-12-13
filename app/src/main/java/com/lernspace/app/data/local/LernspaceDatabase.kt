package com.lernspace.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lernspace.app.data.local.dao.*
import com.lernspace.app.data.local.entity.*

@Database(
    entities = [
        SubjectEntity::class,
        TopicEntity::class,
        TaskEntity::class,
        CalendarEventEntity::class,
        StudySessionEntity::class,
        ReminderEntity::class,
        AvailabilityWindowEntity::class,
        NoteEntity::class,
        UserSettingsEntity::class,
        FlashcardDeckEntity::class,
        FlashcardEntity::class,
        MimoSimulationEntity::class,
        LearningFolderEntity::class,
        NoteLinkEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class LernspaceDatabase : RoomDatabase() {

    abstract fun subjectDao(): SubjectDao
    abstract fun learningFolderDao(): LearningFolderDao
    abstract fun topicDao(): TopicDao
    abstract fun taskDao(): TaskDao
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun reminderDao(): ReminderDao
    abstract fun noteDao(): NoteDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun mimoSimulationDao(): MimoSimulationDao
    abstract fun noteLinkDao(): NoteLinkDao

    companion object {
        @Volatile
        private var INSTANCE: LernspaceDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `flashcard_decks` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `subjectId` TEXT,
                        `subjectName` TEXT NOT NULL,
                        `topicId` TEXT,
                        `topicName` TEXT,
                        `sourceNoteId` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcard_decks_subjectId` ON `flashcard_decks` (`subjectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcard_decks_topicId` ON `flashcard_decks` (`topicId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcard_decks_sourceNoteId` ON `flashcard_decks` (`sourceNoteId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `flashcards` (
                        `id` TEXT NOT NULL,
                        `deckId` TEXT NOT NULL,
                        `front` TEXT NOT NULL,
                        `back` TEXT NOT NULL,
                        `hint` TEXT NOT NULL,
                        `repetitions` INTEGER NOT NULL,
                        `intervalDays` INTEGER NOT NULL,
                        `easeFactor` REAL NOT NULL,
                        `nextReviewAt` INTEGER NOT NULL,
                        `lastReviewedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`deckId`) REFERENCES `flashcard_decks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcards_deckId` ON `flashcards` (`deckId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcards_nextReviewAt` ON `flashcards` (`nextReviewAt`)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mimo_simulations` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `conceptTopic` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `htmlContent` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL DEFAULT 0,
                        `isCommunityOrigin` INTEGER NOT NULL DEFAULT 0,
                        `authorName` TEXT NOT NULL DEFAULT 'Mimo AI',
                        `likesCount` INTEGER NOT NULL DEFAULT 0,
                        `viewsCount` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mimo_simulations_subject` ON `mimo_simulations` (`subject`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mimo_simulations_createdAt` ON `mimo_simulations` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mimo_simulations_isFavorite` ON `mimo_simulations` (`isFavorite`)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN `coverStyle` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE notes ADD COLUMN `coverColorArgb` INTEGER")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Restore existing notes that inadvertently received MINIMAL_SPINE during v4->v5
                db.execSQL("UPDATE notes SET coverStyle = 'NONE' WHERE coverStyle = 'MINIMAL_SPINE'")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_archivedAt_updatedAt` ON `notes` (`archivedAt`, `updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_calendar_events_isWeeklyClass_dayOfWeek` ON `calendar_events` (`isWeeklyClass`, `dayOfWeek`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_calendar_events_isWeeklyClass_dayOffset` ON `calendar_events` (`isWeeklyClass`, `dayOffset`)")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `learning_folders` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `parentFolderId` TEXT,
                        `colorArgb` INTEGER,
                        `sortOrder` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE subjects ADD COLUMN `folderId` TEXT")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE learning_folders ADD COLUMN `subjectId` TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN `folderId` TEXT")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `note_links` (
                        `id` TEXT NOT NULL,
                        `sourceNoteId` TEXT NOT NULL,
                        `targetNoteId` TEXT NOT NULL,
                        `relationType` TEXT NOT NULL DEFAULT 'RELATED',
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`sourceNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`targetNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_links_sourceNoteId` ON `note_links` (`sourceNoteId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_links_targetNoteId` ON `note_links` (`targetNoteId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_note_links_sourceNoteId_targetNoteId` ON `note_links` (`sourceNoteId`, `targetNoteId`)")
            }
        }

        fun getInstance(context: Context): LernspaceDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LernspaceDatabase::class.java,
                    "lernspace_database"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        /**
         * Safely closes the active database and nulls out the singleton instance.
         * Essential when restoring database files from backup so a fresh connection is created.
         */
        fun closeAndReset() {
            synchronized(this) {
                try {
                    INSTANCE?.close()
                } catch (_: Exception) {}
                INSTANCE = null
            }
        }
    }
}

