package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.ActiveGame
import com.example.data.GameRecord
import com.example.domain.SudokuDifficulty
import com.google.firebase.Timestamp

@Entity(tableName = "local_active_games")
data class LocalActiveGameEntity(
  @PrimaryKey val difficultyId: String,
  val difficulty: String,
  val puzzle: String,
  val solution: String,
  val board: String,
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

fun notesCsvToList(csv: String): List<Long> {
  if (csv.isBlank()) return List(81) { 0L }
  val parsed = csv.split(",").map { it.toLongOrNull() ?: 0L }
  return List(81) { idx -> parsed.getOrElse(idx) { 0L } }
}

fun LocalActiveGameEntity.toActiveGame(): ActiveGame = ActiveGame(
  id = difficultyId,
  userId = "",
  difficulty = difficulty,
  puzzle = puzzle,
  solution = solution,
  board = board,
  notes = notesCsvToList(notesCsv),
  elapsedSeconds = elapsedSeconds,
  mistakes = mistakes,
  hintsUsed = hintsUsed,
  status = "IN_PROGRESS",
  createdAt = Timestamp(updatedAtMillis / 1000L, 0),
  updatedAt = Timestamp(updatedAtMillis / 1000L, 0),
)

fun LocalGameRecordEntity.toGameRecord(): GameRecord = GameRecord(
  id = localId,
  userId = "",
  difficulty = difficulty,
  elapsedSeconds = elapsedSeconds,
  mistakes = mistakes,
  hintsUsed = hintsUsed,
  score = score,
  won = won,
  createdAt = Timestamp(createdAtMillis / 1000L, 0),
  updatedAt = Timestamp(createdAtMillis / 1000L, 0),
)

fun SudokuDifficulty.notesArrayToCsv(notes: IntArray): String =
  notes.joinToString(",") { it.toString() }
