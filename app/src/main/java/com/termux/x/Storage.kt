package com.termux.x

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.system.Os
import android.system.OsConstants
import android.system.StructStat
import com.termux.x.ui.editor.CodeLanguageDetector
import com.termux.x.ui.model.EntryNames
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileRules
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.CharacterCodingException
import java.nio.file.Files
import java.util.Properties

class Storage(context: Context, private val home: Uri?) {
    companion object {
        internal const val TEXT_LIMIT = 4 * 1024 * 1024
        private const val ROOT = "/data/data/com.termux/files/home"

        fun isHome(uri: Uri): Boolean =
            uri.authority == "com.termux.documents" && DocumentsContract.isTreeUri(uri) &&
                DocumentsContract.getTreeDocumentId(uri) in setOf(ROOT, "/data/user/0/com.termux/files/home")
    }

    private val resolver = context.contentResolver
    private val tree get() = checkNotNull(home?.takeIf { isHome(it) }) { "请先授权 Termux 主目录" }
    private val List<String>.shared get() = firstOrNull() == "\u0000"
    private val resolvedHome by lazy {
        resolver.openFileDescriptor(uri(emptyList()), "r")?.use { Os.readlink("/proc/self/fd/${it.fd}") }
            ?: throw IOException("无法访问 Termux 主目录")
    }

    private fun validate(name: String) {
        require(name.isNotEmpty() && name != "." && name != ".." && '/' !in name && '\u0000' !in name) {
            "无效的文件名"
        }
    }

    private fun local(path: List<String>): File {
        check(Environment.isExternalStorageManager()) { "请授权所有文件访问权限" }
        return path.drop(1).fold(Environment.getExternalStorageDirectory()) { parent, name ->
            validate(name)
            File(parent, name).also {
                check(!Files.isSymbolicLink(it.toPath())) { "无法操作符号链接 $name" }
            }
        }
    }

    private fun id(path: List<String>): String {
        path.forEach(::validate)
        val root = DocumentsContract.getTreeDocumentId(tree)
        return if (path.isEmpty()) root else root + "/" + path.joinToString("/")
    }

    private fun uri(path: List<String>) = DocumentsContract.buildDocumentUriUsingTree(tree, id(path))

    private inline fun <T> access(path: List<String>, write: Boolean = false, block: (ParcelFileDescriptor) -> T): T {
        val descriptor = if (path.shared) {
            val file = local(path)
            check(file.isFile) { "不是普通文件" }
            ParcelFileDescriptor.open(file, if (write) ParcelFileDescriptor.MODE_READ_WRITE else ParcelFileDescriptor.MODE_READ_ONLY)
        } else {
            resolver.openFileDescriptor(uri(path), if (write) "rw" else "r")
                ?: throw IOException("无法打开 ${path.lastOrNull()}")
        }
        return descriptor.use {
            if (!path.shared) {
                val actual = Os.readlink("/proc/self/fd/${it.fd}")
                check(actual == resolvedHome + "/" + path.joinToString("/")) { "无法操作符号链接 ${path.lastOrNull()}" }
            }
            block(it)
        }
    }

    internal fun mediaDescriptor(path: List<String>) = access(path) {
        check(OsConstants.S_ISREG(Os.fstat(it.fileDescriptor).st_mode)) { "无法读取特殊文件" }
        it.dup()
    }

    internal fun binaryInput(path: List<String>) =
        ParcelFileDescriptor.AutoCloseInputStream(mediaDescriptor(path))

    internal fun binaryOutput(path: List<String>) = access(path, write = true) {
        check(OsConstants.S_ISREG(Os.fstat(it.fileDescriptor).st_mode)) { "无法写入特殊文件" }
        ParcelFileDescriptor.AutoCloseOutputStream(it.dup())
    }

    private fun checkDirectory(path: List<String>) {
        if (path.shared) {
            check(local(path).isDirectory) { "目录不存在" }
        } else if (path.isNotEmpty()) {
            access(path) {}
        }
    }

    fun terminalDirectory(project: String): String {
        val path = projectsRoot + project
        check(entry(path).isDirectory) { "项目目录不存在" }
        checkDirectory(path)
        val configs = listOf(listOf(".termux"), listOf(".config", "termux"))
        for (folder in configs) {
            val file = folder + "termux.properties"
            val properties = Properties()
            try {
                access(file) { descriptor ->
                    ParcelFileDescriptor.AutoCloseInputStream(descriptor.dup()).bufferedReader().use {
                        properties.load(it)
                    }
                }
            } catch (_: FileNotFoundException) {
                continue
            }
            check(properties.getProperty("allow-external-apps")?.trim().toBoolean()) {
                "请在 ~/${file.joinToString("/")} 中设置 allow-external-apps=true"
            }
            return id(path)
        }
        error("请在 ~/.termux/termux.properties 中设置 allow-external-apps=true")
    }

