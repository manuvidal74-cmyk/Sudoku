package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameRecord
import com.example.data.UiState
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import com.example.domain.SudokuVariant
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSudokuBoardColors

@Composable
fun StatsScreen(
  gameRecordsState: UiState<List<GameRecord>>,
  onClearHistory: (List<GameRecord>) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedVariantFilter by remember { mutableStateOf<SudokuVariant?>(null) }
  var selectedDifficultyFilter by remember { mutableStateOf<SudokuDifficulty?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    when (gameRecordsState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.loading_text),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      is UiState.Error -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = gameRecordsState.message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
          )
        }
      }

      is UiState.Success -> {
        val allRecords = gameRecordsState.data
        val filtered = remember(allRecords, selectedVariantFilter, selectedDifficultyFilter) {
          allRecords.filter { rec ->
            val varMatch = selectedVariantFilter == null ||
              SudokuVariant.fromRaw(rec.variant) == selectedVariantFilter
            val diffMatch = selectedDifficultyFilter == null ||
              SudokuDifficulty.fromRaw(rec.difficulty) == selectedDifficultyFilter
            varMatch && diffMatch
          }
        }
        val wonRecords = remember(filtered) { filtered.filter { it.won } }
        val bestScore = remember(wonRecords) { wonRecords.maxOfOrNull { it.score } ?: 0L }
        val avgTime = remember(wonRecords) {
          if (wonRecords.isNotEmpty()) wonRecords.sumOf { it.elapsedSeconds } / wonRecords.size else 0L
        }
        val winsByVariant = remember(allRecords) {
          SudokuVariant.entries.associateWith { variant ->
            allRecords.count { it.won && SudokuVariant.fromRaw(it.variant) == variant }
          }
        }

        LazyColumn(
          modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          item(key = "stats_header") {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.stats_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
              )
              if (allRecords.isNotEmpty()) {
                IconButton(
                  onClick = { showClearConfirm = true },
                  modifier = Modifier.testTag("clear_history_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.stats_clear_history),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          // Unified Analytics & Filter Dashboard Card
          item(key = "stats_dashboard_card") {
            Card(
              shape = RoundedCornerShape(22.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                      FilterChip(
                        selected = selectedVariantFilter == null,
                        onClick = { selectedVariantFilter = null },
                        label = { Text(stringResource(R.string.stats_filter_all_variants)) },
                        modifier = Modifier.testTag("stats_variant_all"),
                      )
                    }
                    items(SudokuVariant.entries, key = { it.id }) { variant ->
                      FilterChip(
                        selected = selectedVariantFilter == variant,
                        onClick = { selectedVariantFilter = variant },
                        label = { Text(variantLabel(variant)) },
                        modifier = Modifier.testTag("stats_variant_${variant.id}"),
                      )
                    }
                  }

                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                      FilterChip(
                        selected = selectedDifficultyFilter == null,
                        onClick = { selectedDifficultyFilter = null },
                        label = { Text(stringResource(R.string.stats_filter_all)) },
                        modifier = Modifier.testTag("stats_filter_all"),
                      )
                    }
                    items(SudokuDifficulty.entries, key = { it.docId }) { diff ->
                      FilterChip(
                        selected = selectedDifficultyFilter == diff,
                        onClick = { selectedDifficultyFilter = diff },
                        label = { Text(difficultyLabel(diff)) },
                        modifier = Modifier.testTag("stats_filter_${diff.docId}"),
                      )
                    }
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  StatMetricTile(
                    icon = Icons.Filled.EmojiEvents,
                    label = stringResource(R.string.stats_won),
                    value = wonRecords.size.toString(),
                    modifier = Modifier.weight(1f),
                  )
                  StatMetricTile(
                    icon = Icons.Filled.Star,
                    label = stringResource(R.string.stats_best_score),
                    value = bestScore.toString(),
                    modifier = Modifier.weight(1f),
                  )
                  StatMetricTile(
                    icon = Icons.Filled.Timer,
                    label = stringResource(R.string.stats_avg_time),
                    value = if (wonRecords.isNotEmpty()) SudokuEngine.formatDuration(avgTime) else "--:--",
                    modifier = Modifier.weight(1f),
                  )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = stringResource(R.string.stats_breakdown_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    for (variant in SudokuVariant.entries) {
                      Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                      ) {
                        Column(
                          modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                          horizontalAlignment = Alignment.CenterHorizontally,
                          verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                          Text(
                            text = (winsByVariant[variant] ?: 0).toString(),
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                          )
                          Text(
                            text = variantLabel(variant),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          if (filtered.isEmpty()) {
            item(key = "stats_empty") {
              Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Insights,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                  )
                  Text(
                    text = stringResource(R.string.stats_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                  )
                  Text(
                    text = stringResource(R.string.stats_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }
          } else {
            item(key = "stats_history_header") {
              Text(
                text = stringResource(R.string.stats_history_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
            items(
              filtered,
              key = { it.id.ifBlank { "${it.variant}_${it.difficulty}_${it.elapsedSeconds}_${it.score}_${it.createdAt?.seconds ?: 0L}" } },
            ) { record ->
              RecordRowCard(record)
            }
          }
        }

        if (showClearConfirm) {
          AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.stats_clear_confirm_title)) },
            text = { Text(stringResource(R.string.stats_clear_confirm_body)) },
            confirmButton = {
              Button(
                onClick = {
                  showClearConfirm = false
                  onClearHistory(allRecords)
                },
                modifier = Modifier.testTag("confirm_clear_history_button"),
              ) {
                Text(stringResource(R.string.action_confirm))
              }
            },
            dismissButton = {
              TextButton(onClick = { showClearConfirm = false }) {
                Text(stringResource(R.string.action_cancel))
              }
            },
          )
        }
      }
    }
  }
}

@Composable
private fun StatMetricTile(
  icon: ImageVector,
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun RecordRowCard(record: GameRecord) {
  val variant = SudokuVariant.fromRaw(record.variant)
  val diff = SudokuDifficulty.fromRaw(record.difficulty)
  val boardColors = LocalSudokuBoardColors.current
  val (badgeBg, badgeFg) = when (diff) {
    SudokuDifficulty.EASY -> boardColors.easyBadgeBg to boardColors.easyBadgeFg
    SudokuDifficulty.MEDIUM -> boardColors.mediumBadgeBg to boardColors.mediumBadgeFg
    SudokuDifficulty.HARD -> boardColors.hardBadgeBg to boardColors.hardBadgeFg
    SudokuDifficulty.EXPERT -> boardColors.expertBadgeBg to boardColors.expertBadgeFg
  }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
          color = badgeBg,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "${variantLabel(variant)} · ${difficultyLabel(diff)}",
            style = MaterialTheme.typography.labelMedium,
            color = badgeFg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        Text(
          text = "Errores: ${record.mistakes} · Pistas: ${record.hintsUsed}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = "${record.score} pts",
          style = MaterialTheme.typography.titleMedium,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = SudokuEngine.formatDuration(record.elapsedSeconds),
          style = MaterialTheme.typography.bodySmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
