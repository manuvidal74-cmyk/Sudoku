package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalActiveGameEntity
import com.example.data.local.LocalGameRecordEntity
import com.example.data.local.SudokuDao
import com.example.data.local.SudokuDatabase
import com.example.domain.SudokuDifficulty
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SudokuLocalDatabaseTest {

  private lateinit var db: SudokuDatabase
  private lateinit var dao: SudokuDao

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, SudokuDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    dao = db.sudokuDao()
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun offlineActiveGameAndRecord_persistAndQueueForSync() = runBlocking {
    val active = LocalActiveGameEntity(
      difficultyId = SudokuDifficulty.EASY.docId,
      difficulty = SudokuDifficulty.EASY.name,
      puzzle = "0".repeat(81),
      solution = "1".repeat(81),
      board = "0".repeat(81),
      notesCsv = List(81) { "0" }.joinToString(","),
      elapsedSeconds = 75L,
      mistakes = 1L,
      hintsUsed = 0L,
      updatedAtMillis = 1000L,
      pendingSync = true,
    )
    dao.upsertActiveGame(active)

    val record = LocalGameRecordEntity(
      localId = "rec-local-1",
      difficulty = SudokuDifficulty.MEDIUM.name,
      elapsedSeconds = 210L,
      mistakes = 0L,
      hintsUsed = 1L,
      score = 1950L,
      won = true,
      createdAtMillis = 2000L,
      pendingSync = true,
    )
    dao.upsertGameRecord(record)

    assertEquals(1, dao.getPendingActiveGames().size)
    assertEquals(1, dao.getPendingGameRecords().size)
    assertEquals(1, dao.observeActiveGames().first().size)
    assertEquals(1, dao.observeGameRecords().first().size)

    dao.deleteActiveGame(SudokuDifficulty.EASY.docId)
    dao.deleteGameRecord("rec-local-1")

    assertTrue(dao.getPendingActiveGames().isEmpty())
    assertTrue(dao.getPendingGameRecords().isEmpty())
  }
}