    fun initialize() {
        val entries = list(emptyList())
        for (name in listOf("project-storage", "editor-storage")) {
            val entry = entries.find { it.name == name }
            if (entry == null) create(listOf(name), true)
            else check(entry.isDirectory) { "$name 已被同名文件占用" }
        }
    }

    fun list(path: List<String>): List<FileNode> {
        fun node(name: String, folder: Boolean, size: Long, modified: Long): FileNode {
            validate(name)
            val type = when {
                !folder -> FileEntryType.File
                path == listOf("project-storage") -> FileEntryType.ProjectFolder
                else -> FileEntryType.Folder
            }
            return FileNode(
                id = name, name = name, type = type, sizeBytes = if (folder) 0 else size,
                modifiedAtMs = modified, permissions = "未知", childrenUnlisted = folder
            )
        }
        if (path.shared) {
            val files = local(path).listFiles() ?: throw IOException("无法读取目录")
            return files.map { node(it.name, it.isDirectory, it.length(), it.lastModified()) }
        }
        checkDirectory(path)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id(path))
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
        val cursor = resolver.query(children, columns, null, null, null) ?: throw IOException("无法读取 Termux 目录")
        return cursor.use {
            buildList {
                while (cursor.moveToNext()) {
                    add(node(cursor.getString(0), cursor.getString(1) == Document.MIME_TYPE_DIR,
                        cursor.getLong(2), cursor.getLong(3)))
                }
            }
        }
    }

    private fun bytes(descriptor: ParcelFileDescriptor): ByteArray {
        val stat = Os.fstat(descriptor.fileDescriptor)
        check(OsConstants.S_ISREG(stat.st_mode)) { "不是普通文件" }
        check(stat.st_size in 0L..TEXT_LIMIT.toLong()) { "仅支持编辑 4 MiB 以内的文件" }
        val buffer = ByteArray(stat.st_size.toInt())
        val input = FileInputStream(descriptor.fileDescriptor)
        var offset = 0
        while (offset < buffer.size) {
            val size = input.read(buffer, offset, buffer.size - offset)
            if (size < 0) throw IOException("读取时文件发生变化")
            offset += size
        }
        check(input.read() == -1) { "读取时文件发生变化" }
        return buffer
    }

    fun read(path: List<String>): String = readText(path, "暂不支持预览")

    private fun readText(path: List<String>, unsupported: String): String = access(path) {
        check(!path.last().endsWith(".pdf", ignoreCase = true)) { unsupported }
        val data = bytes(it)
        check(0.toByte() !in data) { unsupported }
        try {
            data.decodeToString(throwOnInvalidSequence = true)
        } catch (e: CharacterCodingException) {
            throw IOException(unsupported, e)
        }
    }

    fun write(path: List<String>, text: String) {
        val data = text.toByteArray()
        check(data.size <= TEXT_LIMIT) { "仅支持编辑 4 MiB 以内的文件" }
        access(path, write = true) {
            val previous = bytes(it)
            val output = FileOutputStream(it.fileDescriptor)
            fun replace(content: ByteArray) {
                output.channel.position(0)
                output.write(content)
                output.channel.truncate(content.size.toLong())
                output.fd.sync()
            }
            try {
                replace(data)
            } catch (failure: IOException) {
                try {
                    replace(previous)
                } catch (rollback: IOException) {
                    failure.addSuppressed(rollback)
                }
                throw failure
            }
        }
    }

    fun create(path: List<String>, folder: Boolean) {
        val name = path.last()
        validate(name)
        if (path.shared) {
            val target = local(path).toPath()
            if (folder) Files.createDirectory(target) else Files.createFile(target)
            return
        }
        val parent = path.dropLast(1)
        checkDirectory(parent)
        val mime = if (folder) Document.MIME_TYPE_DIR else "application/octet-stream"
        val result = DocumentsContract.createDocument(resolver, uri(parent), mime, name)
            ?: throw IOException("无法创建 $name")
        if (DocumentsContract.getDocumentId(result) != id(path)) {
            check(DocumentsContract.deleteDocument(resolver, result)) { "创建冲突，无法撤销" }
            error("$name 已存在")
        }
    }

    private fun entry(path: List<String>): FileNode {
        validate(path.last())
        return list(path.dropLast(1)).firstOrNull { it.name == path.last() }
            ?: throw IOException("${path.last()} 不存在")
    }

    internal fun remove(path: List<String>) {
        if (path.shared) Files.delete(local(path).toPath())
        else check(DocumentsContract.deleteDocument(resolver, uri(path))) { "删除 ${path.last()} 失败" }
    }

    private fun deleteTree(path: List<String>, folder: Boolean) {
        if (folder) list(path).forEach { deleteTree(path + it.name, it.isDirectory) }
        remove(path)
    }

    fun delete(path: List<String>) = deleteTree(path, entry(path).isDirectory)

    internal fun namesAt(parent: List<String>) = EntryNames(list(parent).map { it.name }, parent.shared)

    fun createNew(parent: List<String>, name: String, folder: Boolean): String {
        val actual = namesAt(parent).reserve(name, folder)
        create(parent + actual, folder)
        return actual
    }

    fun rename(path: List<String>, name: String): String {
        validate(name)
        if (path.last() == name) return name
        val parent = path.dropLast(1)
        val siblings = list(parent)
        val node = siblings.firstOrNull { it.name == path.last() } ?: throw IOException("${path.last()} 不存在")
        val actual = EntryNames(siblings.map { it.name }, parent.shared).reserve(name, node.isDirectory)
        copyOrMove(path, parent + actual, true, node.isDirectory)
        return actual
    }

    internal fun transfer(path: List<String>, dest: List<String>, move: Boolean, names: EntryNames) {
        val node = entry(path)
        val target = dest + names.reserve(node.name, node.isDirectory)
        copyOrMove(path, target, move, node.isDirectory)
    }

    internal fun moveNote(id: String, target: List<String>) {
        copyOrMove(notePath(id), target, true, false)
    }

    internal data class Addition(val ids: List<String>, val warning: String?)

    internal fun add(
        sources: Set<List<String>>,
        destination: List<String>,
        move: Boolean,
        noteDestination: NoteFiles.Destinations? = null,
    ): Addition {
        require(sources.isNotEmpty()) { "请选择文件或目录" }
        FileRules.additionError(sources, destination, move)?.let { error(it) }
        val names = if (noteDestination == null) namesAt(destination) else null
        val nodes = sources.groupBy { it.dropLast(1) }.flatMap { (parent, paths) ->
            val available = visibleEntries(parent, list(parent)).associateBy { it.name }
            paths.map { path ->
                val node = available[path.last()] ?: error("${path.last()} 不存在")
                check(destination != projectsRoot || node.isDirectory) { "项目仅可添加目录" }
                val target = if (destination == notesRoot) {
                    check(!node.isDirectory && CodeLanguageDetector.isTextFile(node.name)) { "仅可添加文本文件" }
                    readText(path, "仅可添加文本文件")
                    checkNotNull(noteDestination).reserve(node.name)
                } else destination + checkNotNull(names).reserve(node.name, node.isDirectory)
                CopySource(path, target, node.isDirectory)
            }
        }
        val warning = try {
            copyBatch(nodes, move)
            null
        } catch (e: OriginalRemovalException) {
            e.message
        }
        return Addition(nodes.map { it.target.drop(destination.size).joinToString("/") }, warning)
    }

    private class OriginalRemovalException(path: List<String>, cause: Exception) :
        IOException("已复制，未能删除原件：${path.last()}", cause)

    private data class CopySource(val path: List<String>, val target: List<String>, val folder: Boolean)

    private fun copyOrMove(path: List<String>, target: List<String>, move: Boolean, folder: Boolean) {
        val nested = target.size >= path.size && path.indices.all { path[it].equals(target[it], ignoreCase = path.shared) }
        require(!nested) { "不能复制或移动到自身或子目录" }
        if (move && path.shared && target.shared) {
            Files.move(local(path).toPath(), local(target).toPath())
            return
        }
        copyBatch(listOf(CopySource(path, target, folder)), move)
    }

    private fun copyBatch(sources: List<CopySource>, move: Boolean) {
        val originals = mutableListOf<Pair<List<String>, StructStat?>>()
        val created = mutableListOf<List<String>>()
        fun copy(from: List<String>, to: List<String>, folder: Boolean) {
            create(to, folder)
            created.add(to)
            if (folder) {
                val names = EntryNames(shared = to.shared)
                list(from).forEach { child ->
                    copy(from + child.name, to + names.reserve(child.name, child.isDirectory), child.isDirectory)
                }
                if (move) originals.add(from to null)
            } else {
                access(from) { input ->
                    val stat = Os.fstat(input.fileDescriptor)
                    check(OsConstants.S_ISREG(stat.st_mode)) { "无法复制特殊文件" }
                    access(to, write = true) { output ->
                        val bytes = FileInputStream(input.fileDescriptor).copyTo(FileOutputStream(output.fileDescriptor))
                        check(bytes == stat.st_size) { "复制时文件发生变化" }
                        output.fileDescriptor.sync()
                    }
                    if (move) originals.add(from to stat)
                }
            }
        }
        try {
            sources.forEach { copy(it.path, it.target, it.folder) }
        } catch (failure: Exception) {
            for (item in created.asReversed()) {
                try {
                    remove(item)
                } catch (cleanup: Exception) {
                    failure.addSuppressed(cleanup)
                }
            }
            throw failure
        }
        for ((path, original) in originals) {
            try {
                if (original == null) {
                    check(list(path).isEmpty()) { "目录内容已改变" }
                } else {
                    val current = access(path) { Os.fstat(it.fileDescriptor) }
                    check(current.st_dev == original.st_dev && current.st_ino == original.st_ino &&
                        current.st_size == original.st_size && current.st_mtime == original.st_mtime) { "文件已改变" }
                }
                remove(path)
            } catch (e: Exception) {
                throw OriginalRemovalException(path, e)
            }
        }
    }
}
