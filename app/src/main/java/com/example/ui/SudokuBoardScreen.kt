package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.SamuraiSubgrid
import com.example.domain.StoryCampaign
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import com.example.domain.SudokuVariant
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSudokuBoardColors
import kotlinx.coroutines.flow.StateFlow

@Composable
fun SudokuBoardScreen(
  state: BoardUiState,
  elapsedSecondsFlow: StateFlow<Long>,
  onSelectCell: (Int) -> Unit,
  onSelectSamuraiSubgrid: (SamuraiSubgrid) -> Unit,
  onToggleSamuraiOverview: () -> Unit,
  onInputDigit: (Int) -> Unit,
  onErase: () -> Unit,
  onUndo: () -> Unit,
  onToggleNotes: () -> Unit,
  onHint: () -> Unit,
  onTogglePause: () -> Unit,
  onContinueAfterMistakes: () -> Unit,
  onStartNewGame: (SudokuDifficulty, SudokuVariant) -> Unit,
  onStartStoryStage: (Int) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }
  var showRulesSheet by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    BoardTopBar(
      state = state,
      elapsedSecondsFlow = elapsedSecondsFlow,
      onBack = onBack,
      onShowRules = { showRulesSheet = true },
      onTogglePause = onTogglePause,
    )

    if (state.variant == SudokuVariant.SAMURAI) {
      Spacer(modifier = Modifier.height(4.dp))
      SamuraiSubgridSelectorBar(
        state = state,
        onSelectSubgrid = onSelectSamuraiSubgrid,
        onToggleOverview = onToggleSamuraiOverview,
        modifier = Modifier.widthIn(max = 640.dp),
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    BoxWithConstraints(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      val availWidth = maxWidth
      val availHeight = maxHeight
      val isWide = availWidth >= 600.dp && availWidth > availHeight
      if (isWide) {
        val boardSize = minOf(availHeight - 12.dp, availWidth * 0.56f)
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.size(boardSize),
            contentAlignment = Alignment.Center,
          ) {
            SudokuBoardGrid(
              state = state,
              onSelectCell = onSelectCell,
              onTogglePause = onTogglePause,
            )
          }

          Column(
            modifier = Modifier.widthIn(min = 240.dp, max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            ActionToolbar(
              state = state,
              onUndo = onUndo,
              onErase = onErase,
              onToggleNotes = onToggleNotes,
              onHint = onHint,
            )
            NumberPadGrid3x3(
              state = state,
              onInputDigit = onInputDigit,
            )
          }
        }
      } else {
        Column(
          modifier = Modifier
            .widthIn(max = 500.dp)
            .fillMaxSize(),
          verticalArrangement = Arrangement.SpaceBetween,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          val maxBoardSide = minOf(availWidth, availHeight - 196.dp).coerceAtLeast(220.dp)
          Box(
            modifier = Modifier
              .size(maxBoardSide)
              .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            SudokuBoardGrid(
              state = state,
              onSelectCell = onSelectCell,
              onTogglePause = onTogglePause,
            )
          }

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            ActionToolbar(
              state = state,
              onUndo = onUndo,
              onErase = onErase,
              onToggleNotes = onToggleNotes,
              onHint = onHint,
            )
            NumberPadRow(
              state = state,
              onInputDigit = onInputDigit,
            )
          }
        }
      }
    }
  }

  if (showRulesSheet) {
    RulesBottomSheet(
      initialVariant = state.variant,
      onDismiss = { showRulesSheet = false },
    )
  }

  if (state.isCompleted) {
    val storyStageId = state.storyStageId
    val storyStage = storyStageId?.let { StoryCampaign.stageById(it) }
    val nextStageId = if (storyStageId != null && storyStageId < StoryCampaign.TOTAL_STAGES) {
      storyStageId + 1
    } else null

    AlertDialog(
      onDismissRequest = {},
      icon = {
        Icon(
          imageVector = Icons.Filled.EmojiEvents,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(36.dp),
        )
      },
      title = {
        Text(
          text = if (storyStage != null) {
            "¡Etapa ${storyStage.id} completada!"
          } else {
            stringResource(R.string.victory_title)
          },
          textAlign = TextAlign.Center,
        )
      },
      text = {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = if (storyStage != null) {
              "${storyStage.title} · ${variantLabel(state.variant)} (${difficultyLabel(state.difficulty)})"
            } else {
              stringResource(
                R.string.victory_subtitle,
                "${variantLabel(state.variant)} · ${difficultyLabel(state.difficulty)}",
              )
            },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
          )
          if (storyStage != null) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              for (s in 1..3) {
                Icon(
                  imageVector = if (s <= state.storyEarnedStars) Icons.Filled.Star else Icons.Filled.StarBorder,
                  contentDescription = null,
                  tint = if (s <= state.storyEarnedStars) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
            if (state.storyEarnedXp > 0L) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
              ) {
                Text(
                  text = stringResource(R.string.story_xp_earned_format, state.storyEarnedXp),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
              }
            }
            state.storyUnlockedNextStage?.let { unlocked ->
              Text(
                text = stringResource(R.string.story_unlocked_next_format, unlocked),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              MetricMini("Tiempo", SudokuEngine.formatDuration(state.elapsedSeconds))
              MetricMini("Errores", state.mistakes.toString())
              MetricMini("Puntos", state.lastScore.toString())
            }
          }
        }
      },
      confirmButton = {
        if (storyStage != null && nextStageId != null) {
          Button(
            onClick = { onStartStoryStage(nextStageId) },
            modifier = Modifier.testTag("victory_next_story_stage_button"),
          ) {
            Text(stringResource(R.string.story_next_stage_button, nextStageId))
          }
        } else {
          Button(
            onClick = {
              if (storyStage != null) onStartStoryStage(storyStage.id)
              else onStartNewGame(state.difficulty, state.variant)
            },
            modifier = Modifier.testTag("victory_play_another_button"),
          ) {
            Text(
              if (storyStage != null) stringResource(R.string.story_replay_stage)
              else stringResource(R.string.action_play_another)
            )
          }
        }
      },
      dismissButton = {
        TextButton(
          onClick = onBack,
          modifier = Modifier.testTag("victory_home_button"),
        ) {
          Text(
            if (storyStage != null) stringResource(R.string.story_back_to_campaign)
            else stringResource(R.string.action_go_home)
          )
        }
      },
    )
  }

  if (state.isFailedThreeMistakes) {
    AlertDialog(
      onDismissRequest = {},
      title = { Text(stringResource(R.string.defeat_title)) },
      text = { Text(stringResource(R.string.defeat_subtitle)) },
      confirmButton = {
        Button(
          onClick = onContinueAfterMistakes,
          modifier = Modifier.testTag("keep_playing_button"),
        ) {
          Text(stringResource(R.string.action_keep_playing))
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = {
            val sid = state.storyStageId
            if (sid != null) onStartStoryStage(sid)
            else onStartNewGame(state.difficulty, state.variant)
          },
          modifier = Modifier.testTag("retry_level_button"),
        ) {
          Text(stringResource(R.string.action_play_another))
        }
      },
    )
  }
}

