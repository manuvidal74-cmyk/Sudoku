package com.example.domain

import kotlin.random.Random

object SudokuVariantsEngine {
  private const val ALL_DIGITS_MASK = SudokuEngine.ALL_DIGITS_MASK

  // =========================================================================
  // KILLER SUDOKU
  // =========================================================================

  fun generateKillerPuzzle(
    difficulty: SudokuDifficulty,
    random: Random = Random.Default,
  ): GeneratedPuzzle {
    val solution = SudokuEngine.generateCompleteGrid(random)
    val maxCageSize = when (difficulty) {
      SudokuDifficulty.EASY -> 3
      SudokuDifficulty.MEDIUM -> 4
      SudokuDifficulty.HARD -> 4
      SudokuDifficulty.EXPERT -> 5
    }
    val cages = generateKillerCages(solution, maxCageSize, random)
    val targetInitialClues = when (difficulty) {
      SudokuDifficulty.EASY -> 18
      SudokuDifficulty.MEDIUM -> 8
      SudokuDifficulty.HARD -> 0
      SudokuDifficulty.EXPERT -> 0
    }

    val puzzle = IntArray(81)
    if (targetInitialClues > 0) {
      val indices = (0 until 81).shuffled(random)
      for (i in 0 until targetInitialClues) {
        val idx = indices[i]
        puzzle[idx] = solution[idx]
      }
    }

    // Ensure unique solution under Killer rules by revealing minimal disambiguating clues
    val disambiguating = ensureUniqueKillerClues(puzzle, solution, cages, random)
    val layoutData = encodeKillerCages(cages)
    return GeneratedPuzzle(
      variant = SudokuVariant.KILLER,
      puzzle = SudokuEngine.gridToString(disambiguating, 81),
      solution = SudokuEngine.gridToString(solution, 81),
      layoutData = layoutData,
    )
  }

  internal fun generateKillerCages(
    solution: IntArray,
    maxCageSize: Int,
    random: Random,
  ): List<KillerCage> {
    val cellToCage = IntArray(81) { -1 }
    val cageCellsList = ArrayList<MutableList<Int>>()
    val order = (0 until 81).shuffled(random)

    for (start in order) {
      if (cellToCage[start] != -1) continue
      val desiredSize = random.nextInt(2, maxCageSize + 1)
      val cageId = cageCellsList.size
      val cells = mutableListOf(start)
      val usedDigits = HashSet<Int>().apply { add(solution[start]) }
      cellToCage[start] = cageId

      while (cells.size < desiredSize) {
        val frontier = ArrayList<Int>()
        for (c in cells) {
          for (nb in orthogonalNeighbors9(c)) {
            if (cellToCage[nb] == -1 && !usedDigits.contains(solution[nb])) {
              frontier.add(nb)
            }
          }
        }
        if (frontier.isEmpty()) break
        val chosen = frontier[random.nextInt(frontier.size)]
        cellToCage[chosen] = cageId
        cells.add(chosen)
        usedDigits.add(solution[chosen])
      }
      cageCellsList.add(cells)
    }

    // Merge singleton cages into adjacent compatible cages when possible
    for (cageId in cageCellsList.indices) {
      val cells = cageCellsList[cageId]
      if (cells.size != 1) continue
      val singleCell = cells[0]
      val singleDigit = solution[singleCell]
      val candidateTarget = orthogonalNeighbors9(singleCell)
        .map { cellToCage[it] }
        .distinct()
        .filter { targetId ->
          targetId != cageId &&
            cageCellsList[targetId].size < 5 &&
            cageCellsList[targetId].none { solution[it] == singleDigit }
        }
        .minByOrNull { cageCellsList[it].size }
      if (candidateTarget != null) {
        cageCellsList[candidateTarget].add(singleCell)
        cellToCage[singleCell] = candidateTarget
        cells.clear()
      }
    }

    val result = ArrayList<KillerCage>()
    var nextId = 0
    for (cells in cageCellsList) {
      if (cells.isEmpty()) continue
      val sorted = cells.sorted()
      val sum = sorted.sumOf { solution[it] }
      result.add(KillerCage(id = nextId++, targetSum = sum, cells = sorted))
    }
    return result
  }

