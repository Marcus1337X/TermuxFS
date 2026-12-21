package com.termux.x

import com.termux.x.ui.model.EntryNames
import com.termux.x.ui.model.FileNode
import java.util.UUID

private const val NOTE_FOLDER_PREFIX = ".termuxfs-notes-"

internal fun noteId(path: List<String>) = path.drop(notesRoot.size).joinToString("/")

internal fun notePath(id: String) = notesRoot + id.split('/')

internal class NoteFiles(
    private val root: List<FileNode>,
    private val folders: Map<String, List<FileNode>>,
) {
    val files = buildList<FileNode> {
        addAll(root.filterNot { it.isDirectory })
        for ((folder, children) in folders) {
            for (child in children) if (!child.isDirectory) add(child.copy(id = "$folder/${child.name}"))
        }
    }

    inner class Destinations(group: String, groupOf: (String) -> String, private val createFolder: (String) -> Unit) {
        private val names = EntryNames(files.filter { groupOf(it.id) == group }.map { it.name })
        private val locations = linkedMapOf(notesRoot to root.mapTo(hashSetOf()) { it.name })

        init {
            for ((folder, children) in folders) {
                locations[notesRoot + folder] = children.mapTo(hashSetOf()) { it.name }
            }
        }

        fun reserve(requested: String, current: FileNode? = null): List<String> {
            val name = names.reserve(requested, false)
            if (current != null && name == current.name) return notePath(current.id)
            val original = current?.let { notePath(it.id).dropLast(1) }
            val parent = original?.takeIf { name !in locations.getValue(it) }
                ?: locations.entries.firstOrNull { name !in it.value }?.key
                ?: newFolder()
            locations.getValue(parent).add(name)
            return parent + name
        }

        private fun newFolder(): List<String> {
            val folder = NOTE_FOLDER_PREFIX + UUID.randomUUID()
            createFolder(folder)
            locations.getValue(notesRoot).add(folder)
            return (notesRoot + folder).also { locations[it] = hashSetOf() }
        }
    }
}

internal fun Storage.noteFiles(): NoteFiles {
    val root = list(notesRoot)
    val folders = root.filter { it.isDirectory && it.name.startsWith(NOTE_FOLDER_PREFIX) }
        .associate { it.name to list(notesRoot + it.name) }
    return NoteFiles(root, folders)
}
