package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveGame
import com.example.data.GameRecord
import com.example.data.NetworkMonitor
import com.example.data.SudokuRepository
import com.example.data.UiState
import com.example.data.local.LocalActiveGameEntity
import com.example.data.local.LocalGameRecordEntity
import com.example.data.local.SudokuDao
import com.example.data.local.notesArrayToCsv
import com.example.data.local.notesCsvToList
import com.example.data.local.toActiveGame
import com.example.data.local.toDomain
import com.example.data.local.toGameRecord
import com.example.data.local.toLocalEntity
import com.example.domain.KillerCage
import com.example.domain.SamuraiSubgrid
import com.example.domain.StoryCampaign
import com.example.domain.StoryProgress
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
import com.example.domain.SudokuVariant
import com.example.domain.SudokuVariantsEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class MoveSnapshot(
  val board: IntArray,
  val notes: IntArray,
)

@Immutable
data class BoardUiState(
  val variant: SudokuVariant,
  val difficulty: SudokuDifficulty,
  val activeDocId: String,
  val puzzle: IntArray,
  val solution: IntArray,
  val board: IntArray,
  val notes: IntArray,
  val layoutData: String = "",
  val killerCages: List<KillerCage> = emptyList(),
  val irregularRegions: IntArray? = null,
  val activeSamuraiSubgrid: SamuraiSubgrid = SamuraiSubgrid.CENTER,
  val samuraiOverviewMode: Boolean = false,
  val selectedIndex: Int = -1,
  val isNotesMode: Boolean = false,
  val elapsedSeconds: Long = 0L,
  val mistakes: Long = 0L,
  val hintsUsed: Long = 0L,
  val isPaused: Boolean = false,
  val isCompleted: Boolean = false,
  val isFailedThreeMistakes: Boolean = false,
  val continuedAfterMistakes: Boolean = false,
  val lastScore: Long = 0L,
  val canUndo: Boolean = false,
  val storyStageId: Int? = null,
  val storyEarnedStars: Int = 0,
  val storyEarnedXp: Long = 0L,
  val storyUnlockedNextStage: Int? = null,
) {
  val conflicts: Set<Int> by lazy {
    SudokuEngine.computeConflicts(
      board = board,
      variant = variant,
      cages = killerCages,
      regions = irregularRegions,
    )
  }

  val digitCounts: IntArray by lazy {
    SudokuEngine.computeDigitCounts(board, variant)
  }

  val activePadDigitCounts: IntArray by lazy {
    if (variant == SudokuVariant.SAMURAI && !samuraiOverviewMode) {
      SudokuVariantsEngine.extractSamuraiSubgridCounts(board, activeSamuraiSubgrid)
    } else {
      digitCounts
    }
  }

  val maxDigitOccurrencesForPad: Int
    get() = if (variant == SudokuVariant.SAMURAI && samuraiOverviewMode) 45 else 9

  val cellToCageIndex: IntArray by lazy {
    val map = IntArray(81) { -1 }
    for (gIdx in killerCages.indices) {
      for (cell in killerCages[gIdx].cells) {
        if (cell in 0..80) map[cell] = gIdx
      }
    }
    map
  }

  val activeCellsFilledCount: Int by lazy {
    var count = 0
    for (i in 0 until variant.totalCells) {
      if (variant == SudokuVariant.SAMURAI && !SudokuVariantsEngine.isSamuraiActiveIndex(i)) continue
      if (board[i] in 1..9) count++
    }
    count
  }

  fun isCellWrong(index: Int): Boolean {
    if (index !in board.indices) return false
    val v = board[index]
    if (v <= 0 || puzzle[index] > 0) return false
    return v != solution[index] || conflicts.contains(index)
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is BoardUiState) return false
    return variant == other.variant &&
      difficulty == other.difficulty &&
      activeDocId == other.activeDocId &&
      puzzle.contentEquals(other.puzzle) &&
      solution.contentEquals(other.solution) &&
      board.contentEquals(other.board) &&
      notes.contentEquals(other.notes) &&
      layoutData == other.layoutData &&
      killerCages == other.killerCages &&
      (irregularRegions contentEquals other.irregularRegions) &&
      activeSamuraiSubgrid == other.activeSamuraiSubgrid &&
      samuraiOverviewMode == other.samuraiOverviewMode &&
      selectedIndex == other.selectedIndex &&
      isNotesMode == other.isNotesMode &&
      elapsedSeconds == other.elapsedSeconds &&
      mistakes == other.mistakes &&
      hintsUsed == other.hintsUsed &&
      isPaused == other.isPaused &&
      isCompleted == other.isCompleted &&
      isFailedThreeMistakes == other.isFailedThreeMistakes &&
      continuedAfterMistakes == other.continuedAfterMistakes &&
      lastScore == other.lastScore &&
      canUndo == other.canUndo &&
      storyStageId == other.storyStageId &&
      storyEarnedStars == other.storyEarnedStars &&
      storyEarnedXp == other.storyEarnedXp &&
      storyUnlockedNextStage == other.storyUnlockedNextStage
  }

  override fun hashCode(): Int {
    var result = variant.hashCode()
    result = 31 * result + difficulty.hashCode()
    result = 31 * result + activeDocId.hashCode()
    result = 31 * result + puzzle.contentHashCode()
    result = 31 * result + solution.contentHashCode()
    result = 31 * result + board.contentHashCode()
    result = 31 * result + notes.contentHashCode()
    result = 31 * result + layoutData.hashCode()
    result = 31 * result + killerCages.hashCode()
    result = 31 * result + (irregularRegions?.contentHashCode() ?: 0)
    result = 31 * result + activeSamuraiSubgrid.hashCode()
    result = 31 * result + samuraiOverviewMode.hashCode()
    result = 31 * result + selectedIndex
    result = 31 * result + isNotesMode.hashCode()
    result = 31 * result + elapsedSeconds.hashCode()
    result = 31 * result + mistakes.hashCode()
    result = 31 * result + hintsUsed.hashCode()
    result = 31 * result + isPaused.hashCode()
    result = 31 * result + isCompleted.hashCode()
    result = 31 * result + isFailedThreeMistakes.hashCode()
    result = 31 * result + continuedAfterMistakes.hashCode()
    result = 31 * result + lastScore.hashCode()
    result = 31 * result + canUndo.hashCode()
    result = 31 * result + (storyStageId ?: 0)
    result = 31 * result + storyEarnedStars
    result = 31 * result + storyEarnedXp.hashCode()
    result = 31 * result + (storyUnlockedNextStage ?: 0)
    return result
  }
}

