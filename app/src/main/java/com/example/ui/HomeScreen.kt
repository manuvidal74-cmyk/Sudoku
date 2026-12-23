package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveGame
import com.example.data.GameRecord
import com.example.data.UiState
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSudokuBoardColors

@Composable
fun HomeScreen(
  userDisplayName: String,
  isGuestMode: Boolean,
  isOnline: Boolean,
  isSyncing: Boolean,
  pendingSyncCount: Int,
  activeGamesState: UiState<List<ActiveGame>>,
  gameRecordsState: UiState<List<GameRecord>>,
  isGenerating: Boolean,
  onStartNewGame: (SudokuDifficulty) -> Unit,
  onResumeGame: (ActiveGame) -> Unit,
  onConnectGoogle: () -> Unit,
  onManualSync: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val activeGames = (activeGamesState as? UiState.Success)?.data.orEmpty()
  val gameRecords = (gameRecordsState as? UiState.Success)?.data.orEmpty()

  val activeByDifficulty = activeGames.associateBy { SudokuDifficulty.fromRaw(it.difficulty) }
  val bestTimeByDifficulty = SudokuDifficulty.entries.associateWith { diff ->
    gameRecords
      .filter { it.won && SudokuDifficulty.fromRaw(it.difficulty) == diff }
      .minOfOrNull { it.elapsedSeconds }
  }
  val latestActive = activeGames.maxByOrNull { it.updatedAt?.seconds ?: 0L }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 640.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            if (!isGuestMode && userDisplayName.isNotBlank()) {
              Text(
                text = userDisplayName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            } else if (isGuestMode) {
              Text(
                text = stringResource(R.string.offline_banner_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
          }

          if (isGuestMode) {
            OutlinedButton(
              onClick = onConnectGoogle,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("connect_google_header_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_connect_google))
            }
          } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = onManualSync,
                modifier = Modifier.testTag("sync_status_button"),
              ) {
                if (isSyncing) {
                  CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                  Icon(
                    imageVector = when {
                      !isOnline -> Icons.Filled.CloudOff
                      pendingSyncCount > 0 -> Icons.Filled.CloudSync
                      else -> Icons.Filled.CloudDone
                    },
                    contentDescription = stringResource(R.string.status_cloud_synced),
                    tint = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                  )
                }
              }
              IconButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Logout,
                  contentDescription = stringResource(R.string.cd_sign_out),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      if (isGuestMode || !isOnline || pendingSyncCount > 0) {
        item {
          SyncStatusBanner(
            isGuestMode = isGuestMode,
            isOnline = isOnline,
            isSyncing = isSyncing,
            pendingSyncCount = pendingSyncCount,
            onConnectGoogle = onConnectGoogle,
            onManualSync = onManualSync,
          )
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(24.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(176.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.img_sudoku_hero),
              contentDescription = stringResource(R.string.cd_hero_banner),
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp)),
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(
                      Color.Black.copy(alpha = 0.08f),
                      Color.Black.copy(alpha = 0.72f),
                    )
                  )
                ),
            )
            Column(
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp),
            ) {
              Text(
                text = stringResource(R.string.hero_title),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.hero_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
              )
            }
          }
        }
      }

      if (latestActive != null) {
        item {
          val diff = SudokuDifficulty.fromRaw(latestActive.difficulty)
          val filled = latestActive.board.count { it in '1'..'9' }
          val progress = (filled / 81f).coerceIn(0f, 1f)

          Text(
            text = stringResource(R.string.continue_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("continue_featured_card"),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = difficultyLabel(diff),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "$filled/81 casillas · ${SudokuEngine.formatDuration(latestActive.elapsedSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                  )
                }
                Button(
                  onClick = { onResumeGame(latestActive) },
                  enabled = !isGenerating,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.testTag("continue_featured_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(text = stringResource(R.string.action_continue))
                }
              }
              LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f),
              )
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.levels_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (isGenerating) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
            )
          }
        }
      }

      items(SudokuDifficulty.entries, key = { it.docId }) { difficulty ->
        DifficultyCard(
          difficulty = difficulty,
          activeGame = activeByDifficulty[difficulty],
          bestTimeSeconds = bestTimeByDifficulty[difficulty],
          isGenerating = isGenerating,
          onStartNew = { onStartNewGame(difficulty) },
          onResume = { active -> onResumeGame(active) },
        )
      }

      item {
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

@Composable
private fun SyncStatusBanner(
  isGuestMode: Boolean,
  isOnline: Boolean,
  isSyncing: Boolean,
  pendingSyncCount: Int,
  onConnectGoogle: () -> Unit,
  onManualSync: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.secondaryContainer,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("offline_sync_banner"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (isOnline) Icons.Filled.CloudSync else Icons.Filled.CloudOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.size(22.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = when {
            isSyncing -> stringResource(R.string.sync_in_progress)
            isGuestMode -> stringResource(R.string.offline_banner_title)
            !isOnline -> stringResource(R.string.offline_banner_title)
            else -> stringResource(R.string.pending_sync_count_format, pendingSyncCount)
          },
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = if (isGuestMode) {
            stringResource(R.string.offline_guest_subtitle)
          } else {
            stringResource(R.string.offline_signed_in_subtitle)
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
        )
      }
      if (isGuestMode && isOnline) {
        Button(
          onClick = onConnectGoogle,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("connect_google_banner_button"),
        ) {
          Text(stringResource(R.string.action_connect_google))
        }
      } else if (!isGuestMode && isOnline && pendingSyncCount > 0 && !isSyncing) {
        OutlinedButton(
          onClick = onManualSync,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(48.dp),
        ) {
          Text("Sincronizar")
        }
      }
    }
  }
}

