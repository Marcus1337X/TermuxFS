package com.termux.x

import android.content.SharedPreferences
import com.termux.x.ui.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject
import java.util.UUID

val notesRoot = listOf("editor-storage")
internal val editorDisplayPath = notesRoot.joinToString("/", prefix = "/")
val projectsRoot = listOf(FileRules.PROJECT_STORAGE_DIR_NAME)
private val hiddenHomeDirectories = setOf(projectsRoot.single(), notesRoot.single(), "storage")

fun visibleEntries(path: List<String>, nodes: List<FileNode>) = when (path) {
    emptyList<String>() -> nodes.filterNot { it.isDirectory && it.name in hiddenHomeDirectories }
    projectsRoot -> nodes.filter { it.isDirectory }
    notesRoot -> nodes.filterNot { it.isDirectory }
    else -> nodes
}

class Library(private val prefs: SharedPreferences) {
    private val names = JSONObject(prefs.getString("groups", "{}")!!)
    private val membership = JSONObject(prefs.getString("membership", "{}")!!)

    fun savedGroup(): String =
        prefs.getString("active-group", null)?.takeIf { names.has(it) } ?: NoteGroup.DEFAULT_ID

    fun snapshot(files: List<FileNode>, group: String, sort: EntrySortOrder) = NotesStoreState(
        groups = names.keys().asSequence().map { NoteGroup(it, names.getString(it)) }.toList(),
        notes = files.map {
            NoteItem(it.id, it.name, groupOf(it.id), sizeBytes = it.sizeBytes, modifiedAtMs = it.modifiedAtMs)
        },
        selectedGroupId = group, sortOrder = sort
    )

    private fun groupOf(id: String) = membership.optString(id)

    internal fun destinations(storage: Storage, group: String) =
        storage.noteFiles().Destinations(group, ::groupOf) { storage.create(notesRoot + it, true) }

    internal fun renameNote(storage: Storage, node: FileNode, name: String) {
        val target = destinations(storage, groupOf(node.id)).reserve(name, node)
        storage.moveNote(node.id, target)
        rename(node.id, noteId(target))
    }

    internal fun regroup(storage: Storage, ids: Set<String>, group: String) {
        val catalog = storage.noteFiles()
        val destination = catalog.Destinations(group, ::groupOf) { storage.create(notesRoot + it, true) }
        for (note in catalog.files) {
            if (note.id !in ids || groupOf(note.id) == group) continue
            val target = destination.reserve(note.name, note)
            if (target.last() == note.name) {
                assign(listOf(note.id), group)
            } else {
                storage.moveNote(note.id, target)
                membership.remove(note.id)
                assign(listOf(noteId(target)), group)
            }
        }
    }

    private fun commit() {
        prefs.edit().putString("groups", names.toString()).putString("membership", membership.toString()).apply()
    }

    fun nameGroup(name: String, id: String = UUID.randomUUID().toString()) {
        names.put(id, name)
        commit()
    }

    fun removeGroup(storage: Storage, id: String) {
        val members = membership.keys().asSequence().filter { groupOf(it) == id }.toSet()
        if (members.isNotEmpty()) regroup(storage, members, NoteGroup.DEFAULT_ID)
        names.remove(id)
        membership.keys().asSequence().filter { membership.getString(it) == id }.toList().forEach { membership.remove(it) }
        commit()
    }

    fun assign(files: List<String>, group: String) {
        files.forEach {
            if (group == NoteGroup.DEFAULT_ID) membership.remove(it)
            else membership.put(it, group)
        }
        commit()
    }

    private fun rename(old: String, new: String) {
        val group = membership.remove(old)
        membership.put(new, group)
        commit()
    }
}

