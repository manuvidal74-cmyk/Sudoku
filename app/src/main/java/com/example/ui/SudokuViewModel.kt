package com.example.ui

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
import com.example.data.local.toGameRecord
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuEngine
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

data class BoardUiState(
  val difficulty: SudokuDifficulty,
  val puzzle: IntArray,
  val solution: IntArray,
  val board: IntArray,
  val notes: IntArray,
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
) {
  val conflicts: Set<Int> by lazy { SudokuEngine.computeConflicts(board) }
  val digitCounts: IntArray by lazy { SudokuEngine.computeDigitCounts(board) }

  fun isCellWrong(index: Int): Boolean {
    val v = board[index]
    if (v == 0 || puzzle[index] != 0) return false
    return v != solution[index] || conflicts.contains(index)
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is BoardUiState) return false
    return difficulty == other.difficulty &&
      puzzle.contentEquals(other.puzzle) &&
      solution.contentEquals(other.solution) &&
      board.contentEquals(other.board) &&
      notes.contentEquals(other.notes) &&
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
      canUndo == other.canUndo
  }

  override fun hashCode(): Int {
    var result = difficulty.hashCode()
    result = 31 * result + puzzle.contentHashCode()
    result = 31 * result + solution.contentHashCode()
    result = 31 * result + board.contentHashCode()
    result = 31 * result + notes.contentHashCode()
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

  val pendingSyncCount: StateFlow<Int> = combine(
    localActiveFlow,
    localRecordsFlow,
  ) { actives, records ->
    actives.count { it.pendingSync } + records.count { it.pendingSync }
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
        merged[item.difficulty] = item
      }
      for (entity in local) {
        if (entity.pendingSync || !merged.containsKey(entity.difficulty)) {
          merged[entity.difficulty] = entity.toActiveGame()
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

  fun startNewGame(difficulty: SudokuDifficulty) {
    if (_isGenerating.value) return
    _isGenerating.value = true
    undoStack.clear()

    viewModelScope.launch {
      try {
        val generated = withContext(Dispatchers.Default) {
          SudokuEngine.generatePuzzle(difficulty)
        }
        val puzzleGrid = SudokuEngine.stringToGrid(generated.puzzle)
        val solutionGrid = SudokuEngine.stringToGrid(generated.solution)
        val initialNotes = IntArray(81)

        _boardState.value = BoardUiState(
          difficulty = difficulty,
          puzzle = puzzleGrid,
          solution = solutionGrid,
          board = puzzleGrid.copyOf(),
          notes = initialNotes,
          selectedIndex = puzzleGrid.indexOfFirst { it == 0 }.takeIf { it >= 0 } ?: 0,
        )
        startTimer()

        val notesLongs = initialNotes.map { it.toLong() }
        val uid = currentUserId
        if (uid != null && networkMonitor.isOnline.value) {
          val saveResult = repository.createActiveGame(
            userId = uid,
            difficulty = difficulty,
            puzzle = generated.puzzle,
            solution = generated.solution,
            board = generated.puzzle,
            notes = notesLongs,
          )
          if (saveResult.isSuccess) {
            dao.deleteActiveGame(difficulty.docId)
          } else {
            saveActiveGameLocally(
              difficulty = difficulty,
              puzzle = generated.puzzle,
              solution = generated.solution,
              board = generated.puzzle,
              notes = initialNotes,
              elapsedSeconds = 0L,
              mistakes = 0L,
              hintsUsed = 0L,
              pendingSync = true,
            )
          }
        } else {
          saveActiveGameLocally(
            difficulty = difficulty,
            puzzle = generated.puzzle,
            solution = generated.solution,
            board = generated.puzzle,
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
    val difficulty = SudokuDifficulty.fromRaw(activeGame.difficulty)
    val puzzleGrid = SudokuEngine.stringToGrid(activeGame.puzzle)
    val solutionGrid = SudokuEngine.stringToGrid(activeGame.solution)
    val boardGrid = SudokuEngine.stringToGrid(activeGame.board)
    val notesArr = IntArray(81) { idx ->
      activeGame.notes.getOrNull(idx)?.toInt() ?: 0
    }

    _boardState.value = BoardUiState(
      difficulty = difficulty,
      puzzle = puzzleGrid,
      solution = solutionGrid,
      board = boardGrid,
      notes = notesArr,
      selectedIndex = boardGrid.indexOfFirst { it == 0 }.takeIf { it >= 0 } ?: 0,
      elapsedSeconds = activeGame.elapsedSeconds,
      mistakes = activeGame.mistakes,
      hintsUsed = activeGame.hintsUsed,
      isPaused = false,
      continuedAfterMistakes = activeGame.mistakes >= 3L,
    )
    startTimer()
  }

  fun selectCell(index: Int) {
    _boardState.update { state ->
      if (state == null || state.isPaused || state.isCompleted || state.isFailedThreeMistakes) state
      else state.copy(selectedIndex = index.coerceIn(0, 80))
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
    if (idx !in 0..80) return
    if (current.puzzle[idx] != 0) return

    if (current.isNotesMode) {
      if (current.board[idx] != 0) return
      pushUndo(current)
      val newNotes = current.notes.copyOf()
      val bit = 1 shl (digit - 1)
      newNotes[idx] = newNotes[idx] xor bit
      val updated = current.copy(notes = newNotes, canUndo = undoStack.isNotEmpty())
      _boardState.value = updated
      persistProgress(updated)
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
      clearPeerNotes(newNotes, idx, digit)
    }

    val isWon = (0 until 81).all { newBoard[it] == current.solution[it] }
    val failedThree = !isWon && !current.continuedAfterMistakes && newMistakes >= 3L
    val score = if (isWon) {
      SudokuEngine.calculateScore(current.difficulty, current.elapsedSeconds, newMistakes, current.hintsUsed)
    } else 0L

    val updated = current.copy(
      board = newBoard,
      notes = newNotes,
      mistakes = newMistakes,
      isCompleted = isWon,
      isFailedThreeMistakes = failedThree,
      lastScore = score,
      canUndo = undoStack.isNotEmpty(),
    )
    _boardState.value = updated

    if (isWon) {
      stopTimer()
      handleVictory(updated)
    } else if (failedThree) {
      stopTimer()
      persistProgress(updated)
    } else {
      persistProgress(updated)
    }
  }

  fun eraseCell() {
    val current = _boardState.value ?: return
    if (current.isPaused || current.isCompleted || current.isFailedThreeMistakes) return
    val idx = current.selectedIndex
    if (idx !in 0..80 || current.puzzle[idx] != 0) return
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
    persistProgress(updated)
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
    persistProgress(updated)
  }

  fun useHint() {
    val current = _boardState.value ?: return
    if (current.isPaused || current.isCompleted || current.isFailedThreeMistakes) return

    val targetIdx = when {
      current.selectedIndex in 0..80 &&
        current.puzzle[current.selectedIndex] == 0 &&
        current.board[current.selectedIndex] != current.solution[current.selectedIndex] -> current.selectedIndex
      else -> (0 until 81).firstOrNull {
        current.puzzle[it] == 0 && current.board[it] != current.solution[it]
      }
    } ?: return

    pushUndo(current)
    val correctDigit = current.solution[targetIdx]
    val newBoard = current.board.copyOf()
    val newNotes = current.notes.copyOf()
    newBoard[targetIdx] = correctDigit
    newNotes[targetIdx] = 0
    clearPeerNotes(newNotes, targetIdx, correctDigit)

    val newHints = current.hintsUsed + 1L
    val isWon = (0 until 81).all { newBoard[it] == current.solution[it] }
    val score = if (isWon) {
      SudokuEngine.calculateScore(current.difficulty, current.elapsedSeconds, current.mistakes, newHints)
    } else 0L

    val updated = current.copy(
      board = newBoard,
      notes = newNotes,
      selectedIndex = targetIdx,
      hintsUsed = newHints,
      isCompleted = isWon,
      lastScore = score,
      canUndo = undoStack.isNotEmpty(),
    )
    _boardState.value = updated

    if (isWon) {
      stopTimer()
      handleVictory(updated)
    } else {
      persistProgress(updated)
    }
  }

  fun togglePause() {
    val current = _boardState.value ?: return
    if (current.isCompleted || current.isFailedThreeMistakes) return
    val nextPaused = !current.isPaused
    val updated = current.copy(isPaused = nextPaused)
    _boardState.value = updated
    if (nextPaused) {
      stopTimer()
      persistProgress(updated)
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
    stopTimer()
    if (current != null && !current.isCompleted) {
      persistProgress(current)
    }
    undoStack.clear()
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

  private fun pushUndo(state: BoardUiState) {
    if (undoStack.size >= 50) undoStack.removeFirst()
    undoStack.addLast(MoveSnapshot(state.board.copyOf(), state.notes.copyOf()))
  }

  private fun clearPeerNotes(notes: IntArray, index: Int, digit: Int) {
    val bitMask = (1 shl (digit - 1)).inv()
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
        val next = current.copy(elapsedSeconds = current.elapsedSeconds + 1L)
        _boardState.value = next
        ticks++
        if (ticks % 15 == 0) {
          persistProgress(next)
        }
      }
    }
  }

  private fun stopTimer() {
    timerJob?.cancel()
    timerJob = null
  }

  private fun persistProgress(state: BoardUiState) {
    val puzzleStr = SudokuEngine.gridToString(state.puzzle)
    val solutionStr = SudokuEngine.gridToString(state.solution)
    val boardStr = SudokuEngine.gridToString(state.board)
    val notesList = state.notes.map { it.toLong() }

    viewModelScope.launch {
      val uid = currentUserId
      if (uid != null && networkMonitor.isOnline.value) {
        val updateRes = repository.updateActiveGame(
          userId = uid,
          difficulty = state.difficulty,
          board = boardStr,
          notes = notesList,
          elapsedSeconds = state.elapsedSeconds,
          mistakes = state.mistakes,
          hintsUsed = state.hintsUsed,
          status = "IN_PROGRESS",
        )
        if (updateRes.isSuccess) {
          dao.deleteActiveGame(state.difficulty.docId)
        } else {
          // Document might not exist remotely yet; save locally with pendingSync = true
          saveActiveGameLocally(
            difficulty = state.difficulty,
            puzzle = puzzleStr,
            solution = solutionStr,
            board = boardStr,
            notes = state.notes,
            elapsedSeconds = state.elapsedSeconds,
            mistakes = state.mistakes,
            hintsUsed = state.hintsUsed,
            pendingSync = true,
          )
        }
      } else {
        saveActiveGameLocally(
          difficulty = state.difficulty,
          puzzle = puzzleStr,
          solution = solutionStr,
          board = boardStr,
          notes = state.notes,
          elapsedSeconds = state.elapsedSeconds,
          mistakes = state.mistakes,
          hintsUsed = state.hintsUsed,
          pendingSync = true,
        )
      }
    }
  }

  private fun handleVictory(state: BoardUiState) {
    viewModelScope.launch {
      dao.deleteActiveGame(state.difficulty.docId)
      val uid = currentUserId
      if (uid != null && networkMonitor.isOnline.value) {
        repository.deleteActiveGame(uid, state.difficulty)
        val recResult = repository.recordCompletedGame(
          userId = uid,
          difficulty = state.difficulty,
          elapsedSeconds = state.elapsedSeconds,
          mistakes = state.mistakes,
          hintsUsed = state.hintsUsed,
          score = state.lastScore,
          won = true,
        )
        if (recResult.isFailure) {
          saveRecordLocally(state)
        }
      } else {
        saveRecordLocally(state)
      }
    }
  }

  private suspend fun saveActiveGameLocally(
    difficulty: SudokuDifficulty,
    puzzle: String,
    solution: String,
    board: String,
    notes: IntArray,
    elapsedSeconds: Long,
    mistakes: Long,
    hintsUsed: Long,
    pendingSync: Boolean,
  ) {
    dao.upsertActiveGame(
      LocalActiveGameEntity(
        difficultyId = difficulty.docId,
        difficulty = difficulty.name,
        puzzle = puzzle,
        solution = solution,
        board = board,
        notesCsv = difficulty.notesArrayToCsv(notes),
        elapsedSeconds = elapsedSeconds,
        mistakes = mistakes,
        hintsUsed = hintsUsed,
        updatedAtMillis = System.currentTimeMillis(),
        pendingSync = pendingSync,
      )
    )
  }

  private suspend fun saveRecordLocally(state: BoardUiState) {
    dao.upsertGameRecord(
      LocalGameRecordEntity(
        localId = UUID.randomUUID().toString(),
        difficulty = state.difficulty.name,
        elapsedSeconds = state.elapsedSeconds,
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
      if (pendingGames.isEmpty() && pendingRecords.isEmpty()) return

      _isSyncing.value = true
      var syncedCount = 0
      try {
        for (game in pendingGames) {
          val diff = SudokuDifficulty.fromRaw(game.difficulty)
          val res = repository.createActiveGame(
            userId = uid,
            difficulty = diff,
            puzzle = game.puzzle,
            solution = game.solution,
            board = game.board,
            notes = notesCsvToList(game.notesCsv),
            elapsedSeconds = game.elapsedSeconds,
            mistakes = game.mistakes,
            hintsUsed = game.hintsUsed,
          )
          if (res.isSuccess) {
            dao.deleteActiveGame(game.difficultyId)
            syncedCount++
          }
        }

        for (rec in pendingRecords) {
          val diff = SudokuDifficulty.fromRaw(rec.difficulty)
          val res = repository.recordCompletedGame(
            userId = uid,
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
