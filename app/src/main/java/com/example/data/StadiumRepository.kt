package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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

class StadiumRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUid: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para guardar en la nube.")
        check(uid == expectedUid) { "La sesión cambió; operación cancelada por seguridad." }
        return uid
    }

    private fun stadiumDocRef(userId: String) =
        db.collection("users").document(userId).collection("stadiums").document(MAIN_STADIUM_ID)

    private fun matchesCollection(userId: String) =
        db.collection("users").document(userId).collection("matches")

    fun observeStadium(userId: String): Flow<StadiumSave?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val docRef = stadiumDocRef(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        StadiumSave::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeMatches(userId: String): Flow<List<MatchRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val colRef = matchesCollection(userId)
        emitAll(
            colRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MatchRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureInitialStadium(userId: String, localSeed: StadiumSave? = null): Result<StadiumSave> {
        val path = "users/$userId/stadiums/$MAIN_STADIUM_ID"
        return try {
            val uid = requireUserId(userId)
            val docRef = stadiumDocRef(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val parsed = existing.toObject(
                    StadiumSave::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: StadiumSave(id = MAIN_STADIUM_ID, userId = uid)
                Result.success(parsed)
            } else {
                val fresh = (localSeed ?: StadiumSave()).copy(id = MAIN_STADIUM_ID, userId = uid)
                docRef.set(fresh.toCreateMap(uid)).await()
                Result.success(fresh)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStadium(userId: String, save: StadiumSave): Result<Unit> {
        val path = "users/$userId/stadiums/$MAIN_STADIUM_ID"
        return try {
            val uid = requireUserId(userId)
            val docRef = stadiumDocRef(uid)
            docRef.update(save.toUpdateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchAndSaveStadium(
        userId: String,
        updatedSave: StadiumSave,
        match: MatchRecord
    ): Result<Unit> {
        val stadiumPath = "users/$userId/stadiums/$MAIN_STADIUM_ID"
        return try {
            val uid = requireUserId(userId)
            val stadiumRef = stadiumDocRef(uid)
            val matchRef = matchesCollection(uid).document()
            db.runBatch { batch ->
                batch.update(stadiumRef, updatedSave.toUpdateMap())
                batch.set(matchRef, match.toCreateMap(uid))
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, stadiumPath)
            Result.failure(e)
        }
    }

    companion object {
        const val MAIN_STADIUM_ID = "main"
    }
}
