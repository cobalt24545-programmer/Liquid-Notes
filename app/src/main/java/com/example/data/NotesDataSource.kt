package com.example.data

import kotlinx.coroutines.flow.Flow

const val LOCAL_USER_ID = "local_device"

interface NotesDataSource {
    fun observeFolders(userId: String): Flow<List<NoteFolder>>
    fun observeNotes(userId: String): Flow<List<NoteItem>>

    suspend fun createFolder(
        userId: String,
        name: String,
        iconKey: FolderIconKey,
        colorHex: String,
        sortOrder: Long,
    ): Result<String>

    suspend fun updateFolder(
        userId: String,
        folderId: String,
        name: String,
        iconKey: FolderIconKey,
        colorHex: String,
    ): Result<Unit>

    suspend fun deleteFolder(
        userId: String,
        folderId: String,
        noteIdsInFolder: List<String>,
    ): Result<Unit>

    suspend fun createNote(
        userId: String,
        folderId: String = DEFAULT_FOLDER_ID,
        title: String = "",
        body: String = "",
        tags: List<String> = emptyList(),
        pinned: Boolean = false,
        paperStyle: PaperStyle = PaperStyle.PLAIN,
    ): Result<String>

    suspend fun updateNoteContent(
        userId: String,
        noteId: String,
        title: String,
        body: String,
        tags: List<String>,
        paperStyle: PaperStyle,
    ): Result<Unit>

    suspend fun setPinned(userId: String, noteId: String, pinned: Boolean): Result<Unit>
    suspend fun setLocked(userId: String, noteId: String, locked: Boolean): Result<Unit>
    suspend fun setPaperStyle(userId: String, noteId: String, style: PaperStyle): Result<Unit>
    suspend fun moveNote(userId: String, noteId: String, targetFolderId: String): Result<Unit>
    suspend fun moveNotes(userId: String, noteIds: Collection<String>, targetFolderId: String): Result<Unit>
    suspend fun softDeleteNote(userId: String, noteId: String): Result<Unit>
    suspend fun softDeleteNotes(userId: String, noteIds: Collection<String>): Result<Unit>
    suspend fun restoreNote(userId: String, noteId: String): Result<Unit>
    suspend fun deleteNotePermanently(userId: String, noteId: String): Result<Unit>
    suspend fun deleteNotesPermanently(userId: String, noteIds: Collection<String>): Result<Unit>
}
