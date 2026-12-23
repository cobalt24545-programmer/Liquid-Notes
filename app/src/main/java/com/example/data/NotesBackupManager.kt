package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

const val BACKUP_FORMAT_ID = "GlassNotes"
const val BACKUP_SCHEMA_VERSION = 1
private const val MAX_BACKUP_BYTES = 50 * 1024 * 1024 // 50 MB guard

private const val PREFS_NAME = "notes_prefs"
private const val KEY_LAST_BACKUP_AT_MS = "last_backup_at_ms"
private const val KEY_LAST_BACKUP_NOTES_COUNT = "last_backup_notes_count"
private const val KEY_LAST_BACKUP_FOLDERS_COUNT = "last_backup_folders_count"

enum class BackupRestoreMode {
    MERGE,
    REPLACE,
}

data class BackupImportResult(
    val foldersImported: Int,
    val notesImported: Int,
)

data class BackupMetadata(
    val lastBackupAtMs: Long,
    val notesCount: Int,
    val foldersCount: Int,
)

data class NotesBackupPayload(
    val version: Int,
    val exportedAtMs: Long,
    val folders: List<NoteFolder>,
    val notes: List<NoteItem>,
)

object NotesBackupManager {

    fun suggestedFileName(nowMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
        return "Notes-Backup-$stamp.json"
    }

