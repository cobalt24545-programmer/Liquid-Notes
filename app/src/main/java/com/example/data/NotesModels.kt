package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

const val DEFAULT_FOLDER_ID = "notes"
const val MAX_FOLDER_NAME_LENGTH = 60
const val MAX_NOTE_TITLE_LENGTH = 300
const val MAX_NOTE_BODY_LENGTH = 200_000
const val MAX_NOTE_TAGS = 10
const val MAX_TAG_LENGTH = 32

data class NoteFolder(
    val id: String = "",
    val name: String = "",
    val iconKey: String = FolderIconKey.FOLDER.key,
    val colorHex: String = "#D99B00",
    val sortOrder: Long = 0L,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
)

data class NoteItem(
    val id: String = "",
    val folderId: String = DEFAULT_FOLDER_ID,
    val title: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val pinned: Boolean = false,
    val locked: Boolean = false,
    val deleted: Boolean = false,
    val deletedAt: Long? = null,
    val paperStyle: String = PaperStyle.PLAIN.key,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
)

enum class PaperStyle(val key: String, val label: String) {
    PLAIN("plain", "Blank"),
    RULED_NARROW("ruled_narrow", "Narrow Lines"),
    RULED_MEDIUM("ruled_medium", "Lines"),
    RULED_WIDE("ruled_wide", "Wide Lines"),
    GRID_SMALL("grid_small", "Small Grid"),
    GRID_MEDIUM("grid_medium", "Grid");

    companion object {
        fun fromKey(raw: String?): PaperStyle =
            entries.firstOrNull { it.key == raw } ?: PLAIN
    }
}

enum class FolderIconKey(val key: String, val label: String) {
    FOLDER("folder", "Folder"),
    WORK("work", "Work"),
    PERSONAL("personal", "Personal"),
    IDEAS("ideas", "Ideas"),
    TRAVEL("travel", "Travel"),
    CHECKLIST("checklist", "Lists"),
    STAR("star", "Favorites"),
    BOOK("book", "Reading");

    companion object {
        fun fromKey(raw: String?): FolderIconKey =
            entries.firstOrNull { it.key == raw } ?: FOLDER
    }
}

enum class NoteSortOption(val label: String) {
    DATE_EDITED("Date Edited"),
    DATE_CREATED("Date Created"),
    TITLE("Title"),
}

enum class NoteViewMode(val label: String) {
    LIST("List"),
    GALLERY("Gallery"),
}

sealed interface FolderFilter {
    data object AllNotes : FolderFilter
    data object DefaultNotes : FolderFilter
    data object Pinned : FolderFilter
    data object RecentlyDeleted : FolderFilter
    data class Custom(val folderId: String) : FolderFilter
    data class Tag(val tag: String) : FolderFilter
}

sealed interface NotesScreenRoute {
    data object Folders : NotesScreenRoute
    data class NotesList(val filter: FolderFilter) : NotesScreenRoute
    data class Editor(val noteId: String, val returnFilter: FolderFilter) : NotesScreenRoute
}

data class ChecklistStats(val checked: Int, val total: Int)

data class NoteDraft(
    val title: String,
    val body: String,
    val tags: List<String>,
    val paperStyle: PaperStyle,
)

enum class TextBlockFormat(val label: String, val prefix: String, val badge: String) {
    TITLE("Title", "# ", "Title"),
    HEADING("Heading", "## ", "Heading"),
    SUBHEADING("Subheading", "### ", "Subheading"),
    BODY("Body", "", "Body"),
    MONO("Monospaced", "` ", "Mono"),
    BULLET("Bullet List", "• ", "• List"),
    DASHED("Dashed List", "- ", "— List"),
    NUMBERED("Numbered", "1. ", "1. List"),
    CHECKLIST("Checklist", "- [ ] ", "Check"),
    QUOTE("Block Quote", "> ", "Quote"),
}

