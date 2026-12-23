package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.BackupRestoreMode
import com.example.data.FolderFilter
import com.example.data.FolderIconKey
import com.example.data.LocalNotesRepository
import com.example.data.NoteFolder
import com.example.data.NoteItem
import com.example.data.NotesBackupManager
import com.example.data.NotesBackupPayload
import com.example.data.NotesScreenRoute
import com.example.data.friendlyErrorMessage
import com.example.ui.NotesViewModel
import com.example.ui.UiState
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.FolderEditorSheet
import com.example.ui.components.GlassStatusBanner
import com.example.ui.components.MoveToFolderSheet
import com.example.ui.components.RestoreBackupDialog
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.GlassNotesTheme
import com.example.ui.theme.NotesTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(AppThemeMode.SYSTEM) }
            GlassNotesTheme(themeMode = themeMode) {
                val rootBackdrop = remember { emptyBackdrop() }
                GlasmioBackdropProvider(backdrop = rootBackdrop) {
                    NotesAppSession(
                        onThemeModeChanged = { themeMode = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesAppSession(
    onThemeModeChanged: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localRepository = remember(context) { LocalNotesRepository(context.applicationContext) }

    val viewModel: NotesViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                NotesViewModel(repository = LocalNotesRepository(app))
            }
        },
    )

    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val controls by viewModel.controls.collectAsStateWithLifecycle()

    var lastBackupMetadata by remember(context) {
        mutableStateOf(NotesBackupManager.readLastBackupMetadata(context))
    }
    var pendingRestorePayload by remember { mutableStateOf<NotesBackupPayload?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.showBanner("Creating backup…")
            scope.launch {
                NotesBackupManager.exportToUri(
                    context = context,
                    uri = uri,
                    repository = localRepository,
                ).onSuccess { metadata ->
                    lastBackupMetadata = metadata
                    val noteLabel = if (metadata.notesCount == 1) "1 note" else "${metadata.notesCount} notes"
                    viewModel.showBanner("Backup saved ($noteLabel)")
                }.onFailure { error ->
                    viewModel.showBanner(friendlyErrorMessage(error))
                }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                NotesBackupManager.readFromUri(context = context, uri = uri)
                    .onSuccess { payload ->
                        pendingRestorePayload = payload
                    }
                    .onFailure { error ->
                        viewModel.showBanner(friendlyErrorMessage(error))
                    }
            }
        }
    }

    LaunchedEffect(controls.themeMode) {
        onThemeModeChanged(controls.themeMode)
    }

    // Auto-dismiss transient status banner
    LaunchedEffect(controls.statusBanner) {
        if (controls.statusBanner != null) {
            delay(2800L)
            viewModel.dismissBanner()
        }
    }

    var showCreateFolderSheet by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<NoteFolder?>(null) }
    var folderPendingDelete by remember { mutableStateOf<NoteFolder?>(null) }
    var notePendingMove by remember { mutableStateOf<NoteItem?>(null) }
    var moveMultipleNotes by remember { mutableStateOf(false) }
    var notePendingPermanentDelete by remember { mutableStateOf<NoteItem?>(null) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val palette = NotesTheme.palette

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.groupedBackground),
    ) {
        when {
            foldersState is UiState.Error || notesState is UiState.Error -> {
                val message = (notesState as? UiState.Error)?.message
                    ?: (foldersState as? UiState.Error)?.message
                    ?: "Unable to load your notes."
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = palette.destructive,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Couldn't Load Notes",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.label,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryLabel,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            foldersState is UiState.Loading || notesState is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Loading Notes…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryLabel,
                        )
                    }
                }
            }

            else -> {
                val folders = (foldersState as UiState.Success).data
                val notes = (notesState as UiState.Success).data

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isExpanded = maxWidth >= 840.dp

                    if (isExpanded) {
                        // Canonical iPadOS / Tablet 3-Pane Split Layout
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .width(280.dp)
                                    .fillMaxHeight(),
                            ) {
                                FoldersScreen(
                                    folders = folders,
                                    notes = notes,
                                    searchQuery = "",
                                    isEditingFolders = controls.isEditingFolders,
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                    onOpenFolder = viewModel::openFolder,
                                    onOpenNote = { id, filter -> viewModel.openNote(id, filter) },
                                    onComposeNote = { viewModel.createNewNote(controls.selectedFolderFilter) },
                                    onCreateFolder = { showCreateFolderSheet = true },
                                    onEditFolder = { editingFolder = it },
                                    onDeleteFolder = { folderPendingDelete = it },
                                    onToggleEditFolders = viewModel::toggleEditingFolders,
                                    onOpenSettings = { showSettingsSheet = true },
                                    sectionHeaderLabel = "On This Device",
                                )
                            }
                            VerticalDivider(color = palette.separator)
                            Box(
                                modifier = Modifier
                                    .width(340.dp)
                                    .fillMaxHeight(),
                            ) {
                                NotesListScreen(
                                    filter = controls.selectedFolderFilter,
                                    folders = folders,
                                    allNotes = notes,
                                    searchQuery = controls.searchQuery,
                                    sortOption = controls.sortOption,
                                    viewMode = controls.viewMode,
                                    isSelectionMode = controls.isSelectionMode,
                                    selectedNoteIds = controls.selectedNoteIds,
                                    showBackButton = false,
                                    onBack = {},
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                    onSortChange = viewModel::setSortOption,
                                    onViewModeChange = viewModel::setViewMode,
                                    onToggleSelectionMode = viewModel::toggleSelectionMode,
                                    onToggleNoteSelected = viewModel::toggleNoteSelected,
                                    onSelectAll = viewModel::selectAllNotes,
                                    onOpenNote = { id -> viewModel.openNote(id, controls.selectedFolderFilter) },
                                    onComposeNote = { viewModel.createNewNote(controls.selectedFolderFilter) },
                                    onTogglePin = viewModel::togglePin,
                                    onMoveNote = { notePendingMove = it },
                                    onDeleteNote = { viewModel.softDeleteNote(it.id) },
                                    onRestoreNote = { viewModel.restoreNote(it.id) },
                                    onDeleteNoteForever = { notePendingPermanentDelete = it },
                                    onMoveSelected = { moveMultipleNotes = true },
                                    onDeleteSelected = {
                                        if (controls.selectedFolderFilter is FolderFilter.RecentlyDeleted) {
                                            showBulkDeleteConfirm = true
                                        } else viewModel.softDeleteSelectedNotes()
                                    },
                                    onEmptyRecentlyDeleted = { showEmptyTrashConfirm = true },
                                )
                            }
                            VerticalDivider(color = palette.separator)
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                val editorId = (controls.route as? NotesScreenRoute.Editor)?.noteId
                                val activeNote = notes.firstOrNull { it.id == editorId }
                                if (activeNote != null) {
                                    NoteEditorScreen(
                                        note = activeNote,
                                        folders = folders,
                                        saveStatus = controls.saveStatus,
                                        isUnlockedInSession = activeNote.id in controls.unlockedNoteIds,
                                        showBackButton = false,
                                        onBack = {},
                                        onUnlockSession = { viewModel.unlockNoteInSession(activeNote.id) },
                                        onScheduleSave = { t, b, tags, style ->
                                            viewModel.scheduleSaveNote(activeNote.id, t, b, tags, style)
                                        },
                                        onFlushSave = { t, b, tags, style ->
                                            viewModel.saveNoteImmediately(activeNote.id, t, b, tags, style)
                                        },
                                        onTogglePin = { viewModel.togglePin(activeNote) },
                                        onToggleLock = { viewModel.toggleLock(activeNote) },
                                        onMoveNote = { notePendingMove = activeNote },
                                        onDuplicateNote = { viewModel.duplicateNote(activeNote) },
                                        onDeleteNote = { viewModel.softDeleteNote(activeNote.id, navigateBackIfOpen = true) },
                                        onRestoreNote = { viewModel.restoreNote(activeNote.id) },
                                        onDeleteForever = { notePendingPermanentDelete = activeNote },
                                        onPaperStyleChange = { style -> viewModel.setPaperStyle(activeNote.id, style) },
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(palette.paper)
                                            .padding(32.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.EditNote,
                                            contentDescription = null,
                                            tint = palette.tertiaryLabel,
                                            modifier = Modifier.size(56.dp),
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "Select a note or create a new one",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.secondaryLabel,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Handheld Phone iOS-style Navigation Stack
                        AnimatedContent(
                            targetState = controls.route,
                            transitionSpec = {
                                val targetDepth = routeDepth(targetState)
                                val initialDepth = routeDepth(initialState)
                                if (targetDepth >= initialDepth) {
                                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                                        (slideOutHorizontally { -it / 4 } + fadeOut())
                                } else {
                                    (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                                        (slideOutHorizontally { it / 3 } + fadeOut())
                                }
                            },
                            label = "notes_navigation",
                        ) { route ->
                            when (route) {
                                NotesScreenRoute.Folders -> FoldersScreen(
                                    folders = folders,
                                    notes = notes,
                                    searchQuery = controls.searchQuery,
                                    isEditingFolders = controls.isEditingFolders,
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                    onOpenFolder = viewModel::openFolder,
                                    onOpenNote = { id, filter -> viewModel.openNote(id, filter) },
                                    onComposeNote = { viewModel.createNewNote(FolderFilter.DefaultNotes) },
                                    onCreateFolder = { showCreateFolderSheet = true },
                                    onEditFolder = { editingFolder = it },
                                    onDeleteFolder = { folderPendingDelete = it },
                                    onToggleEditFolders = viewModel::toggleEditingFolders,
                                    onOpenSettings = { showSettingsSheet = true },
                                    sectionHeaderLabel = "On This Device",
                                )

                                is NotesScreenRoute.NotesList -> NotesListScreen(
                                    filter = route.filter,
                                    folders = folders,
                                    allNotes = notes,
                                    searchQuery = controls.searchQuery,
                                    sortOption = controls.sortOption,
                                    viewMode = controls.viewMode,
                                    isSelectionMode = controls.isSelectionMode,
                                    selectedNoteIds = controls.selectedNoteIds,
                                    showBackButton = true,
                                    onBack = viewModel::navigateBack,
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                    onSortChange = viewModel::setSortOption,
                                    onViewModeChange = viewModel::setViewMode,
                                    onToggleSelectionMode = viewModel::toggleSelectionMode,
                                    onToggleNoteSelected = viewModel::toggleNoteSelected,
                                    onSelectAll = viewModel::selectAllNotes,
                                    onOpenNote = { id -> viewModel.openNote(id, route.filter) },
                                    onComposeNote = { viewModel.createNewNote(route.filter) },
                                    onTogglePin = viewModel::togglePin,
                                    onMoveNote = { notePendingMove = it },
                                    onDeleteNote = { viewModel.softDeleteNote(it.id) },
                                    onRestoreNote = { viewModel.restoreNote(it.id) },
                                    onDeleteNoteForever = { notePendingPermanentDelete = it },
                                    onMoveSelected = { moveMultipleNotes = true },
                                    onDeleteSelected = {
                                        if (route.filter is FolderFilter.RecentlyDeleted) {
                                            showBulkDeleteConfirm = true
                                        } else viewModel.softDeleteSelectedNotes()
                                    },
                                    onEmptyRecentlyDeleted = { showEmptyTrashConfirm = true },
                                )

                                is NotesScreenRoute.Editor -> {
                                    val activeNote = notes.firstOrNull { it.id == route.noteId }
                                    if (activeNote == null) {
                                        LaunchedEffect(route.noteId) {
                                            viewModel.navigateBack()
                                        }
                                    } else {
                                        NoteEditorScreen(
                                            note = activeNote,
                                            folders = folders,
                                            saveStatus = controls.saveStatus,
                                            isUnlockedInSession = activeNote.id in controls.unlockedNoteIds,
                                            showBackButton = true,
                                            onBack = viewModel::navigateBack,
                                            onUnlockSession = { viewModel.unlockNoteInSession(activeNote.id) },
                                            onScheduleSave = { t, b, tags, style ->
                                                viewModel.scheduleSaveNote(activeNote.id, t, b, tags, style)
                                            },
                                            onFlushSave = { t, b, tags, style ->
                                                viewModel.saveNoteImmediately(activeNote.id, t, b, tags, style)
                                            },
                                            onTogglePin = { viewModel.togglePin(activeNote) },
                                            onToggleLock = { viewModel.toggleLock(activeNote) },
                                            onMoveNote = { notePendingMove = activeNote },
                                            onDuplicateNote = { viewModel.duplicateNote(activeNote) },
                                            onDeleteNote = {
                                                viewModel.softDeleteNote(activeNote.id, navigateBackIfOpen = true)
                                            },
                                            onRestoreNote = { viewModel.restoreNote(activeNote.id) },
                                            onDeleteForever = { notePendingPermanentDelete = activeNote },
                                            onPaperStyleChange = { style ->
                                                viewModel.setPaperStyle(activeNote.id, style)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating Liquid Glass Status Banner
                    AnimatedVisibility(
                        visible = controls.statusBanner != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 86.dp),
                    ) {
                        controls.statusBanner?.let { msg ->
                            GlassStatusBanner(
                                message = msg,
                                backdrop = null,
                                onDismiss = viewModel::dismissBanner,
                            )
                        }
                    }
                }

                // Sheets & Dialogs
                if (showCreateFolderSheet) {
                    FolderEditorSheet(
                        onDismiss = { showCreateFolderSheet = false },
                        onSave = { name, icon, colorHex ->
                            viewModel.createFolder(name, icon, colorHex, folders.size)
                        },
                    )
                }

                editingFolder?.let { folder ->
                    FolderEditorSheet(
                        initialName = folder.name,
                        initialIcon = FolderIconKey.fromKey(folder.iconKey),
                        initialColorHex = folder.colorHex,
                        isEditing = true,
                        onDismiss = { editingFolder = null },
                        onSave = { name, icon, colorHex ->
                            viewModel.updateFolder(folder.id, name, icon, colorHex)
                        },
                        onDelete = { folderPendingDelete = folder },
                    )
                }

                folderPendingDelete?.let { folder ->
                    ConfirmDestructiveDialog(
                        title = "Delete \"${folder.name}\"?",
                        message = "All notes inside this folder will be moved safely to Notes.",
                        confirmLabel = "Delete Folder",
                        onConfirm = { viewModel.deleteFolder(folder, notes) },
                        onDismiss = { folderPendingDelete = null },
                    )
                }

                notePendingMove?.let { note ->
                    MoveToFolderSheet(
                        folders = folders,
                        currentFolderId = note.folderId,
                        onDismiss = { notePendingMove = null },
                        onSelectFolder = { folderId, label ->
                            viewModel.moveNote(note.id, folderId, label)
                        },
                    )
                }

                if (moveMultipleNotes) {
                    MoveToFolderSheet(
                        folders = folders,
                        currentFolderId = null,
                        onDismiss = { moveMultipleNotes = false },
                        onSelectFolder = { folderId, label ->
                            viewModel.moveSelectedNotes(folderId, label)
                        },
                    )
                }

                notePendingPermanentDelete?.let { note ->
                    ConfirmDestructiveDialog(
                        title = "Delete Forever?",
                        message = "This note will be permanently deleted and cannot be recovered.",
                        confirmLabel = "Delete Forever",
                        onConfirm = {
                            viewModel.deleteNoteForever(
                                note.id,
                                navigateBackIfOpen = controls.route is NotesScreenRoute.Editor,
                            )
                        },
                        onDismiss = { notePendingPermanentDelete = null },
                    )
                }

                if (showEmptyTrashConfirm) {
                    val deleted = notes.filter { it.deleted }
                    ConfirmDestructiveDialog(
                        title = "Empty Recently Deleted?",
                        message = "All ${deleted.size} note${if (deleted.size == 1) "" else "s"} will be permanently deleted.",
                        confirmLabel = "Delete All",
                        onConfirm = { viewModel.emptyRecentlyDeleted(deleted) },
                        onDismiss = { showEmptyTrashConfirm = false },
                    )
                }

                if (showBulkDeleteConfirm) {
                    ConfirmDestructiveDialog(
                        title = "Delete Selected Forever?",
                        message = "Selected notes will be permanently removed and cannot be recovered.",
                        confirmLabel = "Delete Forever",
                        onConfirm = { viewModel.deleteSelectedNotesForever() },
                        onDismiss = { showBulkDeleteConfirm = false },
                    )
                }

                if (showSettingsSheet) {
                    SettingsSheet(
                        notesCount = notes.count { !it.deleted },
                        foldersCount = folders.size,
                        lastBackupMetadata = lastBackupMetadata,
                        themeMode = controls.themeMode,
                        sortOption = controls.sortOption,
                        viewMode = controls.viewMode,
                        onThemeModeChange = viewModel::setThemeMode,
                        onSortOptionChange = viewModel::setSortOption,
                        onViewModeChange = viewModel::setViewMode,
                        onExportBackup = {
                            exportBackupLauncher.launch(NotesBackupManager.suggestedFileName())
                        },
                        onRestoreBackup = {
                            restoreBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        onDismiss = { showSettingsSheet = false },
                    )
                }

                pendingRestorePayload?.let { payload ->
                    RestoreBackupDialog(
                        payload = payload,
                        onMerge = { viewModel.restoreBackup(payload, BackupRestoreMode.MERGE) },
                        onReplaceAll = { viewModel.restoreBackup(payload, BackupRestoreMode.REPLACE) },
                        onDismiss = { pendingRestorePayload = null },
                    )
                }
            }
        }
    }
}

private fun routeDepth(route: NotesScreenRoute): Int = when (route) {
    NotesScreenRoute.Folders -> 0
    is NotesScreenRoute.NotesList -> 1
    is NotesScreenRoute.Editor -> 2
}