@Composable
private fun MetricMini(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun BoardTopBar(
  state: BoardUiState,
  elapsedSecondsFlow: StateFlow<Long>,
  onBack: () -> Unit,
  onShowRules: () -> Unit,
  onTogglePause: () -> Unit,
) {
  val boardColors = LocalSudokuBoardColors.current
  val (badgeBg, badgeFg) = when (state.difficulty) {
    SudokuDifficulty.EASY -> boardColors.easyBadgeBg to boardColors.easyBadgeFg
    SudokuDifficulty.MEDIUM -> boardColors.mediumBadgeBg to boardColors.mediumBadgeFg
    SudokuDifficulty.HARD -> boardColors.hardBadgeBg to boardColors.hardBadgeFg
    SudokuDifficulty.EXPERT -> boardColors.expertBadgeBg to boardColors.expertBadgeFg
  }

  Row(
    modifier = Modifier
      .widthIn(max = 640.dp)
      .fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      onClick = onBack,
      modifier = Modifier.testTag("board_back_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = stringResource(R.string.cd_back),
      )
    }

    Surface(
      color = badgeBg,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.weight(1f, fill = false),
    ) {
      val badgePrefix = state.storyStageId?.let { "E$it · " }.orEmpty()
      Text(
        text = "$badgePrefix${variantLabel(state.variant)} · ${difficultyLabel(state.difficulty)}",
        style = MaterialTheme.typography.labelMedium,
        color = badgeFg,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      )
    }

    Spacer(modifier = Modifier.weight(1f))

    Text(
      text = if (state.continuedAfterMistakes) {
        stringResource(R.string.mistakes_unlimited_format, state.mistakes)
      } else {
        stringResource(R.string.mistakes_format, state.mistakes)
      },
      style = MaterialTheme.typography.labelMedium,
      color = if (state.mistakes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
      BoardTimerText(elapsedSecondsFlow = elapsedSecondsFlow)
      IconButton(
        onClick = onShowRules,
        modifier = Modifier.testTag("board_rules_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.HelpOutline,
          contentDescription = stringResource(R.string.cd_rules),
        )
      }
      IconButton(
        onClick = onTogglePause,
        modifier = Modifier.testTag("pause_button"),
      ) {
        Icon(
          imageVector = if (state.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
          contentDescription = stringResource(R.string.cd_pause),
        )
      }
    }
  }
}

@Composable
private fun BoardTimerText(elapsedSecondsFlow: StateFlow<Long>) {
  val elapsedSeconds by elapsedSecondsFlow.collectAsStateWithLifecycle()
  Text(
    text = SudokuEngine.formatDuration(elapsedSeconds),
    style = MaterialTheme.typography.titleSmall,
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.onBackground,
    maxLines = 1,
  )
}

@Composable
private fun ActionToolbar(
  state: BoardUiState,
  onUndo: () -> Unit,
  onErase: () -> Unit,
  onToggleNotes: () -> Unit,
  onHint: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceEvenly,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ToolActionButton(
      icon = Icons.AutoMirrored.Filled.Undo,
      label = stringResource(R.string.action_undo),
      enabled = state.canUndo && !state.isPaused,
      active = false,
      onClick = onUndo,
      testTag = "tool_undo_button",
    )
    ToolActionButton(
      icon = Icons.AutoMirrored.Filled.Backspace,
      label = stringResource(R.string.action_erase),
      enabled = !state.isPaused,
      active = false,
      onClick = onErase,
      testTag = "tool_erase_button",
    )
    ToolActionButton(
      icon = Icons.Filled.Edit,
      label = stringResource(R.string.action_notes),
      enabled = !state.isPaused,
      active = state.isNotesMode,
      badge = if (state.isNotesMode) "ON" else null,
      onClick = onToggleNotes,
      testTag = "tool_notes_button",
    )
    ToolActionButton(
      icon = Icons.Filled.Lightbulb,
      label = stringResource(R.string.action_hint),
      enabled = !state.isPaused,
      active = false,
      onClick = onHint,
      testTag = "tool_hint_button",
    )
  }
}

@Composable
private fun ToolActionButton(
  icon: ImageVector,
  label: String,
  enabled: Boolean,
  active: Boolean,
  badge: String? = null,
  onClick: () -> Unit,
  testTag: String,
) {
  val bg = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
  val fg = when {
    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    active -> MaterialTheme.colorScheme.onPrimaryContainer
    else -> MaterialTheme.colorScheme.onSurface
  }

  Surface(
    onClick = onClick,
    enabled = enabled,
    color = bg,
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier
      .height(54.dp)
      .widthIn(min = 68.dp)
      .testTag(testTag),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = fg,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = fg,
        )
      }
      if (badge != null) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
          Text(
            text = badge,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }
    }
  }
}

