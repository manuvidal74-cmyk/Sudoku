package com.example.data

import androidx.annotation.Keep
import com.example.domain.SudokuDifficulty
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ActiveGame(
  @DocumentId val id: String = "",
  val userId: String = "",
  val difficulty: String = SudokuDifficulty.EASY.name,
  val puzzle: String = "",
  val solution: String = "",
  val board: String = "",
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
  val difficulty: String = SudokuDifficulty.EASY.name,
  val elapsedSeconds: Long = 0L,
  val mistakes: Long = 0L,
  val hintsUsed: Long = 0L,
  val score: Long = 0L,
  val won: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}
