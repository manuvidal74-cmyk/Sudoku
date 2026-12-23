package com.example.domain

import kotlin.math.roundToLong
import kotlin.random.Random

data class GeneratedPuzzle(
  val variant: SudokuVariant,
  val puzzle: String,
  val solution: String,
  val layoutData: String = "",
)

object SudokuEngine {
  internal const val ALL_DIGITS_MASK = 0x1FF // bits 0..8 for digits 1..9

  fun generatePuzzle(
    difficulty: SudokuDifficulty,
    variant: SudokuVariant = SudokuVariant.CLASSIC,
    random: Random = Random.Default,
  ): GeneratedPuzzle = when (variant) {
    SudokuVariant.CLASSIC -> generateClassicPuzzle(difficulty, random)
    SudokuVariant.KILLER -> SudokuVariantsEngine.generateKillerPuzzle(difficulty, random)
    SudokuVariant.IRREGULAR -> SudokuVariantsEngine.generateIrregularPuzzle(difficulty, random)
    SudokuVariant.SAMURAI -> SudokuVariantsEngine.generateSamuraiPuzzle(difficulty, random)
  }

  private fun generateClassicPuzzle(
    difficulty: SudokuDifficulty,
    random: Random,
  ): GeneratedPuzzle {
    val solutionGrid = generateCompleteGrid(random)
    val solutionStr = gridToString(solutionGrid, 81)

    var bestPuzzle = solutionGrid.copyOf()
    var bestClues = 81

    repeat(3) {
      val candidate = digHolesUniquely(solutionGrid, difficulty.cluesCount, random)
      val clues = candidate.count { it != 0 }
      if (clues < bestClues) {
        bestClues = clues
        bestPuzzle = candidate
      }
      if (bestClues <= difficulty.cluesCount) {
        return GeneratedPuzzle(
          variant = SudokuVariant.CLASSIC,
          puzzle = gridToString(bestPuzzle, 81),
          solution = solutionStr,
        )
      }
    }

    return GeneratedPuzzle(
      variant = SudokuVariant.CLASSIC,
      puzzle = gridToString(bestPuzzle, 81),
      solution = solutionStr,
    )
  }

  internal fun generateCompleteGrid(random: Random): IntArray {
    val grid = IntArray(81)
    val rowMask = IntArray(9)
    val colMask = IntArray(9)
    val boxMask = IntArray(9)

    for (boxIdx in listOf(0, 4, 8)) {
      val startRow = (boxIdx / 3) * 3
      val startCol = (boxIdx % 3) * 3
      val digits = (1..9).shuffled(random)
      var k = 0
      for (r in startRow until startRow + 3) {
        for (c in startCol until startCol + 3) {
          val d = digits[k++]
          val bit = 1 shl (d - 1)
          grid[r * 9 + c] = d
          rowMask[r] = rowMask[r] or bit
          colMask[c] = colMask[c] or bit
          boxMask[boxIdx] = boxMask[boxIdx] or bit
        }
      }
    }

    solveRandom(grid, rowMask, colMask, boxMask, random)
    return grid
  }

  internal fun solveRandom(
    grid: IntArray,
    rowMask: IntArray,
    colMask: IntArray,
    boxMask: IntArray,
    random: Random,
  ): Boolean {
    var bestIdx = -1
    var bestCandidates = 0
    var bestCount = 10

    for (i in 0 until 81) {
      if (grid[i] != 0) continue
      val r = i / 9
      val c = i % 9
      val b = (r / 3) * 3 + (c / 3)
      val avail = ALL_DIGITS_MASK and (rowMask[r] or colMask[c] or boxMask[b]).inv()
      val cnt = Integer.bitCount(avail)
      if (cnt == 0) return false
      if (cnt < bestCount) {
        bestCount = cnt
        bestIdx = i
        bestCandidates = avail
        if (cnt == 1) break
      }
    }

    if (bestIdx == -1) return true

    val r = bestIdx / 9
    val c = bestIdx % 9
    val b = (r / 3) * 3 + (c / 3)

    val digits = ArrayList<Int>(bestCount)
    for (d in 1..9) {
      if ((bestCandidates and (1 shl (d - 1))) != 0) {
        digits.add(d)
      }
    }
    if (digits.size > 1) digits.shuffle(random)

    for (d in digits) {
      val bit = 1 shl (d - 1)
      grid[bestIdx] = d
      rowMask[r] = rowMask[r] or bit
      colMask[c] = colMask[c] or bit
      boxMask[b] = boxMask[b] or bit

      if (solveRandom(grid, rowMask, colMask, boxMask, random)) return true

      grid[bestIdx] = 0
      rowMask[r] = rowMask[r] xor bit
      colMask[c] = colMask[c] xor bit
      boxMask[b] = boxMask[b] xor bit
    }
    return false
  }

