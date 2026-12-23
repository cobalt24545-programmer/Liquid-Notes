package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupImportResult
import com.example.data.BackupRestoreMode
import com.example.data.DEFAULT_FOLDER_ID
import com.example.data.FolderFilter
import com.example.data.FolderIconKey
import com.example.data.LocalNotesRepository
import com.example.data.NoteFolder
import com.example.data.NoteItem
import com.example.data.NoteSortOption
import com.example.data.NoteViewMode
import com.example.data.NotesBackupPayload
import com.example.data.NotesScreenRoute
import com.example.data.PaperStyle
import com.example.data.displayTitle
import com.example.data.effectiveTimestampMs
import com.example.data.friendlyErrorMessage
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SaveStatus {
    IDLE,
    SAVING,
    SAVED,
    ERROR,
}

data class NotesUiControls(
    val route: NotesScreenRoute = NotesScreenRoute.Folders,
    val selectedFolderFilter: FolderFilter = FolderFilter.AllNotes,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val sortOption: NoteSortOption = NoteSortOption.DATE_EDITED,
    val viewMode: NoteViewMode = NoteViewMode.LIST,
    val isSelectionMode: Boolean = false,
    val selectedNoteIds: Set<String> = emptySet(),
    val isEditingFolders: Boolean = false,
    val saveStatus: SaveStatus = SaveStatus.IDLE,
    val statusBanner: String? = null,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val unlockedNoteIds: Set<String> = emptySet(),
)

