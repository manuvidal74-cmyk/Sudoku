package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.SamuraiSubgrid
import com.example.domain.SudokuVariant
import com.example.domain.SudokuVariantsEngine
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSudokuBoardColors

@Composable
fun SudokuBoardGrid(
  state: BoardUiState,
  onSelectCell: (Int) -> Unit,
  onTogglePause: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier) {
    if (state.variant == SudokuVariant.SAMURAI && state.samuraiOverviewMode) {
      SamuraiOverviewGrid(
        state = state,
        onSelectCell = onSelectCell,
      )
    } else {
      NineByNineGrid(
        state = state,
        onSelectCell = onSelectCell,
      )
    }

    if (state.isPaused) {
      PausedOverlay(onTogglePause = onTogglePause)
    }
  }
}

@Composable
fun SamuraiSubgridSelectorBar(
  state: BoardUiState,
  onSelectSubgrid: (SamuraiSubgrid) -> Unit,
  onToggleOverview: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    contentPadding = PaddingValues(horizontal = 2.dp),
  ) {
    items(SamuraiSubgrid.entries, key = { it.id }) { sub ->
      val selected = !state.samuraiOverviewMode && state.activeSamuraiSubgrid == sub
      FilterChip(
        selected = selected,
        onClick = { onSelectSubgrid(sub) },
        label = {
          Text(
            text = sub.shortLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          )
        },
        modifier = Modifier.testTag("samurai_tab_${sub.id}"),
      )
    }
    item {
      FilterChip(
        selected = state.samuraiOverviewMode,
        onClick = onToggleOverview,
        leadingIcon = {
          Icon(
            imageVector = if (state.samuraiOverviewMode) Icons.Filled.ZoomOutMap else Icons.Filled.ZoomIn,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = {
          Text(
            text = if (state.samuraiOverviewMode) {
              stringResource(R.string.samurai_focus_label)
            } else {
              stringResource(R.string.samurai_overview_label)
            },
            style = MaterialTheme.typography.labelMedium,
          )
        },
        modifier = Modifier.testTag("samurai_overview_toggle"),
      )
    }
  }
}

@Composable
private fun NineByNineGrid(
  state: BoardUiState,
  onSelectCell: (Int) -> Unit,
) {
  val boardColors = LocalSudokuBoardColors.current
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  val isSamurai = state.variant == SudokuVariant.SAMURAI
  val sub = state.activeSamuraiSubgrid

  val selectedGlobal = state.selectedIndex
  val selectedValue = if (selectedGlobal in state.board.indices && state.board[selectedGlobal] > 0) {
    state.board[selectedGlobal]
  } else 0

  val selectedLocalIdx = if (!isSamurai) {
    selectedGlobal
  } else if (selectedGlobal in 0 until 441 && sub.containsGlobal(selectedGlobal / 21, selectedGlobal % 21)) {
    val lr = selectedGlobal / 21 - sub.startRow
    val lc = selectedGlobal % 21 - sub.startCol
    lr * 9 + lc
  } else -1

  val selRow = if (selectedLocalIdx >= 0) selectedLocalIdx / 9 else -1
  val selCol = if (selectedLocalIdx >= 0) selectedLocalIdx % 9 else -1
  val selBox = if (selectedLocalIdx >= 0) (selRow / 3) * 3 + (selCol / 3) else -1
  val selRegion = if (state.variant == SudokuVariant.IRREGULAR && selectedLocalIdx in 0..80) {
    state.irregularRegions?.getOrNull(selectedLocalIdx) ?: -1
  } else -1
  val selCage = if (state.variant == SudokuVariant.KILLER && selectedLocalIdx in 0..80) {
    state.cellToCageIndex[selectedLocalIdx]
  } else -1

  val killerAnchorMap = remember(state.killerCages) {
    val map = HashMap<Int, Int>(state.killerCages.size)
    for (cage in state.killerCages) {
      map[cage.anchorCell] = cage.targetSum
    }
    map
  }

  val noteLayouts = remember(boardColors.noteText, density) {
    val style = TextStyle(
      fontFamily = JetBrainsMonoFamily,
      fontSize = 8.sp,
      fontWeight = FontWeight.Medium,
      color = boardColors.noteText,
    )
    List(9) { idx ->
      textMeasurer.measure(text = (idx + 1).toString(), style = style)
    }
  }

  val killerDashEffect = remember(density) {
    with(density) {
      PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.5.dp.toPx()), 0f)
    }
  }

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
            val localIdx = r * 9 + c
            val globalIdx = if (isSamurai) sub.toGlobalIndex(r, c) else localIdx
            val value = state.board[globalIdx].coerceAtLeast(0)
            val isClue = state.puzzle[globalIdx] > 0
            val isSelected = globalIdx == selectedGlobal
            val box = (r / 3) * 3 + (c / 3)

            val isPeer = selectedLocalIdx >= 0 && when (state.variant) {
              SudokuVariant.IRREGULAR -> {
                val reg = state.irregularRegions?.getOrNull(localIdx) ?: -1
                r == selRow || c == selCol || (selRegion >= 0 && reg == selRegion)
              }
              SudokuVariant.KILLER -> {
                val cageIdx = state.cellToCageIndex[localIdx]
                r == selRow || c == selCol || box == selBox || (selCage >= 0 && cageIdx == selCage)
              }
              else -> r == selRow || c == selCol || box == selBox
            }

            val isSameDigit = selectedValue != 0 && value == selectedValue
            val isWrong = state.isCellWrong(globalIdx)
            val isSamuraiOverlap = isSamurai && SudokuVariantsEngine.samuraiSubgridsForIndex(globalIdx).size > 1

            val baseTint = when {
              state.variant == SudokuVariant.IRREGULAR -> {
                val reg = state.irregularRegions?.getOrNull(localIdx) ?: 0
                boardColors.irregularTints[reg.coerceIn(0, 8)]
              }
              isSamuraiOverlap -> boardColors.overlapCell
              else -> boardColors.boardSurface
            }

            val cellBg = when {
              isSelected -> boardColors.selectedCell
              isWrong -> boardColors.conflictCell
              isSameDigit -> boardColors.sameDigitCell
              isPeer -> boardColors.peerCell
              else -> baseTint
            }

            val killerSum = if (state.variant == SudokuVariant.KILLER) killerAnchorMap[localIdx] else null

            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(cellBg)
                .clickable(enabled = !state.isPaused) { onSelectCell(globalIdx) }
                .testTag("sudoku_cell_$globalIdx"),
              contentAlignment = Alignment.Center,
            ) {
              if (!state.isPaused) {
                if (killerSum != null) {
                  Text(
                    text = killerSum.toString(),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.5.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = boardColors.killerSumText,
                    modifier = Modifier
                      .align(Alignment.TopStart)
                      .padding(start = 2.5.dp, top = 1.dp),
                  )
                }

                if (value != 0) {
                  val textColor = when {
                    isWrong -> boardColors.conflictText
                    isClue -> boardColors.clueText
                    else -> boardColors.userText
                  }
                  Text(
                    text = value.toString(),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = if (killerSum != null) 18.sp else 20.sp,
                    fontWeight = if (isClue) FontWeight.Bold else FontWeight.Medium,
                    color = textColor,
                    modifier = if (killerSum != null) Modifier.padding(top = 5.dp) else Modifier,
                  )
                } else {
                  val noteMask = state.notes[globalIdx]
                  if (noteMask != 0) {
                    NotesMiniCanvas(
                      noteMask = noteMask,
                      noteLayouts = noteLayouts,
                      modifier = if (killerSum != null) {
                        Modifier
                          .fillMaxSize()
                          .padding(top = 7.dp)
                      } else {
                        Modifier.fillMaxSize()
                      },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Variant-aware grid & cage/region borders
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val cellW = w / 9f
      val cellH = h / 9f
      val thinPx = 0.9.dp.toPx()
      val thickPx = 2.3.dp.toPx()

      if (state.variant == SudokuVariant.IRREGULAR) {
        val regions = state.irregularRegions ?: SudokuVariantsEngine.defaultIrregularRegions()
        for (r in 0 until 9) {
          for (c in 0 until 9) {
            val reg = regions[r * 9 + c]
            if (c < 8) {
              val rightReg = regions[r * 9 + (c + 1)]
              val isBoundary = reg != rightReg
              val x = (c + 1) * cellW
              drawLine(
                color = if (isBoundary) boardColors.thickLine else boardColors.thinLine,
                start = Offset(x, r * cellH),
                end = Offset(x, (r + 1) * cellH),
                strokeWidth = if (isBoundary) thickPx else thinPx,
              )
            }
            if (r < 8) {
              val downReg = regions[(r + 1) * 9 + c]
              val isBoundary = reg != downReg
              val y = (r + 1) * cellH
              drawLine(
                color = if (isBoundary) boardColors.thickLine else boardColors.thinLine,
                start = Offset(c * cellW, y),
                end = Offset((c + 1) * cellW, y),
                strokeWidth = if (isBoundary) thickPx else thinPx,
              )
            }
          }
        }
      } else {
        for (i in 1 until 9) {
          val isMajor = i % 3 == 0
          val color = if (isMajor) boardColors.thickLine else boardColors.thinLine
          val stroke = if (isMajor) thickPx else thinPx
          val x = i * cellW
          val y = i * cellH
          drawLine(color = color, start = Offset(x, 0f), end = Offset(x, h), strokeWidth = stroke)
          drawLine(color = color, start = Offset(0f, y), end = Offset(w, y), strokeWidth = stroke)
        }

        if (state.variant == SudokuVariant.KILLER) {
          val cageMap = state.cellToCageIndex
          val inset = 2.5.dp.toPx()
          val cageStroke = 1.2.dp.toPx()

          for (r in 0 until 9) {
            for (c in 0 until 9) {
              val idx = r * 9 + c
              val g = cageMap[idx]
              if (g < 0) continue
              val left = c * cellW
              val top = r * cellH
              val right = (c + 1) * cellW
              val bottom = (r + 1) * cellH

              val topSame = r > 0 && cageMap[(r - 1) * 9 + c] == g
              val bottomSame = r < 8 && cageMap[(r + 1) * 9 + c] == g
              val leftSame = c > 0 && cageMap[r * 9 + (c - 1)] == g
              val rightSame = c < 8 && cageMap[r * 9 + (c + 1)] == g

              val yTop = if (topSame) top else top + inset
              val yBot = if (bottomSame) bottom else bottom - inset
              val xLeft = if (leftSame) left else left + inset
              val xRight = if (rightSame) right else right - inset

              if (!topSame) {
                drawLine(boardColors.killerCageBorder, Offset(xLeft, yTop), Offset(xRight, yTop), cageStroke, pathEffect = killerDashEffect)
              }
              if (!bottomSame) {
                drawLine(boardColors.killerCageBorder, Offset(xLeft, yBot), Offset(xRight, yBot), cageStroke, pathEffect = killerDashEffect)
              }
              if (!leftSame) {
                drawLine(boardColors.killerCageBorder, Offset(xLeft, yTop), Offset(xLeft, yBot), cageStroke, pathEffect = killerDashEffect)
              }
              if (!rightSame) {
                drawLine(boardColors.killerCageBorder, Offset(xRight, yTop), Offset(xRight, yBot), cageStroke, pathEffect = killerDashEffect)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NotesMiniCanvas(
  noteMask: Int,
  noteLayouts: List<TextLayoutResult>,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.padding(2.dp)) {
    val cellW = size.width / 3f
    val cellH = size.height / 3f
    for (d in 1..9) {
      if ((noteMask and (1 shl (d - 1))) == 0) continue
      val idx = d - 1
      val nr = idx / 3
      val nc = idx % 3
      val layout = noteLayouts[idx]
      val x = nc * cellW + (cellW - layout.size.width) * 0.5f
      val y = nr * cellH + (cellH - layout.size.height) * 0.5f
      drawText(
        textLayoutResult = layout,
        topLeft = Offset(x, y),
      )
    }
  }
}

@Composable
private fun SamuraiOverviewGrid(
  state: BoardUiState,
  onSelectCell: (Int) -> Unit,
) {
  val boardColors = LocalSudokuBoardColors.current
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()

  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  val selected = state.selectedIndex

  val clueLayouts = remember(boardColors.clueText, density) {
    val style = TextStyle(
      fontFamily = JetBrainsMonoFamily,
      fontSize = 9.sp,
      fontWeight = FontWeight.Bold,
      color = boardColors.clueText,
    )
    List(9) { textMeasurer.measure((it + 1).toString(), style) }
  }
  val userLayouts = remember(boardColors.userText, density) {
    val style = TextStyle(
      fontFamily = JetBrainsMonoFamily,
      fontSize = 9.sp,
      fontWeight = FontWeight.Medium,
      color = boardColors.userText,
    )
    List(9) { textMeasurer.measure((it + 1).toString(), style) }
  }
  val conflictLayouts = remember(boardColors.conflictText, density) {
    val style = TextStyle(
      fontFamily = JetBrainsMonoFamily,
      fontSize = 9.sp,
      fontWeight = FontWeight.Bold,
      color = boardColors.conflictText,
    )
    List(9) { textMeasurer.measure((it + 1).toString(), style) }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .aspectRatio(1f)
      .clip(RoundedCornerShape(14.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
      .testTag("samurai_overview_canvas")
      .pointerInput(state.isPaused) {
        detectTransformGestures { _, pan, zoom, _ ->
          val nextScale = (scale * zoom).coerceIn(1f, 3.2f)
          scale = nextScale
          offset = if (nextScale <= 1.02f) {
            Offset.Zero
          } else {
            val maxPan = (nextScale - 1f) * size.width * 0.48f
            Offset(
              x = (offset.x + pan.x).coerceIn(-maxPan, maxPan),
              y = (offset.y + pan.y).coerceIn(-maxPan, maxPan),
            )
          }
        }
      }
      .pointerInput(state.isPaused) {
        detectTapGestures { tap ->
          if (state.isPaused) return@detectTapGestures
          val cx = size.width * 0.5f
          val cy = size.height * 0.5f
          val contentX = cx + (tap.x - cx - offset.x) / scale
          val contentY = cy + (tap.y - cy - offset.y) / scale
          val c = ((contentX / size.width) * 21f).toInt()
          val r = ((contentY / size.height) * 21f).toInt()
          if (r in 0 until 21 && c in 0 until 21) {
            val idx = r * 21 + c
            if (SudokuVariantsEngine.isSamuraiActiveIndex(idx)) {
              onSelectCell(idx)
            }
          }
        }
      },
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
          translationX = offset.x
          translationY = offset.y
        },
    ) {
      val cellW = size.width / 21f
      val cellH = size.height / 21f
      val cellSize = Size(cellW, cellH)
      val thinPx = 0.5.dp.toPx()
      val majorPx = 1.5.dp.toPx()

      val selectedVal = if (selected in state.board.indices && state.board[selected] > 0) {
        state.board[selected]
      } else 0

      // 1) Draw active cells & values
      for (r in 0 until 21) {
        val top = r * cellH
        for (c in 0 until 21) {
          val idx = r * 21 + c
          if (!SudokuVariantsEngine.isSamuraiActiveIndex(idx)) continue

          val left = c * cellW
          val topLeft = Offset(left, top)
          val value = state.board[idx].coerceAtLeast(0)
          val isClue = state.puzzle[idx] > 0
          val isSelected = idx == selected
          val isWrong = state.isCellWrong(idx)
          val isSameDigit = selectedVal != 0 && value == selectedVal
          val isOverlap = SudokuVariantsEngine.samuraiSubgridsForIndex(idx).size > 1

          val bg = when {
            isSelected -> boardColors.selectedCell
            isWrong -> boardColors.conflictCell
            isSameDigit -> boardColors.sameDigitCell
            isOverlap -> boardColors.overlapCell
            else -> boardColors.boardSurface
          }
          drawRect(color = bg, topLeft = topLeft, size = cellSize)
          drawRect(color = boardColors.thinLine, topLeft = topLeft, size = cellSize, style = Stroke(thinPx))

          if (!state.isPaused && value in 1..9) {
            val layout = when {
              isWrong -> conflictLayouts[value - 1]
              isClue -> clueLayouts[value - 1]
              else -> userLayouts[value - 1]
            }
            drawText(
              textLayoutResult = layout,
              topLeft = Offset(
                left + (cellW - layout.size.width) * 0.5f,
                top + (cellH - layout.size.height) * 0.5f,
              ),
            )
          }
        }
      }

      // 2) Draw bold 3x3 & subgrid borders
      for (sub in SamuraiSubgrid.entries) {
        val x0 = sub.startCol * cellW
        val y0 = sub.startRow * cellH
        val subW = 9 * cellW
        val subH = 9 * cellH
        for (i in 0..9 step 3) {
          val x = x0 + i * cellW
          val y = y0 + i * cellH
          drawLine(boardColors.thickLine, Offset(x, y0), Offset(x, y0 + subH), majorPx)
          drawLine(boardColors.thickLine, Offset(x0, y), Offset(x0 + subW, y), majorPx)
        }
      }
    }

    if (scale > 1.05f) {
      Surface(
        onClick = {
          scale = 1f
          offset = Offset.Zero
        },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(8.dp),
      ) {
        Text(
          text = "1×",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
    }
  }
}

@Composable
private fun PausedOverlay(onTogglePause: () -> Unit) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
      ),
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
            .size(width = 180.dp, height = 48.dp)
            .testTag("resume_paused_button"),
        ) {
          Text(stringResource(R.string.action_resume))
        }
      }
    }
  }
}