  private fun digHolesUniquely(
    solution: IntArray,
    targetClues: Int,
    random: Random,
  ): IntArray {
    val puzzle = solution.copyOf()
    val indices = (0 until 81).shuffled(random)
    var remainingClues = 81

    for (idx in indices) {
      if (remainingClues <= targetClues) break
      val saved = puzzle[idx]
      puzzle[idx] = 0
      if (countSolutions(puzzle, limit = 2) == 1) {
        remainingClues--
      } else {
        puzzle[idx] = saved
      }
    }
    return puzzle
  }

  fun countSolutions(board: IntArray, limit: Int = 2): Int {
    val grid = board.copyOf()
    val rowMask = IntArray(9)
    val colMask = IntArray(9)
    val boxMask = IntArray(9)

    for (i in 0 until 81) {
      val d = grid[i]
      if (d == 0) continue
      val bit = 1 shl (d - 1)
      val r = i / 9
      val c = i % 9
      val b = (r / 3) * 3 + (c / 3)
      if ((rowMask[r] and bit) != 0 || (colMask[c] and bit) != 0 || (boxMask[b] and bit) != 0) {
        return 0
      }
      rowMask[r] = rowMask[r] or bit
      colMask[c] = colMask[c] or bit
      boxMask[b] = boxMask[b] or bit
    }

    var count = 0
    fun dfs() {
      if (count >= limit) return
      var bestIdx = -1
      var bestAvail = 0
      var bestCnt = 10
      for (i in 0 until 81) {
        if (grid[i] != 0) continue
        val r = i / 9
        val c = i % 9
        val b = (r / 3) * 3 + (c / 3)
        val avail = ALL_DIGITS_MASK and (rowMask[r] or colMask[c] or boxMask[b]).inv()
        val cnt = Integer.bitCount(avail)
        if (cnt == 0) return
        if (cnt < bestCnt) {
          bestCnt = cnt
          bestIdx = i
          bestAvail = avail
          if (cnt == 1) break
        }
      }
      if (bestIdx == -1) {
        count++
        return
      }
      val r = bestIdx / 9
      val c = bestIdx % 9
      val b = (r / 3) * 3 + (c / 3)
      var bits = bestAvail
      while (bits != 0 && count < limit) {
        val lsb = bits and -bits
        val d = Integer.numberOfTrailingZeros(lsb) + 1
        grid[bestIdx] = d
        rowMask[r] = rowMask[r] or lsb
        colMask[c] = colMask[c] or lsb
        boxMask[b] = boxMask[b] or lsb
        dfs()
        grid[bestIdx] = 0
        rowMask[r] = rowMask[r] xor lsb
        colMask[c] = colMask[c] xor lsb
        boxMask[b] = boxMask[b] xor lsb
        bits = bits xor lsb
      }
    }

    dfs()
    return count
  }

  fun computeConflicts(
    board: IntArray,
    variant: SudokuVariant = SudokuVariant.CLASSIC,
    cages: List<KillerCage> = emptyList(),
    regions: IntArray? = null,
  ): Set<Int> = when (variant) {
    SudokuVariant.CLASSIC -> computeClassicConflicts(board)
    SudokuVariant.KILLER -> SudokuVariantsEngine.computeKillerConflicts(board, cages)
    SudokuVariant.IRREGULAR -> SudokuVariantsEngine.computeIrregularConflicts(
      board = board,
      regions = regions ?: SudokuVariantsEngine.defaultIrregularRegions(),
    )
    SudokuVariant.SAMURAI -> SudokuVariantsEngine.computeSamuraiConflicts(board)
  }

