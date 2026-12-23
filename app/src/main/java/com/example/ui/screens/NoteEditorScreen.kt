package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MAX_NOTE_BODY_LENGTH
import com.example.data.MAX_NOTE_TAGS
import com.example.data.MAX_NOTE_TITLE_LENGTH
import com.example.data.NoteFolder
import com.example.data.NoteItem
import com.example.data.PaperStyle
import com.example.data.TextBlockFormat
import com.example.data.formatEditorTimestamp
import com.example.ui.SaveStatus
import com.example.ui.components.AddTagDialog
import com.example.ui.components.GlassActionButton
import com.example.ui.components.GlassCapsuleContainer
import com.example.ui.components.GlassCircleActionButton
import com.example.ui.components.GlassPillRow
import com.example.ui.components.GlassTextActionButton
import com.example.ui.components.NoteInfoSheet
import com.example.ui.components.PaperStyleBackdrop
import com.example.ui.components.PaperStylePickerSheet
import com.example.ui.components.TextFormatSheet
import com.example.ui.components.shareNoteAsMarkdown
import com.example.ui.theme.IosPinOrange
import com.example.ui.theme.IosRestoreGreen
import com.example.ui.theme.NotesTheme
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem

private data class EditorSnapshot(val title: String, val body: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    note: NoteItem,
    folders: List<NoteFolder>,
    saveStatus: SaveStatus,
    isUnlockedInSession: Boolean,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onUnlockSession: () -> Unit,
    onScheduleSave: (title: String, body: String, tags: List<String>, paperStyle: PaperStyle) -> Unit,
    onFlushSave: (title: String, body: String, tags: List<String>, paperStyle: PaperStyle) -> Unit,
    onTogglePin: () -> Unit,
    onToggleLock: () -> Unit,
    onMoveNote: () -> Unit,
    onDuplicateNote: () -> Unit,
    onDeleteNote: () -> Unit,
    onRestoreNote: () -> Unit,
    onDeleteForever: () -> Unit,
    onPaperStyleChange: (PaperStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val palette = NotesTheme.palette

    var title by remember(note.id) { mutableStateOf(note.title) }
    var body by remember(note.id) { mutableStateOf(note.body) }
    var tags by remember(note.id) { mutableStateOf(note.tags) }
    var paperStyle by remember(note.id) { mutableStateOf(PaperStyle.fromKey(note.paperStyle)) }
    var checklistInteractiveMode by remember(note.id) {
        mutableStateOf(note.body.lines().any { it.trimStart().startsWith("- [ ] ") || it.trimStart().startsWith("- [x] ", true) })
    }

    // Undo / Redo stacks
    val undoStack = remember(note.id) { mutableStateListOf<EditorSnapshot>() }
    val redoStack = remember(note.id) { mutableStateListOf<EditorSnapshot>() }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showFormatSheet by remember { mutableStateOf(false) }
    var showPaperSheet by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }

    val folderName = remember(note.folderId, folders) {
        folders.firstOrNull { it.id == note.folderId }?.name ?: "Notes"
    }

    fun pushUndo() {
        val snap = EditorSnapshot(title, body)
        if (undoStack.lastOrNull() != snap) {
            undoStack.add(snap)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
    }

    fun commitChange(
        newTitle: String = title,
        newBody: String = body,
        newTags: List<String> = tags,
        newStyle: PaperStyle = paperStyle,
        recordUndo: Boolean = true,
    ) {
        if (recordUndo && (newTitle != title || newBody != body)) pushUndo()
        title = newTitle.take(MAX_NOTE_TITLE_LENGTH)
        body = newBody.take(MAX_NOTE_BODY_LENGTH)
        tags = newTags.take(MAX_NOTE_TAGS)
        paperStyle = newStyle
        onScheduleSave(title, body, tags, paperStyle)
    }

    fun applyBlockFormat(format: TextBlockFormat) {
        val lines = if (body.isEmpty()) mutableListOf("") else body.lines().toMutableList()
        val lastIdx = lines.lastIndex
        val currentLine = lines[lastIdx]
        val stripped = currentLine
            .removePrefix("- [x] ")
            .removePrefix("- [X] ")
            .removePrefix("- [ ] ")
            .removePrefix("### ")
            .removePrefix("## ")
            .removePrefix("# ")
            .removePrefix("> ")
            .removePrefix("• ")
            .removePrefix("- ")
            .removePrefix("` ")
            .replace(Regex("^\\d+\\.\\s+"), "")

        val nextBody = if (currentLine.isBlank()) {
            lines[lastIdx] = format.prefix
            lines.joinToString("\n")
        } else {
            val formatted = "${format.prefix}$stripped"
            lines[lastIdx] = formatted
            lines.joinToString("\n")
        }
        if (format == TextBlockFormat.CHECKLIST) {
            checklistInteractiveMode = true
        }
        commitChange(newBody = nextBody)
    }

    fun toggleChecklistLine(lineIndex: Int) {
        val lines = body.lines().toMutableList()
        if (lineIndex !in lines.indices) return
        val line = lines[lineIndex]
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val trimmed = line.drop(indent.length)
        lines[lineIndex] = when {
            trimmed.startsWith("- [ ] ") -> "$indent- [x] ${trimmed.substring(6)}"
            trimmed.startsWith("- [x] ", ignoreCase = true) -> "$indent- [ ] ${trimmed.substring(6)}"
            else -> line
        }
        commitChange(newBody = lines.joinToString("\n"))
    }

    // Flush unsaved edits when navigating back
    if (showBackButton) {
        BackHandler {
            if (!note.deleted) {
                onFlushSave(title, body, tags, paperStyle)
            }
            onBack()
        }
    }

    LaunchedEffect(note.paperStyle) {
        paperStyle = PaperStyle.fromKey(note.paperStyle)
    }

    val isLockedOut = note.locked && !isUnlockedInSession

    GlasmioBackdropHost(
        modifier = modifier
            .fillMaxSize()
            .background(palette.paper),
        sampledContent = { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                PaperStyleBackdrop(
                    paperStyle = paperStyle,
                    topOffsetDp = 120.dp,
                    modifier = Modifier.fillMaxSize(),
                )

                if (isLockedOut) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = palette.secondaryLabel,
                            modifier = Modifier.size(54.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "This Note Is Locked",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.label,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap below to unlock and view your private note.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryLabel,
                        )
                        Spacer(Modifier.height(22.dp))
                        GlassActionButton(
                            label = "View Note",
                            onClick = onUnlockSession,
                            surfaceTint = palette.accent,
                            emphasis = GlassEmphasis.Prominent,
                            testTag = "unlock_note_button",
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .statusBarsPadding()
                            .padding(top = 68.dp, bottom = 148.dp)
                            .padding(horizontal = 20.dp),
                    ) {
                        // Timestamp + Folder / Save status header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val statusText = when {
                                note.deleted -> "Recently Deleted • Read Only"
                                saveStatus == SaveStatus.SAVING -> "Syncing…"
                                saveStatus == SaveStatus.ERROR -> "Offline — tap back to retry"
                                else -> formatEditorTimestamp(note.updatedAt ?: note.createdAt)
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (saveStatus == SaveStatus.ERROR) palette.destructive else palette.tertiaryLabel,
                            )
                        }

                        // Editable Title (exact iOS Notes large bold first line)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Title",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = palette.tertiaryLabel,
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = { if (!note.deleted) commitChange(newTitle = it) },
                                enabled = !note.deleted,
                                textStyle = MaterialTheme.typography.headlineLarge.copy(color = palette.label),
                                cursorBrush = SolidColor(palette.accent),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_title_input"),
                            )
                        }

                        // Tags row
                        if (tags.isNotEmpty() || !note.deleted) {
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                tags.forEach { tag ->
                                    Row(
                                        modifier = Modifier
                                            .clip(ContinuousRoundedRectangle(14.dp))
                                            .background(palette.accentSoft)
                                            .clickable(enabled = !note.deleted) {
                                                commitChange(newTags = tags - tag, recordUndo = false)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent,
                                        )
                                        if (!note.deleted) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove tag $tag",
                                                tint = palette.accent,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Interactive Checklist preview/toggles when checklist lines exist
                        val bodyLines = remember(body) { body.lines() }
                        val hasChecklists = remember(bodyLines) {
                            bodyLines.any {
                                val t = it.trimStart()
                                t.startsWith("- [ ] ") || t.startsWith("- [x] ", ignoreCase = true)
                            }
                        }
                        if (hasChecklists && checklistInteractiveMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                bodyLines.forEachIndexed { idx, raw ->
                                    val trimmed = raw.trimStart()
                                    when {
                                        trimmed.startsWith("- [ ] ") || trimmed.startsWith("- [x] ", ignoreCase = true) -> {
                                            val checked = trimmed.startsWith("- [x] ", ignoreCase = true)
                                            val text = trimmed.substring(6)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .clip(ContinuousRoundedRectangle(10.dp))
                                                    .clickable(enabled = !note.deleted) { toggleChecklistLine(idx) }
                                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                    contentDescription = if (checked) "Completed" else "Incomplete",
                                                    tint = if (checked) palette.accent else palette.tertiaryLabel,
                                                    modifier = Modifier.size(23.dp),
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = text.ifEmpty { "Checklist item" },
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                                    ),
                                                    color = if (checked) palette.tertiaryLabel else palette.label,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                        trimmed.startsWith("### ") -> Text(
                                            text = trimmed.substring(4),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.label,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                        )
                                        trimmed.startsWith("## ") -> Text(
                                            text = trimmed.substring(3),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = palette.label,
                                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                        )
                                        trimmed.startsWith("# ") -> Text(
                                            text = trimmed.substring(2),
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = palette.label,
                                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                                        )
                                        trimmed.startsWith("> ") -> Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .background(palette.accentSoft.copy(alpha = 0.45f), ContinuousRoundedRectangle(8.dp))
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = trimmed.substring(2),
                                                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                                                color = palette.secondaryLabel,
                                            )
                                        }
                                        trimmed.startsWith("` ") -> Text(
                                            text = trimmed.substring(2),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                            color = palette.label,
                                            modifier = Modifier.padding(vertical = 2.dp),
                                        )
                                        trimmed.isNotEmpty() -> Text(
                                            text = trimmed,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.label,
                                            modifier = Modifier.padding(vertical = 2.dp),
                                        )
                                    }
                                }
                                if (!note.deleted) {
                                    Row(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .clip(ContinuousRoundedRectangle(12.dp))
                                            .background(palette.groupedBackground)
                                            .clickable { checklistInteractiveMode = false }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Edit raw text & checklists",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent,
                                        )
                                    }
                                }
                            }
                        } else {
                            // Full seamless iOS Notes Body Text Field
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 380.dp),
                            ) {
                                if (body.isEmpty()) {
                                    Text(
                                        text = "Start writing…",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.tertiaryLabel,
                                    )
                                }
                                BasicTextField(
                                    value = body,
                                    onValueChange = { if (!note.deleted) commitChange(newBody = it) },
                                    enabled = !note.deleted,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = palette.label,
                                        lineHeight = 26.sp,
                                    ),
                                    cursorBrush = SolidColor(palette.accent),
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 380.dp)
                                        .testTag("editor_body_input"),
                                )
                            }
                            if (hasChecklists) {
                                Row(
                                    modifier = Modifier
                                        .padding(top = 12.dp)
                                        .clip(ContinuousRoundedRectangle(12.dp))
                                        .background(palette.accentSoft)
                                        .clickable { checklistInteractiveMode = true }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckBox,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Interactive Checklist View",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.accent,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        overlayContent = { backdrop ->
            // Floating Top Liquid Glass Editor Chrome
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.paper.copy(alpha = 0.85f),
                                palette.paper.copy(alpha = 0f),
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (showBackButton) {
                        GlassCircleActionButton(
                            onClick = {
                                if (!note.deleted) onFlushSave(title, body, tags, paperStyle)
                                onBack()
                            },
                            contentDescription = "Back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            backdrop = backdrop,
                            testTag = "editor_back_button",
                            tint = palette.accent,
                        )
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!note.deleted && !isLockedOut && (undoStack.isNotEmpty() || redoStack.isNotEmpty())) {
                            GlassPillRow(backdrop = backdrop) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = undoStack.isNotEmpty()) {
                                            val prev = undoStack.removeAt(undoStack.lastIndex)
                                            redoStack.add(EditorSnapshot(title, body))
                                            commitChange(prev.title, prev.body, recordUndo = false)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                                        contentDescription = "Undo",
                                        tint = if (undoStack.isNotEmpty()) palette.accent else palette.tertiaryLabel,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = redoStack.isNotEmpty()) {
                                            val next = redoStack.removeAt(redoStack.lastIndex)
                                            undoStack.add(EditorSnapshot(title, body))
                                            commitChange(next.title, next.body, recordUndo = false)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                                        contentDescription = "Redo",
                                        tint = if (redoStack.isNotEmpty()) palette.accent else palette.tertiaryLabel,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        GlassCircleActionButton(
                            onClick = {
                                shareNoteAsMarkdown(
                                    context,
                                    note.copy(title = title, body = body, tags = tags),
                                )
                            },
                            contentDescription = "Share as Markdown",
                            icon = Icons.Outlined.Share,
                            backdrop = backdrop,
                            testTag = "editor_share_button",
                            tint = palette.accent,
                        )

                        GlasmioMenu(
                            expanded = showMoreMenu,
                            onExpandedChange = { showMoreMenu = it },
                            itemCount = if (note.deleted) 2 else 8,
                            separatorCount = if (note.deleted) 0 else 1,
                            backdrop = backdrop,
                            anchor = { openMenu ->
                                GlassCircleActionButton(
                                    onClick = openMenu,
                                    contentDescription = "More Note Options",
                                    icon = Icons.Outlined.MoreHoriz,
                                    backdrop = backdrop,
                                    testTag = "editor_more_button",
                                    tint = palette.accent,
                                )
                            },
                            content = { menuBackdrop, dismiss ->
                                if (note.deleted) {
                                    GlasmioMenuItem(
                                        title = "Restore Note",
                                        systemName = "arrow.uturn.backward",
                                        iconTint = IosRestoreGreen,
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); onRestoreNote() },
                                    )
                                    GlasmioMenuItem(
                                        title = "Delete Forever",
                                        systemName = "trash",
                                        destructive = true,
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); onDeleteForever() },
                                    )
                                } else {
                                    GlasmioMenuItem(
                                        title = if (note.pinned) "Unpin Note" else "Pin Note",
                                        systemName = if (note.pinned) "pin.slash" else "pin",
                                        iconTint = IosPinOrange,
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); onTogglePin() },
                                    )
                                    GlasmioMenuItem(
                                        title = if (note.locked) "Unlock Note" else "Lock Note",
                                        systemName = if (note.locked) "lock.open" else "lock",
                                        iconTint = palette.accent,
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); onToggleLock() },
                                    )
                                    GlasmioMenuItem(
                                        title = "Lines & Grids",
                                        systemName = "grid",
                                        iconTint = palette.accent,
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); showPaperSheet = true },
                                    )
                                    GlasmioMenuItem(
                                        title = "Move Note",
                                        systemName = "folder",
                                        iconTint = palette.accent,
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); onMoveNote() },
                                    )
                                    GlasmioMenuItem(
                                        title = "Add Tag",
                                        systemName = "number",
                                        iconTint = palette.accent,
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); showTagDialog = true },
                                    )
                                    GlasmioMenuItem(
                                        title = "Duplicate Note",
                                        systemName = "doc.on.doc",
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); onDuplicateNote() },
                                    )
                                    GlasmioMenuItem(
                                        title = "Note Info",
                                        systemName = "info.circle",
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); showInfoSheet = true },
                                    )
                                    HorizontalDivider(color = palette.separator)
                                    GlasmioMenuItem(
                                        title = "Delete Note",
                                        systemName = "trash",
                                        destructive = true,
                                        backdrop = menuBackdrop,
                                        onClick = { dismiss(); onDeleteNote() },
                                    )
                                }
                            },
                        )

                        if (!note.deleted && !isLockedOut) {
                            GlassTextActionButton(
                                label = "Done",
                                onClick = {
                                    focusManager.clearFocus()
                                    onFlushSave(title, body, tags, paperStyle)
                                },
                                backdrop = backdrop,
                                testTag = "editor_done_button",
                                tint = palette.accent,
                            )
                        }
                    }
                }
            }

            // Iconic iOS 26 Horizontally Scrollable Liquid Glass Formatting Toolbar
            if (!note.deleted && !isLockedOut) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    GlassCapsuleContainer(
                        backdrop = backdrop,
                        cornerRadius = 28.dp,
                        material = NavigationGlassMaterial.RegularSmall,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ToolbarChipButton(
                                icon = Icons.Outlined.TextFields,
                                label = "Aa",
                                contentDescription = "Text formatting",
                                testTag = "toolbar_format",
                                onClick = { showFormatSheet = true },
                            )
                            ToolbarChipButton(
                                icon = Icons.Outlined.CheckBox,
                                label = "Check",
                                contentDescription = "Add checklist item",
                                testTag = "toolbar_checklist",
                                onClick = {
                                    val prefix = if (body.isEmpty() || body.endsWith("\n")) "- [ ] " else "\n- [ ] "
                                    commitChange(newBody = body + prefix)
                                    checklistInteractiveMode = false
                                },
                            )
                            ToolbarChipButton(
                                icon = Icons.Outlined.Tag,
                                label = "Tag",
                                contentDescription = "Add tag",
                                testTag = "toolbar_tag",
                                onClick = { showTagDialog = true },
                            )
                            ToolbarChipButton(
                                icon = Icons.Outlined.GridOn,
                                label = "Paper",
                                contentDescription = "Lines and grids",
                                testTag = "toolbar_paper",
                                onClick = { showPaperSheet = true },
                            )
                            ToolbarChipButton(
                                icon = Icons.Outlined.DriveFileMove,
                                label = "Move",
                                contentDescription = "Move to folder",
                                testTag = "toolbar_move",
                                onClick = onMoveNote,
                            )
                            ToolbarChipButton(
                                icon = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                label = if (note.pinned) "Unpin" else "Pin",
                                contentDescription = "Toggle pin",
                                tint = if (note.pinned) IosPinOrange else palette.label,
                                testTag = "toolbar_pin",
                                onClick = onTogglePin,
                            )
                            ToolbarChipButton(
                                icon = Icons.Outlined.DeleteOutline,
                                label = "Delete",
                                contentDescription = "Delete note",
                                tint = palette.destructive,
                                testTag = "toolbar_delete",
                                onClick = onDeleteNote,
                            )
                        }
                    }
                }
            }
        },
    )

    if (showFormatSheet) {
        TextFormatSheet(
            onApplyFormat = { format -> applyBlockFormat(format) },
            onDismiss = { showFormatSheet = false },
        )
    }

    if (showPaperSheet) {
        PaperStylePickerSheet(
            currentStyle = paperStyle,
            onSelect = { style ->
                paperStyle = style
                onPaperStyleChange(style)
            },
            onDismiss = { showPaperSheet = false },
        )
    }

    if (showTagDialog) {
        AddTagDialog(
            onDismiss = { showTagDialog = false },
            onAddTag = { newTag ->
                if (newTag !in tags && tags.size < MAX_NOTE_TAGS) {
                    commitChange(newTags = tags + newTag, recordUndo = false)
                }
            },
        )
    }

    if (showInfoSheet) {
        NoteInfoSheet(
            note = note.copy(title = title, body = body, tags = tags),
            folderName = folderName,
            onDismiss = { showInfoSheet = false },
        )
    }
}

@Composable
private fun ToolbarChipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color? = null,
) {
    val palette = NotesTheme.palette
    val effectiveTint = tint ?: palette.label
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 44.dp)
            .clip(ContinuousRoundedRectangle(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = effectiveTint,
            modifier = Modifier.size(19.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = effectiveTint,
            maxLines = 1,
        )
    }
}
