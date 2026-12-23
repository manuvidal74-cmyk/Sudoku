package com.example.data

import androidx.annotation.Keep
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuVariant
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ActiveGame(
  @DocumentId val id: String = "",
  val userId: String = "",
  val variant: String = SudokuVariant.CLASSIC.name,
  val difficulty: String = SudokuDifficulty.EASY.name,
  val puzzle: String = "",
  val solution: String = "",
  val board: String = "",
  val layoutData: String = "",
  val notes: List<Long> = List(81) { 0L },
  val elapsedSeconds: Long = 0L,
  val mistakes: Long = 0L,
  val hintsUsed: Long = 0L,
  val status: String = "IN_PROGRESS",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val variant: String = SudokuVariant.CLASSIC.name,
  val difficulty: String = SudokuDifficulty.EASY.name,
  val elapsedSeconds: Long = 0L,
  val mistakes: Long = 0L,
  val hintsUsed: Long = 0L,
  val score: Long = 0L,
  val won: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoryProgressDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val highestUnlockedStage: Long = 1L,
  val totalXp: Long = 0L,
  val currentStreak: Long = 0L,
  val stageStars: List<Long> = List(com.example.domain.StoryCampaign.TOTAL_STAGES) { 0L },
  val stageBestScores: List<Long> = List(com.example.domain.StoryCampaign.TOTAL_STAGES) { 0L },
  val stageBestTimes: List<Long> = List(com.example.domain.StoryCampaign.TOTAL_STAGES) { 0L },
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun StoryProgressDoc.toDomain(): com.example.domain.StoryProgress {
  val total = com.example.domain.StoryCampaign.TOTAL_STAGES
  return com.example.domain.StoryProgress(
    highestUnlockedStage = highestUnlockedStage.toInt().coerceIn(1, total),
    totalXp = totalXp.coerceIn(0L, 1_000_000L),
    currentStreak = currentStreak.toInt().coerceIn(0, 100),
    stageStars = List(total) { idx -> stageStars.getOrElse(idx) { 0L }.toInt().coerceIn(0, 3) },
    stageBestScores = List(total) { idx -> stageBestScores.getOrElse(idx) { 0L }.coerceIn(0L, 1_000_000L) },
    stageBestTimes = List(total) { idx -> stageBestTimes.getOrElse(idx) { 0L }.coerceIn(0L, 864000L) },
  )
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}
