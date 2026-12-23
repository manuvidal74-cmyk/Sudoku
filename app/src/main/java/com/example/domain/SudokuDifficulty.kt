package com.example.domain

enum class SudokuDifficulty(
  val docId: String,
  val cluesCount: Int,
  val baseScore: Long,
  val timeBonusMultiplier: Long,
) {
  EASY(docId = "easy", cluesCount = 42, baseScore = 1000L, timeBonusMultiplier = 2L),
  MEDIUM(docId = "medium", cluesCount = 34, baseScore = 1600L, timeBonusMultiplier = 3L),
  HARD(docId = "hard", cluesCount = 28, baseScore = 2400L, timeBonusMultiplier = 4L),
  EXPERT(docId = "expert", cluesCount = 23, baseScore = 3500L, timeBonusMultiplier = 5L);

  companion object {
    fun fromRaw(raw: String): SudokuDifficulty =
      entries.firstOrNull { it.name == raw } ?: EASY
  }
}