  private fun ensureUniqueKillerClues(
    initialPuzzle: IntArray,
    solution: IntArray,
    cages: List<KillerCage>,
    random: Random,
  ): IntArray {
    val puzzle = initialPuzzle.copyOf()
    val found = ArrayList<IntArray>(2)

    repeat(81) {
      found.clear()
      val completed = solveKillerLimited(puzzle, cages, limit = 2, outSolutions = found)
      if (completed && found.size == 1) return puzzle
      if (completed && found.size >= 2) {
        val s0 = found[0]
        val s1 = found[1]
        val diffIndices = (0 until 81).filter { puzzle[it] == 0 && s0[it] != s1[it] }
        if (diffIndices.isEmpty()) return puzzle
        val pick = diffIndices[random.nextInt(diffIndices.size)]
        puzzle[pick] = solution[pick]
      } else {
        val emptyIndices = (0 until 81).filter { puzzle[it] == 0 }
        if (emptyIndices.isEmpty()) return puzzle
        val pick = emptyIndices[random.nextInt(emptyIndices.size)]
        puzzle[pick] = solution[pick]
      }
    }
    return puzzle
  }

  fun countKillerSolutions(
    board: IntArray,
    cages: List<KillerCage>,
    limit: Int = 2,
  ): Int {
    val out = ArrayList<IntArray>(limit)
    solveKillerLimited(board, cages, limit, out)
    return out.size
  }

  private fun solveKillerLimited(
    board: IntArray,
    cages: List<KillerCage>,
    limit: Int,
    outSolutions: MutableList<IntArray>,
  ): Boolean {
    val grid = board.copyOf()
    val rowMask = IntArray(9)
    val colMask = IntArray(9)
    val boxMask = IntArray(9)
    val cageCount = cages.size
    val cellToCage = IntArray(81) { -1 }
    val cageMask = IntArray(cageCount)
    val cageRemSum = IntArray(cageCount)
    val cageRemCells = IntArray(cageCount)

    for (gIdx in cages.indices) {
      val cage = cages[gIdx]
      cageRemSum[gIdx] = cage.targetSum
      cageRemCells[gIdx] = cage.cells.size
      for (c in cage.cells) {
        cellToCage[c] = gIdx
      }
    }

    for (i in 0 until 81) {
      val d = grid[i]
      if (d == 0) continue
      val bit = 1 shl (d - 1)
      val r = i / 9
      val c = i % 9
      val b = (r / 3) * 3 + (c / 3)
      val g = cellToCage[i]
      if ((rowMask[r] and bit) != 0 || (colMask[c] and bit) != 0 || (boxMask[b] and bit) != 0) return true
      if (g >= 0 && (cageMask[g] and bit) != 0) return true
      rowMask[r] = rowMask[r] or bit
      colMask[c] = colMask[c] or bit
      boxMask[b] = boxMask[b] or bit
      if (g >= 0) {
        cageMask[g] = cageMask[g] or bit
        cageRemSum[g] -= d
        cageRemCells[g] -= 1
        if (cageRemSum[g] < 0 || (cageRemCells[g] == 0 && cageRemSum[g] != 0)) return true
      }
    }

    var steps = 0
    var aborted = false
    fun dfs() {
      if (outSolutions.size >= limit) return
      if (steps > 250_000) {
        aborted = true
        return
      }
      steps++

      var bestIdx = -1
      var bestAvail = 0
      var bestCnt = 10

      for (i in 0 until 81) {
        if (grid[i] != 0) continue
        val r = i / 9
        val c = i % 9
        val b = (r / 3) * 3 + (c / 3)
        val g = cellToCage[i]
        var avail = ALL_DIGITS_MASK and (rowMask[r] or colMask[c] or boxMask[b]).inv()
        if (g >= 0) {
          avail = avail and cageMask[g].inv()
          val remCellsAfter = cageRemCells[g] - 1
          val remSum = cageRemSum[g]
          if (remCellsAfter == 0) {
            if (remSum !in 1..9) return
            avail = avail and (1 shl (remSum - 1))
          } else {
            val minTail = remCellsAfter * (remCellsAfter + 1) / 2
            val maxTail = remCellsAfter * (19 - remCellsAfter) / 2
            var filtered = 0
            var bits = avail
            while (bits != 0) {
              val lsb = bits and -bits
              val d = Integer.numberOfTrailingZeros(lsb) + 1
              val left = remSum - d
              if (left in minTail..maxTail) {
                filtered = filtered or lsb
              }
              bits = bits xor lsb
            }
            avail = filtered
          }
        }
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
        outSolutions.add(grid.copyOf())
        return
      }

      val r = bestIdx / 9
      val c = bestIdx % 9
      val b = (r / 3) * 3 + (c / 3)
      val g = cellToCage[bestIdx]
      var bits = bestAvail
      while (bits != 0 && outSolutions.size < limit) {
        val lsb = bits and -bits
        val d = Integer.numberOfTrailingZeros(lsb) + 1
        grid[bestIdx] = d
        rowMask[r] = rowMask[r] or lsb
        colMask[c] = colMask[c] or lsb
        boxMask[b] = boxMask[b] or lsb
        if (g >= 0) {
          cageMask[g] = cageMask[g] or lsb
          cageRemSum[g] -= d
          cageRemCells[g] -= 1
        }
        dfs()
        grid[bestIdx] = 0
        rowMask[r] = rowMask[r] xor lsb
        colMask[c] = colMask[c] xor lsb
        boxMask[b] = boxMask[b] xor lsb
        if (g >= 0) {
          cageMask[g] = cageMask[g] xor lsb
          cageRemSum[g] += d
          cageRemCells[g] += 1
        }
        bits = bits xor lsb
      }
    }

    dfs()
    return !aborted
  }

