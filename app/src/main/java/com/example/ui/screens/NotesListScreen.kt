package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DEFAULT_FOLDER_ID
import com.example.data.FolderFilter
import com.example.data.NoteFolder
import com.example.data.NoteItem
import com.example.data.NoteSortOption
import com.example.data.NoteViewMode
import com.example.data.PaperStyle
import com.example.data.checklistStats
import com.example.data.displayTitle
import com.example.data.formatNoteRowDate
import com.example.data.noteSectionBucket
import com.example.data.previewSnippet
import com.example.ui.NotesViewModel
import com.example.ui.components.GlassCapsuleContainer
import com.example.ui.components.GlassCircleActionButton
import com.example.ui.components.GlassSearchCapsule
import com.example.ui.components.GlassTextActionButton
import com.example.ui.components.PaperStyleBackdrop
import com.example.ui.theme.IosMovePurple
import com.example.ui.theme.IosPinOrange
import com.example.ui.theme.IosRestoreGreen
import com.example.ui.theme.NotesTheme
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListSwipeAction
import io.github.neoruaa.glasmio.ui.GlasmioListSwipeActions
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle
import io.github.neoruaa.glasmio.ui.GlasmioSwipeActionStyle

@Composable
fun NotesListScreen(
    filter: FolderFilter,
    folders: List<NoteFolder>,
    allNotes: List<NoteItem>,
    searchQuery: String,
    sortOption: NoteSortOption,
    viewMode: NoteViewMode,
    isSelectionMode: Boolean,
    selectedNoteIds: Set<String>,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortChange: (NoteSortOption) -> Unit,
    onViewModeChange: (NoteViewMode) -> Unit,
    onToggleSelectionMode: (Boolean) -> Unit,
    onToggleNoteSelected: (String) -> Unit,
    onSelectAll: (List<String>) -> Unit,
    onOpenNote: (String) -> Unit,
    onComposeNote: () -> Unit,
    onTogglePin: (NoteItem) -> Unit,
    onMoveNote: (NoteItem) -> Unit,
    onDeleteNote: (NoteItem) -> Unit,
    onRestoreNote: (NoteItem) -> Unit,
    onDeleteNoteForever: (NoteItem) -> Unit,
    onMoveSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onEmptyRecentlyDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (showBackButton) {
        BackHandler {
            if (isSelectionMode) onToggleSelectionMode(false) else onBack()
        }
    }

    val palette = NotesTheme.palette
    val listState = rememberLazyListState()
    val showCollapsedTitle by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 70 }
    }
    var showMenu by remember { mutableStateOf(false) }

    val folderTitle = remember(filter, folders) { NotesViewModel.folderDisplayName(filter, folders) }
    val isTrash = filter is FolderFilter.RecentlyDeleted
    val filteredNotes = remember(allNotes, filter, searchQuery, sortOption) {
        NotesViewModel.filterNotes(allNotes, filter, searchQuery, sortOption)
    }
    val sections = remember(filteredNotes, sortOption) {
        if (filteredNotes.isEmpty()) emptyList()
        else {
            val grouped = LinkedHashMap<String, MutableList<NoteItem>>()
            filteredNotes.forEach { note ->
                val bucket = noteSectionBucket(note, sortOption)
                grouped.getOrPut(bucket) { mutableListOf() }.add(note)
            }
            grouped.entries.toList()
        }
    }
    val folderNameMap = remember(folders) {
        folders.associate { it.id to it.name } + (DEFAULT_FOLDER_ID to "Notes")
    }

    GlasmioBackdropHost(
        modifier = modifier
            .fillMaxSize()
            .background(palette.groupedBackground),
        sampledContent = { _ ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.groupedBackground),
                contentPadding = PaddingValues(
                    top = 74.dp,
                    bottom = 112.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
            ) {
                item(key = "header_title") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp)
                            .padding(bottom = 14.dp),
                    ) {
                        Text(
                            text = folderTitle,
                            style = MaterialTheme.typography.displayLarge,
                            color = palette.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isTrash) {
                                "${filteredNotes.size} Note${if (filteredNotes.size == 1) "" else "s"} • Permanently deleted after 30 days"
                            } else {
                                "${filteredNotes.size} Note${if (filteredNotes.size == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryLabel,
                        )
                    }
                }

                if (filteredNotes.isEmpty()) {
                    item(key = "empty_notes") {
                        GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                            GlasmioContentUnavailableView(
                                configuration = GlasmioContentUnavailableConfiguration(
                                    text = when {
                                        searchQuery.isNotBlank() -> "No Results"
                                        isTrash -> "Recently Deleted is Empty"
                                        else -> "No Notes Yet"
                                    },
                                    secondaryText = when {
                                        searchQuery.isNotBlank() -> "Try searching for another word or tag."
                                        isTrash -> "Deleted notes appear here so you can restore them."
                                        else -> "Tap the compose button to start writing."
                                    },
                                    systemName = when {
                                        searchQuery.isNotBlank() -> "magnifyingglass"
                                        isTrash -> "trash"
                                        else -> "square.and.pencil"
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 32.dp),
                            )
                        }
                    }
                } else {
                    sections.forEach { (sectionName, sectionNotes) ->
                        if (sectionName != "All") {
                            item(key = "sec_$sectionName") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, top = 12.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (sectionName == "Pinned") {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = null,
                                            tint = IosPinOrange,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    GlasmioSectionTitle(title = sectionName)
                                }
                            }
                        }

                        if (viewMode == NoteViewMode.LIST) {
                            item(key = "list_$sectionName") {
                                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                                    Column {
                                        sectionNotes.forEachIndexed { idx, note ->
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    color = palette.separator,
                                                    modifier = Modifier.padding(
                                                        start = if (isSelectionMode) 56.dp else 16.dp
                                                    ),
                                                )
                                            }
                                            SwipeableNoteRow(
                                                note = note,
                                                folderLabel = if (filter is FolderFilter.AllNotes || filter is FolderFilter.Tag || filter is FolderFilter.Pinned) {
                                                    folderNameMap[note.folderId] ?: "Notes"
                                                } else null,
                                                isTrash = isTrash,
                                                isSelectionMode = isSelectionMode,
                                                selected = note.id in selectedNoteIds,
                                                onClick = {
                                                    if (isSelectionMode) onToggleNoteSelected(note.id)
                                                    else onOpenNote(note.id)
                                                },
                                                onPin = { onTogglePin(note) },
                                                onMove = { onMoveNote(note) },
                                                onDelete = {
                                                    if (isTrash) onDeleteNoteForever(note)
                                                    else onDeleteNote(note)
                                                },
                                                onRestore = { onRestoreNote(note) },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            item(key = "gallery_$sectionName") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    sectionNotes.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            pair.forEach { note ->
                                                GalleryNoteCard(
                                                    note = note,
                                                    selected = note.id in selectedNoteIds,
                                                    isSelectionMode = isSelectionMode,
                                                    onClick = {
                                                        if (isSelectionMode) onToggleNoteSelected(note.id)
                                                        else onOpenNote(note.id)
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        overlayContent = { backdrop ->
            // Top Floating Liquid Glass Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.groupedBackground.copy(alpha = if (showCollapsedTitle) 0.90f else 0.72f),
                                palette.groupedBackground.copy(alpha = 0f),
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (isSelectionMode) {
                        val allSelected = filteredNotes.isNotEmpty() && filteredNotes.all { it.id in selectedNoteIds }
                        GlassTextActionButton(
                            label = if (allSelected) "Deselect" else "Select All",
                            onClick = { onSelectAll(filteredNotes.map { it.id }) },
                            backdrop = backdrop,
                            tint = palette.accent,
                        )
                    } else if (showBackButton) {
                        GlassCircleActionButton(
                            onClick = onBack,
                            contentDescription = "Back to Folders",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            backdrop = backdrop,
                            testTag = "notes_back_button",
                            tint = palette.accent,
                        )
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }

                    AnimatedVisibility(
                        visible = showCollapsedTitle,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        GlassCapsuleContainer(
                            backdrop = backdrop,
                            cornerRadius = 22.dp,
                            material = NavigationGlassMaterial.RegularSmall,
                        ) {
                            Text(
                                text = folderTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }

                    if (isSelectionMode) {
                        GlassTextActionButton(
                            label = "Done",
                            onClick = { onToggleSelectionMode(false) },
                            backdrop = backdrop,
                            tint = palette.accent,
                        )
                    } else {
                        val menuItemCount = 1 +
                            (if (filteredNotes.isNotEmpty()) 1 else 0) +
                            NoteSortOption.entries.size +
                            (if (isTrash && filteredNotes.isNotEmpty()) 1 else 0)
                        val menuSeparatorCount = 1 + (if (isTrash && filteredNotes.isNotEmpty()) 1 else 0)
                        GlasmioMenu(
                            expanded = showMenu,
                            onExpandedChange = { showMenu = it },
                            itemCount = menuItemCount,
                            separatorCount = menuSeparatorCount,
                            backdrop = backdrop,
                            anchor = { openMenu ->
                                GlassCircleActionButton(
                                    onClick = openMenu,
                                    contentDescription = "Folder Options",
                                    icon = Icons.Outlined.MoreHoriz,
                                    backdrop = backdrop,
                                    testTag = "folder_options_button",
                                    tint = palette.accent,
                                )
                            },
                            content = { menuBackdrop, dismiss ->
                                GlasmioMenuItem(
                                    title = if (viewMode == NoteViewMode.LIST) "View as Gallery" else "View as List",
                                    systemName = if (viewMode == NoteViewMode.LIST) "square.grid.2x2" else "list.bullet",
                                    backdrop = menuBackdrop,
                                    iconTint = palette.accent,
                                    onClick = {
                                        dismiss()
                                        onViewModeChange(
                                            if (viewMode == NoteViewMode.LIST) NoteViewMode.GALLERY else NoteViewMode.LIST
                                        )
                                    },
                                )
                                if (filteredNotes.isNotEmpty()) {
                                    GlasmioMenuItem(
                                        title = "Select Notes",
                                        systemName = "checkmark.circle",
                                        backdrop = menuBackdrop,
                                        iconTint = palette.accent,
                                        onClick = {
                                            dismiss()
                                            onToggleSelectionMode(true)
                                        },
                                    )
                                }
                                HorizontalDivider(color = palette.separator)
                                NoteSortOption.entries.forEach { option ->
                                    GlasmioMenuItem(
                                        title = "Sort: ${option.label}",
                                        checked = sortOption == option,
                                        systemName = "arrow.up.arrow.down",
                                        backdrop = menuBackdrop,
                                        onClick = {
                                            dismiss()
                                            onSortChange(option)
                                        },
                                    )
                                }
                                if (isTrash && filteredNotes.isNotEmpty()) {
                                    HorizontalDivider(color = palette.separator)
                                    GlasmioMenuItem(
                                        title = "Empty Trash",
                                        systemName = "trash",
                                        destructive = true,
                                        backdrop = menuBackdrop,
                                        onClick = {
                                            dismiss()
                                            onEmptyRecentlyDeleted()
                                        },
                                    )
                                }
                            },
                        )
                    }
                }
            }

            // Bottom Liquid Glass Island
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (isSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isTrash) {
                            GlassTextActionButton(
                                label = "Move (${selectedNoteIds.size})",
                                onClick = onMoveSelected,
                                backdrop = backdrop,
                                tint = if (selectedNoteIds.isNotEmpty()) palette.accent else palette.tertiaryLabel,
                            )
                        } else {
                            Spacer(Modifier.width(48.dp))
                        }
                        GlassTextActionButton(
                            label = if (isTrash) "Delete Forever (${selectedNoteIds.size})" else "Delete (${selectedNoteIds.size})",
                            onClick = onDeleteSelected,
                            backdrop = backdrop,
                            tint = if (selectedNoteIds.isNotEmpty()) palette.destructive else palette.tertiaryLabel,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassSearchCapsule(
                            query = searchQuery,
                            onQueryChange = onSearchQueryChange,
                            placeholder = "Search $folderTitle",
                            backdrop = backdrop,
                            testTag = "notes_search_input",
                            modifier = Modifier.weight(1f),
                        )
                        if (!isTrash) {
                            GlassCircleActionButton(
                                onClick = onComposeNote,
                                contentDescription = "Compose Note",
                                icon = Icons.Outlined.EditNote,
                                backdrop = backdrop,
                                testTag = "notes_compose_button",
                                tint = if (palette.isDark) Color(0xFF1C1600) else Color.White,
                                surfaceTint = palette.accent,
                                emphasis = GlassEmphasis.Prominent,
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun SwipeableNoteRow(
    note: NoteItem,
    folderLabel: String?,
    isTrash: Boolean,
    isSelectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onPin: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
) {
    val palette = NotesTheme.palette
    var revealedEnd by remember(note.id) { mutableStateOf(false) }
    var revealedStart by remember(note.id) { mutableStateOf(false) }
    val checks = remember(note.body) { note.checklistStats() }

    val rowBody: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.elevatedCard)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 13.dp)
                .testTag("note_row_${note.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = if (selected) "Selected" else "Not selected",
                    tint = if (selected) palette.accent else palette.tertiaryLabel,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = note.displayTitle(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (note.locked) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Locked",
                            tint = palette.secondaryLabel,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (note.pinned && !note.deleted) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = IosPinOrange,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatNoteRowDate(note.updatedAt ?: note.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryLabel,
                        maxLines = 1,
                    )
                    Text(
                        text = note.previewSnippet(),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.tertiaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (folderLabel != null || checks.total > 0 || note.tags.isNotEmpty()) {
                    Spacer(Modifier.height(5.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (folderLabel != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = palette.tertiaryLabel,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = folderLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryLabel,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (checks.total > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckBox,
                                    contentDescription = null,
                                    tint = if (checks.checked == checks.total) palette.accent else palette.tertiaryLabel,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${checks.checked}/${checks.total}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryLabel,
                                )
                            }
                        }
                        if (note.tags.isNotEmpty()) {
                            Text(
                                text = note.tags.take(2).joinToString(" ") { "#$it" },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    if (isSelectionMode) {
        rowBody()
    } else {
        GlasmioListSwipeActions(
            revealed = revealedEnd,
            onRevealedChange = { revealedEnd = it },
            actionsAtStart = false,
            actions = {
                if (isTrash) {
                    GlasmioListSwipeAction(
                        systemName = "arrow.uturn.backward",
                        onClick = {
                            revealedEnd = false
                            onRestore()
                        },
                        containerColor = IosRestoreGreen,
                        label = "Restore",
                        contentDescription = "Restore note",
                        style = GlasmioSwipeActionStyle.SymbolAndLabel,
                    )
                    GlasmioListSwipeAction(
                        systemName = "trash",
                        onClick = {
                            revealedEnd = false
                            onDelete()
                        },
                        containerColor = palette.destructive,
                        label = "Delete",
                        contentDescription = "Delete permanently",
                        style = GlasmioSwipeActionStyle.SymbolAndLabel,
                    )
                } else {
                    GlasmioListSwipeAction(
                        systemName = if (note.pinned) "pin.slash" else "pin",
                        onClick = {
                            revealedEnd = false
                            onPin()
                        },
                        containerColor = IosPinOrange,
                        label = if (note.pinned) "Unpin" else "Pin",
                        contentDescription = if (note.pinned) "Unpin note" else "Pin note",
                        style = GlasmioSwipeActionStyle.SymbolAndLabel,
                    )
                    GlasmioListSwipeAction(
                        systemName = "folder",
                        onClick = {
                            revealedEnd = false
                            onMove()
                        },
                        containerColor = IosMovePurple,
                        label = "Move",
                        contentDescription = "Move note",
                        style = GlasmioSwipeActionStyle.SymbolAndLabel,
                    )
                    GlasmioListSwipeAction(
                        systemName = "trash",
                        onClick = {
                            revealedEnd = false
                            onDelete()
                        },
                        containerColor = palette.destructive,
                        label = "Delete",
                        contentDescription = "Delete note",
                        style = GlasmioSwipeActionStyle.SymbolAndLabel,
                    )
                }
            },
            content = { rowBody() },
        )
    }
}

@Composable
private fun GalleryNoteCard(
    note: NoteItem,
    selected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NotesTheme.palette
    val style = PaperStyle.fromKey(note.paperStyle)
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("gallery_card_${note.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp)
                .clip(ContinuousRoundedRectangle(18.dp))
                .border(
                    width = if (selected) 2.5.dp else 0.75.dp,
                    color = if (selected) palette.accent else palette.separator,
                    shape = ContinuousRoundedRectangle(18.dp),
                ),
        ) {
            PaperStyleBackdrop(
                paperStyle = style,
                topOffsetDp = 16.dp,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
            ) {
                Text(
                    text = note.displayTitle(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = note.previewSnippet(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryLabel,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isSelectionMode) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = if (selected) "Selected" else "Not selected",
                    tint = if (selected) palette.accent else palette.tertiaryLabel,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(22.dp),
                )
            } else if (note.pinned && !note.deleted) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Pinned",
                    tint = IosPinOrange,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(16.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = note.displayTitle(),
            style = MaterialTheme.typography.labelLarge,
            color = palette.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = formatNoteRowDate(note.updatedAt ?: note.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondaryLabel,
            maxLines = 1,
        )
    }
}
