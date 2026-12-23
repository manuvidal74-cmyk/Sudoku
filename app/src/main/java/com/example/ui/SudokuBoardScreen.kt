package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSudokuBoardColors

@Composable
fun SudokuBoardScreen(
  state: BoardUiState,
  onSelectCell: (Int) -> Unit,
  onInputDigit: (Int) -> Unit,
  onErase: () -> Unit,
  onUndo: () -> Unit,
  onToggleNotes: () -> Unit,
  onHint: () -> Unit,
  onTogglePause: () -> Unit,
  onContinueAfterMistakes: () -> Unit,
  onStartNewGame: (SudokuDifficulty) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    BoardTopBar(
      state = state,
      onBack = onBack,
      onTogglePause = onTogglePause,
    )

    Spacer(modifier = Modifier.height(8.dp))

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
            SudokuGrid(
              state = state,
              onSelectCell = onSelectCell,
              onTogglePause = onTogglePause,
            )
          }

          Column(
            modifier = Modifier
              .widthIn(min = 240.dp, max = 320.dp),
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
          val maxBoardSide = minOf(availWidth, availHeight - 196.dp).coerceAtLeast(240.dp)
          Box(
            modifier = Modifier
              .size(maxBoardSide)
              .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            SudokuGrid(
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

  if (state.isCompleted) {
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
          text = stringResource(R.string.victory_title),
          textAlign = TextAlign.Center,
        )
      },
      text = {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.victory_subtitle, difficultyLabel(state.difficulty)),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
          )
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
        Button(
          onClick = { onStartNewGame(state.difficulty) },
          modifier = Modifier.testTag("victory_play_another_button"),
        ) {
          Text(stringResource(R.string.action_play_another))
        }
      },
      dismissButton = {
        TextButton(
          onClick = onBack,
          modifier = Modifier.testTag("victory_home_button"),
        ) {
          Text(stringResource(R.string.action_go_home))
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
          onClick = { onStartNewGame(state.difficulty) },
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
  onBack: () -> Unit,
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
    horizontalArrangement = Arrangement.SpaceBetween,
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
    ) {
      Text(
        text = difficultyLabel(state.difficulty),
        style = MaterialTheme.typography.labelLarge,
        color = badgeFg,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      )
    }

    Text(
      text = if (state.continuedAfterMistakes) {
        stringResource(R.string.mistakes_unlimited_format, state.mistakes)
      } else {
        stringResource(R.string.mistakes_format, state.mistakes)
      },
      style = MaterialTheme.typography.labelLarge,
      color = if (state.mistakes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = SudokuEngine.formatDuration(state.elapsedSeconds),
        style = MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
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
private fun SudokuGrid(
  state: BoardUiState,
  onSelectCell: (Int) -> Unit,
  onTogglePause: () -> Unit,
) {
  val boardColors = LocalSudokuBoardColors.current
  val selected = state.selectedIndex
  val selectedRow = if (selected >= 0) selected / 9 else -1
  val selectedCol = if (selected >= 0) selected % 9 else -1
  val selectedBox = if (selected >= 0) (selectedRow / 3) * 3 + (selectedCol / 3) else -1
  val selectedValue = if (selected in 0..80) state.board[selected] else 0

  Box(
    modifier = Modifier
      .fillMaxSize()
      .aspectRatio(1f)
      .clip(RoundedCornerShape(14.dp))
      .background(boardColors.boardSurface)
      .border(2.dp, boardColors.thickLine, RoundedCornerShape(14.dp)),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      for (r in 0 until 9) {
        Row(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        ) {
          for (c in 0 until 9) {
            val idx = r * 9 + c
            val value = state.board[idx]
            val isClue = state.puzzle[idx] != 0
            val isSelected = idx == selected
            val box = (r / 3) * 3 + (c / 3)
            val isPeer = selected >= 0 && (r == selectedRow || c == selectedCol || box == selectedBox)
            val isSameDigit = selectedValue != 0 && value == selectedValue
            val isWrong = state.isCellWrong(idx)

            val cellBg = when {
              isSelected -> boardColors.selectedCell
              isWrong -> boardColors.conflictCell
              isSameDigit -> boardColors.sameDigitCell
              isPeer -> boardColors.peerCell
              else -> boardColors.boardSurface
            }

            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(cellBg)
                .clickable(enabled = !state.isPaused) { onSelectCell(idx) }
                .testTag("sudoku_cell_$idx"),
              contentAlignment = Alignment.Center,
            ) {
              if (!state.isPaused) {
                if (value != 0) {
                  val textColor = when {
                    isWrong -> boardColors.conflictText
                    isClue -> boardColors.clueText
                    else -> boardColors.userText
                  }
                  Text(
                    text = value.toString(),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 20.sp,
                    fontWeight = if (isClue) FontWeight.Bold else FontWeight.Medium,
                    color = textColor,
                  )
                } else {
                  val noteMask = state.notes[idx]
                  if (noteMask != 0) {
                    NotesMiniGrid(noteMask = noteMask, noteColor = boardColors.noteText)
                  }
                }
              }
            }
          }
        }
      }
    }

    // Crisp grid lines drawn on top of cell backgrounds
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val cellW = w / 9f
      val cellH = h / 9f
      val thinPx = 1.dp.toPx()
      val thickPx = 2.2.dp.toPx()

      for (i in 1 until 9) {
        val isMajor = i % 3 == 0
        val color = if (isMajor) boardColors.thickLine else boardColors.thinLine
        val stroke = if (isMajor) thickPx else thinPx
        val x = i * cellW
        val y = i * cellH
        drawLine(color = color, start = Offset(x, 0f), end = Offset(x, h), strokeWidth = stroke)
        drawLine(color = color, start = Offset(0f, y), end = Offset(w, y), strokeWidth = stroke)
      }
    }

    if (state.isPaused) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.paused_title),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = stringResource(R.string.paused_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
              onClick = onTogglePause,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("resume_paused_button"),
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.action_resume))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NotesMiniGrid(noteMask: Int, noteColor: androidx.compose.ui.graphics.Color) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(2.dp),
    verticalArrangement = Arrangement.SpaceEvenly,
  ) {
    for (nr in 0 until 3) {
      Row(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        for (nc in 0 until 3) {
          val d = nr * 3 + nc + 1
          val active = (noteMask and (1 shl (d - 1))) != 0
          Text(
            text = if (active) d.toString() else "",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            color = noteColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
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
      icon = Icons.Filled.Backspace,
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
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    for (digit in 1..9) {
      val remaining = (9 - state.digitCounts[digit]).coerceAtLeast(0)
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
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for (row in 0 until 3) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        for (col in 0 until 3) {
          val digit = row * 3 + col + 1
          val remaining = (9 - state.digitCounts[digit]).coerceAtLeast(0)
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