  fun computeKillerConflicts(board: IntArray, cages: List<KillerCage>): Set<Int> {
    val conflicts = HashSet<Int>(SudokuEngine.computeClassicConflicts(board))
    for (cage in cages) {
      val seenDigits = HashMap<Int, MutableList<Int>>()
      var sum = 0
      var emptyCount = 0
      val filledCells = ArrayList<Int>(cage.cells.size)
      for (idx in cage.cells) {
        val v = board[idx]
        if (v == 0) {
          emptyCount++
        } else {
          sum += v
          filledCells.add(idx)
          seenDigits.getOrPut(v) { mutableListOf() }.add(idx)
        }
      }
      for ((_, dupCells) in seenDigits) {
        if (dupCells.size > 1) conflicts.addAll(dupCells)
      }
      val invalidSum = when {
        emptyCount == 0 -> sum != cage.targetSum
        filledCells.isNotEmpty() -> {
          val minPossible = sum + emptyCount * (emptyCount + 1) / 2
          val maxPossible = sum + emptyCount * (19 - emptyCount) / 2
          cage.targetSum < minPossible || cage.targetSum > maxPossible
        }
        else -> false
      }
      if (invalidSum) {
        conflicts.addAll(filledCells)
      }
    }
    return conflicts
  }

  fun encodeKillerCages(cages: List<KillerCage>): String =
    cages.joinToString("|") { cage -> "${cage.targetSum}:${cage.cells.joinToString(",")}" }

  fun decodeKillerCages(raw: String): List<KillerCage> {
    if (raw.isBlank()) return emptyList()
    return raw.split("|").mapIndexedNotNull { idx, entry ->
      val parts = entry.split(":")
      if (parts.size != 2) return@mapIndexedNotNull null
      val sum = parts[0].toIntOrNull() ?: return@mapIndexedNotNull null
      val cells = parts[1].split(",").mapNotNull { it.toIntOrNull() }.filter { it in 0..80 }
      if (cells.isEmpty()) return@mapIndexedNotNull null
      KillerCage(id = idx, targetSum = sum, cells = cells)
    }
  }

  // =========================================================================
  // IRREGULAR SUDOKU (JIGSAW)
  // =========================================================================

  private val BASE_IRREGULAR_LAYOUT = intArrayOf(
    0, 0, 0, 1, 1, 1, 2, 2, 2,
    0, 0, 0, 1, 1, 2, 2, 2, 5,
    0, 0, 1, 1, 1, 2, 2, 5, 5,
    0, 3, 1, 4, 4, 2, 5, 5, 5,
    3, 3, 3, 4, 4, 4, 5, 5, 8,
    3, 3, 3, 4, 4, 7, 5, 8, 8,
    3, 3, 6, 4, 4, 7, 7, 8, 8,
    6, 6, 6, 6, 7, 7, 7, 8, 8,
    6, 6, 6, 6, 7, 7, 7, 8, 8,
  )

  private val BASE_IRREGULAR_SOLUTION = intArrayOf(
    1, 2, 3, 4, 5, 6, 7, 8, 9,
    6, 7, 8, 3, 9, 1, 4, 5, 2,
    5, 9, 1, 7, 8, 2, 6, 3, 4,
    4, 5, 2, 9, 1, 3, 8, 6, 7,
    8, 4, 9, 6, 2, 7, 5, 1, 3,
    2, 1, 6, 5, 3, 4, 9, 7, 8,
    7, 3, 5, 8, 4, 9, 1, 2, 6,
    3, 6, 4, 1, 7, 8, 2, 9, 5,
    9, 8, 7, 2, 6, 5, 3, 4, 1,
  )

