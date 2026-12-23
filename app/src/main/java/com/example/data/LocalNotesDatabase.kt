package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Date
import java.util.UUID

private const val TAG_SEPARATOR = "\u001F"

@Entity(tableName = "local_folders")
data class LocalFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: String,
    val sortOrder: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long,
) {
    fun toModel(): NoteFolder = NoteFolder(
        id = id,
        userId = LOCAL_USER_ID,
        name = name,
        iconKey = iconKey,
        colorHex = colorHex,
        sortOrder = sortOrder,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs)),
    )
}

@Entity(tableName = "local_notes")
data class LocalNoteEntity(
    @PrimaryKey val id: String,
    val folderId: String,
    val title: String,
    val body: String,
    val serializedTags: String,
    val pinned: Boolean,
    val locked: Boolean,
    val deleted: Boolean,
    val deletedAtMs: Long?,
    val paperStyle: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
) {
    fun toModel(): NoteItem = NoteItem(
        id = id,
        userId = LOCAL_USER_ID,
        folderId = folderId,
        title = title,
        body = body,
        tags = if (serializedTags.isEmpty()) emptyList() else serializedTags.split(TAG_SEPARATOR).filter { it.isNotEmpty() },
        pinned = pinned,
        locked = locked,
        deleted = deleted,
        deletedAt = deletedAtMs?.let { Timestamp(Date(it)) },
        paperStyle = paperStyle,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs)),
    )
}

@Dao
interface LocalNotesDao {
    @Query("SELECT * FROM local_folders ORDER BY sortOrder ASC, LOWER(name) ASC")
    fun observeFolders(): Flow<List<LocalFolderEntity>>

