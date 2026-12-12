package com.termux.x.ui.model
import androidx.compose.runtime.Immutable
import java.util.Locale

enum class ToolsSubTool(val title: String) {
    Files("文件"),
    Projects("项目"),
    Notes("编辑"),
}

enum class EditSearchScope(val label: String) {
    InGroup("组内"),
    Global("全局"),
}

@Immutable
data class EditExtensionFilter(
    val normalizedExt: String = "",
) {
    val isAll: Boolean
        get() = normalizedExt.isEmpty()

    val displayLabel: String
        get() = if (isAll) "全部" else ".$normalizedExt"

    fun matches(note: NoteItem): Boolean {
        if (isAll) return true
        val ext = note.extension
        return when (normalizedExt) {
            "md", "markdown" -> ext == "md" || ext == "markdown"
            "yml", "yaml" -> ext == "yml" || ext == "yaml"
            "htm", "html" -> ext == "htm" || ext == "html"
            else -> ext == normalizedExt
        }
    }

    companion object {
        val All = EditExtensionFilter("")

        val PRESET_EXTENSIONS: List<String> = listOf(
            "md", "txt", "json", "sh", "py", "kt", "js", "html", "xml", "yml",
        )

        fun fromRaw(raw: String): EditExtensionFilter {
            val cleaned = raw.trim().trimStart('.').lowercase(Locale.ROOT)
            return if (cleaned.isEmpty()) All else EditExtensionFilter(cleaned)
        }
    }
}

enum class NoteSortBy(val label: String) {
    ModifiedTime("修改时间"),
    Size("文件大小"),
    Name("名称"),
}

@Immutable
data class NoteGroup(
    val id: String,
    val name: String,
    val deletable: Boolean = true,
) {
    companion object {
        const val ALL_ID = "__all__"
        const val UNGROUPED_ID = ""
        val AllGroup = NoteGroup(id = ALL_ID, name = "全部", deletable = false)
    }
}

private fun computeUtf8ByteLength(s: String): Long {
    val len = s.length
    var bytes = 0L
    var i = 0
    while (i < len) {
        val c = s[i].code
        if (c < 0x80) {
            bytes += 1L
        } else if (c < 0x800) {
            bytes += 2L
        } else if (c in 0xD800..0xDBFF && i + 1 < len && s[i + 1].code in 0xDC00..0xDFFF) {
            bytes += 4L
            i++
        } else {
            bytes += 3L
        }
        i++
    }
    return bytes
}

@Immutable
data class NoteItem(
    val id: String,
    val name: String,
    val groupId: String = NoteGroup.UNGROUPED_ID,
    val content: String = "",
    val sizeBytes: Long = computeUtf8ByteLength(content),
    val modifiedAtMs: Long = System.currentTimeMillis(),
) {

    val sizeText: String
        get() = formatFileSize(sizeBytes)

    val modifiedTimeText: String
        get() = formatNoteTimestamp(modifiedAtMs)

    val extension: String
        get() {
            val dot = name.lastIndexOf('.')
            return if (dot > 0 && dot < name.lastIndex) name.substring(dot + 1).lowercase(Locale.ROOT) else ""
        }
}

@Immutable
data class EditorPreferences(
    val fontSizeSp: Float = 12f,
    val lineHeightMultiplier: Float = 1.35f,
    val tabSize: Int = 2,
    val softTab: Boolean = true,
    val showLineNumbers: Boolean = true,
    val wordWrap: Boolean = true,
    val autoIndent: Boolean = true,
    val autoCloseBrackets: Boolean = true,
    val autoCloseTags: Boolean = true,
    val wordCompletion: Boolean = true,
    val codeFolding: Boolean = true,
    val rainbowBrackets: Boolean = true,
    val autosaveDelayMs: Long = 2000L,
) {
    fun indentString(): String = if (softTab) " ".repeat(tabSize.coerceIn(1, 8)) else "\t"
}

@Immutable
data class NotesStoreState(
    val groups: List<NoteGroup> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val selectedGroupId: String = NoteGroup.ALL_ID,
    val sortOrder: EntrySortOrder = EntrySortOrder.NewestFirst,
    val editorPrefs: EditorPreferences = EditorPreferences(),
) {
    fun visibleGroups(): List<NoteGroup> = listOf(NoteGroup.AllGroup, NoteGroup("", "未分组", false)) + groups

    fun currentGroupName(): String =
        if (selectedGroupId == NoteGroup.ALL_ID) {
            NoteGroup.AllGroup.name
        } else {
            visibleGroups().firstOrNull { it.id == selectedGroupId }?.name ?: NoteGroup.AllGroup.name
        }

    fun countForGroup(groupId: String): Int =
        if (groupId == NoteGroup.ALL_ID) notes.size else notes.count { it.groupId == groupId }

    fun filteredAndSortedNotes(
        query: String,
        extensionFilter: EditExtensionFilter = EditExtensionFilter.All,
        searchScope: EditSearchScope = EditSearchScope.InGroup,
    ): List<NoteItem> {
        val trimmedQuery = query.trim()
        val byGroup = if (
            selectedGroupId == NoteGroup.ALL_ID ||
            (trimmedQuery.isNotEmpty() && searchScope == EditSearchScope.Global)
        ) {
            notes
        } else {
            notes.filter { it.groupId == selectedGroupId }
        }
        val byExtension = if (extensionFilter.isAll) {
            byGroup
        } else {
            byGroup.filter { extensionFilter.matches(it) }
        }
        val matched = if (trimmedQuery.isEmpty()) {
            byExtension
        } else {
            byExtension.filter { note ->
                note.name.contains(trimmedQuery, ignoreCase = true) ||
                    note.content.contains(trimmedQuery, ignoreCase = true)
            }
        }
        val comparator: Comparator<NoteItem> = when (sortOrder) {
            EntrySortOrder.NewestFirst -> SORT_NEWEST_FIRST
            EntrySortOrder.OldestFirst -> SORT_OLDEST_FIRST
            EntrySortOrder.NameAsc -> SORT_NAME_ASC
            EntrySortOrder.NameDesc -> SORT_NAME_DESC
            EntrySortOrder.SizeDesc -> SORT_SIZE_DESC
            EntrySortOrder.SizeAsc -> SORT_SIZE_ASC
        }
        return matched.sortedWith(comparator)
    }

    private companion object {
        val SORT_NEWEST_FIRST = Comparator<NoteItem> { a, b ->
            val t = b.modifiedAtMs.compareTo(a.modifiedAtMs)
            if (t != 0) t else a.name.compareTo(b.name, ignoreCase = true)
        }
        val SORT_OLDEST_FIRST = Comparator<NoteItem> { a, b ->
            val t = a.modifiedAtMs.compareTo(b.modifiedAtMs)
            if (t != 0) t else a.name.compareTo(b.name, ignoreCase = true)
        }
        val SORT_NAME_ASC = Comparator<NoteItem> { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
        val SORT_NAME_DESC = Comparator<NoteItem> { a, b -> b.name.compareTo(a.name, ignoreCase = true) }
        val SORT_SIZE_DESC = Comparator<NoteItem> { a, b ->
            val s = b.sizeBytes.compareTo(a.sizeBytes)
            if (s != 0) s else a.name.compareTo(b.name, ignoreCase = true)
        }
        val SORT_SIZE_ASC = Comparator<NoteItem> { a, b ->
            val s = a.sizeBytes.compareTo(b.sizeBytes)
            if (s != 0) s else a.name.compareTo(b.name, ignoreCase = true)
        }
    }
}

fun formatNoteTimestamp(millis: Long): String = formatSmartEntryTimestamp(millis)