  fun defaultIrregularRegions(): IntArray = BASE_IRREGULAR_LAYOUT.copyOf()

  fun generateIrregularPuzzle(
    difficulty: SudokuDifficulty,
    random: Random = Random.Default,
  ): GeneratedPuzzle {
    var chosenRegions: IntArray? = null
    var chosenSolution: IntArray? = null

    for (attempt in 0 until 5) {
      val candidateRegions = generateRandomIrregularRegions(random)
      val candidateSolution = solveRandomIrregular(candidateRegions, random, maxSteps = 25_000)
      if (candidateSolution != null) {
        chosenRegions = candidateRegions
        chosenSolution = candidateSolution
        break
      }
    }

    val regions: IntArray
    val solution: IntArray
    if (chosenRegions != null && chosenSolution != null) {
      regions = chosenRegions!!
      solution = chosenSolution!!
    } else {
      val (fallbackRegions, fallbackSolution) = transformBaseIrregularPair(random)
      regions = fallbackRegions
      solution = fallbackSolution
    }

    val targetClues = when (difficulty) {
      SudokuDifficulty.EASY -> 39
      SudokuDifficulty.MEDIUM -> 32
      SudokuDifficulty.HARD -> 26
      SudokuDifficulty.EXPERT -> 21
    }

    var bestPuzzle = solution.copyOf()
    var bestClues = 81
    repeat(2) {
      val candidate = digHolesIrregular(solution, regions, targetClues, random)
      val clues = candidate.count { it != 0 }
      if (clues < bestClues) {
        bestClues = clues
        bestPuzzle = candidate
      }
    }

    return GeneratedPuzzle(
      variant = SudokuVariant.IRREGULAR,
      puzzle = SudokuEngine.gridToString(bestPuzzle, 81),
      solution = SudokuEngine.gridToString(solution, 81),
      layoutData = encodeIrregularRegions(regions),
    )
  }

  private fun transformBaseIrregularPair(random: Random): Pair<IntArray, IntArray> {
    val regions = IntArray(81)
    val solution = IntArray(81)
    val rot = random.nextInt(4)
    val flip = random.nextBoolean()
    val digits = (1..9).shuffled(random)
    for (r in 0 until 9) {
      for (c in 0 until 9) {
        val fc = if (flip) 8 - c else c
        val (nr, nc) = when (rot) {
          0 -> r to fc
          1 -> fc to (8 - r)
          2 -> (8 - r) to (8 - fc)
          else -> (8 - fc) to r
        }
        val srcIdx = r * 9 + c
        val dstIdx = nr * 9 + nc
        regions[dstIdx] = BASE_IRREGULAR_LAYOUT[srcIdx]
        solution[dstIdx] = digits[BASE_IRREGULAR_SOLUTION[srcIdx] - 1]
      }
    }
    return regions to solution
  }

  internal fun generateRandomIrregularRegions(random: Random): IntArray {
    // Apply random dihedral symmetry to base layout, then perform connectivity-preserving border swaps
    val regions = IntArray(81)
    val rot = random.nextInt(4)
    val flip = random.nextBoolean()
    for (r in 0 until 9) {
      for (c in 0 until 9) {
        val fc = if (flip) 8 - c else c
        val (nr, nc) = when (rot) {
          0 -> r to fc
          1 -> fc to (8 - r)
          2 -> (8 - r) to (8 - fc)
          else -> (8 - fc) to r
        }
        regions[nr * 9 + nc] = BASE_IRREGULAR_LAYOUT[r * 9 + c]
      }
    }

    val cellsByRegion = Array(9) { HashSet<Int>() }
    for (i in 0 until 81) {
      cellsByRegion[regions[i]].add(i)
    }

    repeat(160) {
      val a = random.nextInt(81)
      val neighbors = orthogonalNeighbors9(a)
      val b = neighbors[random.nextInt(neighbors.size)]
      val regA = regions[a]
      val regB = regions[b]
      if (regA == regB) return@repeat

      // Swap temporarily and verify both 9-cell regions stay orthogonally connected
      cellsByRegion[regA].remove(a)
      cellsByRegion[regA].add(b)
      cellsByRegion[regB].remove(b)
      cellsByRegion[regB].add(a)

      if (isSetConnected(cellsByRegion[regA]) && isSetConnected(cellsByRegion[regB])) {
        regions[a] = regB
        regions[b] = regA
      } else {
        cellsByRegion[regA].remove(b)
        cellsByRegion[regA].add(a)
        cellsByRegion[regB].remove(a)
        cellsByRegion[regB].add(b)
      }
    }
    return regions
  }