internal fun searchFiles(
    path: List<String>, query: String, exclude: FileSearchExcludeMode, filter: FileTypeFilter,
    listDirectory: (List<String>) -> List<FileNode>,
) = flow {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return@flow
    val matches = mutableListOf<FileSearchHit>()
    val pending = ArrayDeque<List<String>>()
    pending.add(path)
    var inaccessible = 0
    var published = 0
    var lastUpdate = 0L
    val context = currentCoroutineContext()
    while (pending.isNotEmpty()) {
        context.ensureActive()
        val parent = pending.removeFirst()
        val children = try {
            visibleEntries(parent, listDirectory(parent))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (parent == path) throw e
            inaccessible++
            continue
        }
        for (node in children) {
            context.ensureActive()
            if (node.isDirectory) pending.add(parent + node.name)
            if (!filter.matches(node) || (node.isDirectory && exclude == FileSearchExcludeMode.ExcludeDirectories) ||
                (!node.isDirectory && exclude == FileSearchExcludeMode.ExcludeFiles)) continue
            val score = FileRules.computeSearchMatchScore(node.name, node.isDirectory, needle, parent.size)
            if (score >= 0) matches.add(FileSearchHit(
                node.copy(id = (parent + node.name).joinToString("/")), parent, FileRules.toDisplayPath(parent), score
            ))
        }
        if (matches.size != published && (published == 0 || System.nanoTime() - lastUpdate >= 250_000_000L)) {
            matches.sortWith(FileRules.SEARCH_HIT_COMPARATOR)
            emit(matches.toList())
            published = matches.size
            lastUpdate = System.nanoTime()
        }
    }
    if (inaccessible > 0 && matches.isEmpty()) error("未找到匹配项，$inaccessible 个目录无法读取")
    if (matches.size != published) emit(matches.sortedWith(FileRules.SEARCH_HIT_COMPARATOR))
}.flowOn(Dispatchers.IO)

fun SharedPreferences.editorSettings() = EditorPreferences(
    fontSizeSp = getFloat("fontSizeSp", 12f),
    lineHeightMultiplier = getFloat("lineHeightMultiplier", 1.35f),
    tabSize = getInt("tabSize", 2),
    softTab = getBoolean("softTab", true),
    showLineNumbers = getBoolean("showLineNumbers", true),
    wordWrap = getBoolean("wordWrap", true),
    autoIndent = getBoolean("autoIndent", true),
    autoCloseBrackets = getBoolean("autoCloseBrackets", true),
    autoCloseTags = getBoolean("autoCloseTags", true),
    wordCompletion = getBoolean("wordCompletion", true),
    codeFolding = getBoolean("codeFolding", true),
    rainbowBrackets = getBoolean("rainbowBrackets", true),
    autosaveDelayMs = getLong("autosaveDelayMs", 0L),
)

fun SharedPreferences.saveEditor(value: EditorPreferences) {
    edit()
        .putFloat("fontSizeSp", value.fontSizeSp)
        .putFloat("lineHeightMultiplier", value.lineHeightMultiplier)
        .putInt("tabSize", value.tabSize)
        .putBoolean("softTab", value.softTab)
        .putBoolean("showLineNumbers", value.showLineNumbers)
        .putBoolean("wordWrap", value.wordWrap)
        .putBoolean("autoIndent", value.autoIndent)
        .putBoolean("autoCloseBrackets", value.autoCloseBrackets)
        .putBoolean("autoCloseTags", value.autoCloseTags)
        .putBoolean("wordCompletion", value.wordCompletion)
        .putBoolean("codeFolding", value.codeFolding)
        .putBoolean("rainbowBrackets", value.rainbowBrackets)
        .putLong("autosaveDelayMs", value.autosaveDelayMs)
        .apply()
}

fun Storage.searchContent(notes: List<NoteItem>, query: String, skippedContent: (Int) -> Unit) = flow {
    val result = mutableSetOf<String>()
    var skipped = 0
    var published = 0
    var lastUpdate = 0L
    for (note in notes) {
        currentCoroutineContext().ensureActive()
        if (note.name.contains(query, true)) continue
        try {
            if (read(notePath(note.id)).contains(query, true)) result.add(note.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            skipped++
        }
        if (result.size != published && (published == 0 || System.nanoTime() - lastUpdate >= 250_000_000L)) {
            emit(result.toSet())
            published = result.size
            lastUpdate = System.nanoTime()
        }
    }
    if (result.size != published) emit(result.toSet())
    if (skipped > 0) withContext(Dispatchers.Main) {
        skippedContent(skipped)
    }
}.flowOn(Dispatchers.IO)
