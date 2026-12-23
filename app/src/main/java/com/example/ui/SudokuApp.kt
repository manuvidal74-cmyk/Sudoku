package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.NetworkMonitor
import com.example.data.SudokuRepository
import com.example.data.local.SudokuDatabase
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class AppTab {
  PLAY,
  STORY,
  STATS,
}

@Composable
fun SudokuApp(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  var isOfflineGuest by rememberSaveable { mutableStateOf(false) }

  val user = currentUser
  if (user == null && !isOfflineGuest) {
    AuthScreen(
      onAuthSuccess = { isOfflineGuest = false },
      onPlayOffline = { isOfflineGuest = true },
    )
  } else {
    val effectiveUid = user?.uid
    val sessionKey = effectiveUid ?: "offline_guest"
    key(sessionKey) {
      MainSudokuContent(
        currentUserId = effectiveUid,
        sessionKey = sessionKey,
        userDisplayName = user?.displayName ?: user?.email.orEmpty(),
        isGuestMode = user == null,
        onSignedOut = { isOfflineGuest = false },
        onSignedInFromGuest = { isOfflineGuest = false },
      )
    }
  }
}

@Composable
private fun MainSudokuContent(
  currentUserId: String?,
  sessionKey: String,
  userDisplayName: String,
  isGuestMode: Boolean,
  onSignedOut: () -> Unit,
  onSignedInFromGuest: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val networkMonitor = remember(context) { NetworkMonitor(context) }

  DisposableEffect(networkMonitor) {
    onDispose { networkMonitor.unregister() }
  }

  val viewModel: SudokuViewModel = viewModel(
    key = sessionKey,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        val dao = SudokuDatabase.getInstance(app).sudokuDao()
        SudokuViewModel(
          repository = SudokuRepository(db),
          dao = dao,
          networkMonitor = networkMonitor,
          currentUserId = currentUserId,
        )
      }
    },
  )

  val activeGamesState by viewModel.activeGamesState.collectAsStateWithLifecycle()
  val gameRecordsState by viewModel.gameRecordsState.collectAsStateWithLifecycle()
  val storyProgress by viewModel.storyProgressState.collectAsStateWithLifecycle()
  val boardState by viewModel.boardState.collectAsStateWithLifecycle()
  val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
  val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
  val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
  val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

  var currentTab by rememberSaveable { mutableStateOf(AppTab.PLAY) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.dismissMessage()
    }
  }

  val connectGoogle: () -> Unit = {
    onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = onSignedInFromGuest,
      onAuthError = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
      },
      scope = scope,
      onAuthCancelled = {
        scope.launch {
          snackbarHostState.showSnackbar(context.getString(R.string.auth_error_cancelled))
        }
      },
    )
  }

  val activeBoard = boardState
  val showBottomOrRailNav = activeBoard == null

  if (activeBoard == null && currentTab != AppTab.PLAY) {
    BackHandler { currentTab = AppTab.PLAY }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = showBottomOrRailNav && maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (showBottomOrRailNav && !useRail) {
          NavigationBar {
            NavigationBarItem(
              selected = currentTab == AppTab.PLAY,
              onClick = { currentTab = AppTab.PLAY },
              icon = {
                Icon(
                  imageVector = if (currentTab == AppTab.PLAY) Icons.Filled.GridOn else Icons.Outlined.GridOn,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_play)) },
              modifier = Modifier.testTag("nav_play"),
            )
            NavigationBarItem(
              selected = currentTab == AppTab.STORY,
              onClick = { currentTab = AppTab.STORY },
              icon = {
                Icon(
                  imageVector = if (currentTab == AppTab.STORY) Icons.Filled.AutoStories else Icons.Outlined.AutoStories,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_story)) },
              modifier = Modifier.testTag("nav_story"),
            )
            NavigationBarItem(
              selected = currentTab == AppTab.STATS,
              onClick = { currentTab = AppTab.STATS },
              icon = {
                Icon(
                  imageVector = if (currentTab == AppTab.STATS) Icons.Filled.Insights else Icons.Outlined.Insights,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_stats)) },
              modifier = Modifier.testTag("nav_stats"),
            )
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useRail) {
          NavigationRail {
            NavigationRailItem(
              selected = currentTab == AppTab.PLAY,
              onClick = { currentTab = AppTab.PLAY },
              icon = {
                Icon(
                  imageVector = if (currentTab == AppTab.PLAY) Icons.Filled.GridOn else Icons.Outlined.GridOn,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_play)) },
              modifier = Modifier.testTag("nav_rail_play"),
            )
            NavigationRailItem(
              selected = currentTab == AppTab.STORY,
              onClick = { currentTab = AppTab.STORY },
              icon = {
                Icon(
                  imageVector = if (currentTab == AppTab.STORY) Icons.Filled.AutoStories else Icons.Outlined.AutoStories,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_story)) },
              modifier = Modifier.testTag("nav_rail_story"),
            )
            NavigationRailItem(
              selected = currentTab == AppTab.STATS,
              onClick = { currentTab = AppTab.STATS },
              icon = {
                Icon(
                  imageVector = if (currentTab == AppTab.STATS) Icons.Filled.Insights else Icons.Outlined.Insights,
                  contentDescription = null,
                )
              },
              label = { Text(stringResource(R.string.nav_stats)) },
              modifier = Modifier.testTag("nav_rail_stats"),
            )
          }
        }

        if (activeBoard != null) {
          SudokuBoardScreen(
            state = activeBoard,
            elapsedSecondsFlow = viewModel.elapsedSeconds,
            onSelectCell = viewModel::selectCell,
            onSelectSamuraiSubgrid = viewModel::selectSamuraiSubgrid,
            onToggleSamuraiOverview = viewModel::toggleSamuraiOverview,
            onInputDigit = viewModel::inputDigit,
            onErase = viewModel::eraseCell,
            onUndo = viewModel::undo,
            onToggleNotes = viewModel::toggleNotesMode,
            onHint = viewModel::useHint,
            onTogglePause = viewModel::togglePause,
            onContinueAfterMistakes = viewModel::continueAfterMistakes,
            onStartNewGame = viewModel::startNewGame,
            onStartStoryStage = viewModel::startStoryStage,
            onBack = viewModel::exitBoard,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Crossfade(
            targetState = currentTab,
            label = "main_tab_crossfade",
            modifier = Modifier.fillMaxSize(),
          ) { tab ->
            when (tab) {
              AppTab.PLAY -> HomeScreen(
                userDisplayName = userDisplayName,
                isGuestMode = isGuestMode,
                isOnline = isOnline,
                isSyncing = isSyncing,
                pendingSyncCount = pendingSyncCount,
                activeGamesState = activeGamesState,
                gameRecordsState = gameRecordsState,
                storyProgress = storyProgress,
                isGenerating = isGenerating,
                onStartNewGame = viewModel::startNewGame,
                onStartStoryStage = viewModel::startStoryStage,
                onResumeGame = viewModel::resumeGame,
                onOpenStoryMode = { currentTab = AppTab.STORY },
                onConnectGoogle = connectGoogle,
                onManualSync = viewModel::triggerManualSync,
                onSignOut = {
                  signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onSignedOut,
                  )
                },
                modifier = Modifier.fillMaxSize(),
              )

              AppTab.STORY -> StoryScreen(
                storyProgress = storyProgress,
                activeGamesState = activeGamesState,
                isGenerating = isGenerating,
                onStartStoryStage = viewModel::startStoryStage,
                onResumeGame = viewModel::resumeGame,
                modifier = Modifier.fillMaxSize(),
              )

              AppTab.STATS -> StatsScreen(
                gameRecordsState = gameRecordsState,
                onClearHistory = viewModel::clearHistory,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }
      }
    }
  }
}
