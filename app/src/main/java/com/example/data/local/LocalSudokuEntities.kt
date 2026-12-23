package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.ActiveGame
import com.example.data.GameRecord
import com.example.domain.SudokuVariant
import com.google.firebase.Timestamp

@Entity(tableName = "local_active_games")
data class LocalActiveGameEntity(
  @PrimaryKey val difficultyId: String,
  val variant: String = SudokuVariant.CLASSIC.name,
  val difficulty: String,
  val puzzle: String,
  val solution: String,
  val board: String,
  val layoutData: String = "",
  val notesCsv: String,
  val elapsedSeconds: Long,
  val mistakes: Long,
  val hintsUsed: Long,
  val updatedAtMillis: Long,
  val pendingSync: Boolean = true,
)

@Entity(tableName = "local_game_records")
data class LocalGameRecordEntity(
  @PrimaryKey val localId: String,
  val variant: String = SudokuVariant.CLASSIC.name,
  val difficulty: String,
  val elapsedSeconds: Long,
  val mistakes: Long,
  val hintsUsed: Long,
  val score: Long,
  val won: Boolean,
  val createdAtMillis: Long,
  val pendingSync: Boolean = true,
)

fun notesListToCsv(notes: List<Long>): String = notes.joinToString(",")

fun notesArrayToCsv(notes: IntArray): String = notes.joinToString(",") { it.toString() }

fun notesCsvToList(csv: String, expectedSize: Int = 81): List<Long> {
  if (csv.isBlank()) return List(expectedSize) { 0L }
  val parsed = csv.split(",").map { it.toLongOrNull() ?: 0L }
  return List(expectedSize) { idx -> parsed.getOrElse(idx) { 0L } }
}

fun LocalActiveGameEntity.toActiveGame(): ActiveGame {
  val parsedVariant = SudokuVariant.fromRaw(variant)
  return ActiveGame(
    id = difficultyId,
    userId = "",
    variant = parsedVariant.name,
    difficulty = difficulty,
    puzzle = puzzle,
    solution = solution,
    board = board,
    layoutData = layoutData,
    notes = notesCsvToList(notesCsv, expectedSize = parsedVariant.totalCells),
    elapsedSeconds = elapsedSeconds,
    mistakes = mistakes,
    hintsUsed = hintsUsed,
    status = "IN_PROGRESS",
    createdAt = Timestamp(updatedAtMillis / 1000L, 0),
    updatedAt = Timestamp(updatedAtMillis / 1000L, 0),
  )
}

@Entity(tableName = "local_story_progress")
data class LocalStoryProgressEntity(
  @PrimaryKey val id: String = "campaign",
  val highestUnlockedStage: Int = 1,
  val totalXp: Long = 0L,
  val currentStreak: Int = 0,
  val stageStarsCsv: String = "",
  val stageBestScoresCsv: String = "",
  val stageBestTimesCsv: String = "",
  val updatedAtMillis: Long = 0L,
  val pendingSync: Boolean = true,
)

fun LocalStoryProgressEntity.toDomain(): com.example.domain.StoryProgress {
  val total = com.example.domain.StoryCampaign.TOTAL_STAGES
  val stars = stageStarsCsv.split(",").mapNotNull { it.toIntOrNull() }
  val scores = stageBestScoresCsv.split(",").mapNotNull { it.toLongOrNull() }
  val times = stageBestTimesCsv.split(",").mapNotNull { it.toLongOrNull() }
  return com.example.domain.StoryProgress(
    highestUnlockedStage = highestUnlockedStage.coerceIn(1, total),
    totalXp = totalXp.coerceIn(0L, 1_000_000L),
    currentStreak = currentStreak.coerceIn(0, 100),
    stageStars = List(total) { idx -> stars.getOrElse(idx) { 0 }.coerceIn(0, 3) },
    stageBestScores = List(total) { idx -> scores.getOrElse(idx) { 0L }.coerceIn(0L, 1_000_000L) },
    stageBestTimes = List(total) { idx -> times.getOrElse(idx) { 0L }.coerceIn(0L, 864000L) },
  )
}

fun com.example.domain.StoryProgress.toLocalEntity(
  pendingSync: Boolean,
  updatedAtMillis: Long = System.currentTimeMillis(),
): LocalStoryProgressEntity = LocalStoryProgressEntity(
  id = "campaign",
  highestUnlockedStage = highestUnlockedStage,
  totalXp = totalXp,
  currentStreak = currentStreak,
  stageStarsCsv = stageStars.joinToString(","),
  stageBestScoresCsv = stageBestScores.joinToString(","),
  stageBestTimesCsv = stageBestTimes.joinToString(","),
  updatedAtMillis = updatedAtMillis,
  pendingSync = pendingSync,
)

fun LocalGameRecordEntity.toGameRecord(): GameRecord = GameRecord(
  id = localId,
  userId = "",
  variant = SudokuVariant.fromRaw(variant).name,
  difficulty = difficulty,
  elapsedSeconds = elapsedSeconds,
  mistakes = mistakes,
  hintsUsed = hintsUsed,
  score = score,
  won = won,
  createdAt = Timestamp(createdAtMillis / 1000L, 0),
  updatedAt = Timestamp(createdAtMillis / 1000L, 0),
)
