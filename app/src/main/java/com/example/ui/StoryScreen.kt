package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveGame
import com.example.data.UiState
import com.example.domain.StoryCampaign
import com.example.domain.StoryChapter
import com.example.domain.StoryProgress
import com.example.domain.StoryRank
import com.example.domain.StoryStage
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import com.example.domain.SudokuVariant
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSudokuBoardColors

@Composable
fun StoryScreen(
  storyProgress: StoryProgress,
  activeGamesState: UiState<List<ActiveGame>>,
  isGenerating: Boolean,
  onStartStoryStage: (Int) -> Unit,
  onResumeGame: (ActiveGame) -> Unit,
  modifier: Modifier = Modifier,
) {
  var rulesSheetVariant by remember { mutableStateOf<SudokuVariant?>(null) }

  val activeGames = (activeGamesState as? UiState.Success)?.data.orEmpty()
  val activeByStage: Map<Int, ActiveGame> = remember(activeGames) {
    activeGames.mapNotNull { game ->
      val stageId = StoryCampaign.parseStageIdFromDocId(game.id)
      if (stageId != null) stageId to game else null
    }.toMap()
  }

  val targetStageId = remember(storyProgress, activeByStage) {
    activeByStage.keys.maxOrNull() ?: storyProgress.highestUnlockedStage
  }
  val targetActiveGame = activeByStage[targetStageId]
  val defaultChapterId = remember(targetStageId) {
    StoryCampaign.stageById(targetStageId)?.chapterId ?: 1
  }
  var expandedChapterId by rememberSaveable(defaultChapterId) {
    mutableIntStateOf(defaultChapterId)
  }

  val stagesByChapter = remember {
    StoryCampaign.stages.groupBy { it.chapterId }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 640.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "story_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.story_title),
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(R.string.story_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (isGenerating) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              strokeWidth = 2.dp,
            )
          }
        }
      }

      item(key = "story_mastery_hero") {
        StoryMasteryHeroCard(
          progress = storyProgress,
          targetStageId = targetStageId,
          targetActiveGame = targetActiveGame,
          isGenerating = isGenerating,
          onStartStage = { onStartStoryStage(targetStageId) },
          onResumeGame = onResumeGame,
        )
      }

      items(StoryCampaign.chapters, key = { "chapter_${it.id}" }) { chapter ->
        val chapterStages = stagesByChapter[chapter.id].orEmpty()
        ChapterGroupCard(
          chapter = chapter,
          stages = chapterStages,
          storyProgress = storyProgress,
          activeByStage = activeByStage,
          isExpanded = expandedChapterId == chapter.id,
          isGenerating = isGenerating,
          onToggleExpand = {
            expandedChapterId = if (expandedChapterId == chapter.id) -1 else chapter.id
          },
          onStartStage = onStartStoryStage,
          onResumeGame = onResumeGame,
          onShowRules = { rulesSheetVariant = it },
        )
      }

      item(key = "story_bottom_spacer") {
        Spacer(modifier = Modifier.height(8.dp))
      }
    }
  }

  val sheetVariant = rulesSheetVariant
  if (sheetVariant != null) {
    RulesBottomSheet(
      initialVariant = sheetVariant,
      onDismiss = { rulesSheetVariant = null },
    )
  }
}

