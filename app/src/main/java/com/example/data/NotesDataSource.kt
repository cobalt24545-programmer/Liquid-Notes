package com.example.data

import kotlinx.coroutines.flow.Flow

interface NotesDataSource {
    fun observeFolders(): Flow<List<NoteFolder>>
    fun observeNotes(): Flow<List<NoteItem>>

    suspend fun createFolder(
        name: String,
        iconKey: FolderIconKey,
        colorHex: String,
        sortOrder: Long,
    ): Result<String>

    suspend fun updateFolder(
        folderId: String,
        name: String,
        iconKey: FolderIconKey,
        colorHex: String,
    ): Result<Unit>

    suspend fun deleteFolder(
        folderId: String,
        noteIdsInFolder: List<String>,
    ): Result<Unit>

    suspend fun createNote(
        folderId: String = DEFAULT_FOLDER_ID,
        title: String = "",
        body: String = "",
        tags: List<String> = emptyList(),
        pinned: Boolean = false,
        paperStyle: PaperStyle = PaperStyle.PLAIN,
    ): Result<String>

    suspend fun updateNoteContent(
        noteId: String,
        title: String,
        body: String,
        tags: List<String>,
        paperStyle: PaperStyle,
    ): Result<Unit>

    suspend fun setPinned(noteId: String, pinned: Boolean): Result<Unit>
    suspend fun setLocked(noteId: String, locked: Boolean): Result<Unit>
    suspend fun setPaperStyle(noteId: String, style: PaperStyle): Result<Unit>
    suspend fun moveNote(noteId: String, targetFolderId: String): Result<Unit>
    suspend fun moveNotes(noteIds: Collection<String>, targetFolderId: String): Result<Unit>
    suspend fun softDeleteNote(noteId: String): Result<Unit>
    suspend fun softDeleteNotes(noteIds: Collection<String>): Result<Unit>
    suspend fun restoreNote(noteId: String): Result<Unit>
    suspend fun deleteNotePermanently(noteId: String): Result<Unit>
    suspend fun deleteNotesPermanently(noteIds: Collection<String>): Result<Unit>
}