    @Query("SELECT * FROM local_folders ORDER BY sortOrder ASC, LOWER(name) ASC")
    suspend fun getAllFoldersOnce(): List<LocalFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: LocalFolderEntity)

    @Query("UPDATE local_folders SET name = :name, iconKey = :iconKey, colorHex = :colorHex, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateFolder(id: String, name: String, iconKey: String, colorHex: String, updatedAtMs: Long)

    @Query("DELETE FROM local_folders WHERE id = :id")
    suspend fun deleteFolderById(id: String)

    @Query("SELECT * FROM local_notes")
    fun observeNotes(): Flow<List<LocalNoteEntity>>

    @Query("SELECT * FROM local_notes")
    suspend fun getAllNotesOnce(): List<LocalNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: LocalNoteEntity)

    @Query("UPDATE local_notes SET title = :title, body = :body, serializedTags = :tags, paperStyle = :paperStyle, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateNoteContent(id: String, title: String, body: String, tags: String, paperStyle: String, updatedAtMs: Long)

    @Query("UPDATE local_notes SET pinned = :pinned, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, updatedAtMs: Long)

    @Query("UPDATE local_notes SET locked = :locked, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun setLocked(id: String, locked: Boolean, updatedAtMs: Long)

    @Query("UPDATE local_notes SET paperStyle = :style, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun setPaperStyle(id: String, style: String, updatedAtMs: Long)

    @Query("UPDATE local_notes SET folderId = :folderId, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun moveNote(id: String, folderId: String, updatedAtMs: Long)

    @Query("UPDATE local_notes SET folderId = :folderId, updatedAtMs = :updatedAtMs WHERE id IN (:ids)")
    suspend fun moveNotes(ids: List<String>, folderId: String, updatedAtMs: Long)

    @Query("UPDATE local_notes SET deleted = 1, pinned = 0, deletedAtMs = :nowMs, updatedAtMs = :nowMs WHERE id = :id")
    suspend fun softDeleteNote(id: String, nowMs: Long)

    @Query("UPDATE local_notes SET deleted = 1, pinned = 0, deletedAtMs = :nowMs, updatedAtMs = :nowMs WHERE id IN (:ids)")
    suspend fun softDeleteNotes(ids: List<String>, nowMs: Long)

    @Query("UPDATE local_notes SET deleted = 0, deletedAtMs = NULL, updatedAtMs = :nowMs WHERE id = :id")
    suspend fun restoreNote(id: String, nowMs: Long)

    @Query("DELETE FROM local_notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    @Query("DELETE FROM local_notes WHERE id IN (:ids)")
    suspend fun deleteNotesByIds(ids: List<String>)

    @Query("DELETE FROM local_notes")
    suspend fun clearAllNotes()

    @Query("DELETE FROM local_folders")
    suspend fun clearAllFolders()
}

@Database(
    entities = [LocalFolderEntity::class, LocalNoteEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LocalNotesDatabase : RoomDatabase() {
    abstract fun localNotesDao(): LocalNotesDao

    companion object {
        @Volatile
        private var INSTANCE: LocalNotesDatabase? = null

        fun getInstance(context: Context): LocalNotesDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalNotesDatabase::class.java,
                    "glass_notes_local.db",
                ).build().also { INSTANCE = it }
            }
    }
}

class LocalNotesRepository(
    private val dao: LocalNotesDao,
) : NotesDataSource {

    constructor(context: Context) : this(LocalNotesDatabase.getInstance(context).localNotesDao())

    override fun observeFolders(userId: String): Flow<List<NoteFolder>> =
        dao.observeFolders().map { list -> list.map { it.toModel() } }

    override fun observeNotes(userId: String): Flow<List<NoteItem>> =
        dao.observeNotes().map { list -> list.map { it.toModel() } }

    suspend fun getSnapshot(): Pair<List<NoteFolder>, List<NoteItem>> =
        dao.getAllFoldersOnce().map { it.toModel() } to dao.getAllNotesOnce().map { it.toModel() }

    suspend fun clearAll(): Result<Unit> = runSafe {
        dao.clearAllNotes()
        dao.clearAllFolders()
    }

    override suspend fun createFolder(
        userId: String,
        name: String,
        iconKey: FolderIconKey,
        colorHex: String,
        sortOrder: Long,
    ): Result<String> = runSafe {
        val cleanName = name.trim().take(MAX_FOLDER_NAME_LENGTH)
        require(cleanName.isNotEmpty()) { "Folder name cannot be empty." }
        val id = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        dao.upsertFolder(
            LocalFolderEntity(
                id = id,
                name = cleanName,
                iconKey = iconKey.key,
                colorHex = colorHex.take(16),
                sortOrder = sortOrder.coerceIn(0L, 10_000L),
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        id
    }

    override suspend fun updateFolder(
        userId: String,
        folderId: String,
        name: String,
        iconKey: FolderIconKey,
        colorHex: String,
    ): Result<Unit> = runSafe {
        val cleanName = name.trim().take(MAX_FOLDER_NAME_LENGTH)
        require(cleanName.isNotEmpty()) { "Folder name cannot be empty." }
        dao.updateFolder(folderId, cleanName, iconKey.key, colorHex.take(16), System.currentTimeMillis())
    }

    override suspend fun deleteFolder(
        userId: String,
        folderId: String,
        noteIdsInFolder: List<String>,
    ): Result<Unit> = runSafe {
        val now = System.currentTimeMillis()
        if (noteIdsInFolder.isNotEmpty()) {
            dao.moveNotes(noteIdsInFolder, DEFAULT_FOLDER_ID, now)
        }
        dao.deleteFolderById(folderId)
    }

    override suspend fun createNote(
        userId: String,
        folderId: String,
        title: String,
        body: String,
        tags: List<String>,
        pinned: Boolean,
        paperStyle: PaperStyle,
    ): Result<String> = runSafe {
        val id = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val safeTags = sanitizeTags(tags)
        dao.upsertNote(
            LocalNoteEntity(
                id = id,
                folderId = folderId.ifBlank { DEFAULT_FOLDER_ID },
                title = title.take(MAX_NOTE_TITLE_LENGTH),
                body = body.take(MAX_NOTE_BODY_LENGTH),
                serializedTags = safeTags.joinToString(TAG_SEPARATOR),
                pinned = pinned,
                locked = false,
                deleted = false,
                deletedAtMs = null,
                paperStyle = paperStyle.key,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        id
    }

    override suspend fun updateNoteContent(
        userId: String,
        noteId: String,
        title: String,
        body: String,
        tags: List<String>,
        paperStyle: PaperStyle,
    ): Result<Unit> = runSafe {
        dao.updateNoteContent(
            id = noteId,
            title = title.take(MAX_NOTE_TITLE_LENGTH),
            body = body.take(MAX_NOTE_BODY_LENGTH),
            tags = sanitizeTags(tags).joinToString(TAG_SEPARATOR),
            paperStyle = paperStyle.key,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    override suspend fun setPinned(userId: String, noteId: String, pinned: Boolean): Result<Unit> = runSafe {
        dao.setPinned(noteId, pinned, System.currentTimeMillis())
    }

    override suspend fun setLocked(userId: String, noteId: String, locked: Boolean): Result<Unit> = runSafe {
        dao.setLocked(noteId, locked, System.currentTimeMillis())
    }

    override suspend fun setPaperStyle(userId: String, noteId: String, style: PaperStyle): Result<Unit> = runSafe {
        dao.setPaperStyle(noteId, style.key, System.currentTimeMillis())
    }

    override suspend fun moveNote(userId: String, noteId: String, targetFolderId: String): Result<Unit> = runSafe {
        dao.moveNote(noteId, targetFolderId.ifBlank { DEFAULT_FOLDER_ID }, System.currentTimeMillis())
    }

    override suspend fun moveNotes(
        userId: String,
        noteIds: Collection<String>,
        targetFolderId: String,
    ): Result<Unit> = runSafe {
        if (noteIds.isNotEmpty()) {
            dao.moveNotes(noteIds.toList(), targetFolderId.ifBlank { DEFAULT_FOLDER_ID }, System.currentTimeMillis())
        }
    }

    override suspend fun softDeleteNote(userId: String, noteId: String): Result<Unit> = runSafe {
        dao.softDeleteNote(noteId, System.currentTimeMillis())
    }

    override suspend fun softDeleteNotes(userId: String, noteIds: Collection<String>): Result<Unit> = runSafe {
        if (noteIds.isNotEmpty()) {
            dao.softDeleteNotes(noteIds.toList(), System.currentTimeMillis())
        }
    }

    override suspend fun restoreNote(userId: String, noteId: String): Result<Unit> = runSafe {
        dao.restoreNote(noteId, System.currentTimeMillis())
    }

    override suspend fun deleteNotePermanently(userId: String, noteId: String): Result<Unit> = runSafe {
        dao.deleteNoteById(noteId)
    }

    override suspend fun deleteNotesPermanently(userId: String, noteIds: Collection<String>): Result<Unit> = runSafe {
        if (noteIds.isNotEmpty()) {
            dao.deleteNotesByIds(noteIds.toList())
        }
    }

    private fun sanitizeTags(tags: List<String>): List<String> =
        tags.map { it.trim().removePrefix("#").take(MAX_TAG_LENGTH) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_NOTE_TAGS)

    private suspend fun <T> runSafe(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
