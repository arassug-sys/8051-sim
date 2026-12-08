package com.example.data

import android.content.Context
import com.example.R
import com.example.model.SavedProgram
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProgramRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id),
    ),
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observePrograms(userId: String): Flow<List<SavedProgram>> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank" }
    val path = "users/$userId/programs"
    emitAll(
      db.collection("users").document(userId).collection("programs")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            SavedProgram::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  suspend fun createProgram(title: String, code: String): Result<SavedProgram> {
    val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
    var docPath = "users/$uidPreview/programs"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim()
      require(cleanTitle.length in 1..MAX_TITLE_LENGTH) {
        "Program title must be 1 to $MAX_TITLE_LENGTH characters."
      }
      require(code.length in 1..MAX_CODE_LENGTH) {
        "Program code must be 1 to $MAX_CODE_LENGTH characters."
      }
      val docRef = db.collection("users").document(uid).collection("programs").document()
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "title" to cleanTitle,
        "code" to code,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(
        SavedProgram(
          id = docRef.id,
          userId = uid,
          title = cleanTitle,
          code = code,
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateProgram(programId: String, title: String, code: String): Result<Unit> {
    val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
    var docPath = "users/$uidPreview/programs/$programId"
    return try {
      val uid = requireUserId()
      require(programId.isNotBlank()) { "Program ID must not be blank for update." }
      val cleanTitle = title.trim()
      require(cleanTitle.length in 1..MAX_TITLE_LENGTH) {
        "Program title must be 1 to $MAX_TITLE_LENGTH characters."
      }
      require(code.length in 1..MAX_CODE_LENGTH) {
        "Program code must be 1 to $MAX_CODE_LENGTH characters."
      }
      val docRef = db.collection("users").document(uid).collection("programs").document(programId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "title" to cleanTitle,
          "code" to code,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteProgram(programId: String): Result<Unit> {
    val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
    var docPath = "users/$uidPreview/programs/$programId"
    return try {
      val uid = requireUserId()
      require(programId.isNotBlank()) { "Program ID must not be blank for delete." }
      val docRef = db.collection("users").document(uid).collection("programs").document(programId)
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

  companion object {
    const val MAX_TITLE_LENGTH = 80
    const val MAX_CODE_LENGTH = 32000
  }
}