  internal fun isSetConnected(cells: Set<Int>): Boolean {
    if (cells.isEmpty()) return false
    val start = cells.first()
    val visited = HashSet<Int>(cells.size)
    val queue = ArrayDeque<Int>(cells.size)
    visited.add(start)
    queue.addLast(start)
    while (queue.isNotEmpty()) {
      val cur = queue.removeFirst()
      for (nb in orthogonalNeighbors9(cur)) {
        if (cells.contains(nb) && visited.add(nb)) {
          queue.addLast(nb)
        }
      }
    }
    return visited.size == cells.size
  }

  private fun solveRandomIrregular(
    regions: IntArray,
    random: Random,
    maxSteps: Int = 25_000,
  ): IntArray? {
    val grid = IntArray(81)
    val rowMask = IntArray(9)
    val colMask = IntArray(9)
    val regMask = IntArray(9)
    var steps = 0

    fun dfs(): Boolean {
      if (steps > maxSteps) return false
      steps++
      var bestIdx = -1
      var bestAvail = 0
      var bestCnt = 10
      for (i in 0 until 81) {
        if (grid[i] != 0) continue
        val r = i / 9
        val c = i % 9
        val g = regions[i]
        val avail = ALL_DIGITS_MASK and (rowMask[r] or colMask[c] or regMask[g]).inv()
        val cnt = Integer.bitCount(avail)
        if (cnt == 0) return false
        if (cnt < bestCnt) {
          bestCnt = cnt
          bestIdx = i
          bestAvail = avail
          if (cnt == 1) break
        }
      }
      if (bestIdx == -1) return true

      val r = bestIdx / 9
      val c = bestIdx % 9
      val g = regions[bestIdx]
      val digits = ArrayList<Int>(bestCountDigits(bestAvail))
      for (d in 1..9) {
        if ((bestAvail and (1 shl (d - 1))) != 0) digits.add(d)
      }
      if (digits.size > 1) digits.shuffle(random)

      for (d in digits) {
        val bit = 1 shl (d - 1)
        grid[bestIdx] = d
        rowMask[r] = rowMask[r] or bit
        colMask[c] = colMask[c] or bit
        regMask[g] = regMask[g] or bit
        if (dfs()) return true
        grid[bestIdx] = 0
        rowMask[r] = rowMask[r] xor bit
        colMask[c] = colMask[c] xor bit
        regMask[g] = regMask[g] xor bit
      }
      return false
    }

    return if (dfs()) grid else null
  }

