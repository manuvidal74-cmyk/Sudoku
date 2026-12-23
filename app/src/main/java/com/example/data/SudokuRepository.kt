package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.SudokuDifficulty
import com.example.domain.SudokuVariant
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SudokuRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeActiveGames(userId: String): Flow<List<ActiveGame>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid/activeGames"
    emitAll(
      db.collection("users").document(uid).collection("activeGames")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(ActiveGame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { it.status == "IN_PROGRESS" }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeGameRecords(userId: String): Flow<List<GameRecord>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid/gameRecords"
    emitAll(
      db.collection("users").document(uid).collection("gameRecords")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(GameRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun createActiveGame(
    userId: String,
    variant: SudokuVariant,
    difficulty: SudokuDifficulty,
    puzzle: String,
    solution: String,
    board: String,
    layoutData: String,
    notes: List<Long>,
    elapsedSeconds: Long = 0L,
    mistakes: Long = 0L,
    hintsUsed: Long = 0L,
    docId: String = variant.activeGameDocId(difficulty),
  ): Result<Unit> {
    var docPath = "users/$userId/activeGames/$docId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val expected = variant.totalCells
      require(puzzle.length == expected && solution.length == expected && board.length == expected) {
        "Invalid board dimensions"
      }
      require(notes.size == expected) { "Invalid notes array size" }
      require(layoutData.length <= 4096) { "Layout metadata exceeds limit" }
      val docRef = db.collection("users").document(uid).collection("activeGames").document(docId)
      docPath = docRef.path
      docRef.delete().await()
      val payload = mapOf(
        "userId" to uid,
        "variant" to variant.name,
        "difficulty" to difficulty.name,
        "puzzle" to puzzle,
        "solution" to solution,
        "board" to board,
        "layoutData" to layoutData,
        "notes" to notes,
        "elapsedSeconds" to elapsedSeconds.coerceIn(0L, 864000L),
        "mistakes" to mistakes.coerceIn(0L, 100L),
        "hintsUsed" to hintsUsed.coerceIn(0L, 369L),
        "status" to "IN_PROGRESS",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateActiveGame(
    userId: String,
    variant: SudokuVariant,
    difficulty: SudokuDifficulty,
    docId: String = variant.activeGameDocId(difficulty),
    board: String,
    notes: List<Long>,
    elapsedSeconds: Long,
    mistakes: Long,
    hintsUsed: Long,
    status: String = "IN_PROGRESS",
  ): Result<Unit> {
    var docPath = "users/$userId/activeGames/$docId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val expected = variant.totalCells
      require(board.length == expected && notes.size == expected) { "Invalid board state" }
      val docRef = db.collection("users").document(uid).collection("activeGames").document(docId)
      docPath = docRef.path
      val updates = mapOf(
        "board" to board,
        "notes" to notes,
        "elapsedSeconds" to elapsedSeconds.coerceIn(0L, 864000L),
        "mistakes" to mistakes.coerceIn(0L, 100L),
        "hintsUsed" to hintsUsed.coerceIn(0L, 369L),
        "status" to status,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteActiveGame(
    userId: String,
    variant: SudokuVariant,
    difficulty: SudokuDifficulty,
    docId: String = variant.activeGameDocId(difficulty),
  ): Result<Unit> {
    var docPath = "users/$userId/activeGames/$docId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
      val docRef = db.collection("users").document(uid).collection("activeGames").document(docId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun recordCompletedGame(
    userId: String,
    variant: SudokuVariant,
    difficulty: SudokuDifficulty,
    elapsedSeconds: Long,
    mistakes: Long,
    hintsUsed: Long,
    score: Long,
    won: Boolean,
  ): Result<Unit> {
    var docPath = "users/$userId/gameRecords"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val docRef = db.collection("users").document(uid).collection("gameRecords").document()
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "variant" to variant.name,
        "difficulty" to difficulty.name,
        "elapsedSeconds" to elapsedSeconds.coerceIn(0L, 864000L),
        "mistakes" to mistakes.coerceIn(0L, 100L),
        "hintsUsed" to hintsUsed.coerceIn(0L, 369L),
        "score" to score.coerceIn(0L, 1000000L),
        "won" to won,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun clearGameHistory(userId: String, recordIds: List<String>): Result<Unit> {
    val basePath = "users/$userId/gameRecords"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
      val collection = db.collection("users").document(uid).collection("gameRecords")
      for (chunk in recordIds.chunked(400)) {
        val batch = db.batch()
        for (id in chunk) {
          if (id.isNotBlank()) {
            batch.delete(collection.document(id))
          }
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, basePath)
      Result.failure(e)
    }
  }

  fun observeStoryProgress(userId: String): Flow<com.example.domain.StoryProgress?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val docRef = db.collection("users").document(uid).collection("storyProgress").document("campaign")
    val path = docRef.path
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(StoryProgressDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?.toDomain()
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  suspend fun saveStoryProgress(
    userId: String,
    progress: com.example.domain.StoryProgress,
  ): Result<Unit> {
    var docPath = "users/$userId/storyProgress/campaign"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val docRef = db.collection("users").document(uid).collection("storyProgress").document("campaign")
      docPath = docRef.path
      val existingSnap = docRef.get().await()
      val total = com.example.domain.StoryCampaign.TOTAL_STAGES
      val stars = List(total) { idx -> progress.stageStars.getOrElse(idx) { 0 }.toLong().coerceIn(0L, 3L) }
      val scores = List(total) { idx -> progress.stageBestScores.getOrElse(idx) { 0L }.coerceIn(0L, 1_000_000L) }
      val times = List(total) { idx -> progress.stageBestTimes.getOrElse(idx) { 0L }.coerceIn(0L, 864000L) }
      if (existingSnap.exists()) {
        val createdAt = existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
        val updates = mapOf(
          "userId" to uid,
          "highestUnlockedStage" to progress.highestUnlockedStage.toLong().coerceIn(1L, total.toLong()),
          "totalXp" to progress.totalXp.coerceIn(0L, 1_000_000L),
          "currentStreak" to progress.currentStreak.toLong().coerceIn(0L, 100L),
          "stageStars" to stars,
          "stageBestScores" to scores,
          "stageBestTimes" to times,
          "createdAt" to createdAt,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        docRef.update(updates).await()
      } else {
        val payload = mapOf(
          "userId" to uid,
          "highestUnlockedStage" to progress.highestUnlockedStage.toLong().coerceIn(1L, total.toLong()),
          "totalXp" to progress.totalXp.coerceIn(0L, 1_000_000L),
          "currentStreak" to progress.currentStreak.toLong().coerceIn(0L, 100L),
          "stageStars" to stars,
          "stageBestScores" to scores,
          "stageBestTimes" to times,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }
}