@Composable
private fun NumberPadRow(
  state: BoardUiState,
  onInputDigit: (Int) -> Unit,
) {
  val counts = state.activePadDigitCounts
  val maxCount = state.maxDigitOccurrencesForPad
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    for (digit in 1..9) {
      val remaining = (maxCount - counts[digit]).coerceAtLeast(0)
      DigitKey(
        digit = digit,
        remaining = remaining,
        enabled = !state.isPaused && (remaining > 0 || state.isNotesMode),
        onClick = { onInputDigit(digit) },
        modifier = Modifier
          .weight(1f)
          .height(56.dp),
      )
    }
  }
}

@Composable
private fun NumberPadGrid3x3(
  state: BoardUiState,
  onInputDigit: (Int) -> Unit,
) {
  val counts = state.activePadDigitCounts
  val maxCount = state.maxDigitOccurrencesForPad
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for (row in 0 until 3) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        for (col in 0 until 3) {
          val digit = row * 3 + col + 1
          val remaining = (maxCount - counts[digit]).coerceAtLeast(0)
          DigitKey(
            digit = digit,
            remaining = remaining,
            enabled = !state.isPaused && (remaining > 0 || state.isNotesMode),
            onClick = { onInputDigit(digit) },
            modifier = Modifier
              .weight(1f)
              .height(58.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun DigitKey(
  digit: Int,
  remaining: Int,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(12.dp),
    color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    tonalElevation = if (enabled) 2.dp else 0.dp,
    modifier = modifier.testTag("digit_key_$digit"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(vertical = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = digit.toString(),
        fontFamily = JetBrainsMonoFamily,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
      )
      Text(
        text = if (remaining > 0) remaining.toString() else "✓",
        fontFamily = JetBrainsMonoFamily,
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.75f else 0.35f),
      )
    }
  }
}