  private fun digHolesIrregular(
    solution: IntArray,
    regions: IntArray,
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
      if (countIrregularSolutions(puzzle, regions, limit = 2) == 1) {
        remainingClues--
      } else {
        puzzle[idx] = saved
      }
    }
    return puzzle
  }

  fun countIrregularSolutions(
    board: IntArray,
    regions: IntArray,
    limit: Int = 2,
  ): Int {
    val grid = board.copyOf()
    val rowMask = IntArray(9)
    val colMask = IntArray(9)
    val regMask = IntArray(9)

    for (i in 0 until 81) {
      val d = grid[i]
      if (d == 0) continue
      val bit = 1 shl (d - 1)
      val r = i / 9
      val c = i % 9
      val g = regions[i]
      if ((rowMask[r] and bit) != 0 || (colMask[c] and bit) != 0 || (regMask[g] and bit) != 0) {
        return 0
      }
      rowMask[r] = rowMask[r] or bit
      colMask[c] = colMask[c] or bit
      regMask[g] = regMask[g] or bit
    }

    var count = 0
    var steps = 0
    fun dfs() {
      if (count >= limit || steps > 80_000) return
      steps++
      var bestIdx = -1
      var bestAvail = 0
      var bestCnt = 10
      for (i in 0 until 81) {
        if (grid[i] != 0) continue
        val r = i / 9
        val c = i % 9
        val g = regions[i]
        val avail = ALL_DIGITS_MASK and (rowMask[r] or colMask[c] or regMask[g]).inv()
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
      val g = regions[bestIdx]
      var bits = bestAvail
      while (bits != 0 && count < limit) {
        val lsb = bits and -bits
        val d = Integer.numberOfTrailingZeros(lsb) + 1
        grid[bestIdx] = d
        rowMask[r] = rowMask[r] or lsb
        colMask[c] = colMask[c] or lsb
        regMask[g] = regMask[g] or lsb
        dfs()
        grid[bestIdx] = 0
        rowMask[r] = rowMask[r] xor lsb
        colMask[c] = colMask[c] xor lsb
        regMask[g] = regMask[g] xor lsb
        bits = bits xor lsb
      }
    }

    dfs()
    return if (steps > 80_000 && count < limit) limit else count
  }

  fun computeIrregularConflicts(board: IntArray, regions: IntArray): Set<Int> {
    val conflicts = HashSet<Int>()
    for (r in 0 until 9) {
      for (c1 in 0 until 9) {
        val idx1 = r * 9 + c1
        val v = board[idx1]
        if (v == 0) continue
        for (c2 in c1 + 1 until 9) {
          val idx2 = r * 9 + c2
          if (board[idx2] == v) {
            conflicts.add(idx1)
            conflicts.add(idx2)
          }
        }
      }
    }
    for (c in 0 until 9) {
      for (r1 in 0 until 9) {
        val idx1 = r1 * 9 + c
        val v = board[idx1]
        if (v == 0) continue
        for (r2 in r1 + 1 until 9) {
          val idx2 = r2 * 9 + c
          if (board[idx2] == v) {
            conflicts.add(idx1)
            conflicts.add(idx2)
          }
        }
      }
    }
    val regionCells = Array(9) { ArrayList<Int>(9) }
    for (i in 0 until 81) {
      val reg = regions[i].coerceIn(0, 8)
      regionCells[reg].add(i)
    }
    for (cells in regionCells) {
      for (i in cells.indices) {
        val idx1 = cells[i]
        val v = board[idx1]
        if (v == 0) continue
        for (j in i + 1 until cells.size) {
          val idx2 = cells[j]
          if (board[idx2] == v) {
            conflicts.add(idx1)
            conflicts.add(idx2)
          }
        }
      }
    }
    return conflicts
  }

  fun encodeIrregularRegions(regions: IntArray): String =
    regions.joinToString("") { it.coerceIn(0, 8).toString() }

  fun decodeIrregularRegions(raw: String): IntArray {
    if (raw.length != 81) return defaultIrregularRegions()
    return IntArray(81) { idx ->
      val ch = raw[idx]
      if (ch in '0'..'8') ch - '0' else BASE_IRREGULAR_LAYOUT[idx]
    }
  }

  // =========================================================================
  // SAMURAI SUDOKU (21x21 = 441 cells, 369 active)
  // =========================================================================

  private val SAMURAI_ACTIVE_FLAGS = BooleanArray(441) { idx ->
    val r = idx / 21
    val c = idx % 21
    SamuraiSubgrid.entries.any { it.containsGlobal(r, c) }
  }

  private val SAMURAI_MEMBERSHIP: Array<IntArray> = Array(441) { idx ->
    val r = idx / 21
    val c = idx % 21
    SamuraiSubgrid.entries.filter { it.containsGlobal(r, c) }.map { it.id }.toIntArray()
  }

  private val SAMURAI_ACTIVE_INDICES: IntArray =
    (0 until 441).filter { SAMURAI_ACTIVE_FLAGS[it] }.toIntArray()

  fun isSamuraiActiveIndex(index: Int): Boolean =
    index in 0 until 441 && SAMURAI_ACTIVE_FLAGS[index]

  fun samuraiSubgridsForIndex(index: Int): IntArray =
    if (index in 0 until 441) SAMURAI_MEMBERSHIP[index] else IntArray(0)

  fun generateSamuraiPuzzle(
    difficulty: SudokuDifficulty,
    random: Random = Random.Default,
  ): GeneratedPuzzle {
    val solution = generateSamuraiSolution(random)
    val targetClues = when (difficulty) {
      SudokuDifficulty.EASY -> 200
      SudokuDifficulty.MEDIUM -> 165
      SudokuDifficulty.HARD -> 135
      SudokuDifficulty.EXPERT -> 112
    }
    val puzzle = digSamuraiHoles(solution, targetClues, random)
    return GeneratedPuzzle(
      variant = SudokuVariant.SAMURAI,
      puzzle = SudokuEngine.gridToString(puzzle, 441),
      solution = SudokuEngine.gridToString(solution, 441),
      layoutData = "",
    )
  }

  internal fun generateSamuraiSolution(random: Random): IntArray {
    repeat(10) {
      val center = SudokuEngine.generateCompleteGrid(random)
      val topLeft = solveSubgridWithCorner(center, cornerRowInCenter = 0, cornerColInCenter = 0, targetBoxRow = 6, targetBoxCol = 6, random = random)
        ?: return@repeat
      val topRight = solveSubgridWithCorner(center, cornerRowInCenter = 0, cornerColInCenter = 6, targetBoxRow = 6, targetBoxCol = 0, random = random)
        ?: return@repeat
      val bottomLeft = solveSubgridWithCorner(center, cornerRowInCenter = 6, cornerColInCenter = 0, targetBoxRow = 0, targetBoxCol = 6, random = random)
        ?: return@repeat
      val bottomRight = solveSubgridWithCorner(center, cornerRowInCenter = 6, cornerColInCenter = 6, targetBoxRow = 0, targetBoxCol = 0, random = random)
        ?: return@repeat

      val full = IntArray(441) { -1 }
      writeSubgrid(full, SamuraiSubgrid.TOP_LEFT, topLeft)
      writeSubgrid(full, SamuraiSubgrid.TOP_RIGHT, topRight)
      writeSubgrid(full, SamuraiSubgrid.CENTER, center)
      writeSubgrid(full, SamuraiSubgrid.BOTTOM_LEFT, bottomLeft)
      writeSubgrid(full, SamuraiSubgrid.BOTTOM_RIGHT, bottomRight)
      return full
    }
    error("Unable to generate Samurai solution")
  }

  private fun solveSubgridWithCorner(
    center: IntArray,
    cornerRowInCenter: Int,
    cornerColInCenter: Int,
    targetBoxRow: Int,
    targetBoxCol: Int,
    random: Random,
  ): IntArray? {
    val grid = IntArray(81)
    val rowMask = IntArray(9)
    val colMask = IntArray(9)
    val boxMask = IntArray(9)

    for (dr in 0 until 3) {
      for (dc in 0 until 3) {
        val d = center[(cornerRowInCenter + dr) * 9 + (cornerColInCenter + dc)]
        val r = targetBoxRow + dr
        val c = targetBoxCol + dc
        val b = (r / 3) * 3 + (c / 3)
        val bit = 1 shl (d - 1)
        grid[r * 9 + c] = d
        rowMask[r] = rowMask[r] or bit
        colMask[c] = colMask[c] or bit
        boxMask[b] = boxMask[b] or bit
      }
    }

    return if (SudokuEngine.solveRandom(grid, rowMask, colMask, boxMask, random)) grid else null
  }

  private fun writeSubgrid(full: IntArray, subgrid: SamuraiSubgrid, grid81: IntArray) {
    for (r in 0 until 9) {
      for (c in 0 until 9) {
        full[subgrid.toGlobalIndex(r, c)] = grid81[r * 9 + c]
      }
    }
  }

  private fun digSamuraiHoles(
    solution: IntArray,
    targetClues: Int,
    random: Random,
  ): IntArray {
    val puzzle = solution.copyOf()
    val active = SAMURAI_ACTIVE_INDICES.toList().shuffled(random)
    var remainingClues = SAMURAI_ACTIVE_INDICES.size
    var uniquenessChecks = 0

    for (idx in active) {
      if (remainingClues <= targetClues || uniquenessChecks > 310) break
      val saved = puzzle[idx]
      puzzle[idx] = 0
      uniquenessChecks++
      if (countSamuraiSolutions(puzzle, limit = 2) == 1) {
        remainingClues--
      } else {
        puzzle[idx] = saved
      }
    }
    return puzzle
  }

  fun countSamuraiSolutions(board: IntArray, limit: Int = 2): Int {
    val grid = board.copyOf()
    val rowMask = Array(5) { IntArray(9) }
    val colMask = Array(5) { IntArray(9) }
    val boxMask = Array(5) { IntArray(9) }

    for (idx in SAMURAI_ACTIVE_INDICES) {
      val d = grid[idx]
      if (d <= 0) continue
      val bit = 1 shl (d - 1)
      val gr = idx / 21
      val gc = idx % 21
      for (subId in SAMURAI_MEMBERSHIP[idx]) {
        val sub = SamuraiSubgrid.entries[subId]
        val lr = gr - sub.startRow
        val lc = gc - sub.startCol
        val lb = (lr / 3) * 3 + (lc / 3)
        if ((rowMask[subId][lr] and bit) != 0 ||
          (colMask[subId][lc] and bit) != 0 ||
          (boxMask[subId][lb] and bit) != 0
        ) {
          return 0
        }
        rowMask[subId][lr] = rowMask[subId][lr] or bit
        colMask[subId][lc] = colMask[subId][lc] or bit
        boxMask[subId][lb] = boxMask[subId][lb] or bit
      }
    }

    var count = 0
    var steps = 0

    fun dfs() {
      if (count >= limit || steps > 150_000) return
      steps++
      var bestIdx = -1
      var bestAvail = 0
      var bestCnt = 10

      for (idx in SAMURAI_ACTIVE_INDICES) {
        if (grid[idx] != 0) continue
        val gr = idx / 21
        val gc = idx % 21
        var forbidden = 0
        val subs = SAMURAI_MEMBERSHIP[idx]
        for (k in subs.indices) {
          val subId = subs[k]
          val sub = SamuraiSubgrid.entries[subId]
          val lr = gr - sub.startRow
          val lc = gc - sub.startCol
          val lb = (lr / 3) * 3 + (lc / 3)
          forbidden = forbidden or rowMask[subId][lr] or colMask[subId][lc] or boxMask[subId][lb]
        }
        val avail = ALL_DIGITS_MASK and forbidden.inv()
        val cnt = Integer.bitCount(avail)
        if (cnt == 0) return
        if (cnt < bestCnt) {
          bestCnt = cnt
          bestIdx = idx
          bestAvail = avail
          if (cnt == 1) break
        }
      }

      if (bestIdx == -1) {
        count++
        return
      }

      val gr = bestIdx / 21
      val gc = bestIdx % 21
      val subs = SAMURAI_MEMBERSHIP[bestIdx]
      var bits = bestAvail
      while (bits != 0 && count < limit) {
        val lsb = bits and -bits
        val d = Integer.numberOfTrailingZeros(lsb) + 1
        grid[bestIdx] = d
        for (k in subs.indices) {
          val subId = subs[k]
          val sub = SamuraiSubgrid.entries[subId]
          val lr = gr - sub.startRow
          val lc = gc - sub.startCol
          val lb = (lr / 3) * 3 + (lc / 3)
          rowMask[subId][lr] = rowMask[subId][lr] or lsb
          colMask[subId][lc] = colMask[subId][lc] or lsb
          boxMask[subId][lb] = boxMask[subId][lb] or lsb
        }
        dfs()
        grid[bestIdx] = 0
        for (k in subs.indices) {
          val subId = subs[k]
          val sub = SamuraiSubgrid.entries[subId]
          val lr = gr - sub.startRow
          val lc = gc - sub.startCol
          val lb = (lr / 3) * 3 + (lc / 3)
          rowMask[subId][lr] = rowMask[subId][lr] xor lsb
          colMask[subId][lc] = colMask[subId][lc] xor lsb
          boxMask[subId][lb] = boxMask[subId][lb] xor lsb
        }
        bits = bits xor lsb
      }
    }

    dfs()
    return if (steps > 150_000 && count < limit) limit else count
  }

  fun computeSamuraiConflicts(board: IntArray): Set<Int> {
    val conflicts = HashSet<Int>()
    for (sub in SamuraiSubgrid.entries) {
      val subBoard = IntArray(81)
      for (r in 0 until 9) {
        for (c in 0 until 9) {
          val gIdx = sub.toGlobalIndex(r, c)
          subBoard[r * 9 + c] = if (gIdx < board.size && board[gIdx] > 0) board[gIdx] else 0
        }
      }
      val subConflicts = SudokuEngine.computeClassicConflicts(subBoard)
      for (localIdx in subConflicts) {
        val lr = localIdx / 9
        val lc = localIdx % 9
        conflicts.add(sub.toGlobalIndex(lr, lc))
      }
    }
    return conflicts
  }

  fun extractSamuraiSubgridCounts(board: IntArray, subgrid: SamuraiSubgrid): IntArray {
    val counts = IntArray(10)
    for (r in 0 until 9) {
      for (c in 0 until 9) {
        val idx = subgrid.toGlobalIndex(r, c)
        val v = if (idx < board.size) board[idx] else 0
        if (v in 1..9) counts[v]++
      }
    }
    return counts
  }

  private fun orthogonalNeighbors9(idx: Int): List<Int> {
    val r = idx / 9
    val c = idx % 9
    val res = ArrayList<Int>(4)
    if (r > 0) res.add((r - 1) * 9 + c)
    if (r < 8) res.add((r + 1) * 9 + c)
    if (c > 0) res.add(r * 9 + (c - 1))
    if (c < 8) res.add(r * 9 + (c + 1))
    return res
  }

  private fun bestCountDigits(mask: Int): Int = Integer.bitCount(mask).coerceAtLeast(1)
}
