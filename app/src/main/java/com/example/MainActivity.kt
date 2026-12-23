package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.DEFAULT_FOLDER_ID
import com.example.data.FolderFilter
import com.example.data.FolderIconKey
import com.example.data.LOCAL_USER_ID
import com.example.data.LocalNotesRepository
import com.example.data.NoteFolder
import com.example.data.NoteItem
import com.example.data.NotesRepository
import com.example.data.NotesScreenRoute
import com.example.data.PaperStyle
import com.example.data.friendlyFirestoreMessage
import com.example.ui.NotesViewModel
import com.example.ui.UiState
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.FolderEditorSheet
import com.example.ui.components.GlassActionButton
import com.example.ui.components.GlassStatusBanner
import com.example.ui.components.MoveToFolderSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.GlassNotesTheme
import com.example.ui.theme.NotesTheme
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.kyant.capsule.ContinuousRoundedRectangle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PREFS_NAME = "notes_prefs"
private const val KEY_USE_LOCAL_MODE = "use_local_mode"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(AppThemeMode.SYSTEM) }
            GlassNotesTheme(themeMode = themeMode) {
                val rootBackdrop = remember { emptyBackdrop() }
                GlasmioBackdropProvider(backdrop = rootBackdrop) {
                    NotesAppRoot(
                        onThemeModeChanged = { themeMode = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesAppRoot(
    onThemeModeChanged: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    var useLocalMode by remember { mutableStateOf(prefs.getBoolean(KEY_USE_LOCAL_MODE, false)) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showImportPrompt by remember { mutableStateOf(false) }

    val localRepository = remember(context) { LocalNotesRepository(context.applicationContext) }
    val localNotes by localRepository.observeNotes(LOCAL_USER_ID)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val localFolders by localRepository.observeFolders(LOCAL_USER_ID)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val setLocalMode: (Boolean) -> Unit = { enabled ->
        useLocalMode = enabled
        prefs.edit().putBoolean(KEY_USE_LOCAL_MODE, enabled).apply()
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        useLocalMode -> {
            key(LOCAL_USER_ID) {
                NotesAppSession(
                    sessionKey = LOCAL_USER_ID,
                    isLocalMode = true,
                    userEmail = null,
                    localRepository = localRepository,
                    localNotesCount = localNotes.size,
                    showImportPrompt = false,
                    onConsumeImportPrompt = {},
                    onSwitchToLocal = {},
                    onGoogleSignInFromLocal = {
                        setLocalMode(false)
                        currentUser = Firebase.auth.currentUser
                        if (localNotes.isNotEmpty() || localFolders.isNotEmpty()) {
                            showImportPrompt = true
                        }
                    },
                    onSignOutComplete = { setLocalMode(false) },
                    onThemeModeChanged = onThemeModeChanged,
                )
            }
        }

        user != null -> {
            key(user.uid) {
                NotesAppSession(
                    sessionKey = user.uid,
                    isLocalMode = false,
                    userEmail = user.email,
                    localRepository = localRepository,
                    localNotesCount = localNotes.size,
                    showImportPrompt = showImportPrompt && (localNotes.isNotEmpty() || localFolders.isNotEmpty()),
                    onConsumeImportPrompt = { showImportPrompt = false },
                    onSwitchToLocal = { setLocalMode(true) },
                    onGoogleSignInFromLocal = {},
                    onSignOutComplete = { setLocalMode(false) },
                    onThemeModeChanged = onThemeModeChanged,
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = {
                    setLocalMode(false)
                    currentUser = Firebase.auth.currentUser
                    if (localNotes.isNotEmpty() || localFolders.isNotEmpty()) {
                        showImportPrompt = true
                    }
                },
                onContinueLocal = { setLocalMode(true) },
            )
        }
    }
}

@Composable
private fun NotesAppSession(
    sessionKey: String,
    isLocalMode: Boolean,
    userEmail: String?,
    localRepository: LocalNotesRepository,
    localNotesCount: Int,
    showImportPrompt: Boolean,
    onConsumeImportPrompt: () -> Unit,
    onSwitchToLocal: () -> Unit,
    onGoogleSignInFromLocal: () -> Unit,
    onSignOutComplete: () -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val cloudRepository = remember(context, isLocalMode) {
        if (isLocalMode) null
        else {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            NotesRepository(FirebaseFirestore.getInstance(databaseId))
        }
    }

    val viewModel: NotesViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                if (isLocalMode) {
                    NotesViewModel(
                        repository = LocalNotesRepository(app),
                        currentUserId = LOCAL_USER_ID,
                        isLocalMode = true,
                    )
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    NotesViewModel(
                        repository = NotesRepository(db),
                        currentUserId = sessionKey,
                        isLocalMode = false,
                    )
                }
            }
        },
    )

    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val controls by viewModel.controls.collectAsStateWithLifecycle()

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
    val performSignOut = {
        onSignOutComplete()
        signOut(credentialManager = credentialManager, scope = scope)
    }
    val performSignInFromLocal = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onGoogleSignInFromLocal,
            onAuthError = { msg -> viewModel.showBanner(msg) },
            scope = scope,
            onAuthCancelled = {},
        )
    }
    val performImportLocalToCloud: () -> Unit = {
        val targetRepo = cloudRepository
        if (targetRepo != null && !isLocalMode) {
            viewModel.showBanner("Copying local notes to cloud…")
            scope.launch {
                importLocalNotesToCloud(
                    uid = sessionKey,
                    localRepo = localRepository,
                    cloudRepo = targetRepo,
                ).onSuccess { count ->
                    val label = if (count == 1) "1 note" else "$count notes"
                    viewModel.showBanner("Copied $label to cloud")
                }.onFailure { error ->
                    viewModel.showBanner(friendlyFirestoreMessage(error))
                }
            }
        }
    }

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
                        text = if (isLocalMode) "Couldn't Load Notes" else "Couldn't Sync Notes",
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
                    if (!isLocalMode) {
                        Spacer(Modifier.height(20.dp))
                        GlassActionButton(
                            label = "Sign Out & Retry",
                            onClick = performSignOut,
                            surfaceTint = palette.accent,
                            emphasis = GlassEmphasis.Prominent,
                        )
                    }
                }
            }

            foldersState is UiState.Loading || notesState is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (isLocalMode) "Loading Notes…" else "Syncing Notes…",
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
                                    sectionHeaderLabel = if (isLocalMode) "On This Device" else "Cloud",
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
                                    sectionHeaderLabel = if (isLocalMode) "On This Device" else "Cloud",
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
                        isLocalMode = isLocalMode,
                        userEmail = userEmail,
                        localNotesCount = localNotesCount,
                        themeMode = controls.themeMode,
                        sortOption = controls.sortOption,
                        viewMode = controls.viewMode,
                        onThemeModeChange = viewModel::setThemeMode,
                        onSortOptionChange = viewModel::setSortOption,
                        onViewModeChange = viewModel::setViewMode,
                        onSignInWithGoogle = performSignInFromLocal,
                        onSwitchToLocal = onSwitchToLocal,
                        onImportLocalToCloud = performImportLocalToCloud,
                        onSignOut = performSignOut,
                        onDismiss = { showSettingsSheet = false },
                    )
                }

                if (showImportPrompt && !isLocalMode) {
                    val label = if (localNotesCount == 1) "1 local note" else "$localNotesCount local notes"
                    GlasmioAlertDialog(
                        onDismissRequest = onConsumeImportPrompt,
                        title = "Copy Local Notes to Cloud?",
                        message = "You have $label saved on this device. Would you like to copy them into your Google-synced cloud notes?",
                        visible = true,
                        buttons = listOf(
                            GlasmioAlertButtonSpec(
                                label = "Not Now",
                                onClick = onConsumeImportPrompt,
                                role = GlasmioAlertButtonRole.Cancel,
                            ),
                            GlasmioAlertButtonSpec(
                                label = "Copy to Cloud",
                                onClick = {
                                    onConsumeImportPrompt()
                                    performImportLocalToCloud()
                                },
                                role = GlasmioAlertButtonRole.Default,
                            ),
                        ),
                    )
                }
            }
        }
    }
}