class SudokuViewModel(
  private val repository: SudokuRepository,
  private val dao: SudokuDao,
  private val networkMonitor: NetworkMonitor,
  private val currentUserId: String?,
) : ViewModel() {

  val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

  private val localActiveFlow: Flow<List<LocalActiveGameEntity>> = dao.observeActiveGames()
  private val localRecordsFlow: Flow<List<LocalGameRecordEntity>> = dao.observeGameRecords()
  private val localStoryFlow = dao.observeStoryProgress()

  val storyProgressState: StateFlow<StoryProgress> = if (currentUserId == null) {
    localStoryFlow
      .map { it?.toDomain() ?: StoryProgress() }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(StoryProgress())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = StoryProgress(),
      )
  } else {
    combine(
      repository.observeStoryProgress(currentUserId).catch { error ->
        if (error is CancellationException) throw error
        emit(null)
      },
      localStoryFlow,
    ) { remote, local ->
      val localDomain = local?.toDomain()
      when {
        remote != null && localDomain != null -> StoryCampaign.merge(remote, localDomain)
        remote != null -> remote
        localDomain != null -> localDomain
        else -> StoryProgress()
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = StoryProgress(),
    )
  }

  val pendingSyncCount: StateFlow<Int> = combine(
    localActiveFlow,
    localRecordsFlow,
    localStoryFlow,
  ) { actives, records, story ->
    actives.count { it.pendingSync } +
      records.count { it.pendingSync } +
      if (story?.pendingSync == true) 1 else 0
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000L),
    initialValue = 0,
  )

  val activeGamesState: StateFlow<UiState<List<ActiveGame>>> = if (currentUserId == null) {
    localActiveFlow
      .map<List<LocalActiveGameEntity>, UiState<List<ActiveGame>>> { list ->
        UiState.Success(list.map { it.toActiveGame() })
      }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(UiState.Error(error.message ?: "Error al cargar partidas locales"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )
  } else {
    combine(
      repository.observeActiveGames(currentUserId),
      localActiveFlow,
    ) { remote, local ->
      val merged = LinkedHashMap<String, ActiveGame>()
      for (item in remote) {
        val key = item.id.ifBlank {
          SudokuVariant.fromRaw(item.variant).activeGameDocId(SudokuDifficulty.fromRaw(item.difficulty))
        }
        merged[key] = item
      }
      for (entity in local) {
        if (entity.pendingSync || !merged.containsKey(entity.difficultyId)) {
          merged[entity.difficultyId] = entity.toActiveGame()
        }
      }
      UiState.Success(merged.values.toList()) as UiState<List<ActiveGame>>
    }.catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      emit(UiState.Error(rootError.message ?: "Error al cargar las partidas guardadas"))
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = UiState.Loading,
    )
  }

  val gameRecordsState: StateFlow<UiState<List<GameRecord>>> = if (currentUserId == null) {
    localRecordsFlow
      .map<List<LocalGameRecordEntity>, UiState<List<GameRecord>>> { list ->
        UiState.Success(list.map { it.toGameRecord() })
      }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(UiState.Error(error.message ?: "Error al cargar el historial local"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )
  } else {
    combine(
      repository.observeGameRecords(currentUserId),
      localRecordsFlow,
    ) { remote, local ->
      val pendingLocal = local.filter { it.pendingSync }.map { it.toGameRecord() }
      val combined = (pendingLocal + remote).sortedByDescending { it.createdAt?.seconds ?: 0L }
      UiState.Success(combined) as UiState<List<GameRecord>>
    }.catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      emit(UiState.Error(rootError.message ?: "Error al cargar el historial"))
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = UiState.Loading,
    )
  }

  private val _boardState = MutableStateFlow<BoardUiState?>(null)
  val boardState: StateFlow<BoardUiState?> = _boardState.asStateFlow()

  private val _elapsedSeconds = MutableStateFlow(0L)
  val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

  private val _isGenerating = MutableStateFlow(false)
  val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

  private val _isSyncing = MutableStateFlow(false)
  val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val undoStack = ArrayDeque<MoveSnapshot>()
  private val syncMutex = Mutex()
  private var timerJob: Job? = null

  init {
    if (currentUserId != null) {
      viewModelScope.launch {
        networkMonitor.isOnline.collect { online ->
          if (online) {
            syncPendingToCloud(currentUserId)
          }
        }
      }
    }
  }

  fun startNewGame(
    difficulty: SudokuDifficulty,
    variant: SudokuVariant = SudokuVariant.CLASSIC,
  ) {
    startGameInternal(
      difficulty = difficulty,
      variant = variant,
      storyStageId = null,
    )
  }

  fun startStoryStage(stageId: Int) {
    val stage = StoryCampaign.stageById(stageId) ?: return
    val currentProgress = storyProgressState.value
    if (!currentProgress.isUnlocked(stage.id)) return
    startGameInternal(
      difficulty = stage.difficulty,
      variant = stage.variant,
      storyStageId = stage.id,
    )
  }

  private fun startGameInternal(
    difficulty: SudokuDifficulty,
    variant: SudokuVariant,
    storyStageId: Int?,
  ) {
    if (_isGenerating.value) return
    _isGenerating.value = true
    undoStack.clear()

    viewModelScope.launch {
      try {
        val generated = withContext(Dispatchers.Default) {
          SudokuEngine.generatePuzzle(difficulty = difficulty, variant = variant)
        }
        val total = variant.totalCells
        val puzzleGrid = SudokuEngine.stringToGrid(generated.puzzle, total)
        val solutionGrid = SudokuEngine.stringToGrid(generated.solution, total)
        val initialNotes = IntArray(total)
        val killerCages = if (variant == SudokuVariant.KILLER) {
          SudokuVariantsEngine.decodeKillerCages(generated.layoutData)
        } else emptyList()
        val irregularRegions = if (variant == SudokuVariant.IRREGULAR) {
          SudokuVariantsEngine.decodeIrregularRegions(generated.layoutData)
        } else null
        val docId = storyStageId?.let { StoryCampaign.stageDocId(it) } ?: variant.activeGameDocId(difficulty)
        val initialSelected = firstSelectableIndex(variant, puzzleGrid, SamuraiSubgrid.CENTER)

        _elapsedSeconds.value = 0L
        _boardState.value = BoardUiState(
          variant = variant,
          difficulty = difficulty,
          activeDocId = docId,
          puzzle = puzzleGrid,
          solution = solutionGrid,
          board = puzzleGrid.copyOf(),
          notes = initialNotes,
          layoutData = generated.layoutData,
          killerCages = killerCages,
          irregularRegions = irregularRegions,
          activeSamuraiSubgrid = SamuraiSubgrid.CENTER,
          samuraiOverviewMode = false,
          selectedIndex = initialSelected,
          elapsedSeconds = 0L,
          storyStageId = storyStageId,
        )
        startTimer()

        val notesLongs = initialNotes.map { it.toLong() }
        val uid = currentUserId
        if (uid != null && networkMonitor.isOnline.value) {
          val saveResult = repository.createActiveGame(
            userId = uid,
            variant = variant,
            difficulty = difficulty,
            puzzle = generated.puzzle,
            solution = generated.solution,
            board = generated.puzzle,
            layoutData = generated.layoutData,
            notes = notesLongs,
            docId = docId,
          )
          if (saveResult.isSuccess) {
            dao.deleteActiveGame(docId)
          } else {
            saveActiveGameLocally(
              docId = docId,
              variant = variant,
              difficulty = difficulty,
              puzzle = generated.puzzle,
              solution = generated.solution,
              board = generated.puzzle,
              layoutData = generated.layoutData,
              notes = initialNotes,
              elapsedSeconds = 0L,
              mistakes = 0L,
              hintsUsed = 0L,
              pendingSync = true,
            )
          }
        } else {
          saveActiveGameLocally(
            docId = docId,
            variant = variant,
            difficulty = difficulty,
            puzzle = generated.puzzle,
            solution = generated.solution,
            board = generated.puzzle,
            layoutData = generated.layoutData,
            notes = initialNotes,
            elapsedSeconds = 0L,
            mistakes = 0L,
            hintsUsed = 0L,
            pendingSync = true,
          )
        }
      } finally {
        _isGenerating.value = false
      }
    }
  }

  fun resumeGame(activeGame: ActiveGame) {
    undoStack.clear()
    val variant = SudokuVariant.fromRaw(activeGame.variant)
    val difficulty = SudokuDifficulty.fromRaw(activeGame.difficulty)
    val docId = activeGame.id.ifBlank { variant.activeGameDocId(difficulty) }
    val storyStageId = StoryCampaign.parseStageIdFromDocId(docId)
    val total = variant.totalCells
    val puzzleGrid = SudokuEngine.stringToGrid(activeGame.puzzle, total)
    val solutionGrid = SudokuEngine.stringToGrid(activeGame.solution, total)
    val boardGrid = SudokuEngine.stringToGrid(activeGame.board, total)
    val notesArr = IntArray(total) { idx ->
      activeGame.notes.getOrNull(idx)?.toInt() ?: 0
    }
    val killerCages = if (variant == SudokuVariant.KILLER) {
      SudokuVariantsEngine.decodeKillerCages(activeGame.layoutData)
    } else emptyList()
    val irregularRegions = if (variant == SudokuVariant.IRREGULAR) {
      SudokuVariantsEngine.decodeIrregularRegions(activeGame.layoutData)
    } else null

    _elapsedSeconds.value = activeGame.elapsedSeconds
    _boardState.value = BoardUiState(
      variant = variant,
      difficulty = difficulty,
      activeDocId = docId,
      puzzle = puzzleGrid,
      solution = solutionGrid,
      board = boardGrid,
      notes = notesArr,
      layoutData = activeGame.layoutData,
      killerCages = killerCages,
      irregularRegions = irregularRegions,
      activeSamuraiSubgrid = SamuraiSubgrid.CENTER,
      samuraiOverviewMode = false,
      selectedIndex = firstSelectableIndex(variant, boardGrid, SamuraiSubgrid.CENTER),
      elapsedSeconds = activeGame.elapsedSeconds,
      mistakes = activeGame.mistakes,
      hintsUsed = activeGame.hintsUsed,
      isPaused = false,
      continuedAfterMistakes = activeGame.mistakes >= 3L,
      storyStageId = storyStageId,
    )
    startTimer()
  }

  fun selectCell(index: Int) {
    _boardState.update { state ->
      if (state == null || state.isPaused || state.isCompleted || state.isFailedThreeMistakes) return@update state
      val maxIdx = state.variant.totalCells - 1
      if (index !in 0..maxIdx) return@update state
      if (state.variant == SudokuVariant.SAMURAI && !SudokuVariantsEngine.isSamuraiActiveIndex(index)) {
        return@update state
      }
      var nextSubgrid = state.activeSamuraiSubgrid
      if (state.variant == SudokuVariant.SAMURAI && state.samuraiOverviewMode) {
        val gr = index / 21
        val gc = index % 21
        if (!nextSubgrid.containsGlobal(gr, gc)) {
          nextSubgrid = SamuraiSubgrid.entries.firstOrNull { it.containsGlobal(gr, gc) } ?: nextSubgrid
        }
      }
      state.copy(
        selectedIndex = index,
        activeSamuraiSubgrid = nextSubgrid,
      )
    }
  }

  fun selectSamuraiSubgrid(subgrid: SamuraiSubgrid) {
    _boardState.update { state ->
      if (state == null || state.variant != SudokuVariant.SAMURAI) return@update state
      val cur = state.selectedIndex
      val keepSelected = cur in 0 until 441 && subgrid.containsGlobal(cur / 21, cur % 21)
      val nextSel = if (keepSelected) cur else firstSelectableIndex(SudokuVariant.SAMURAI, state.board, subgrid)
      state.copy(
        activeSamuraiSubgrid = subgrid,
        samuraiOverviewMode = false,
        selectedIndex = nextSel,
      )
    }
  }

  fun toggleSamuraiOverview() {
    _boardState.update { state ->
      if (state == null || state.variant != SudokuVariant.SAMURAI) state
      else state.copy(samuraiOverviewMode = !state.samuraiOverviewMode)
    }
  }

  fun toggleNotesMode() {
    _boardState.update { state ->
      if (state == null || state.isPaused || state.isCompleted || state.isFailedThreeMistakes) state
      else state.copy(isNotesMode = !state.isNotesMode)
    }
  }

  fun inputDigit(digit: Int) {
    if (digit !in 1..9) return
    val current = _boardState.value ?: return
    if (current.isPaused || current.isCompleted || current.isFailedThreeMistakes) return
    val idx = current.selectedIndex
    if (idx !in current.board.indices) return
    if (current.variant == SudokuVariant.SAMURAI && !SudokuVariantsEngine.isSamuraiActiveIndex(idx)) return
    if (current.puzzle[idx] > 0) return

    val elapsedNow = _elapsedSeconds.value
    if (current.isNotesMode) {
      if (current.board[idx] > 0) return
      pushUndo(current)
      val newNotes = current.notes.copyOf()
      val bit = 1 shl (digit - 1)
      newNotes[idx] = newNotes[idx] xor bit
      val updated = current.copy(notes = newNotes, canUndo = undoStack.isNotEmpty())
      _boardState.value = updated
      persistProgress(updated, elapsedNow)
      return
    }

    if (current.board[idx] == digit) return

    pushUndo(current)
    val newBoard = current.board.copyOf()
    val newNotes = current.notes.copyOf()
    newBoard[idx] = digit
    newNotes[idx] = 0

    var newMistakes = current.mistakes
    if (digit != current.solution[idx]) {
      newMistakes++
    } else {
      clearPeerNotes(
        notes = newNotes,
        index = idx,
        digit = digit,
        variant = current.variant,
        killerCages = current.killerCages,
        irregularRegions = current.irregularRegions,
      )
    }

    val isWon = isBoardSolved(current.variant, newBoard, current.solution)
    val failedThree = !isWon && !current.continuedAfterMistakes && newMistakes >= 3L
    val score = if (isWon) {
      SudokuEngine.calculateScore(
        difficulty = current.difficulty,
        elapsedSeconds = elapsedNow,
        mistakes = newMistakes,
        hintsUsed = current.hintsUsed,
        variant = current.variant,
      )
    } else 0L

    val updated = current.copy(
      board = newBoard,
      notes = newNotes,
      elapsedSeconds = if (isWon || failedThree) elapsedNow else current.elapsedSeconds,
      mistakes = newMistakes,
      isCompleted = isWon,
      isFailedThreeMistakes = failedThree,
      lastScore = score,
      canUndo = undoStack.isNotEmpty(),
    )
    _boardState.value = updated

    if (isWon) {
      stopTimer()
      handleVictory(updated, elapsedNow)
    } else if (failedThree) {
      stopTimer()
      persistProgress(updated, elapsedNow)
    } else {
      persistProgress(updated, elapsedNow)
    }
  }

  fun eraseCell() {
    val current = _boardState.value ?: return
    if (current.isPaused || current.isCompleted || current.isFailedThreeMistakes) return
    val idx = current.selectedIndex
    if (idx !in current.board.indices || current.puzzle[idx] != 0) return
    if (current.board[idx] == 0 && current.notes[idx] == 0) return

    pushUndo(current)
    val newBoard = current.board.copyOf()
    val newNotes = current.notes.copyOf()
    newBoard[idx] = 0
    newNotes[idx] = 0

    val updated = current.copy(
      board = newBoard,
      notes = newNotes,
      canUndo = undoStack.isNotEmpty(),
    )
    _boardState.value = updated
    persistProgress(updated, _elapsedSeconds.value)
  }

  fun undo() {
    val current = _boardState.value ?: return
    if (current.isPaused || current.isCompleted || current.isFailedThreeMistakes) return
    if (undoStack.isEmpty()) return

    val snapshot = undoStack.removeLast()
    val updated = current.copy(
      board = snapshot.board,
      notes = snapshot.notes,
      canUndo = undoStack.isNotEmpty(),
    )
    _boardState.value = updated
    persistProgress(updated, _elapsedSeconds.value)
  }

  fun useHint() {
    val current = _boardState.value ?: return
    if (current.isPaused || current.isCompleted || current.isFailedThreeMistakes) return

    val total = current.variant.totalCells
    val targetIdx = when {
      current.selectedIndex in 0 until total &&
        (current.variant != SudokuVariant.SAMURAI || SudokuVariantsEngine.isSamuraiActiveIndex(current.selectedIndex)) &&
        current.puzzle[current.selectedIndex] == 0 &&
        current.board[current.selectedIndex] != current.solution[current.selectedIndex] -> current.selectedIndex
      else -> (0 until total).firstOrNull { idx ->
        (current.variant != SudokuVariant.SAMURAI || SudokuVariantsEngine.isSamuraiActiveIndex(idx)) &&
          current.puzzle[idx] == 0 &&
          current.board[idx] != current.solution[idx]
      }
    } ?: return

    pushUndo(current)
    val correctDigit = current.solution[targetIdx]
    val newBoard = current.board.copyOf()
    val newNotes = current.notes.copyOf()
    newBoard[targetIdx] = correctDigit
    newNotes[targetIdx] = 0
    clearPeerNotes(
      notes = newNotes,
      index = targetIdx,
      digit = correctDigit,
      variant = current.variant,
      killerCages = current.killerCages,
      irregularRegions = current.irregularRegions,
    )

    val elapsedNow = _elapsedSeconds.value
    val newHints = current.hintsUsed + 1L
    val isWon = isBoardSolved(current.variant, newBoard, current.solution)
    val score = if (isWon) {
      SudokuEngine.calculateScore(
        difficulty = current.difficulty,
        elapsedSeconds = elapsedNow,
        mistakes = current.mistakes,
        hintsUsed = newHints,
        variant = current.variant,
      )
    } else 0L

    var nextSubgrid = current.activeSamuraiSubgrid
    if (current.variant == SudokuVariant.SAMURAI && !nextSubgrid.containsGlobal(targetIdx / 21, targetIdx % 21)) {
      nextSubgrid = SamuraiSubgrid.entries.firstOrNull { it.containsGlobal(targetIdx / 21, targetIdx % 21) } ?: nextSubgrid
    }

    val updated = current.copy(
      board = newBoard,
      notes = newNotes,
      selectedIndex = targetIdx,
      activeSamuraiSubgrid = nextSubgrid,
      elapsedSeconds = if (isWon) elapsedNow else current.elapsedSeconds,
      hintsUsed = newHints,
      isCompleted = isWon,
      lastScore = score,
      canUndo = undoStack.isNotEmpty(),
    )
    _boardState.value = updated

    if (isWon) {
      stopTimer()
      handleVictory(updated, elapsedNow)
    } else {
      persistProgress(updated, elapsedNow)
    }
  }

  fun togglePause() {
    val current = _boardState.value ?: return
    if (current.isCompleted || current.isFailedThreeMistakes) return
    val nextPaused = !current.isPaused
    val elapsedNow = _elapsedSeconds.value
    val updated = current.copy(
      isPaused = nextPaused,
      elapsedSeconds = elapsedNow,
    )
    _boardState.value = updated
    if (nextPaused) {
      stopTimer()
      persistProgress(updated, elapsedNow)
    } else {
      startTimer()
    }
  }

  fun continueAfterMistakes() {
    _boardState.update { state ->
      if (state == null) null
      else state.copy(isFailedThreeMistakes = false, continuedAfterMistakes = true)
    }
    startTimer()
  }

  fun exitBoard() {
    val current = _boardState.value
    val elapsedNow = _elapsedSeconds.value
    stopTimer()
    if (current != null && !current.isCompleted) {
      persistProgress(current, elapsedNow)
    }
    undoStack.clear()
    _elapsedSeconds.value = 0L
    _boardState.value = null
  }

  fun clearHistory(records: List<GameRecord>) {
    viewModelScope.launch {
      dao.clearAllGameRecords()
      val uid = currentUserId
      if (uid != null && networkMonitor.isOnline.value) {
        val ids = records.map { it.id }.filter { it.isNotBlank() }
        if (ids.isNotEmpty()) {
          repository.clearGameHistory(uid, ids).onFailure {
            _statusMessage.value = "No se pudo borrar el historial en la nube."
          }
        }
      }
    }
  }

  fun triggerManualSync() {
    val uid = currentUserId ?: return
    if (!networkMonitor.isOnline.value) {
      _statusMessage.value = "Sin conexión a internet. Se sincronizará al reconectar."
      return
    }
    viewModelScope.launch {
      syncPendingToCloud(uid)
    }
  }

  fun dismissMessage() {
    _statusMessage.value = null
  }

  private fun firstSelectableIndex(
    variant: SudokuVariant,
    board: IntArray,
    samuraiSubgrid: SamuraiSubgrid,
  ): Int {
    if (variant == SudokuVariant.SAMURAI) {
      for (r in 0 until 9) {
        for (c in 0 until 9) {
          val gIdx = samuraiSubgrid.toGlobalIndex(r, c)
          if (board[gIdx] == 0) return gIdx
        }
      }
      return samuraiSubgrid.toGlobalIndex(4, 4)
    }
    return board.indexOfFirst { it == 0 }.takeIf { it >= 0 } ?: 0
  }

  private fun isBoardSolved(
    variant: SudokuVariant,
    board: IntArray,
    solution: IntArray,
  ): Boolean {
    for (i in 0 until variant.totalCells) {
      if (variant == SudokuVariant.SAMURAI && !SudokuVariantsEngine.isSamuraiActiveIndex(i)) continue
      if (board[i] != solution[i]) return false
    }
    return true
  }

  private fun pushUndo(state: BoardUiState) {
    if (undoStack.size >= 50) undoStack.removeFirst()
    undoStack.addLast(MoveSnapshot(state.board.copyOf(), state.notes.copyOf()))
  }

  private fun clearPeerNotes(
    notes: IntArray,
    index: Int,
    digit: Int,
    variant: SudokuVariant,
    killerCages: List<KillerCage>,
    irregularRegions: IntArray?,
  ) {
    val bitMask = (1 shl (digit - 1)).inv()
    when (variant) {
      SudokuVariant.CLASSIC, SudokuVariant.KILLER -> {
        val r = index / 9
        val c = index % 9
        val br = (r / 3) * 3
        val bc = (c / 3) * 3
        for (i in 0 until 9) {
          notes[r * 9 + i] = notes[r * 9 + i] and bitMask
          notes[i * 9 + c] = notes[i * 9 + c] and bitMask
        }
        for (dr in 0 until 3) {
          for (dc in 0 until 3) {
            notes[(br + dr) * 9 + (bc + dc)] = notes[(br + dr) * 9 + (bc + dc)] and bitMask
          }
        }
        if (variant == SudokuVariant.KILLER) {
          val cage = killerCages.firstOrNull { index in it.cells }
          if (cage != null) {
            for (cIdx in cage.cells) {
              notes[cIdx] = notes[cIdx] and bitMask
            }
          }
        }
      }

      SudokuVariant.IRREGULAR -> {
        val r = index / 9
        val c = index % 9
        for (i in 0 until 9) {
          notes[r * 9 + i] = notes[r * 9 + i] and bitMask
          notes[i * 9 + c] = notes[i * 9 + c] and bitMask
        }
        val regs = irregularRegions
        if (regs != null && index in 0..80) {
          val myReg = regs[index]
          for (i in 0 until 81) {
            if (regs[i] == myReg) {
              notes[i] = notes[i] and bitMask
            }
          }
        }
      }

      SudokuVariant.SAMURAI -> {
        val gr = index / 21
        val gc = index % 21
        for (subId in SudokuVariantsEngine.samuraiSubgridsForIndex(index)) {
          val sub = SamuraiSubgrid.entries[subId]
          val lr = gr - sub.startRow
          val lc = gc - sub.startCol
          val br = (lr / 3) * 3
          val bc = (lc / 3) * 3
          for (i in 0 until 9) {
            val rowIdx = sub.toGlobalIndex(lr, i)
            val colIdx = sub.toGlobalIndex(i, lc)
            notes[rowIdx] = notes[rowIdx] and bitMask
            notes[colIdx] = notes[colIdx] and bitMask
          }
          for (dr in 0 until 3) {
            for (dc in 0 until 3) {
              val bIdx = sub.toGlobalIndex(br + dr, bc + dc)
              notes[bIdx] = notes[bIdx] and bitMask
            }
          }
        }
      }
    }
  }

  private fun startTimer() {
    stopTimer()
    timerJob = viewModelScope.launch {
      var ticks = 0
      while (isActive) {
        delay(1000L)
        val current = _boardState.value
        if (current == null || current.isPaused || current.isCompleted || current.isFailedThreeMistakes) {
          break
        }
        val nextElapsed = _elapsedSeconds.value + 1L
        _elapsedSeconds.value = nextElapsed
        ticks++
        if (ticks % 15 == 0) {
          persistProgress(current, nextElapsed)
        }
      }
    }
  }

  private fun stopTimer() {
    timerJob?.cancel()
    timerJob = null
  }

  private fun persistProgress(
    state: BoardUiState,
    elapsedSeconds: Long = _elapsedSeconds.value,
  ) {
    val total = state.variant.totalCells
    val puzzleStr = SudokuEngine.gridToString(state.puzzle, total)
    val solutionStr = SudokuEngine.gridToString(state.solution, total)
    val boardStr = SudokuEngine.gridToString(state.board, total)
    val notesList = state.notes.map { it.toLong() }

    viewModelScope.launch {
      val uid = currentUserId
      if (uid != null && networkMonitor.isOnline.value) {
        val updateRes = repository.updateActiveGame(
          userId = uid,
          variant = state.variant,
          difficulty = state.difficulty,
          docId = state.activeDocId,
          board = boardStr,
          notes = notesList,
          elapsedSeconds = elapsedSeconds,
          mistakes = state.mistakes,
          hintsUsed = state.hintsUsed,
          status = "IN_PROGRESS",
        )
        if (updateRes.isSuccess) {
          dao.deleteActiveGame(state.activeDocId)
        } else {
          saveActiveGameLocally(
            docId = state.activeDocId,
            variant = state.variant,
            difficulty = state.difficulty,
            puzzle = puzzleStr,
            solution = solutionStr,
            board = boardStr,
            layoutData = state.layoutData,
            notes = state.notes,
            elapsedSeconds = elapsedSeconds,
            mistakes = state.mistakes,
            hintsUsed = state.hintsUsed,
            pendingSync = true,
          )
        }
      } else {
        saveActiveGameLocally(
          docId = state.activeDocId,
          variant = state.variant,
          difficulty = state.difficulty,
          puzzle = puzzleStr,
          solution = solutionStr,
          board = boardStr,
          layoutData = state.layoutData,
          notes = state.notes,
          elapsedSeconds = elapsedSeconds,
          mistakes = state.mistakes,
          hintsUsed = state.hintsUsed,
          pendingSync = true,
        )
      }
    }
  }

  private fun handleVictory(state: BoardUiState, elapsedSeconds: Long) {
    val storyStage = state.storyStageId?.let { StoryCampaign.stageById(it) }
    if (storyStage != null) {
      val prevProgress = storyProgressState.value
      val stars = StoryCampaign.calculateStars(state.mistakes, state.hintsUsed)
      val (updatedProgress, earnedXp) = StoryCampaign.recordStageCompletion(
        current = prevProgress,
        stage = storyStage,
        elapsedSeconds = elapsedSeconds,
        mistakes = state.mistakes,
        hintsUsed = state.hintsUsed,
        score = state.lastScore,
      )
      val unlockedNext = if (updatedProgress.highestUnlockedStage > prevProgress.highestUnlockedStage) {
        updatedProgress.highestUnlockedStage
      } else null

      _boardState.update { cur ->
        cur?.copy(
          storyEarnedStars = stars,
          storyEarnedXp = earnedXp,
          storyUnlockedNextStage = unlockedNext,
        )
      }

      viewModelScope.launch {
        dao.upsertStoryProgress(updatedProgress.toLocalEntity(pendingSync = true))
        val uid = currentUserId
        if (uid != null && networkMonitor.isOnline.value) {
          val syncRes = repository.saveStoryProgress(uid, updatedProgress)
          if (syncRes.isSuccess) {
            dao.upsertStoryProgress(updatedProgress.toLocalEntity(pendingSync = false))
          }
        }
      }
    }

    viewModelScope.launch {
      dao.deleteActiveGame(state.activeDocId)
      val uid = currentUserId
      if (uid != null && networkMonitor.isOnline.value) {
        repository.deleteActiveGame(
          userId = uid,
          variant = state.variant,
          difficulty = state.difficulty,
          docId = state.activeDocId,
        )
        val recResult = repository.recordCompletedGame(
          userId = uid,
          variant = state.variant,
          difficulty = state.difficulty,
          elapsedSeconds = elapsedSeconds,
          mistakes = state.mistakes,
          hintsUsed = state.hintsUsed,
          score = state.lastScore,
          won = true,
        )
        if (recResult.isFailure) {
          saveRecordLocally(state, elapsedSeconds)
        }
      } else {
        saveRecordLocally(state, elapsedSeconds)
      }
    }
  }

  private suspend fun saveActiveGameLocally(
    docId: String,
    variant: SudokuVariant,
    difficulty: SudokuDifficulty,
    puzzle: String,
    solution: String,
    board: String,
    layoutData: String,
    notes: IntArray,
    elapsedSeconds: Long,
    mistakes: Long,
    hintsUsed: Long,
    pendingSync: Boolean,
  ) {
    dao.upsertActiveGame(
      LocalActiveGameEntity(
        difficultyId = docId,
        variant = variant.name,
        difficulty = difficulty.name,
        puzzle = puzzle,
        solution = solution,
        board = board,
        layoutData = layoutData,
        notesCsv = notesArrayToCsv(notes),
        elapsedSeconds = elapsedSeconds,
        mistakes = mistakes,
        hintsUsed = hintsUsed,
        updatedAtMillis = System.currentTimeMillis(),
        pendingSync = pendingSync,
      )
    )
  }

  private suspend fun saveRecordLocally(state: BoardUiState, elapsedSeconds: Long) {
    dao.upsertGameRecord(
      LocalGameRecordEntity(
        localId = UUID.randomUUID().toString(),
        variant = state.variant.name,
        difficulty = state.difficulty.name,
        elapsedSeconds = elapsedSeconds,
        mistakes = state.mistakes,
        hintsUsed = state.hintsUsed,
        score = state.lastScore,
        won = true,
        createdAtMillis = System.currentTimeMillis(),
        pendingSync = true,
      )
    )
  }

  private suspend fun syncPendingToCloud(uid: String) {
    syncMutex.withLock {
      if (!networkMonitor.isOnline.value) return
      val pendingGames = dao.getPendingActiveGames()
      val pendingRecords = dao.getPendingGameRecords()
      val localStory = dao.getStoryProgress()
      val hasPendingStory = localStory?.pendingSync == true
      if (pendingGames.isEmpty() && pendingRecords.isEmpty() && !hasPendingStory) return

      _isSyncing.value = true
      var syncedCount = 0
      try {
        for (game in pendingGames) {
          val variant = SudokuVariant.fromRaw(game.variant)
          val diff = SudokuDifficulty.fromRaw(game.difficulty)
          val res = repository.createActiveGame(
            userId = uid,
            variant = variant,
            difficulty = diff,
            puzzle = game.puzzle,
            solution = game.solution,
            board = game.board,
            layoutData = game.layoutData,
            notes = notesCsvToList(game.notesCsv, expectedSize = variant.totalCells),
            elapsedSeconds = game.elapsedSeconds,
            mistakes = game.mistakes,
            hintsUsed = game.hintsUsed,
            docId = game.difficultyId,
          )
          if (res.isSuccess) {
            dao.deleteActiveGame(game.difficultyId)
            syncedCount++
          }
        }

        for (rec in pendingRecords) {
          val variant = SudokuVariant.fromRaw(rec.variant)
          val diff = SudokuDifficulty.fromRaw(rec.difficulty)
          val res = repository.recordCompletedGame(
            userId = uid,
            variant = variant,
            difficulty = diff,
            elapsedSeconds = rec.elapsedSeconds,
            mistakes = rec.mistakes,
            hintsUsed = rec.hintsUsed,
            score = rec.score,
            won = rec.won,
          )
          if (res.isSuccess) {
            dao.deleteGameRecord(rec.localId)
            syncedCount++
          }
        }

        if (localStory != null && localStory.pendingSync) {
          val merged = StoryCampaign.merge(storyProgressState.value, localStory.toDomain())
          val res = repository.saveStoryProgress(uid, merged)
          if (res.isSuccess) {
            dao.upsertStoryProgress(merged.toLocalEntity(pendingSync = false))
            syncedCount++
          }
        }

        if (syncedCount > 0) {
          _statusMessage.value = "Partidas sincronizadas en la nube ($syncedCount)"
        }
      } finally {
        _isSyncing.value = false
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    stopTimer()
  }
}
