package com.example

import com.example.domain.StoryCampaign
import com.example.domain.StoryProgress
import com.example.domain.StoryRank
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryCampaignTest {

  @Test
  fun storyCampaign_startsEasyAlternatesVariantsAndScalesToExpert() {
    val stages = StoryCampaign.stages
    assertEquals(StoryCampaign.TOTAL_STAGES, stages.size)

    // Starts at low difficulty with Classic Easy
    assertEquals(SudokuDifficulty.EASY, stages.first().difficulty)
    assertEquals(SudokuVariant.CLASSIC, stages.first().variant)

    // Chapter 1 covers all 4 variants in Easy
    val chapter1Variants = stages.filter { it.chapterId == 1 }.map { it.variant }.toSet()
    assertEquals(SudokuVariant.entries.toSet(), chapter1Variants)

    // Consecutive stages alternate variants frequently and scale through Medium, Hard, Expert
    assertTrue(stages.any { it.difficulty == SudokuDifficulty.MEDIUM })
    assertTrue(stages.any { it.difficulty == SudokuDifficulty.HARD })
    assertEquals(SudokuDifficulty.EXPERT, stages.last().difficulty)
    assertEquals(SudokuVariant.SAMURAI, stages.last().variant)
  }

  @Test
  fun recordStageCompletion_unlocksNextStageAwardsStarsAndRaisesRank() {
    var progress = StoryProgress()
    assertTrue(progress.isUnlocked(1))
    assertFalse(progress.isUnlocked(2))
    assertEquals(StoryRank.APPRENTICE, progress.rank)

    for (stageId in 1..4) {
      val stage = StoryCampaign.stageById(stageId)!!
      val (next, earnedXp) = StoryCampaign.recordStageCompletion(
        current = progress,
        stage = stage,
        elapsedSeconds = 95L,
        mistakes = 0L,
        hintsUsed = 0L,
        score = 1350L,
      )
      assertTrue(earnedXp > 0L)
      assertEquals(3, next.starsFor(stageId))
      assertTrue(next.isUnlocked(stageId + 1))
      progress = next
    }

    assertEquals(4, progress.completedCount)
    assertEquals(12, progress.totalStars)
    assertEquals(4, progress.currentStreak)
    assertTrue(progress.rank.level >= StoryRank.EXPLORER.level)
  }

  @Test
  fun merge_preservesHighestOfflineAndCloudProgress() {
    val cloud = StoryProgress(
      highestUnlockedStage = 3,
      totalXp = 400L,
      currentStreak = 1,
      stageStars = listOf(3, 2) + List(18) { 0 },
    )
    val offline = StoryProgress(
      highestUnlockedStage = 5,
      totalXp = 980L,
      currentStreak = 4,
      stageStars = listOf(3, 3, 2, 3) + List(16) { 0 },
    )
    val merged = StoryCampaign.merge(cloud, offline)
    assertEquals(5, merged.highestUnlockedStage)
    assertEquals(980L, merged.totalXp)
    assertEquals(3, merged.starsFor(2))
    assertEquals(3, merged.starsFor(4))
  }
}