@Composable
private fun DifficultyCard(
  difficulty: SudokuDifficulty,
  activeGame: ActiveGame?,
  bestTimeSeconds: Long?,
  isGenerating: Boolean,
  onStartNew: () -> Unit,
  onResume: (ActiveGame) -> Unit,
) {
  val boardColors = LocalSudokuBoardColors.current
  val (badgeBg, badgeFg) = when (difficulty) {
    SudokuDifficulty.EASY -> boardColors.easyBadgeBg to boardColors.easyBadgeFg
    SudokuDifficulty.MEDIUM -> boardColors.mediumBadgeBg to boardColors.mediumBadgeFg
    SudokuDifficulty.HARD -> boardColors.hardBadgeBg to boardColors.hardBadgeFg
    SudokuDifficulty.EXPERT -> boardColors.expertBadgeBg to boardColors.expertBadgeFg
  }

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("level_card_${difficulty.docId}"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = badgeBg,
          shape = RoundedCornerShape(10.dp),
        ) {
          Text(
            text = difficultyLabel(difficulty),
            style = MaterialTheme.typography.labelLarge,
            color = badgeFg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = if (bestTimeSeconds != null) Icons.Filled.EmojiEvents else Icons.Filled.Timer,
            contentDescription = null,
            tint = if (bestTimeSeconds != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (bestTimeSeconds != null) {
              stringResource(R.string.best_time_format, SudokuEngine.formatDuration(bestTimeSeconds))
            } else {
              stringResource(R.string.no_best_time)
            },
            style = MaterialTheme.typography.labelMedium,
            fontFamily = if (bestTimeSeconds != null) JetBrainsMonoFamily else MaterialTheme.typography.labelMedium.fontFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = difficultyDescription(difficulty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(R.string.clues_count_format, difficulty.cluesCount),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (activeGame != null) {
          Button(
            onClick = { onResume(activeGame) },
            enabled = !isGenerating,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("resume_${difficulty.docId}_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "${stringResource(R.string.action_continue)} (${SudokuEngine.formatDuration(activeGame.elapsedSeconds)})",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = onStartNew,
            enabled = !isGenerating,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .height(48.dp)
              .testTag("new_${difficulty.docId}_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.action_new_game))
          }
        } else {
          Button(
            onClick = onStartNew,
            enabled = !isGenerating,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("play_${difficulty.docId}_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.action_new_game))
          }
        }
      }
    }
  }
}

@Composable
fun difficultyLabel(difficulty: SudokuDifficulty): String = when (difficulty) {
  SudokuDifficulty.EASY -> stringResource(R.string.level_easy)
  SudokuDifficulty.MEDIUM -> stringResource(R.string.level_medium)
  SudokuDifficulty.HARD -> stringResource(R.string.level_hard)
  SudokuDifficulty.EXPERT -> stringResource(R.string.level_expert)
}

@Composable
fun difficultyDescription(difficulty: SudokuDifficulty): String = when (difficulty) {
  SudokuDifficulty.EASY -> stringResource(R.string.level_easy_desc)
  SudokuDifficulty.MEDIUM -> stringResource(R.string.level_medium_desc)
  SudokuDifficulty.HARD -> stringResource(R.string.level_hard_desc)
  SudokuDifficulty.EXPERT -> stringResource(R.string.level_expert_desc)
}
