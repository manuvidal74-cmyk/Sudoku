package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalActiveGameEntity
import com.example.data.local.LocalGameRecordEntity
import com.example.data.local.SudokuDao
import com.example.data.local.SudokuDatabase
import com.example.data.local.toDomain
import com.example.data.local.toLocalEntity
import com.example.domain.StoryProgress
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuVariant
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
  fun offlineActiveGameAndRecord_persistVariantsAndQueueForSync() = runBlocking {
    val active = LocalActiveGameEntity(
      difficultyId = SudokuVariant.KILLER.activeGameDocId(SudokuDifficulty.EASY),
      variant = SudokuVariant.KILLER.name,
      difficulty = SudokuDifficulty.EASY.name,
      puzzle = "0".repeat(81),
      solution = "1".repeat(81),
      board = "0".repeat(81),
      layoutData = "10:0,1",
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
      variant = SudokuVariant.SAMURAI.name,
      difficulty = SudokuDifficulty.MEDIUM.name,
      elapsedSeconds = 210L,
      mistakes = 0L,
      hintsUsed = 1L,
      score = 4100L,
      won = true,
      createdAtMillis = 2000L,
      pendingSync = true,
    )
    dao.upsertGameRecord(record)

    assertEquals(1, dao.getPendingActiveGames().size)
    assertEquals(1, dao.getPendingGameRecords().size)
    assertEquals(SudokuVariant.KILLER.name, dao.observeActiveGames().first().first().variant)
    assertEquals(SudokuVariant.SAMURAI.name, dao.observeGameRecords().first().first().variant)

    dao.deleteActiveGame(active.difficultyId)
    dao.deleteGameRecord("rec-local-1")

    assertTrue(dao.getPendingActiveGames().isEmpty())
    assertTrue(dao.getPendingGameRecords().isEmpty())
  }

  @Test
  fun storyProgress_persistsOfflineAndRoundTripsThroughRoom() = runBlocking {
    val initial = StoryProgress(
      highestUnlockedStage = 4,
      totalXp = 620L,
      currentStreak = 3,
      stageStars = listOf(3, 2, 3) + List(17) { 0 },
      stageBestScores = listOf(1200L, 1100L, 1400L) + List(17) { 0L },
      stageBestTimes = listOf(80L, 130L, 150L) + List(17) { 0L },
    )
    val entity = initial.toLocalEntity(pendingSync = true)
    dao.upsertStoryProgress(entity)

    val loaded = dao.getStoryProgress()
    assertTrue(loaded != null && loaded.pendingSync)
    val roundTripped = loaded!!.toDomain()
    assertEquals(4, roundTripped.highestUnlockedStage)
    assertEquals(620L, roundTripped.totalXp)
    assertEquals(3, roundTripped.starsFor(3))
    assertEquals(130L, roundTripped.bestTimeFor(2))
  }
}