    fun readLastBackupMetadata(context: Context): BackupMetadata? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val atMs = prefs.getLong(KEY_LAST_BACKUP_AT_MS, 0L)
        if (atMs <= 0L) return null
        return BackupMetadata(
            lastBackupAtMs = atMs,
            notesCount = prefs.getInt(KEY_LAST_BACKUP_NOTES_COUNT, 0),
            foldersCount = prefs.getInt(KEY_LAST_BACKUP_FOLDERS_COUNT, 0),
        )
    }

    fun saveLastBackupMetadata(
        context: Context,
        atMs: Long,
        notesCount: Int,
        foldersCount: Int,
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_BACKUP_AT_MS, atMs)
            .putInt(KEY_LAST_BACKUP_NOTES_COUNT, notesCount)
            .putInt(KEY_LAST_BACKUP_FOLDERS_COUNT, foldersCount)
            .apply()
    }

    fun formatBackupSummary(metadata: BackupMetadata?): String {
        if (metadata == null) return "No backup saved yet"
        val dateStr = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault())
            .format(Date(metadata.lastBackupAtMs))
        val noteLabel = if (metadata.notesCount == 1) "1 note" else "${metadata.notesCount} notes"
        val folderLabel = if (metadata.foldersCount == 1) "1 folder" else "${metadata.foldersCount} folders"
        return "Last backup: $dateStr ($noteLabel, $folderLabel)"
    }

    fun serialize(folders: List<NoteFolder>, notes: List<NoteItem>, exportedAtMs: Long): String {
        val root = JSONObject().apply {
            put("app", BACKUP_FORMAT_ID)
            put("version", BACKUP_SCHEMA_VERSION)
            put("exportedAtMs", exportedAtMs)
            put("folders", JSONArray().apply {
                folders.forEach { folder ->
                    put(
                        JSONObject().apply {
                            put("id", folder.id)
                            put("name", folder.name)
                            put("iconKey", folder.iconKey)
                            put("colorHex", folder.colorHex)
                            put("sortOrder", folder.sortOrder)
                            put("createdAtMs", folder.createdAt ?: exportedAtMs)
                            put("updatedAtMs", folder.updatedAt ?: folder.createdAt ?: exportedAtMs)
                        }
                    )
                }
            })
            put("notes", JSONArray().apply {
                notes.forEach { note ->
                    put(
                        JSONObject().apply {
                            put("id", note.id)
                            put("folderId", note.folderId)
                            put("title", note.title)
                            put("body", note.body)
                            put("tags", JSONArray().apply {
                                note.tags.forEach { put(it) }
                            })
                            put("pinned", note.pinned)
                            put("locked", note.locked)
                            put("deleted", note.deleted)
                            if (note.deletedAt != null) {
                                put("deletedAtMs", note.deletedAt)
                            } else {
                                put("deletedAtMs", JSONObject.NULL)
                            }
                            put("paperStyle", note.paperStyle)
                            put("createdAtMs", note.createdAt ?: exportedAtMs)
                            put("updatedAtMs", note.updatedAt ?: note.createdAt ?: exportedAtMs)
                        }
                    )
                }
            })
        }
        return root.toString(2)
    }

    fun parse(rawJson: String): Result<NotesBackupPayload> = try {
        val root = JSONObject(rawJson)
        val version = root.optInt("version", 1)
        val foldersJson = root.optJSONArray("folders")
        val notesJson = root.optJSONArray("notes")
        require(foldersJson != null || notesJson != null) {
            "This file doesn't look like a valid Notes backup."
        }
        val now = System.currentTimeMillis()
        val exportedAtMs = root.optLong("exportedAtMs", now).takeIf { it > 0L } ?: now

        val folders = mutableListOf<NoteFolder>()
        if (foldersJson != null) {
            for (i in 0 until foldersJson.length()) {
                val obj = foldersJson.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim().take(MAX_FOLDER_NAME_LENGTH)
                if (name.isEmpty()) continue
                val id = obj.optString("id", "").trim()
                    .ifBlank { "local_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
                val createdAtMs = obj.optLong("createdAtMs", exportedAtMs).takeIf { it > 0L } ?: exportedAtMs
                val updatedAtMs = obj.optLong("updatedAtMs", createdAtMs).takeIf { it > 0L } ?: createdAtMs
                folders += NoteFolder(
                    id = id,
                    name = name,
                    iconKey = FolderIconKey.fromKey(obj.optString("iconKey", FolderIconKey.FOLDER.key)).key,
                    colorHex = obj.optString("colorHex", "#D99B00").take(16).ifBlank { "#D99B00" },
                    sortOrder = obj.optLong("sortOrder", i.toLong()).coerceIn(0L, 10_000L),
                    createdAt = createdAtMs,
                    updatedAt = updatedAtMs,
                )
            }
        }

        val notes = mutableListOf<NoteItem>()
        if (notesJson != null) {
            for (i in 0 until notesJson.length()) {
                val obj = notesJson.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                    .ifBlank { "local_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
                val tagsList = mutableListOf<String>()
                val tagsArr = obj.optJSONArray("tags")
                if (tagsArr != null) {
                    for (t in 0 until tagsArr.length()) {
                        val tag = tagsArr.optString(t, "").trim()
                        if (tag.isNotEmpty()) tagsList += tag
                    }
                }
                val deleted = obj.optBoolean("deleted", false)
                val deletedAtMs = if (deleted && !obj.isNull("deletedAtMs")) {
                    obj.optLong("deletedAtMs", exportedAtMs).takeIf { it > 0L }
                } else null
                val createdAtMs = obj.optLong("createdAtMs", exportedAtMs).takeIf { it > 0L } ?: exportedAtMs
                val updatedAtMs = obj.optLong("updatedAtMs", createdAtMs).takeIf { it > 0L } ?: createdAtMs

                notes += NoteItem(
                    id = id,
                    folderId = obj.optString("folderId", DEFAULT_FOLDER_ID).ifBlank { DEFAULT_FOLDER_ID },
                    title = obj.optString("title", "").take(MAX_NOTE_TITLE_LENGTH),
                    body = obj.optString("body", "").take(MAX_NOTE_BODY_LENGTH),
                    tags = sanitizeNoteTags(tagsList),
                    pinned = obj.optBoolean("pinned", false),
                    locked = obj.optBoolean("locked", false),
                    deleted = deleted,
                    deletedAt = deletedAtMs,
                    paperStyle = PaperStyle.fromKey(obj.optString("paperStyle", PaperStyle.PLAIN.key)).key,
                    createdAt = createdAtMs,
                    updatedAt = updatedAtMs,
                )
            }
        }

        Result.success(
            NotesBackupPayload(
                version = version,
                exportedAtMs = exportedAtMs,
                folders = folders,
                notes = notes,
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalArgumentException(
                "Could not read backup file. Please choose a valid Notes JSON backup.",
                e,
            )
        )
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        repository: LocalNotesRepository,
    ): Result<BackupMetadata> = withContext(Dispatchers.IO) {
        try {
            val (folders, notes) = repository.getSnapshot()
            val now = System.currentTimeMillis()
            val json = serialize(folders = folders, notes = notes, exportedAtMs = now)
            val stream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Couldn't open destination file."))
            stream.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            saveLastBackupMetadata(
                context = context,
                atMs = now,
                notesCount = notes.size,
                foldersCount = folders.size,
            )
            Result.success(
                BackupMetadata(
                    lastBackupAtMs = now,
                    notesCount = notes.size,
                    foldersCount = folders.size,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readFromUri(
        context: Context,
        uri: Uri,
    ): Result<NotesBackupPayload> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Couldn't open backup file."))
            val bytes = stream.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_BACKUP_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Backup file is too large (over 50 MB).")
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
            parse(bytes.toString(Charsets.UTF_8))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
