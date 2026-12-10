package com.example.data

import android.content.Context
import com.example.R
import com.example.model.PasswordCategory
import com.example.model.PasswordEntry
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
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

class PasswordRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUser(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Anda harus masuk dengan Google terlebih dahulu.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Sesi akun berubah; operasi dibatalkan demi keamanan." }
        }
        return uid
    }

    fun observePasswords(userId: String): Flow<List<PasswordEntry>> = flow {
        val uid = requireSignedInUser(userId)
        val path = "users/$uid/passwords"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("passwords")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PasswordEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<PasswordEntry> { it.favorite }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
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

    suspend fun addPassword(
        userId: String,
        title: String,
        username: String,
        password: String,
        category: PasswordCategory,
        website: String?,
        notes: String?,
        favorite: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/passwords"
        return try {
            val uid = requireSignedInUser(userId)
            val cleanTitle = title.trim()
            val cleanUsername = username.trim()
            val cleanWebsite = website?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanTitle.length in 1..80) { "Nama layanan harus 1 hingga 80 karakter." }
            require(cleanUsername.length in 1..120) { "Username/email harus 1 hingga 120 karakter." }
            require(password.length in 1..200) { "Kata sandi harus 1 hingga 200 karakter." }
            require((cleanWebsite?.length ?: 0) <= 200) { "Website maksimal 200 karakter." }
            require((cleanNotes?.length ?: 0) <= 500) { "Catatan maksimal 500 karakter." }

            val docRef = db.collection("users").document(uid).collection("passwords").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "username" to cleanUsername,
                "password" to password,
                "category" to category.label,
                "favorite" to favorite,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanWebsite != null) payload["website"] = cleanWebsite
            if (cleanNotes != null) payload["notes"] = cleanNotes

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePassword(
        userId: String,
        entryId: String,
        title: String,
        username: String,
        password: String,
        category: PasswordCategory,
        website: String?,
        notes: String?,
        favorite: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/passwords/$entryId"
        return try {
            val uid = requireSignedInUser(userId)
            require(entryId.isNotBlank()) { "ID entri tidak valid." }

            val cleanTitle = title.trim()
            val cleanUsername = username.trim()
            val cleanWebsite = website?.trim() ?: ""
            val cleanNotes = notes?.trim() ?: ""

            require(cleanTitle.length in 1..80) { "Nama layanan harus 1 hingga 80 karakter." }
            require(cleanUsername.length in 1..120) { "Username/email harus 1 hingga 120 karakter." }
            require(password.length in 1..200) { "Kata sandi harus 1 hingga 200 karakter." }
            require(cleanWebsite.length <= 200) { "Website maksimal 200 karakter." }
            require(cleanNotes.length <= 500) { "Catatan maksimal 500 karakter." }

            val docRef = db.collection("users").document(uid).collection("passwords").document(entryId)
            docPath = docRef.path

            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "username" to cleanUsername,
                    "password" to password,
                    "category" to category.label,
                    "website" to cleanWebsite,
                    "notes" to cleanNotes,
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(
        userId: String,
        entryId: String,
        favorite: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/passwords/$entryId"
        return try {
            val uid = requireSignedInUser(userId)
            require(entryId.isNotBlank()) { "ID entri tidak valid." }
            val docRef = db.collection("users").document(uid).collection("passwords").document(entryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePassword(userId: String, entryId: String): Result<Unit> {
        var docPath = "users/$userId/passwords/$entryId"
        return try {
            val uid = requireSignedInUser(userId)
            require(entryId.isNotBlank()) { "ID entri tidak valid." }
            val docRef = db.collection("users").document(uid).collection("passwords").document(entryId)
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
}