class NotesViewModel(
    private val repository: LocalNotesRepository,
) : ViewModel() {

    val foldersState: StateFlow<UiState<List<NoteFolder>>> = repository.observeFolders()
        .map<List<NoteFolder>, UiState<List<NoteFolder>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(friendlyErrorMessage(error)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val notesState: StateFlow<UiState<List<NoteItem>>> = repository.observeNotes()
        .map<List<NoteItem>, UiState<List<NoteItem>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(friendlyErrorMessage(error)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    private val _controls = MutableStateFlow(NotesUiControls())
    val controls: StateFlow<NotesUiControls> = _controls.asStateFlow()

    private var saveJob: Job? = null

    fun openFolder(filter: FolderFilter) {
        _controls.update {
            it.copy(
                route = NotesScreenRoute.NotesList(filter),
                selectedFolderFilter = filter,
                isSelectionMode = false,
                selectedNoteIds = emptySet(),
                isSearchActive = false,
                searchQuery = "",
                isEditingFolders = false,
            )
        }
    }

    fun openNote(noteId: String, returnFilter: FolderFilter = _controls.value.selectedFolderFilter) {
        _controls.update {
            it.copy(
                route = NotesScreenRoute.Editor(noteId, returnFilter),
                selectedFolderFilter = returnFilter,
                isSelectionMode = false,
                selectedNoteIds = emptySet(),
                saveStatus = SaveStatus.IDLE,
            )
        }
    }

    fun navigateBack() {
        val current = _controls.value.route
        when (current) {
            is NotesScreenRoute.Editor -> {
                _controls.update {
                    it.copy(
                        route = NotesScreenRoute.NotesList(current.returnFilter),
                        saveStatus = SaveStatus.IDLE,
                    )
                }
            }
            is NotesScreenRoute.NotesList -> {
                _controls.update {
                    it.copy(
                        route = NotesScreenRoute.Folders,
                        isSelectionMode = false,
                        selectedNoteIds = emptySet(),
                        isSearchActive = false,
                        searchQuery = "",
                    )
                }
            }
            NotesScreenRoute.Folders -> Unit
        }
    }

    fun setSearchQuery(query: String) {
        _controls.update { it.copy(searchQuery = query) }
    }

    fun setSearchActive(active: Boolean) {
        _controls.update {
            it.copy(isSearchActive = active, searchQuery = if (active) it.searchQuery else "")
        }
    }

    fun setSortOption(option: NoteSortOption) {
        _controls.update { it.copy(sortOption = option) }
    }

    fun setViewMode(mode: NoteViewMode) {
        _controls.update { it.copy(viewMode = mode) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _controls.update { it.copy(themeMode = mode) }
    }

    fun toggleEditingFolders() {
        _controls.update { it.copy(isEditingFolders = !it.isEditingFolders) }
    }

    fun toggleSelectionMode(enabled: Boolean = !_controls.value.isSelectionMode) {
        _controls.update {
            it.copy(isSelectionMode = enabled, selectedNoteIds = if (enabled) it.selectedNoteIds else emptySet())
        }
    }

    fun toggleNoteSelected(noteId: String) {
        _controls.update { state ->
            val next = if (noteId in state.selectedNoteIds) {
                state.selectedNoteIds - noteId
            } else {
                state.selectedNoteIds + noteId
            }
            state.copy(selectedNoteIds = next)
        }
    }

    fun selectAllNotes(ids: List<String>) {
        _controls.update { state ->
            val allSelected = ids.isNotEmpty() && ids.all { it in state.selectedNoteIds }
            state.copy(selectedNoteIds = if (allSelected) emptySet() else ids.toSet())
        }
    }

    fun unlockNoteInSession(noteId: String) {
        _controls.update { it.copy(unlockedNoteIds = it.unlockedNoteIds + noteId) }
    }

    fun showBanner(message: String) {
        _controls.update { it.copy(statusBanner = message) }
    }

    fun dismissBanner() {
        _controls.update { it.copy(statusBanner = null) }
    }

    fun createNewNote(
        filter: FolderFilter = _controls.value.selectedFolderFilter,
        initialTitle: String = "",
        initialBody: String = "",
        onCreated: ((String) -> Unit)? = null,
    ) {
        val folderId = when (filter) {
            is FolderFilter.Custom -> filter.folderId
            else -> DEFAULT_FOLDER_ID
        }
        val tags = when (filter) {
            is FolderFilter.Tag -> listOf(filter.tag)
            else -> emptyList()
        }
        val pinned = filter is FolderFilter.Pinned
        val returnFilter = if (filter is FolderFilter.RecentlyDeleted) FolderFilter.AllNotes else filter

        viewModelScope.launch {
            repository.createNote(
                folderId = folderId,
                title = initialTitle,
                body = initialBody,
                tags = tags,
                pinned = pinned,
            ).onSuccess { newId ->
                openNote(newId, returnFilter)
                onCreated?.invoke(newId)
            }.onFailure { error ->
                _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
            }
        }
    }

    fun duplicateNote(note: NoteItem) {
        viewModelScope.launch {
            repository.createNote(
                folderId = note.folderId,
                title = if (note.title.isBlank()) "" else "${note.title} Copy",
                body = note.body,
                tags = note.tags,
                pinned = false,
                paperStyle = PaperStyle.fromKey(note.paperStyle),
            ).onSuccess {
                _controls.update { state -> state.copy(statusBanner = "Note duplicated") }
            }.onFailure { error ->
                _controls.update { state -> state.copy(statusBanner = friendlyErrorMessage(error)) }
            }
        }
    }

    fun scheduleSaveNote(
        noteId: String,
        title: String,
        body: String,
        tags: List<String>,
        paperStyle: PaperStyle,
    ) {
        saveJob?.cancel()
        _controls.update { it.copy(saveStatus = SaveStatus.SAVING) }
        saveJob = viewModelScope.launch {
            delay(450L)
            persistNote(noteId, title, body, tags, paperStyle)
        }
    }

    fun saveNoteImmediately(
        noteId: String,
        title: String,
        body: String,
        tags: List<String>,
        paperStyle: PaperStyle,
    ) {
        saveJob?.cancel()
        viewModelScope.launch {
            persistNote(noteId, title, body, tags, paperStyle)
        }
    }

    private suspend fun persistNote(
        noteId: String,
        title: String,
        body: String,
        tags: List<String>,
        paperStyle: PaperStyle,
    ) {
        _controls.update { it.copy(saveStatus = SaveStatus.SAVING) }
        repository.updateNoteContent(
            noteId = noteId,
            title = title,
            body = body,
            tags = tags,
            paperStyle = paperStyle,
        ).onSuccess {
            _controls.update { it.copy(saveStatus = SaveStatus.SAVED) }
        }.onFailure { error ->
            _controls.update {
                it.copy(
                    saveStatus = SaveStatus.ERROR,
                    statusBanner = friendlyErrorMessage(error),
                )
            }
        }
    }

    fun togglePin(note: NoteItem) {
        viewModelScope.launch {
            repository.setPinned(note.id, !note.pinned)
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun toggleLock(note: NoteItem) {
        viewModelScope.launch {
            val nextLocked = !note.locked
            repository.setLocked(note.id, nextLocked)
                .onSuccess {
                    _controls.update { state ->
                        val unlocked = if (nextLocked) {
                            state.unlockedNoteIds + note.id
                        } else {
                            state.unlockedNoteIds - note.id
                        }
                        state.copy(
                            unlockedNoteIds = unlocked,
                            statusBanner = if (nextLocked) "Note locked" else "Note unlocked",
                        )
                    }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun setPaperStyle(noteId: String, style: PaperStyle) {
        viewModelScope.launch {
            repository.setPaperStyle(noteId, style)
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun moveNote(noteId: String, folderId: String, folderLabel: String) {
        viewModelScope.launch {
            repository.moveNote(noteId, folderId)
                .onSuccess {
                    _controls.update { it.copy(statusBanner = "Moved to $folderLabel") }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun moveSelectedNotes(folderId: String, folderLabel: String) {
        val ids = _controls.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.moveNotes(ids, folderId)
                .onSuccess {
                    _controls.update {
                        it.copy(
                            isSelectionMode = false,
                            selectedNoteIds = emptySet(),
                            statusBanner = "Moved ${ids.size} note${if (ids.size == 1) "" else "s"} to $folderLabel",
                        )
                    }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun softDeleteNote(noteId: String, navigateBackIfOpen: Boolean = false) {
        saveJob?.cancel()
        viewModelScope.launch {
            repository.softDeleteNote(noteId)
                .onSuccess {
                    _controls.update { state ->
                        val nextRoute = if (navigateBackIfOpen && state.route is NotesScreenRoute.Editor) {
                            NotesScreenRoute.NotesList(state.route.returnFilter)
                        } else state.route
                        state.copy(
                            route = nextRoute,
                            statusBanner = "Moved to Recently Deleted",
                        )
                    }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun softDeleteSelectedNotes() {
        val ids = _controls.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.softDeleteNotes(ids)
                .onSuccess {
                    _controls.update {
                        it.copy(
                            isSelectionMode = false,
                            selectedNoteIds = emptySet(),
                            statusBanner = "Moved ${ids.size} note${if (ids.size == 1) "" else "s"} to Recently Deleted",
                        )
                    }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun restoreNote(noteId: String) {
        viewModelScope.launch {
            repository.restoreNote(noteId)
                .onSuccess {
                    _controls.update { it.copy(statusBanner = "Note restored") }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun deleteNoteForever(noteId: String, navigateBackIfOpen: Boolean = false) {
        viewModelScope.launch {
            repository.deleteNotePermanently(noteId)
                .onSuccess {
                    _controls.update { state ->
                        val nextRoute = if (navigateBackIfOpen && state.route is NotesScreenRoute.Editor) {
                            NotesScreenRoute.NotesList(state.route.returnFilter)
                        } else state.route
                        state.copy(route = nextRoute, statusBanner = "Note permanently deleted")
                    }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun emptyRecentlyDeleted(deletedNotes: List<NoteItem>) {
        if (deletedNotes.isEmpty()) return
        viewModelScope.launch {
            repository.deleteNotesPermanently(deletedNotes.map { it.id })
                .onSuccess {
                    _controls.update { it.copy(statusBanner = "Recently Deleted emptied") }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun deleteSelectedNotesForever() {
        val ids = _controls.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteNotesPermanently(ids)
                .onSuccess {
                    _controls.update {
                        it.copy(
                            isSelectionMode = false,
                            selectedNoteIds = emptySet(),
                            statusBanner = "Permanently deleted ${ids.size} note${if (ids.size == 1) "" else "s"}",
                        )
                    }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun createFolder(name: String, iconKey: FolderIconKey, colorHex: String, currentCount: Int) {
        viewModelScope.launch {
            repository.createFolder(
                name = name,
                iconKey = iconKey,
                colorHex = colorHex,
                sortOrder = currentCount.toLong(),
            ).onFailure { error ->
                _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
            }
        }
    }

    fun updateFolder(folderId: String, name: String, iconKey: FolderIconKey, colorHex: String) {
        viewModelScope.launch {
            repository.updateFolder(
                folderId = folderId,
                name = name,
                iconKey = iconKey,
                colorHex = colorHex,
            ).onFailure { error ->
                _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
            }
        }
    }

    fun deleteFolder(folder: NoteFolder, notes: List<NoteItem>) {
        val noteIds = notes.filter { it.folderId == folder.id }.map { it.id }
        viewModelScope.launch {
            repository.deleteFolder(folder.id, noteIds)
                .onSuccess {
                    _controls.update { state ->
                        val nextRoute = if (state.route is NotesScreenRoute.NotesList &&
                            state.route.filter == FolderFilter.Custom(folder.id)
                        ) {
                            NotesScreenRoute.Folders
                        } else state.route
                        state.copy(
                            route = nextRoute,
                            statusBanner = if (noteIds.isEmpty()) "Deleted \"${folder.name}\""
                            else "Deleted \"${folder.name}\" — notes moved to Notes",
                        )
                    }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    fun restoreBackup(
        payload: NotesBackupPayload,
        mode: BackupRestoreMode,
    ) {
        saveJob?.cancel()
        viewModelScope.launch {
            repository.importBackup(payload, mode)
                .onSuccess { result: BackupImportResult ->
                    val noteLabel = if (result.notesImported == 1) "1 note" else "${result.notesImported} notes"
                    val folderLabel = if (result.foldersImported == 1) "1 folder" else "${result.foldersImported} folders"
                    val verb = if (mode == BackupRestoreMode.REPLACE) "Restored" else "Merged"
                    _controls.update { state ->
                        state.copy(
                            route = if (mode == BackupRestoreMode.REPLACE) NotesScreenRoute.Folders else state.route,
                            isSelectionMode = false,
                            selectedNoteIds = emptySet(),
                            statusBanner = "$verb $noteLabel & $folderLabel",
                        )
                    }
                }
                .onFailure { error ->
                    _controls.update { it.copy(statusBanner = friendlyErrorMessage(error)) }
                }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5000L

        fun filterNotes(
            notes: List<NoteItem>,
            filter: FolderFilter,
            searchQuery: String,
            sortOption: NoteSortOption,
        ): List<NoteItem> {
            val base = when (filter) {
                FolderFilter.AllNotes -> notes.filter { !it.deleted }
                FolderFilter.DefaultNotes -> notes.filter { !it.deleted && it.folderId == DEFAULT_FOLDER_ID }
                FolderFilter.Pinned -> notes.filter { !it.deleted && it.pinned }
                FolderFilter.RecentlyDeleted -> notes.filter { it.deleted }
                is FolderFilter.Custom -> notes.filter { !it.deleted && it.folderId == filter.folderId }
                is FolderFilter.Tag -> notes.filter { !it.deleted && it.tags.any { t -> t.equals(filter.tag, ignoreCase = true) } }
            }
            val q = searchQuery.trim()
            val searched = if (q.isEmpty()) base else base.filter { note ->
                note.title.contains(q, ignoreCase = true) ||
                    note.body.contains(q, ignoreCase = true) ||
                    note.tags.any { it.contains(q, ignoreCase = true) }
            }
            return when (sortOption) {
                NoteSortOption.DATE_EDITED -> searched.sortedWith(
                    compareByDescending<NoteItem> { it.pinned && !it.deleted }
                        .thenByDescending { it.effectiveTimestampMs() }
                )
                NoteSortOption.DATE_CREATED -> searched.sortedWith(
                    compareByDescending<NoteItem> { it.pinned && !it.deleted }
                        .thenByDescending { it.createdAt ?: it.effectiveTimestampMs() }
                )
                NoteSortOption.TITLE -> searched.sortedWith(
                    compareByDescending<NoteItem> { it.pinned && !it.deleted }
                        .thenBy { it.displayTitle().lowercase() }
                )
            }
        }

        fun folderDisplayName(filter: FolderFilter, folders: List<NoteFolder>): String = when (filter) {
            FolderFilter.AllNotes -> "All Notes"
            FolderFilter.DefaultNotes -> "Notes"
            FolderFilter.Pinned -> "Pinned"
            FolderFilter.RecentlyDeleted -> "Recently Deleted"
            is FolderFilter.Tag -> "#${filter.tag}"
            is FolderFilter.Custom -> folders.firstOrNull { it.id == filter.folderId }?.name ?: "Folder"
        }
    }
}
