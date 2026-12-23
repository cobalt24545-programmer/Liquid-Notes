package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BackupMetadata
import com.example.data.DEFAULT_FOLDER_ID
import com.example.data.FolderIconKey
import com.example.data.MAX_FOLDER_NAME_LENGTH
import com.example.data.MAX_TAG_LENGTH
import com.example.data.NoteFolder
import com.example.data.NoteItem
import com.example.data.NoteSortOption
import com.example.data.NoteViewMode
import com.example.data.NotesBackupManager
import com.example.data.NotesBackupPayload
import com.example.data.PaperStyle
import com.example.data.TextBlockFormat
import com.example.data.checklistStats
import com.example.data.formatEditorTimestamp
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.FolderAccentPalette
import com.example.ui.theme.NotesTheme
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioAlertFieldGroup
import io.github.neoruaa.glasmio.ui.GlasmioAlertTextField
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioTextField

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderEditorSheet(
    initialName: String = "",
    initialIcon: FolderIconKey = FolderIconKey.FOLDER,
    initialColorHex: String = FolderAccentPalette.first(),
    isEditing: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (name: String, icon: FolderIconKey, colorHex: String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val palette = NotesTheme.palette
    var name by remember { mutableStateOf(initialName) }
    var selectedIcon by remember { mutableStateOf(initialIcon) }
    var selectedColorHex by remember { mutableStateOf(initialColorHex) }
    val selectedColor = parseColorHex(selectedColorHex, palette.accent)

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
        skipPartiallyExpanded = true,
        fitContent = true,
    ) {
        val sheetBackdrop = remember { emptyBackdrop() }
        GlasmioBackdropProvider(backdrop = sheetBackdrop) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassActionButton(
                    label = "Cancel",
                    onClick = onDismiss,
                    contentColor = palette.accent,
                    size = GlasmioButtonSize.Medium,
                    testTag = "folder_dialog_cancel",
                )
                Text(
                    text = if (isEditing) "Edit Folder" else "New Folder",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.label,
                )
                GlassActionButton(
                    label = if (isEditing) "Done" else "Create",
                    onClick = {
                        val clean = name.trim()
                        if (clean.isNotEmpty()) {
                            onSave(clean, selectedIcon, selectedColorHex)
                            onDismiss()
                        }
                    },
                    enabled = name.trim().isNotEmpty(),
                    surfaceTint = if (name.trim().isNotEmpty()) palette.accent else null,
                    emphasis = if (name.trim().isNotEmpty()) GlassEmphasis.Prominent else GlassEmphasis.Regular,
                    size = GlasmioButtonSize.Medium,
                    testTag = "folder_dialog_save",
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(selectedColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = folderIconVector(selectedIcon),
                    contentDescription = null,
                    tint = selectedColor,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            GlasmioTextField(
                value = name,
                onValueChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) name = it },
                placeholder = "Folder name",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folder_name_input"),
            )

            Spacer(modifier = Modifier.height(18.dp))
            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FolderAccentPalette.forEach { hex ->
                        val c = parseColorHex(hex, palette.accent)
                        val active = hex.equals(selectedColorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (active) 3.dp else 0.dp,
                                    color = if (active) palette.label else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { selectedColorHex = hex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FolderIconKey.entries.forEach { key ->
                        val active = key == selectedIcon
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                                .clip(ContinuousRoundedRectangle(12.dp))
                                .background(
                                    if (active) selectedColor.copy(alpha = 0.2f) else palette.groupedBackground
                                )
                                .clickable { selectedIcon = key },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = folderIconVector(key),
                                contentDescription = key.label,
                                tint = if (active) selectedColor else palette.secondaryLabel,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            if (isEditing && onDelete != null) {
                Spacer(modifier = Modifier.height(16.dp))
                GlassActionButton(
                    label = "Delete Folder",
                    icon = Icons.Outlined.DeleteOutline,
                    destructive = true,
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "folder_delete_button",
                )
            }
        }
        }
    }
}

@Composable
fun MoveToFolderSheet(
    folders: List<NoteFolder>,
    currentFolderId: String?,
    onDismiss: () -> Unit,
    onSelectFolder: (folderId: String, label: String) -> Unit,
) {
    val palette = NotesTheme.palette
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
        skipPartiallyExpanded = true,
        fitContent = true,
        title = "Move to Folder",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                Column {
                    MoveFolderRow(
                        label = "Notes",
                        iconKey = FolderIconKey.FOLDER,
                        tint = palette.accent,
                        selected = currentFolderId == DEFAULT_FOLDER_ID,
                        onClick = {
                            onSelectFolder(DEFAULT_FOLDER_ID, "Notes")
                            onDismiss()
                        },
                    )
                    folders.forEach { folder ->
                        HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 58.dp))
                        MoveFolderRow(
                            label = folder.name,
                            iconKey = FolderIconKey.fromKey(folder.iconKey),
                            tint = parseColorHex(folder.colorHex, palette.accent),
                            selected = currentFolderId == folder.id,
                            onClick = {
                                onSelectFolder(folder.id, folder.name)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveFolderRow(
    label: String,
    iconKey: FolderIconKey,
    tint: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = NotesTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NoteRowIconBadge(icon = folderIconVector(iconKey), tint = tint)
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Current folder",
                tint = palette.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun PaperStylePickerSheet(
    currentStyle: PaperStyle,
    onSelect: (PaperStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = NotesTheme.palette
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
        skipPartiallyExpanded = true,
        fitContent = true,
        title = "Lines & Grids",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PaperStyle.entries.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { style ->
                        val active = style == currentStyle
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onSelect(style)
                                    onDismiss()
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(82.dp)
                                    .clip(ContinuousRoundedRectangle(14.dp))
                                    .border(
                                        width = if (active) 2.5.dp else 1.dp,
                                        color = if (active) palette.accent else palette.separator,
                                        shape = ContinuousRoundedRectangle(14.dp),
                                    ),
                            ) {
                                PaperStyleBackdrop(
                                    paperStyle = style,
                                    topOffsetDp = 12.dp,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) palette.accent else palette.secondaryLabel,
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

@Composable
fun TextFormatSheet(
    onApplyFormat: (TextBlockFormat) -> Unit,
    onDismiss: () -> Unit,
) {
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
        skipPartiallyExpanded = true,
        fitContent = true,
        title = "Format",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormatTile(
                    label = "Title",
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                ) {
                    onApplyFormat(TextBlockFormat.TITLE)
                    onDismiss()
                }
                FormatTile(
                    label = "Heading",
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                ) {
                    onApplyFormat(TextBlockFormat.HEADING)
                    onDismiss()
                }
                FormatTile(
                    label = "Subheading",
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                ) {
                    onApplyFormat(TextBlockFormat.SUBHEADING)
                    onDismiss()
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormatTile(
                    label = "Body",
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyLarge,
                ) {
                    onApplyFormat(TextBlockFormat.BODY)
                    onDismiss()
                }
                FormatTile(
                    label = "Monospaced",
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                ) {
                    onApplyFormat(TextBlockFormat.MONO)
                    onDismiss()
                }
                FormatTile(
                    label = "Quote",
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                ) {
                    onApplyFormat(TextBlockFormat.QUOTE)
                    onDismiss()
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormatTile(label = "• Bullet", modifier = Modifier.weight(1f), textStyle = MaterialTheme.typography.labelLarge) {
                    onApplyFormat(TextBlockFormat.BULLET)
                    onDismiss()
                }
                FormatTile(label = "— Dashed", modifier = Modifier.weight(1f), textStyle = MaterialTheme.typography.labelLarge) {
                    onApplyFormat(TextBlockFormat.DASHED)
                    onDismiss()
                }
                FormatTile(label = "1. List", modifier = Modifier.weight(1f), textStyle = MaterialTheme.typography.labelLarge) {
                    onApplyFormat(TextBlockFormat.NUMBERED)
                    onDismiss()
                }
                FormatTile(label = "Check", modifier = Modifier.weight(1f), textStyle = MaterialTheme.typography.labelLarge) {
                    onApplyFormat(TextBlockFormat.CHECKLIST)
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun FormatTile(
    label: String,
    textStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = NotesTheme.palette
    GlasmioGroupedList(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(ContinuousRoundedRectangle(14.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            Text(text = label, style = textStyle, color = palette.label, maxLines = 1)
        }
    }
}

@Composable
fun AddTagDialog(
    onDismiss: () -> Unit,
    onAddTag: (String) -> Unit,
) {
    var tagInput by remember { mutableStateOf(TextFieldValue("")) }
    GlasmioAlertDialog(
        onDismissRequest = onDismiss,
        title = "Add Tag",
        message = "Enter a tag to organize this note.",
        visible = true,
        buttons = listOf(
            GlasmioAlertButtonSpec(
                label = "Cancel",
                onClick = onDismiss,
                role = GlasmioAlertButtonRole.Cancel,
            ),
            GlasmioAlertButtonSpec(
                label = "Add",
                onClick = {
                    val clean = tagInput.text.trim().removePrefix("#").lowercase()
                    if (clean.isNotEmpty()) {
                        onAddTag(clean)
                        onDismiss()
                    }
                },
                role = GlasmioAlertButtonRole.Default,
                enabled = tagInput.text.isNotBlank(),
            ),
        ),
        content = {
            GlasmioAlertFieldGroup(modifier = Modifier.fillMaxWidth()) {
                GlasmioAlertTextField(
                    value = tagInput,
                    onValueChange = { next ->
                        val sanitized = next.text.replace(" ", "").removePrefix("#").take(MAX_TAG_LENGTH)
                        tagInput = next.copy(text = sanitized)
                    },
                    placeholder = "ideas, work, errands",
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_tag_input"),
                )
            }
        },
    )
}

@Composable
fun NoteInfoSheet(
    note: NoteItem,
    folderName: String,
    onDismiss: () -> Unit,
) {
    val palette = NotesTheme.palette
    val words = remember(note.title, note.body) {
        "${note.title} ${note.body}".trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }
    val chars = note.title.length + note.body.length
    val checks = note.checklistStats()
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
        skipPartiallyExpanded = true,
        fitContent = true,
        title = "Note Info",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                Column {
                    InfoRow("Folder", folderName)
                    HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 16.dp))
                    InfoRow("Edited", formatEditorTimestamp(note.updatedAt))
                    HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 16.dp))
                    InfoRow("Created", formatEditorTimestamp(note.createdAt))
                    HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 16.dp))
                    InfoRow("Words", words.toString())
                    HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 16.dp))
                    InfoRow("Characters", chars.toString())
                    if (checks.total > 0) {
                        HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 16.dp))
                        InfoRow("Checklist", "${checks.checked} of ${checks.total} completed")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = NotesTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.secondaryLabel)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SettingsSheet(
    notesCount: Int,
    foldersCount: Int,
    lastBackupMetadata: BackupMetadata?,
    themeMode: AppThemeMode,
    sortOption: NoteSortOption,
    viewMode: NoteViewMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSortOptionChange: (NoteSortOption) -> Unit,
    onViewModeChange: (NoteViewMode) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = NotesTheme.palette
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = true,
        skipPartiallyExpanded = true,
        fitContent = true,
        title = "Settings",
    ) {
        val sheetBackdrop = remember { emptyBackdrop() }
        GlasmioBackdropProvider(backdrop = sheetBackdrop) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                GlasmioSectionTitle(
                    title = "Appearance",
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                GlasmioSegmentedControl(
                    items = AppThemeMode.entries.map { it to it.label },
                    selected = themeMode,
                    onSelected = onThemeModeChange,
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp,
                )

                Spacer(Modifier.height(16.dp))
                GlasmioSectionTitle(
                    title = "Default Sort",
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        NoteSortOption.entries.forEachIndexed { idx, opt ->
                            if (idx > 0) {
                                HorizontalDivider(color = palette.separator, modifier = Modifier.padding(start = 16.dp))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onSortOptionChange(opt) }
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(opt.label, style = MaterialTheme.typography.bodyLarge, color = palette.label)
                                if (opt == sortOption) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.accent)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                GlasmioSectionTitle(
                    title = "Default View",
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                GlasmioSegmentedControl(
                    items = NoteViewMode.entries.map { it to "View as ${it.label}" },
                    selected = viewMode,
                    onSelected = onViewModeChange,
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp,
                )

                Spacer(Modifier.height(20.dp))
                GlasmioSectionTitle(
                    title = "Backup & Restore",
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Smartphone,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Stored On This Device",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = palette.label,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val noteLabel = if (notesCount == 1) "1 note" else "$notesCount notes"
                        val folderLabel = if (foldersCount == 1) "1 folder" else "$foldersCount folders"
                        Text(
                            text = "$noteLabel · $folderLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryLabel,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = NotesBackupManager.formatBackupSummary(lastBackupMetadata),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.tertiaryLabel,
                        )
                        Spacer(Modifier.height(14.dp))
                        GlassActionButton(
                            label = "Back Up Now",
                            icon = Icons.Outlined.SaveAlt,
                            surfaceTint = palette.accent,
                            emphasis = GlassEmphasis.Prominent,
                            onClick = {
                                onDismiss()
                                onExportBackup()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "backup_export_button",
                        )
                        Spacer(Modifier.height(10.dp))
                        GlassActionButton(
                            label = "Restore from Backup",
                            icon = Icons.Outlined.Restore,
                            iconTint = palette.accent,
                            contentColor = palette.label,
                            onClick = {
                                onDismiss()
                                onRestoreBackup()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "backup_restore_button",
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Saves a portable JSON backup file to Downloads, Drive, or any folder you choose.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryLabel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RestoreBackupDialog(
    payload: NotesBackupPayload,
    onMerge: () -> Unit,
    onReplaceAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val noteLabel = if (payload.notes.size == 1) "1 note" else "${payload.notes.size} notes"
    val folderLabel = if (payload.folders.size == 1) "1 folder" else "${payload.folders.size} folders"
    val backupDate = formatEditorTimestamp(payload.exportedAtMs)
    GlasmioAlertDialog(
        onDismissRequest = onDismiss,
        title = "Restore Backup?",
        message = "This backup from $backupDate contains $noteLabel and $folderLabel. Merge keeps your newer local edits, or Replace All wipes current notes first.",
        visible = true,
        buttons = listOf(
            GlasmioAlertButtonSpec(
                label = "Merge with Existing",
                onClick = {
                    onMerge()
                    onDismiss()
                },
                role = GlasmioAlertButtonRole.Default,
            ),
            GlasmioAlertButtonSpec(
                label = "Replace All Notes",
                onClick = {
                    onReplaceAll()
                    onDismiss()
                },
                role = GlasmioAlertButtonRole.Destructive,
            ),
            GlasmioAlertButtonSpec(
                label = "Cancel",
                onClick = onDismiss,
                role = GlasmioAlertButtonRole.Cancel,
            ),
        ),
    )
}

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlasmioAlertDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        visible = true,
        buttons = listOf(
            GlasmioAlertButtonSpec(
                label = "Cancel",
                onClick = onDismiss,
                role = GlasmioAlertButtonRole.Cancel,
            ),
            GlasmioAlertButtonSpec(
                label = confirmLabel,
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                role = GlasmioAlertButtonRole.Destructive,
            ),
        ),
    )
}