fun NoteItem.displayTitle(): String {
    val cleanTitle = title.trim()
    if (cleanTitle.isNotEmpty()) return cleanTitle
    val firstLine = body.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
    if (!firstLine.isNullOrEmpty()) {
        return firstLine
            .removePrefix("- [x] ")
            .removePrefix("- [X] ")
            .removePrefix("- [ ] ")
            .removePrefix("### ")
            .removePrefix("## ")
            .removePrefix("# ")
            .removePrefix("> ")
            .removePrefix("• ")
            .removePrefix("` ")
            .ifBlank { "New Note" }
            .take(80)
    }
    return "New Note"
}

fun NoteItem.previewSnippet(): String {
    if (locked) return "Locked note"
    val lines = body.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { line ->
            when {
                line.startsWith("- [x] ", ignoreCase = true) -> "✓ " + line.substring(6)
                line.startsWith("- [ ] ") -> "○ " + line.substring(6)
                line.startsWith("### ") -> line.substring(4)
                line.startsWith("## ") -> line.substring(3)
                line.startsWith("# ") -> line.substring(2)
                line.startsWith("> ") -> line.substring(2)
                line.startsWith("` ") -> line.substring(2)
                else -> line
            }
        }
        .toList()
    if (title.isBlank()) {
        return lines.drop(1).joinToString("  ").ifBlank { "No additional text" }
    }
    return lines.joinToString("  ").ifBlank { "No additional text" }
}

fun NoteItem.checklistStats(): ChecklistStats {
    var total = 0
    var checked = 0
    body.lineSequence().forEach { raw ->
        val trimmed = raw.trimStart()
        when {
            trimmed.startsWith("- [x] ", ignoreCase = true) -> {
                total++
                checked++
            }
            trimmed.startsWith("- [ ] ") -> {
                total++
            }
        }
    }
    return ChecklistStats(checked, total)
}

fun NoteItem.effectiveTimestampMs(): Long =
    updatedAt ?: createdAt ?: 0L

fun NoteItem.toMarkdown(): String = buildString {
    if (title.isNotBlank()) {
        append("# ").append(title.trim()).append("\n\n")
    }
    if (body.isNotBlank()) {
        append(body.trimEnd()).append("\n")
    }
    if (tags.isNotEmpty()) {
        append("\n")
        append(tags.joinToString(" ") { "#$it" })
        append("\n")
    }
}

fun formatNoteRowDate(timestampMs: Long?): String {
    if (timestampMs == null || timestampMs <= 0L) return "Just now"
    val date = Date(timestampMs)
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { time = date }
    return when {
        isSameDay(now, target) ->
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        isYesterday(now, target) -> "Yesterday"
        daysBetween(target, now) < 7 ->
            SimpleDateFormat("EEEE", Locale.getDefault()).format(date)
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) ->
            SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        else ->
            SimpleDateFormat("M/d/yy", Locale.getDefault()).format(date)
    }
}

fun formatEditorTimestamp(timestampMs: Long?): String {
    val date = if (timestampMs != null && timestampMs > 0L) Date(timestampMs) else Date()
    return SimpleDateFormat("MMMM d, yyyy 'at' h:mm a", Locale.getDefault()).format(date)
}

fun noteSectionBucket(note: NoteItem, sortOption: NoteSortOption): String {
    if (note.pinned && !note.deleted) return "Pinned"
    if (sortOption == NoteSortOption.TITLE) return "All"
    val ts = if (sortOption == NoteSortOption.DATE_CREATED) {
        note.createdAt ?: note.effectiveTimestampMs()
    } else {
        note.effectiveTimestampMs()
    }
    val date = Date(ts)
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { time = date }
    val days = daysBetween(target, now)
    return when {
        isSameDay(now, target) -> "Today"
        isYesterday(now, target) -> "Yesterday"
        days in 0..7 -> "Previous 7 Days"
        days in 0..30 -> "Previous 30 Days"
        else -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date)
    }
}

fun friendlyErrorMessage(error: Throwable?): String =
    error?.localizedMessage?.takeIf { it.isNotBlank() }
        ?: "Something went wrong. Please try again."

private fun isSameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

private fun isYesterday(now: Calendar, target: Calendar): Boolean {
    val y = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    return isSameDay(y, target)
}

private fun daysBetween(earlier: Calendar, later: Calendar): Long {
    val diffMs = later.timeInMillis - earlier.timeInMillis
    return (diffMs / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
}