  internal fun computeClassicConflicts(board: IntArray): Set<Int> {
    val conflicts = HashSet<Int>()
    val firstSeen = IntArray(10)

    for (r in 0 until 9) {
      firstSeen.fill(-1)
      val rowOffset = r * 9
      for (c in 0 until 9) {
        val idx = rowOffset + c
        val v = board[idx]
        if (v !in 1..9) continue
        val prev = firstSeen[v]
        if (prev >= 0) {
          conflicts.add(prev)
          conflicts.add(idx)
        } else {
          firstSeen[v] = idx
        }
      }
    }

    for (c in 0 until 9) {
      firstSeen.fill(-1)
      for (r in 0 until 9) {
        val idx = r * 9 + c
        val v = board[idx]
        if (v !in 1..9) continue
        val prev = firstSeen[v]
        if (prev >= 0) {
          conflicts.add(prev)
          conflicts.add(idx)
        } else {
          firstSeen[v] = idx
        }
      }
    }

    for (box in 0 until 9) {
      firstSeen.fill(-1)
      val br = (box / 3) * 3
      val bc = (box % 3) * 3
      for (dr in 0 until 3) {
        val rowOffset = (br + dr) * 9
        for (dc in 0 until 3) {
          val idx = rowOffset + bc + dc
          val v = board[idx]
          if (v !in 1..9) continue
          val prev = firstSeen[v]
          if (prev >= 0) {
            conflicts.add(prev)
            conflicts.add(idx)
          } else {
            firstSeen[v] = idx
          }
        }
      }
    }

    return conflicts
  }

  fun computeDigitCounts(board: IntArray, variant: SudokuVariant = SudokuVariant.CLASSIC): IntArray {
    val counts = IntArray(10)
    for (i in board.indices) {
      if (variant == SudokuVariant.SAMURAI && !SudokuVariantsEngine.isSamuraiActiveIndex(i)) continue
      val v = board[i]
      if (v in 1..9) counts[v]++
    }
    return counts
  }

  fun stringToGrid(raw: String, totalCells: Int = 81): IntArray {
    val arr = IntArray(totalCells) { idx ->
      if (totalCells == 441 && !SudokuVariantsEngine.isSamuraiActiveIndex(idx)) -1 else 0
    }
    for (i in 0 until minOf(totalCells, raw.length)) {
      if (totalCells == 441 && !SudokuVariantsEngine.isSamuraiActiveIndex(i)) {
        arr[i] = -1
        continue
      }
      val ch = raw[i]
      arr[i] = if (ch in '1'..'9') ch - '0' else 0
    }
    return arr
  }

  fun gridToString(grid: IntArray, totalCells: Int = grid.size): String {
    val sb = StringBuilder(totalCells)
    for (i in 0 until totalCells) {
      if (totalCells == 441 && !SudokuVariantsEngine.isSamuraiActiveIndex(i)) {
        sb.append('.')
      } else {
        val v = if (i < grid.size) grid[i] else 0
        sb.append(if (v in 1..9) ('0' + v) else '0')
      }
    }
    return sb.toString()
  }

  fun calculateScore(
    difficulty: SudokuDifficulty,
    elapsedSeconds: Long,
    mistakes: Long,
    hintsUsed: Long,
    variant: SudokuVariant = SudokuVariant.CLASSIC,
  ): Long {
    val basePar = when (difficulty) {
      SudokuDifficulty.EASY -> 240L
      SudokuDifficulty.MEDIUM -> 420L
      SudokuDifficulty.HARD -> 660L
      SudokuDifficulty.EXPERT -> 960L
    }
    val parSeconds = (basePar * variant.parTimeMultiplier).roundToLong()
    val timeBonus = maxOf(0L, (parSeconds - elapsedSeconds) * difficulty.timeBonusMultiplier)
    val base = (difficulty.baseScore * variant.scoreMultiplier).roundToLong()
    val penalty = mistakes * 150L + hintsUsed * 200L
    return maxOf(100L, base + timeBonus - penalty)
  }

  fun formatDuration(seconds: Long): String {
    val safe = maxOf(0L, seconds)
    val mins = safe / 60L
    val secs = safe % 60L
    return "%02d:%02d".format(mins, secs)
  }
}
