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

enum class SudokuVariant(
  val id: String,
  val gridSide: Int,
  val totalCells: Int,
  val activeCellsCount: Int,
  val scoreMultiplier: Double,
  val parTimeMultiplier: Double,
) {
  CLASSIC(
    id = "classic",
    gridSide = 9,
    totalCells = 81,
    activeCellsCount = 81,
    scoreMultiplier = 1.0,
    parTimeMultiplier = 1.0,
  ),
  KILLER(
    id = "killer",
    gridSide = 9,
    totalCells = 81,
    activeCellsCount = 81,
    scoreMultiplier = 1.4,
    parTimeMultiplier = 1.4,
  ),
  IRREGULAR(
    id = "irregular",
    gridSide = 9,
    totalCells = 81,
    activeCellsCount = 81,
    scoreMultiplier = 1.25,
    parTimeMultiplier = 1.25,
  ),
  SAMURAI(
    id = "samurai",
    gridSide = 21,
    totalCells = 441,
    activeCellsCount = 369,
    scoreMultiplier = 2.5,
    parTimeMultiplier = 3.5,
  );

  fun activeGameDocId(difficulty: SudokuDifficulty): String = "${id}_${difficulty.docId}"

  companion object {
    fun fromRaw(raw: String?): SudokuVariant =
      entries.firstOrNull { it.name == raw || it.id == raw } ?: CLASSIC
  }
}

data class KillerCage(
  val id: Int,
  val targetSum: Int,
  val cells: List<Int>,
) {
  val anchorCell: Int get() = cells.minOrNull() ?: 0
}

enum class SamuraiSubgrid(
  val id: Int,
  val startRow: Int,
  val startCol: Int,
  val shortLabel: String,
) {
  TOP_LEFT(0, 0, 0, "Sup. Izq"),
  TOP_RIGHT(1, 0, 12, "Sup. Der"),
  CENTER(2, 6, 6, "Centro"),
  BOTTOM_LEFT(3, 12, 0, "Inf. Izq"),
  BOTTOM_RIGHT(4, 12, 12, "Inf. Der");

  fun toGlobalIndex(localRow: Int, localCol: Int): Int =
    (startRow + localRow) * 21 + (startCol + localCol)

  fun containsGlobal(globalRow: Int, globalCol: Int): Boolean =
    globalRow in startRow until (startRow + 9) && globalCol in startCol until (startCol + 9)
}
