package com.example

import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuEngineTest {

  @Test
  fun generatePuzzle_allDifficultiesHaveUniqueSolutionsAndValidBoards() {
    val rng = Random(42)
    for (difficulty in SudokuDifficulty.entries) {
      val generated = SudokuEngine.generatePuzzle(difficulty, rng)
      assertEquals(81, generated.puzzle.length)
      assertEquals(81, generated.solution.length)

      val puzzleGrid = SudokuEngine.stringToGrid(generated.puzzle)
      val solutionGrid = SudokuEngine.stringToGrid(generated.solution)

      // No conflicts in puzzle or solution
      assertTrue(SudokuEngine.computeConflicts(puzzleGrid).isEmpty())
      assertTrue(SudokuEngine.computeConflicts(solutionGrid).isEmpty())
      assertTrue(solutionGrid.all { it in 1..9 })

      // Every clue matches solution
      for (i in 0 until 81) {
        if (puzzleGrid[i] != 0) {
          assertEquals(solutionGrid[i], puzzleGrid[i])
        }
      }

      // Unique solution verified
      assertEquals(1, SudokuEngine.countSolutions(puzzleGrid, limit = 2))
    }
  }

  @Test
  fun computeConflicts_detectsRowColumnAndBoxDuplicates() {
    val grid = IntArray(81)
    grid[0] = 5
    grid[1] = 5 // same row & box
    grid[9] = 5 // same col & box
    val conflicts = SudokuEngine.computeConflicts(grid)
    assertTrue(conflicts.containsAll(listOf(0, 1, 9)))
  }

  @Test
  fun formatDuration_formatsMinutesAndSeconds() {
    assertEquals("00:00", SudokuEngine.formatDuration(0))
    assertEquals("02:05", SudokuEngine.formatDuration(125))
  }
}
