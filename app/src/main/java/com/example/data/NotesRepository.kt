package com.example.data

import android.content.Context
import com.example.R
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

class NotesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : NotesDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing your notes.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in account changed; refusing cross-user access.")
        }
        return uid
    }

    private fun foldersCollection(uid: String) =
        db.collection("users").document(uid).collection("folders")

    private fun notesCollection(uid: String) =
        db.collection("users").document(uid).collection("notes")

    override fun observeFolders(userId: String): Flow<List<NoteFolder>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/folders"
        emitAll(
            foldersCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NoteFolder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareBy<NoteFolder> { it.sortOrder }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeNotes(userId: String): Flow<List<NoteItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/notes"
        emitAll(
            notesCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NoteItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createFolder(
        userId: String,
        name: String,
        iconKey: FolderIconKey,
        colorHex: String,
        sortOrder: Long,
    ): Result<String> {
        var path = "users/$userId/folders"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(MAX_FOLDER_NAME_LENGTH)
            require(cleanName.isNotEmpty()) { "Folder name cannot be empty." }
            val docRef = foldersCollection(uid).document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "iconKey" to iconKey.key,
                "colorHex" to colorHex.take(16),
                "sortOrder" to sortOrder.coerceIn(0L, 10_000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateFolder(
        userId: String,
        folderId: String,
        name: String,
        iconKey: FolderIconKey,
        colorHex: String,
    ): Result<Unit> {
        var path = "users/$userId/folders/$folderId"
        return try {
            val uid = requireUserId(userId)
            require(folderId.isNotBlank()) { "Folder ID is missing." }
            val cleanName = name.trim().take(MAX_FOLDER_NAME_LENGTH)
            require(cleanName.isNotEmpty()) { "Folder name cannot be empty." }
            val docRef = foldersCollection(uid).document(folderId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "iconKey" to iconKey.key,
                    "colorHex" to colorHex.take(16),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteFolder(
        userId: String,
        folderId: String,
        noteIdsInFolder: List<String>,
    ): Result<Unit> {
        var path = "users/$userId/folders/$folderId"
        return try {
            val uid = requireUserId(userId)
            require(folderId.isNotBlank()) { "Folder ID is missing." }
            val batch = db.batch()
            noteIdsInFolder.forEach { noteId ->
                if (noteId.isNotBlank()) {
                    batch.update(
                        notesCollection(uid).document(noteId),
                        mapOf(
                            "folderId" to DEFAULT_FOLDER_ID,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.delete(foldersCollection(uid).document(folderId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createNote(
        userId: String,
        folderId: String,
        title: String,
        body: String,
        tags: List<String>,
        pinned: Boolean,
        paperStyle: PaperStyle,
    ): Result<String> {
        var path = "users/$userId/notes"
        return try {
            val uid = requireUserId(userId)
            val docRef = notesCollection(uid).document()
            path = docRef.path
            val safeFolder = folderId.takeIf { it.isNotBlank() && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                ?: DEFAULT_FOLDER_ID
            val safeTags = tags.map { it.trim().removePrefix("#").take(MAX_TAG_LENGTH) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(MAX_NOTE_TAGS)
            val payload = mapOf(
                "userId" to uid,
                "folderId" to safeFolder,
                "title" to title.take(MAX_NOTE_TITLE_LENGTH),
                "body" to body.take(MAX_NOTE_BODY_LENGTH),
                "tags" to safeTags,
                "pinned" to pinned,
                "locked" to false,
                "deleted" to false,
                "paperStyle" to paperStyle.key,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateNoteContent(
        userId: String,
        noteId: String,
        title: String,
        body: String,
        tags: List<String>,
        paperStyle: PaperStyle,
    ): Result<Unit> {
        var path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID is missing." }
            val safeTags = tags.map { it.trim().removePrefix("#").take(MAX_TAG_LENGTH) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(MAX_NOTE_TAGS)
            val docRef = notesCollection(uid).document(noteId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to title.take(MAX_NOTE_TITLE_LENGTH),
                    "body" to body.take(MAX_NOTE_BODY_LENGTH),
                    "tags" to safeTags,
                    "paperStyle" to paperStyle.key,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun setPinned(userId: String, noteId: String, pinned: Boolean): Result<Unit> =
        updateNoteFields(userId, noteId, mapOf("pinned" to pinned))

    override suspend fun setLocked(userId: String, noteId: String, locked: Boolean): Result<Unit> =
        updateNoteFields(userId, noteId, mapOf("locked" to locked))

    override suspend fun setPaperStyle(userId: String, noteId: String, style: PaperStyle): Result<Unit> =
        updateNoteFields(userId, noteId, mapOf("paperStyle" to style.key))

    override suspend fun moveNote(userId: String, noteId: String, targetFolderId: String): Result<Unit> {
        val safeFolder = targetFolderId.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
            ?: DEFAULT_FOLDER_ID
        return updateNoteFields(userId, noteId, mapOf("folderId" to safeFolder))
    }

    override suspend fun moveNotes(userId: String, noteIds: Collection<String>, targetFolderId: String): Result<Unit> {
        var path = "users/$userId/notes"
        return try {
            val uid = requireUserId(userId)
            val safeFolder = targetFolderId.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                ?: DEFAULT_FOLDER_ID
            val batch = db.batch()
            noteIds.forEach { id ->
                if (id.isNotBlank()) {
                    batch.update(
                        notesCollection(uid).document(id),
                        mapOf("folderId" to safeFolder, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun softDeleteNote(userId: String, noteId: String): Result<Unit> =
        updateNoteFields(
            userId,
            noteId,
            mapOf(
                "deleted" to true,
                "pinned" to false,
                "deletedAt" to FieldValue.serverTimestamp(),
            )
        )

    override suspend fun softDeleteNotes(userId: String, noteIds: Collection<String>): Result<Unit> {
        var path = "users/$userId/notes"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            noteIds.forEach { id ->
                if (id.isNotBlank()) {
                    batch.update(
                        notesCollection(uid).document(id),
                        mapOf(
                            "deleted" to true,
                            "pinned" to false,
                            "deletedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun restoreNote(userId: String, noteId: String): Result<Unit> =
        updateNoteFields(
            userId,
            noteId,
            mapOf(
                "deleted" to false,
                "deletedAt" to FieldValue.delete(),
            )
        )

    override suspend fun deleteNotePermanently(userId: String, noteId: String): Result<Unit> {
        var path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID is missing." }
            val docRef = notesCollection(uid).document(noteId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteNotesPermanently(userId: String, noteIds: Collection<String>): Result<Unit> {
        var path = "users/$userId/notes"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            noteIds.forEach { id ->
                if (id.isNotBlank()) {
                    batch.delete(notesCollection(uid).document(id))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun updateNoteFields(
        userId: String,
        noteId: String,
        fields: Map<String, Any>,
    ): Result<Unit> {
        var path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID is missing." }
            val docRef = notesCollection(uid).document(noteId)
            path = docRef.path
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