private suspend fun importLocalNotesToCloud(
    uid: String,
    localRepo: LocalNotesRepository,
    cloudRepo: NotesRepository,
): Result<Int> {
    val (localFolders, localNotes) = localRepo.getSnapshot()
    val folderIdMap = mutableMapOf<String, String>()

    for (folder in localFolders) {
        val result = cloudRepo.createFolder(
            userId = uid,
            name = folder.name,
            iconKey = FolderIconKey.fromKey(folder.iconKey),
            colorHex = folder.colorHex,
            sortOrder = folder.sortOrder,
        )
        val newFolderId = result.getOrElse { return Result.failure(it) }
        folderIdMap[folder.id] = newFolderId
    }

    for (note in localNotes) {
        val mappedFolderId = folderIdMap[note.folderId] ?: DEFAULT_FOLDER_ID
        val createResult = cloudRepo.createNote(
            userId = uid,
            folderId = mappedFolderId,
            title = note.title,
            body = note.body,
            tags = note.tags,
            pinned = note.pinned,
            paperStyle = PaperStyle.fromKey(note.paperStyle),
        )
        val newNoteId = createResult.getOrElse { return Result.failure(it) }
        if (note.locked) {
            cloudRepo.setLocked(uid, newNoteId, true).onFailure { return Result.failure(it) }
        }
        if (note.deleted) {
            cloudRepo.softDeleteNote(uid, newNoteId).onFailure { return Result.failure(it) }
        }
    }

    localRepo.clearAll().onFailure { return Result.failure(it) }
    return Result.success(localNotes.size)
}

private fun routeDepth(route: NotesScreenRoute): Int = when (route) {
    NotesScreenRoute.Folders -> 0
    is NotesScreenRoute.NotesList -> 1
    is NotesScreenRoute.Editor -> 2
}