@Composable
private fun StoryMasteryHeroCard(
  progress: StoryProgress,
  targetStageId: Int,
  targetActiveGame: ActiveGame?,
  isGenerating: Boolean,
  onStartStage: () -> Unit,
  onResumeGame: (ActiveGame) -> Unit,
) {
  val rank = progress.rank
  val nextRank = StoryRank.nextRank(rank)
  val xpProgress = if (nextRank == null) {
    1f
  } else {
    val span = (nextRank.minXp - rank.minXp).coerceAtLeast(1L)
    ((progress.totalXp - rank.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
  }
  val targetStage = StoryCampaign.stageById(targetStageId) ?: StoryCampaign.stages.first()

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("story_hero_card"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(
              MaterialTheme.colorScheme.primaryContainer,
              MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
            )
          )
        )
        .padding(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(12.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Nivel ${rank.level} · ${storyRankLabel(rank)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }

          Text(
            text = "${progress.totalXp} XP",
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          LinearProgressIndicator(
            progress = { xpProgress },
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
          )
          Text(
            text = if (nextRank != null) {
              "Faltan ${(nextRank.minXp - progress.totalXp).coerceAtLeast(0L)} XP para ${storyRankLabel(nextRank)}"
            } else {
              "¡Rango máximo alcanzado!"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StoryStatPill(
            icon = Icons.Filled.EmojiEvents,
            label = "Etapas",
            value = "${progress.completedCount}/${StoryCampaign.TOTAL_STAGES}",
            modifier = Modifier.weight(1f),
          )
          StoryStatPill(
            icon = Icons.Filled.Star,
            label = "Estrellas",
            value = "${progress.totalStars}/${progress.maxStars}",
            modifier = Modifier.weight(1f),
          )
          StoryStatPill(
            icon = Icons.Filled.LocalFireDepartment,
            label = "Racha",
            value = progress.currentStreak.toString(),
            modifier = Modifier.weight(1f),
          )
        }

        Button(
          onClick = {
            if (targetActiveGame != null) onResumeGame(targetActiveGame) else onStartStage()
          },
          enabled = !isGenerating,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("story_primary_cta_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          val ctaLabel = if (targetActiveGame != null) {
            stringResource(R.string.story_resume_stage_cta, targetStageId)
          } else {
            stringResource(R.string.story_next_stage_cta, targetStageId)
          }
          Text(
            text = "$ctaLabel · ${variantLabel(targetStage.variant)}",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun StoryStatPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
    shape = RoundedCornerShape(14.dp),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(16.dp),
      )
      Column {
        Text(
          text = value,
          style = MaterialTheme.typography.labelLarge,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun ChapterGroupCard(
  chapter: StoryChapter,
  stages: List<StoryStage>,
  storyProgress: StoryProgress,
  activeByStage: Map<Int, ActiveGame>,
  isExpanded: Boolean,
  isGenerating: Boolean,
  onToggleExpand: () -> Unit,
  onStartStage: (Int) -> Unit,
  onResumeGame: (ActiveGame) -> Unit,
  onShowRules: (SudokuVariant) -> Unit,
) {
  val boardColors = LocalSudokuBoardColors.current
  val (badgeBg, badgeFg) = when (chapter.targetDifficulty) {
    SudokuDifficulty.EASY -> boardColors.easyBadgeBg to boardColors.easyBadgeFg
    SudokuDifficulty.MEDIUM -> boardColors.mediumBadgeBg to boardColors.mediumBadgeFg
    SudokuDifficulty.HARD -> boardColors.hardBadgeBg to boardColors.hardBadgeFg
    SudokuDifficulty.EXPERT -> boardColors.expertBadgeBg to boardColors.expertBadgeFg
  }
  val completedCount = remember(stages, storyProgress) {
    stages.count { storyProgress.starsFor(it.id) > 0 }
  }
  val earnedStars = remember(stages, storyProgress) {
    stages.sumOf { storyProgress.starsFor(it.id) }
  }
  val maxChapterStars = stages.size * 3
  val hasActiveTarget = remember(stages, storyProgress) {
    stages.any { it.id == storyProgress.highestUnlockedStage }
  }

  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = if (hasActiveTarget) {
      BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
    } else {
      BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    },
    elevation = CardDefaults.cardElevation(defaultElevation = if (isExpanded) 2.dp else 1.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("story_chapter_card_${chapter.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 68.dp)
          .clickable(onClick = onToggleExpand)
          .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = chapter.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = chapter.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Surface(
            color = badgeBg,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = "$completedCount/${stages.size}",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              color = badgeFg,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          Text(
            text = stringResource(R.string.story_chapter_stars_format, earnedStars, maxChapterStars),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
          )
        }

        Icon(
          imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(modifier = Modifier.fillMaxWidth()) {
          stages.forEachIndexed { index, stage ->
            if (index > 0 || isExpanded) {
              HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
            StoryStageRow(
              stage = stage,
              isUnlocked = storyProgress.isUnlocked(stage.id),
              isCurrentTarget = stage.id == storyProgress.highestUnlockedStage,
              stars = storyProgress.starsFor(stage.id),
              bestTimeSeconds = storyProgress.bestTimeFor(stage.id),
              activeGame = activeByStage[stage.id],
              isGenerating = isGenerating,
              onPlay = { onStartStage(stage.id) },
              onResume = onResumeGame,
              onShowRules = { onShowRules(stage.variant) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StoryStageRow(
  stage: StoryStage,
  isUnlocked: Boolean,
  isCurrentTarget: Boolean,
  stars: Int,
  bestTimeSeconds: Long,
  activeGame: ActiveGame?,
  isGenerating: Boolean,
  onPlay: () -> Unit,
  onResume: (ActiveGame) -> Unit,
  onShowRules: () -> Unit,
) {
  val rowBg = if (isCurrentTarget) {
    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
  } else {
    MaterialTheme.colorScheme.surface
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(rowBg)
      .padding(horizontal = 16.dp, vertical = 12.dp)
      .testTag("story_stage_card_${stage.id}"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(
            when {
              stars > 0 -> MaterialTheme.colorScheme.primary
              isUnlocked -> MaterialTheme.colorScheme.primaryContainer
              else -> MaterialTheme.colorScheme.surfaceVariant
            }
          ),
        contentAlignment = Alignment.Center,
      ) {
        when {
          !isUnlocked -> Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          stars > 0 -> Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(18.dp),
          )
          else -> Text(
            text = stage.id.toString(),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "${stage.id}. ${stage.title}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (isUnlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = variantLabel(stage.variant),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = stage.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = onShowRules,
        modifier = Modifier.testTag("story_stage_rules_${stage.id}"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.HelpOutline,
          contentDescription = stringResource(R.string.cd_rules),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        for (s in 1..3) {
          Icon(
            imageVector = if (s <= stars) Icons.Filled.Star else Icons.Filled.StarBorder,
            contentDescription = null,
            tint = if (s <= stars) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(16.dp),
          )
        }
        if (bestTimeSeconds > 0L) {
          Text(
            text = "· ${SudokuEngine.formatDuration(bestTimeSeconds)}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
          )
        }
      }

      if (isUnlocked) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (activeGame != null) {
            Button(
              onClick = { onResume(activeGame) },
              enabled = !isGenerating,
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 14.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("story_resume_stage_${stage.id}"),
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(SudokuEngine.formatDuration(activeGame.elapsedSeconds))
            }
            OutlinedButton(
              onClick = onPlay,
              enabled = !isGenerating,
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("story_restart_stage_${stage.id}"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_new_game), modifier = Modifier.size(16.dp))
            }
          } else if (stars > 0) {
            OutlinedButton(
              onClick = onPlay,
              enabled = !isGenerating,
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 14.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("story_replay_stage_${stage.id}"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.story_replay_stage))
            }
          } else {
            Button(
              onClick = onPlay,
              enabled = !isGenerating,
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 16.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("story_play_stage_${stage.id}"),
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.story_play_stage))
            }
          }
        }
      } else {
        Text(
          text = stringResource(R.string.story_locked_hint, stage.id - 1),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun storyRankLabel(rank: StoryRank): String = when (rank) {
  StoryRank.APPRENTICE -> stringResource(R.string.story_rank_apprentice)
  StoryRank.EXPLORER -> stringResource(R.string.story_rank_explorer)
  StoryRank.TACTICIAN -> stringResource(R.string.story_rank_tactician)
  StoryRank.MASTER -> stringResource(R.string.story_rank_master)
  StoryRank.GRANDMASTER -> stringResource(R.string.story_rank_grandmaster)
}
