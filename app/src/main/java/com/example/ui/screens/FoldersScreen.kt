package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DEFAULT_FOLDER_ID
import com.example.data.FolderFilter
import com.example.data.FolderIconKey
import com.example.data.NoteFolder
import com.example.data.NoteItem
import com.example.data.displayTitle
import com.example.data.formatNoteRowDate
import com.example.data.previewSnippet
import com.example.ui.components.GlassCapsuleContainer
import com.example.ui.components.GlassCircleActionButton
import com.example.ui.components.GlassSearchCapsule
import com.example.ui.components.GlassTextActionButton
import com.example.ui.components.NoteRowIconBadge
import com.example.ui.components.folderIconVector
import com.example.ui.components.parseColorHex
import com.example.ui.theme.IosPinOrange
import com.example.ui.theme.NotesTheme
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoldersScreen(
    folders: List<NoteFolder>,
    notes: List<NoteItem>,
    searchQuery: String,
    isEditingFolders: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onOpenFolder: (FolderFilter) -> Unit,
    onOpenNote: (String, FolderFilter) -> Unit,
    onComposeNote: () -> Unit,
    onCreateFolder: () -> Unit,
    onEditFolder: (NoteFolder) -> Unit,
    onDeleteFolder: (NoteFolder) -> Unit,
    onToggleEditFolders: () -> Unit,
    onOpenSettings: () -> Unit,
    sectionHeaderLabel: String = "On This Device",
    modifier: Modifier = Modifier,
) {
    val palette = NotesTheme.palette
    val listState = rememberLazyListState()
    val showCollapsedTitle by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 70 }
    }

    val activeNotes = remember(notes) { notes.filter { !it.deleted } }
    val allNotesCount = activeNotes.size
    val defaultNotesCount = remember(activeNotes) { activeNotes.count { it.folderId == DEFAULT_FOLDER_ID } }
    val pinnedCount = remember(activeNotes) { activeNotes.count { it.pinned } }
    val deletedCount = remember(notes) { notes.count { it.deleted } }
    val allTags = remember(activeNotes) {
        activeNotes.flatMap { it.tags }
            .groupingBy { it.lowercase() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
    }
    val folderCounts = remember(activeNotes) {
        activeNotes.groupingBy { it.folderId }.eachCount()
    }
    val searchResults = remember(activeNotes, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else activeNotes.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.body.contains(q, ignoreCase = true) ||
                it.tags.any { t -> t.contains(q, ignoreCase = true) }
        }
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
                item(key = "large_title") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp)
                            .padding(bottom = 14.dp),
                    ) {
                        Text(
                            text = "Folders",
                            style = MaterialTheme.typography.displayLarge,
                            color = palette.label,
                        )
                    }
                }

                if (searchQuery.isNotBlank()) {
                    item(key = "search_header") {
                        Text(
                            text = "${searchResults.size} Result${if (searchResults.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.label,
                            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
                        )
                    }
                    if (searchResults.isEmpty()) {
                        item(key = "search_empty") {
                            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                                GlasmioContentUnavailableView(
                                    configuration = GlasmioContentUnavailableConfiguration(
                                        text = "No Results",
                                        secondaryText = "No notes matched \"$searchQuery\".",
                                        systemName = "magnifyingglass",
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp, horizontal = 16.dp),
                                )
                            }
                        }
                    } else {
                        item(key = "search_results_card") {
                            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    searchResults.forEachIndexed { idx, note ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                color = palette.separator,
                                                modifier = Modifier.padding(start = 16.dp),
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenNote(note.id, FolderFilter.AllNotes) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                        ) {
                                            Text(
                                                text = note.displayTitle(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = formatNoteRowDate(note.updatedAt ?: note.createdAt),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.secondaryLabel,
                                                )
                                                Text(
                                                    text = note.previewSnippet(),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.tertiaryLabel,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // System Smart Folders Group (iOS Notes "iCloud" section equivalent)
                    item(key = "section_primary_label") {
                        GlasmioSectionTitle(
                            title = sectionHeaderLabel,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                    }

                    item(key = "primary_folders_card") {
                        GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                FolderListRow(
                                    label = "All Notes",
                                    count = allNotesCount,
                                    icon = Icons.Outlined.FolderOpen,
                                    iconTint = palette.accent,
                                    testTag = "folder_all_notes",
                                    onClick = { onOpenFolder(FolderFilter.AllNotes) },
                                )
                                HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 58.dp))
                                FolderListRow(
                                    label = "Notes",
                                    count = defaultNotesCount,
                                    icon = Icons.Outlined.Folder,
                                    iconTint = palette.accent,
                                    testTag = "folder_default_notes",
                                    onClick = { onOpenFolder(FolderFilter.DefaultNotes) },
                                )
                                if (pinnedCount > 0) {
                                    HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 58.dp))
                                    FolderListRow(
                                        label = "Pinned",
                                        count = pinnedCount,
                                        icon = Icons.Outlined.PushPin,
                                        iconTint = IosPinOrange,
                                        testTag = "folder_pinned",
                                        onClick = { onOpenFolder(FolderFilter.Pinned) },
                                    )
                                }
                                if (deletedCount > 0) {
                                    HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 58.dp))
                                    FolderListRow(
                                        label = "Recently Deleted",
                                        count = deletedCount,
                                        icon = Icons.Outlined.DeleteOutline,
                                        iconTint = palette.destructive,
                                        testTag = "folder_recently_deleted",
                                        onClick = { onOpenFolder(FolderFilter.RecentlyDeleted) },
                                    )
                                }
                            }
                        }
                    }

                    // User-created Folders
                    if (folders.isNotEmpty()) {
                        item(key = "section_custom_label") {
                            Spacer(Modifier.height(22.dp))
                            GlasmioSectionTitle(
                                title = "Folders",
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                            )
                        }
                        item(key = "custom_folders_card") {
                            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    folders.forEachIndexed { idx, folder ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                color = palette.separator,
                                                modifier = Modifier.padding(start = 58.dp),
                                            )
                                        }
                                        val tint = parseColorHex(folder.colorHex, palette.accent)
                                        FolderListRow(
                                            label = folder.name,
                                            count = folderCounts[folder.id] ?: 0,
                                            icon = folderIconVector(FolderIconKey.fromKey(folder.iconKey)),
                                            iconTint = tint,
                                            isEditing = isEditingFolders,
                                            testTag = "folder_item_${folder.id}",
                                            onEdit = { onEditFolder(folder) },
                                            onDelete = { onDeleteFolder(folder) },
                                            onClick = {
                                                if (isEditingFolders) onEditFolder(folder)
                                                else onOpenFolder(FolderFilter.Custom(folder.id))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Tags Browser (exact iOS Notes Tags section)
                    if (allTags.isNotEmpty()) {
                        item(key = "section_tags_label") {
                            Spacer(Modifier.height(22.dp))
                            GlasmioSectionTitle(
                                title = "Tags",
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                            )
                        }
                        item(key = "tags_cloud") {
                            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                                FlowRow(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    allTags.forEach { (tag, count) ->
                                        Row(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 38.dp)
                                                .clip(ContinuousRoundedRectangle(20.dp))
                                                .background(palette.accentSoft)
                                                .clickable { onOpenFolder(FolderFilter.Tag(tag)) }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Tag,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                text = tag,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = palette.label,
                                            )
                                            Text(
                                                text = count.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.secondaryLabel,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (allNotesCount == 0 && folders.isEmpty()) {
                        item(key = "welcome_hint") {
                            Spacer(Modifier.height(24.dp))
                            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                                GlasmioContentUnavailableView(
                                    configuration = GlasmioContentUnavailableConfiguration(
                                        text = "Ready for your first note",
                                        secondaryText = "Tap the compose button below to write a note, or create a folder to stay organized.",
                                        systemName = "square.and.pencil",
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 24.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        overlayContent = { backdrop ->
            // Top Floating Liquid Glass Navigation Header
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
                    GlassCircleActionButton(
                        onClick = onOpenSettings,
                        contentDescription = "Settings",
                        icon = Icons.Outlined.Settings,
                        backdrop = backdrop,
                        testTag = "settings_button",
                        tint = palette.accent,
                    )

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
                                text = "Folders",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.label,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            )
                        }
                    }

                    if (folders.isNotEmpty()) {
                        GlassTextActionButton(
                            label = if (isEditingFolders) "Done" else "Edit",
                            onClick = onToggleEditFolders,
                            backdrop = backdrop,
                            testTag = "edit_folders_button",
                            tint = palette.accent,
                        )
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }
                }
            }

            // Iconic iOS 26 Liquid Glass Bottom Island: New Folder + Search Capsule + Compose
            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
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
                    GlassCircleActionButton(
                        onClick = onCreateFolder,
                        contentDescription = "New Folder",
                        icon = Icons.Outlined.CreateNewFolder,
                        backdrop = backdrop,
                        testTag = "new_folder_button",
                        tint = palette.accent,
                    )
                    GlassSearchCapsule(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "Search",
                        backdrop = backdrop,
                        testTag = "folders_search_input",
                        modifier = Modifier.weight(1f),
                    )
                    GlassCircleActionButton(
                        onClick = onComposeNote,
                        contentDescription = "New Note",
                        icon = Icons.Outlined.EditNote,
                        backdrop = backdrop,
                        testTag = "folders_compose_button",
                        tint = if (palette.isDark) Color(0xFF1C1600) else Color.White,
                        surfaceTint = palette.accent,
                        emphasis = GlassEmphasis.Prominent,
                    )
                }
            }
        },
    )
}

@Composable
private fun FolderListRow(
    label: String,
    count: Int,
    icon: ImageVector,
    iconTint: Color,
    testTag: String,
    isEditing: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val palette = NotesTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NoteRowIconBadge(icon = icon, tint = iconTint)
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = palette.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isEditing && onEdit != null && onDelete != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit $label",
                    tint = palette.accent,
                    modifier = Modifier.size(19.dp),
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete $label",
                    tint = palette.destructive,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryLabel,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.tertiaryLabel,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
