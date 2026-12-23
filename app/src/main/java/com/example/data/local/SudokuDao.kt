package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SudokuDao {
  @Query("SELECT * FROM local_active_games ORDER BY updatedAtMillis DESC")
  fun observeActiveGames(): Flow<List<LocalActiveGameEntity>>

  @Query("SELECT * FROM local_game_records ORDER BY createdAtMillis DESC")
  fun observeGameRecords(): Flow<List<LocalGameRecordEntity>>

  @Query("SELECT * FROM local_active_games WHERE pendingSync = 1")
  suspend fun getPendingActiveGames(): List<LocalActiveGameEntity>

  @Query("SELECT * FROM local_game_records WHERE pendingSync = 1")
  suspend fun getPendingGameRecords(): List<LocalGameRecordEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertActiveGame(entity: LocalActiveGameEntity)

  @Query("DELETE FROM local_active_games WHERE difficultyId = :difficultyId")
  suspend fun deleteActiveGame(difficultyId: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertGameRecord(entity: LocalGameRecordEntity)

  @Query("DELETE FROM local_game_records WHERE localId = :localId")
  suspend fun deleteGameRecord(localId: String)

  @Query("DELETE FROM local_game_records")
  suspend fun clearAllGameRecords()

  @Query("SELECT * FROM local_story_progress WHERE id = 'campaign' LIMIT 1")
  fun observeStoryProgress(): Flow<LocalStoryProgressEntity?>

  @Query("SELECT * FROM local_story_progress WHERE id = 'campaign' LIMIT 1")
  suspend fun getStoryProgress(): LocalStoryProgressEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertStoryProgress(entity: LocalStoryProgressEntity)

  @Query("DELETE FROM local_story_progress")
  suspend fun deleteStoryProgress()
}
