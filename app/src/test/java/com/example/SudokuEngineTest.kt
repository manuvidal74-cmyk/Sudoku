package com.example

import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import com.example.domain.SudokuVariant
import com.example.domain.SudokuVariantsEngine
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuEngineTest {

  @Test
  fun generatePuzzle_classicAllDifficultiesHaveUniqueSolutions() {
    val rng = Random(42)
    for (difficulty in SudokuDifficulty.entries) {
      val generated = SudokuEngine.generatePuzzle(difficulty, SudokuVariant.CLASSIC, rng)
      assertEquals(81, generated.puzzle.length)
      assertEquals(81, generated.solution.length)

      val puzzleGrid = SudokuEngine.stringToGrid(generated.puzzle, 81)
      val solutionGrid = SudokuEngine.stringToGrid(generated.solution, 81)

      assertTrue(SudokuEngine.computeConflicts(puzzleGrid).isEmpty())
      assertTrue(SudokuEngine.computeConflicts(solutionGrid).isEmpty())
      assertTrue(solutionGrid.all { it in 1..9 })

      for (i in 0 until 81) {
        if (puzzleGrid[i] != 0) assertEquals(solutionGrid[i], puzzleGrid[i])
      }
      assertEquals(1, SudokuEngine.countSolutions(puzzleGrid, limit = 2))
    }
  }

  @Test
  fun generatePuzzle_killerCagesPartition81CellsAndMatchSolutionSum() {
    val rng = Random(99)
    for (difficulty in SudokuDifficulty.entries) {
      val generated = SudokuEngine.generatePuzzle(difficulty, SudokuVariant.KILLER, rng)
      assertEquals(SudokuVariant.KILLER, generated.variant)
      assertEquals(81, generated.puzzle.length)
      assertEquals(81, generated.solution.length)

      val cages = SudokuVariantsEngine.decodeKillerCages(generated.layoutData)
      val covered = cages.flatMap { it.cells }
      assertEquals(81, covered.size)
      assertEquals((0 until 81).toSet(), covered.toSet())

      val puzzleGrid = SudokuEngine.stringToGrid(generated.puzzle, 81)
      val solutionGrid = SudokuEngine.stringToGrid(generated.solution, 81)
      assertTrue(SudokuEngine.computeConflicts(solutionGrid, SudokuVariant.KILLER, cages = cages).isEmpty())

      for (cage in cages) {
        assertTrue(SudokuVariantsEngine.isSetConnected(cage.cells.toSet()))
        assertEquals(cage.targetSum, cage.cells.sumOf { solutionGrid[it] })
        assertEquals(cage.cells.size, cage.cells.map { solutionGrid[it] }.distinct().size)
      }

      assertEquals(1, SudokuVariantsEngine.countKillerSolutions(puzzleGrid, cages, limit = 2))
    }
  }

  @Test
  fun generatePuzzle_irregularRegionsConnectedAndUnique() {
    val rng = Random(123)
    for (difficulty in SudokuDifficulty.entries) {
      val generated = SudokuEngine.generatePuzzle(difficulty, SudokuVariant.IRREGULAR, rng)
      assertEquals(81, generated.layoutData.length)
      val regions = SudokuVariantsEngine.decodeIrregularRegions(generated.layoutData)
      for (reg in 0..8) {
        val cells = (0 until 81).filter { regions[it] == reg }.toSet()
        assertEquals(9, cells.size)
        assertTrue(SudokuVariantsEngine.isSetConnected(cells))
      }

      val puzzleGrid = SudokuEngine.stringToGrid(generated.puzzle, 81)
      val solutionGrid = SudokuEngine.stringToGrid(generated.solution, 81)
      assertTrue(SudokuEngine.computeConflicts(solutionGrid, SudokuVariant.IRREGULAR, regions = regions).isEmpty())
      assertEquals(1, SudokuVariantsEngine.countIrregularSolutions(puzzleGrid, regions, limit = 2))
    }
  }

  @Test
  fun generatePuzzle_samuraiHas369ValidActiveCellsAndUniqueSolution() {
    val rng = Random(77)
    val generated = SudokuEngine.generatePuzzle(SudokuDifficulty.MEDIUM, SudokuVariant.SAMURAI, rng)
    assertEquals(441, generated.puzzle.length)
    assertEquals(441, generated.solution.length)

    val puzzleGrid = SudokuEngine.stringToGrid(generated.puzzle, 441)
    val solutionGrid = SudokuEngine.stringToGrid(generated.solution, 441)
    val activeCount = (0 until 441).count { SudokuVariantsEngine.isSamuraiActiveIndex(it) }
    assertEquals(369, activeCount)

    for (i in 0 until 441) {
      if (SudokuVariantsEngine.isSamuraiActiveIndex(i)) {
        assertTrue(solutionGrid[i] in 1..9)
        if (puzzleGrid[i] > 0) assertEquals(solutionGrid[i], puzzleGrid[i])
      } else {
        assertEquals(-1, solutionGrid[i])
      }
    }

    assertTrue(SudokuEngine.computeConflicts(solutionGrid, SudokuVariant.SAMURAI).isEmpty())
    assertEquals(1, SudokuVariantsEngine.countSamuraiSolutions(puzzleGrid, limit = 2))
  }

  @Test
  fun computeConflicts_detectsRowColumnBoxAndKillerSumViolations() {
    val grid = IntArray(81)
    grid[0] = 5
    grid[1] = 5
    grid[9] = 5
    val conflicts = SudokuEngine.computeConflicts(grid)
    assertTrue(conflicts.containsAll(listOf(0, 1, 9)))

    val killerBoard = IntArray(81)
    killerBoard[0] = 4
    killerBoard[1] = 6
    val cages = listOf(com.example.domain.KillerCage(0, targetSum = 9, cells = listOf(0, 1)))
    val killerConflicts = SudokuEngine.computeConflicts(killerBoard, SudokuVariant.KILLER, cages = cages)
    assertTrue(killerConflicts.containsAll(listOf(0, 1)))
  }

  @Test
  fun formatDuration_formatsMinutesAndSeconds() {
    assertEquals("00:00", SudokuEngine.formatDuration(0))
    assertEquals("02:05", SudokuEngine.formatDuration(125))
  }
}
