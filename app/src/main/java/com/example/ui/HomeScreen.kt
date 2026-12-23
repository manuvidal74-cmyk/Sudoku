package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.domain.StoryCampaign
import com.example.domain.StoryProgress
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import com.example.domain.SudokuVariant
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
  storyProgress: StoryProgress,
  isGenerating: Boolean,
  onStartNewGame: (SudokuDifficulty, SudokuVariant) -> Unit,
  onStartStoryStage: (Int) -> Unit,
  onResumeGame: (ActiveGame) -> Unit,
  onOpenStoryMode: () -> Unit,
  onConnectGoogle: () -> Unit,
  onManualSync: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedVariant by rememberSaveable { mutableStateOf(SudokuVariant.CLASSIC) }
  var selectedDifficulty by rememberSaveable { mutableStateOf(SudokuDifficulty.EASY) }
  var rulesSheetVariant by remember { mutableStateOf<SudokuVariant?>(null) }

  val activeGames = (activeGamesState as? UiState.Success)?.data.orEmpty()
  val gameRecords = (gameRecordsState as? UiState.Success)?.data.orEmpty()

  val freePlayActiveGames = remember(activeGames) {
    activeGames.filter { StoryCampaign.parseStageIdFromDocId(it.id) == null }
  }
  val storyActiveByStage = remember(activeGames) {
    activeGames.mapNotNull { game ->
      val sid = StoryCampaign.parseStageIdFromDocId(game.id)
      if (sid != null) sid to game else null
    }.toMap()
  }
  val activeVariantsWithSaves = remember(freePlayActiveGames) {
    freePlayActiveGames.map { SudokuVariant.fromRaw(it.variant) }.toSet()
  }
  val activeForSelectedVariant = remember(freePlayActiveGames, selectedVariant) {
    freePlayActiveGames
      .filter { SudokuVariant.fromRaw(it.variant) == selectedVariant }
      .associateBy { SudokuDifficulty.fromRaw(it.difficulty) }
  }
  val bestTimeByDifficulty = remember(gameRecords, selectedVariant) {
    SudokuDifficulty.entries.associateWith { diff ->
      gameRecords
        .filter {
          it.won &&
            SudokuVariant.fromRaw(it.variant) == selectedVariant &&
            SudokuDifficulty.fromRaw(it.difficulty) == diff
        }
        .minOfOrNull { it.elapsedSeconds }
    }
  }
  val latestFreeActive = remember(freePlayActiveGames) {
    freePlayActiveGames.maxByOrNull { it.updatedAt?.seconds ?: 0L }
  }

  val targetStoryStageId = remember(storyProgress, storyActiveByStage) {
    storyActiveByStage.keys.maxOrNull() ?: storyProgress.highestUnlockedStage
  }
  val targetStoryActive = storyActiveByStage[targetStoryStageId]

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
      item(key = "header") {
        GameHubHeader(
          userDisplayName = userDisplayName,
          isGuestMode = isGuestMode,
          isOnline = isOnline,
          isSyncing = isSyncing,
          pendingSyncCount = pendingSyncCount,
          onConnectGoogle = onConnectGoogle,
          onManualSync = onManualSync,
          onSignOut = onSignOut,
        )
      }

      if (latestFreeActive != null) {
        item(key = "continue_active") {
          ContinueActiveCard(
            activeGame = latestFreeActive,
            isGenerating = isGenerating,
            onResumeGame = onResumeGame,
          )
        }
      }

      item(key = "featured_story_hero") {
        FeaturedStoryHeroCard(
          storyProgress = storyProgress,
          targetStageId = targetStoryStageId,
          targetActiveGame = targetStoryActive,
          isGenerating = isGenerating,
          onStartStoryStage = { onStartStoryStage(targetStoryStageId) },
          onResumeGame = onResumeGame,
          onOpenStoryMode = onOpenStoryMode,
        )
      }

      item(key = "quick_play_console") {
        QuickPlayConsoleCard(
          selectedVariant = selectedVariant,
          selectedDifficulty = selectedDifficulty,
          activeVariantsWithSaves = activeVariantsWithSaves,
          activeForSelectedVariant = activeForSelectedVariant,
          bestTimeByDifficulty = bestTimeByDifficulty,
          isGenerating = isGenerating,
          onSelectVariant = { selectedVariant = it },
          onSelectDifficulty = { selectedDifficulty = it },
          onShowRules = { rulesSheetVariant = selectedVariant },
          onStartNewGame = { onStartNewGame(selectedDifficulty, selectedVariant) },
          onResumeGame = onResumeGame,
        )
      }

      item(key = "bottom_spacer") {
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
private fun GameHubHeader(
  userDisplayName: String,
  isGuestMode: Boolean,
  isOnline: Boolean,
  isSyncing: Boolean,
  pendingSyncCount: Int,
  onConnectGoogle: () -> Unit,
  onManualSync: () -> Unit,
  onSignOut: () -> Unit,
) {
  var showAccountMenu by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.weight(1f),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.GridOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
          )
        }
      }
      Column {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = when {
            isGuestMode -> stringResource(R.string.home_sync_local)
            userDisplayName.isNotBlank() -> userDisplayName
            else -> stringResource(R.string.home_sync_synced)
          },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val syncLabel = when {
        isSyncing -> "…"
        isGuestMode -> stringResource(R.string.action_connect_google)
        !isOnline -> stringResource(R.string.home_sync_offline)
        pendingSyncCount > 0 -> stringResource(R.string.home_sync_pending, pendingSyncCount)
        else -> stringResource(R.string.home_sync_synced)
      }
      val syncIcon = when {
        isGuestMode -> Icons.Filled.AccountCircle
        !isOnline -> Icons.Filled.CloudOff
        pendingSyncCount > 0 -> Icons.Filled.CloudSync
        else -> Icons.Filled.CloudDone
      }
      val syncContainer = when {
        isGuestMode -> MaterialTheme.colorScheme.primaryContainer
        !isOnline -> MaterialTheme.colorScheme.secondaryContainer
        pendingSyncCount > 0 -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
      }
      val syncContent = when {
        isGuestMode -> MaterialTheme.colorScheme.onPrimaryContainer
        !isOnline || pendingSyncCount > 0 -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.primary
      }

      Surface(
        onClick = if (isGuestMode) onConnectGoogle else onManualSync,
        shape = RoundedCornerShape(14.dp),
        color = syncContainer,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag(if (isGuestMode) "connect_google_header_button" else "sync_status_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (isSyncing) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = syncContent,
            )
          } else {
            Icon(
              imageVector = syncIcon,
              contentDescription = syncLabel,
              tint = syncContent,
              modifier = Modifier.size(18.dp),
            )
          }
          Text(
            text = syncLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = syncContent,
            maxLines = 1,
          )
        }
      }

      if (!isGuestMode) {
        Box {
          Surface(
            onClick = { showAccountMenu = true },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier
              .size(48.dp)
              .testTag("sign_out_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = stringResource(R.string.cd_sign_out),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
              )
            }
          }

          DropdownMenu(
            expanded = showAccountMenu,
            onDismissRequest = { showAccountMenu = false },
          ) {
            if (userDisplayName.isNotBlank()) {
              DropdownMenuItem(
                text = {
                  Text(
                    text = userDisplayName,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                onClick = { showAccountMenu = false },
                enabled = false,
              )
              HorizontalDivider()
            }
            DropdownMenuItem(
              text = { Text(stringResource(R.string.status_cloud_synced)) },
              leadingIcon = { Icon(Icons.Filled.Sync, contentDescription = null) },
              onClick = {
                showAccountMenu = false
                onManualSync()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.auth_sign_out)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
              onClick = {
                showAccountMenu = false
                onSignOut()
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FeaturedStoryHeroCard(
  storyProgress: StoryProgress,
  targetStageId: Int,
  targetActiveGame: ActiveGame?,
  isGenerating: Boolean,
  onStartStoryStage: () -> Unit,
  onResumeGame: (ActiveGame) -> Unit,
  onOpenStoryMode: () -> Unit,
) {
  val currentStage = StoryCampaign.stageById(targetStageId) ?: StoryCampaign.stages.first()
  val rank = storyProgress.rank

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("home_story_banner_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(126.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_sudoku_hero),
          contentDescription = stringResource(R.string.cd_hero_banner),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(
                  Color.Black.copy(alpha = 0.25f),
                  Color.Black.copy(alpha = 0.82f),
                )
              )
            ),
        )

        Surface(
          color = MaterialTheme.colorScheme.primary,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(14.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Nivel ${rank.level} · ${storyRankLabel(rank)}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }

        Column(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = stringResource(R.string.story_home_card_title, targetStageId),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${currentStage.title} · ${variantLabel(currentStage.variant)} (${difficultyLabel(currentStage.difficulty)})",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = {
            if (targetActiveGame != null) onResumeGame(targetActiveGame) else onStartStoryStage()
          },
          enabled = !isGenerating,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("home_story_play_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (targetActiveGame != null) {
              stringResource(R.string.story_resume_stage_cta, targetStageId)
            } else {
              stringResource(R.string.story_next_stage_cta, targetStageId)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onOpenStoryMode,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("home_story_map_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoStories,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.story_home_card_cta))
        }
      }
    }
  }
}

@Composable
private fun ContinueActiveCard(
  activeGame: ActiveGame,
  isGenerating: Boolean,
  onResumeGame: (ActiveGame) -> Unit,
) {
  val activeVar = SudokuVariant.fromRaw(activeGame.variant)
  val diff = SudokuDifficulty.fromRaw(activeGame.difficulty)
  val filled = remember(activeGame.board) { activeGame.board.count { it in '1'..'9' } }
  val totalActive = activeVar.activeCellsCount
  val progress = (filled / totalActive.toFloat()).coerceIn(0f, 1f)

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
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${stringResource(R.string.continue_section_title)} · ${variantLabel(activeVar)}",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${difficultyLabel(diff)} · $filled/$totalActive casillas · ${SudokuEngine.formatDuration(activeGame.elapsedSeconds)}",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Button(
          onClick = { onResumeGame(activeGame) },
          enabled = !isGenerating,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("continue_featured_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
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
        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
      )
    }
  }
}

@Composable
private fun QuickPlayConsoleCard(
  selectedVariant: SudokuVariant,
  selectedDifficulty: SudokuDifficulty,
  activeVariantsWithSaves: Set<SudokuVariant>,
  activeForSelectedVariant: Map<SudokuDifficulty, ActiveGame>,
  bestTimeByDifficulty: Map<SudokuDifficulty, Long?>,
  isGenerating: Boolean,
  onSelectVariant: (SudokuVariant) -> Unit,
  onSelectDifficulty: (SudokuDifficulty) -> Unit,
  onShowRules: () -> Unit,
  onStartNewGame: () -> Unit,
  onResumeGame: (ActiveGame) -> Unit,
) {
  val selectedActive = activeForSelectedVariant[selectedDifficulty]
  val diffRows = remember { SudokuDifficulty.entries.chunked(2) }

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("quick_play_console_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = stringResource(R.string.quick_play_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${variantLabel(selectedVariant)} · ${variantShortDescription(selectedVariant)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(
          onClick = onShowRules,
          modifier = Modifier
            .height(48.dp)
            .testTag("open_rules_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(R.string.rules_button_label))
        }
      }

      // 4-variant compact console selector
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        for (variant in SudokuVariant.entries) {
          val isSelected = variant == selectedVariant
          val hasSave = variant in activeVariantsWithSaves
          Surface(
            onClick = { onSelectVariant(variant) },
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            },
            border = if (isSelected) {
              BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            } else {
              null
            },
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 60.dp)
              .testTag("variant_card_${variant.id}"),
          ) {
            Box(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 4.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = variantIcon(variant),
                  contentDescription = null,
                  tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = variantLabel(variant),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (hasSave) {
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
                )
              }
            }
          }
        }
      }

      // 2x2 Difficulty Grid inside the same grouped console
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (rowDiffs in diffRows) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            for (difficulty in rowDiffs) {
              DifficultyGridTile(
                variant = selectedVariant,
                difficulty = difficulty,
                selected = difficulty == selectedDifficulty,
                activeGame = activeForSelectedVariant[difficulty],
                bestTimeSeconds = bestTimeByDifficulty[difficulty],
                onSelect = { onSelectDifficulty(difficulty) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      // Grouped primary launch footer
      AnimatedContent(
        targetState = Triple(selectedVariant, selectedDifficulty, selectedActive != null),
        label = "quick_play_cta_transition",
      ) { (variant, diff, hasActive) ->
        if (hasActive && selectedActive != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onResumeGame(selectedActive) },
              enabled = !isGenerating,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .testTag("resume_${variant.id}_${diff.docId}_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "${stringResource(R.string.action_continue)} (${SudokuEngine.formatDuration(selectedActive.elapsedSeconds)})",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            OutlinedButton(
              onClick = onStartNewGame,
              enabled = !isGenerating,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .height(50.dp)
                .testTag("new_${variant.id}_${diff.docId}_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.action_new_short))
            }
          }
        } else {
          Button(
            onClick = onStartNewGame,
            enabled = !isGenerating,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("play_${variant.id}_${diff.docId}_button"),
          ) {
            if (isGenerating) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(
                R.string.quick_play_start_format,
                variantLabel(variant),
                difficultyLabel(diff),
              ),
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DifficultyGridTile(
  variant: SudokuVariant,
  difficulty: SudokuDifficulty,
  selected: Boolean,
  activeGame: ActiveGame?,
  bestTimeSeconds: Long?,
  onSelect: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val boardColors = LocalSudokuBoardColors.current
  val (badgeBg, badgeFg) = when (difficulty) {
    SudokuDifficulty.EASY -> boardColors.easyBadgeBg to boardColors.easyBadgeFg
    SudokuDifficulty.MEDIUM -> boardColors.mediumBadgeBg to boardColors.mediumBadgeFg
    SudokuDifficulty.HARD -> boardColors.hardBadgeBg to boardColors.hardBadgeFg
    SudokuDifficulty.EXPERT -> boardColors.expertBadgeBg to boardColors.expertBadgeFg
  }

  val cluesHint = when (variant) {
    SudokuVariant.CLASSIC -> stringResource(R.string.clues_count_format, difficulty.cluesCount)
    SudokuVariant.IRREGULAR -> {
      val irregularClues = when (difficulty) {
        SudokuDifficulty.EASY -> 39
        SudokuDifficulty.MEDIUM -> 32
        SudokuDifficulty.HARD -> 26
        SudokuDifficulty.EXPERT -> 21
      }
      stringResource(R.string.clues_count_format, irregularClues)
    }
    SudokuVariant.KILLER -> when (difficulty) {
      SudokuDifficulty.EASY -> stringResource(R.string.killer_clues_format, 18)
      SudokuDifficulty.MEDIUM -> stringResource(R.string.killer_clues_format, 8)
      SudokuDifficulty.HARD, SudokuDifficulty.EXPERT -> stringResource(R.string.killer_no_clues_format)
    }
    SudokuVariant.SAMURAI -> {
      val samuraiClues = when (difficulty) {
        SudokuDifficulty.EASY -> 200
        SudokuDifficulty.MEDIUM -> 165
        SudokuDifficulty.HARD -> 135
        SudokuDifficulty.EXPERT -> 112
      }
      stringResource(R.string.samurai_clues_format, samuraiClues)
    }
  }

  Surface(
    onClick = onSelect,
    shape = RoundedCornerShape(16.dp),
    color = if (selected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    },
    border = if (selected) {
      BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
      BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    },
    modifier = modifier
      .heightIn(min = 82.dp)
      .testTag("level_card_${variant.id}_${difficulty.docId}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = badgeBg,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = difficultyLabel(difficulty),
            style = MaterialTheme.typography.labelMedium,
            color = badgeFg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        if (activeGame != null) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary),
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (bestTimeSeconds != null) {
          Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = SudokuEngine.formatDuration(bestTimeSeconds),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        } else {
          Text(
            text = stringResource(R.string.no_best_time),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Text(
        text = cluesHint,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private fun variantIcon(variant: SudokuVariant): ImageVector = when (variant) {
  SudokuVariant.CLASSIC -> Icons.Filled.GridOn
  SudokuVariant.KILLER -> Icons.Filled.Calculate
  SudokuVariant.IRREGULAR -> Icons.Filled.Extension
  SudokuVariant.SAMURAI -> Icons.Filled.Dashboard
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
