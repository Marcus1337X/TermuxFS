package com.termux.x.ui.model
import androidx.compose.runtime.Immutable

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
data class NoteGroup(
    val id: String,
    val name: String,
    val deletable: Boolean = true,
) {
    val displayName: String
        get() = if (deletable && name == All.name) "全部（自定义）" else name

    companion object {
        const val DEFAULT_ID = ""
        val All = NoteGroup(id = DEFAULT_ID, name = "全部", deletable = false)
    }
}

@Immutable
data class NoteItem(
    val id: String,
    val name: String,
    val groupId: String = NoteGroup.DEFAULT_ID,
    val sizeBytes: Long = 0L,
    val modifiedAtMs: Long = System.currentTimeMillis(),
) {

    val sizeText: String
        get() = formatFileSize(sizeBytes)

    val modifiedTimeText: String
        get() = formatNoteTimestamp(modifiedAtMs)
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
    val autosaveDelayMs: Long = 0L,
) {
    fun indentString(): String = if (softTab) " ".repeat(tabSize.coerceIn(1, 8)) else "\t"
}

@Immutable
data class NotesStoreState(
    val groups: List<NoteGroup> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val selectedGroupId: String = NoteGroup.DEFAULT_ID,
    val sortOrder: EntrySortOrder = EntrySortOrder.NewestFirst,
    val editorPrefs: EditorPreferences = EditorPreferences(),
) {
    fun visibleGroups(): List<NoteGroup> = listOf(NoteGroup.All) + groups

    fun currentGroupName(): String =
        groups.firstOrNull { it.id == selectedGroupId }?.displayName ?: NoteGroup.All.name

    fun countForGroup(groupId: String): Int =
        if (groupId == NoteGroup.DEFAULT_ID) notes.size else notes.count { it.groupId == groupId }

    fun notesInScope(scope: EditSearchScope): List<NoteItem> =
        if (selectedGroupId == NoteGroup.DEFAULT_ID || scope == EditSearchScope.Global) notes
        else notes.filter { it.groupId == selectedGroupId }

    fun filteredAndSortedNotes(
        query: String,
        searchScope: EditSearchScope = EditSearchScope.InGroup,
        contentMatches: Set<String> = emptySet(),
    ): List<NoteItem> {
        val trimmedQuery = query.trim()
        val byGroup = notesInScope(if (trimmedQuery.isEmpty()) EditSearchScope.InGroup else searchScope)
        val matched = if (trimmedQuery.isEmpty()) {
            byGroup
        } else {
            byGroup.filter { note ->
                note.name.contains(trimmedQuery, ignoreCase = true) ||
                    note.id in contentMatches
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
