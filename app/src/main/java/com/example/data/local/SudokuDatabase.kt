package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    LocalActiveGameEntity::class,
    LocalGameRecordEntity::class,
    LocalStoryProgressEntity::class,
  ],
  version = 3,
  exportSchema = false,
)
abstract class SudokuDatabase : RoomDatabase() {
  abstract fun sudokuDao(): SudokuDao

  companion object {
    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE local_active_games ADD COLUMN variant TEXT NOT NULL DEFAULT 'CLASSIC'")
        db.execSQL("ALTER TABLE local_active_games ADD COLUMN layoutData TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE local_game_records ADD COLUMN variant TEXT NOT NULL DEFAULT 'CLASSIC'")
      }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `local_story_progress` (
            `id` TEXT NOT NULL,
            `highestUnlockedStage` INTEGER NOT NULL,
            `totalXp` INTEGER NOT NULL,
            `currentStreak` INTEGER NOT NULL,
            `stageStarsCsv` TEXT NOT NULL,
            `stageBestScoresCsv` TEXT NOT NULL,
            `stageBestTimesCsv` TEXT NOT NULL,
            `updatedAtMillis` INTEGER NOT NULL,
            `pendingSync` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent()
        )
      }
    }

    @Volatile
    private var INSTANCE: SudokuDatabase? = null

    fun getInstance(context: Context): SudokuDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          SudokuDatabase::class.java,
          "sudoku_local.db",
        )
          .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
