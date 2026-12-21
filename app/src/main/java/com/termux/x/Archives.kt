package com.termux.x

import com.termux.x.ui.model.EntryNames
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileRules
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

fun Storage.archive(
    parent: List<String>,
    nodes: List<FileNode>,
    destination: List<String>,
    outputName: String,
    extract: Boolean,
) {
    require(!FileRules.isProjectStorageRoot(destination)) { "请进入具体项目目录后再操作" }
    val output = destination + namesAt(destination).reserve(outputName, extract)
    val created = mutableListOf<List<String>>()
    fun add(path: List<String>, directory: Boolean) {
        create(path, directory)
        created.add(path)
    }
    try {
        if (extract) {
            val archive = nodes.single().name
            add(output, true)
            binaryInput(parent + archive).use { input ->
                unpack(archive, input,
                    shared = FileRules.sectionOf(destination) == FileToolSection.SystemStorage,
                    makeFolder = { add(output + it, true) },
                    openFile = {
                        val path = output + it
                        add(path, false)
                        binaryOutput(path)
                    },
                )
            }
        } else {
            for (node in nodes) {
                val source = parent + node.name
                require(output.take(source.size) != source) { "不能保存到待压缩对象内部" }
            }
            add(output, false)
            ZipOutputStream(binaryOutput(output).buffered()).use { zip ->
                fun append(folder: List<String>, node: FileNode) {
                    val path = folder + node.name
                    val name = path.drop(parent.size).joinToString("/")
                    require('\\' !in name) { "文件名包含反斜杠，无法安全压缩" }
                    zip.putNextEntry(ZipEntry(if (node.isDirectory) "$name/" else name))
                    if (!node.isDirectory) binaryInput(path).use { it.copyTo(zip) }
                    zip.closeEntry()
                    if (node.isDirectory) list(path).forEach { append(path, it) }
                }
                nodes.forEach { append(parent, it) }
            }
        }
    } catch (error: Exception) {
        for (path in created.asReversed()) {
            try {
                remove(path)
            } catch (cleanup: Exception) {
                error.addSuppressed(cleanup)
            }
        }
        throw error
    }
}

internal fun unpack(
    name: String,
    input: InputStream,
    makeFolder: (List<String>) -> Unit,
    openFile: (List<String>) -> OutputStream,
    shared: Boolean = false,
) {
    var entries = 0
    var remaining = 512L * 1024 * 1024
    val buffer = ByteArray(16384)
    class Directory(val name: String, var explicit: Boolean) {
        val names = EntryNames(shared = shared)
        val children = mutableMapOf<String, Directory>()
    }
    val root = Directory("", true)
    var directoryCount = 0
    fun entry(raw: String, folder: Boolean, data: InputStream) {
        check(++entries <= 50_000) { "压缩包条目超过 50000 项" }
        val normalized = raw.replace('\\', '/')
        val parts = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        require(!normalized.startsWith('/') && parts.none { it == ".." || '\u0000' in it }) { "压缩包包含非法路径" }
        require(parts.size <= 128 && (folder || parts.isNotEmpty())) { "压缩包路径无效或层级过深" }
        val path = mutableListOf<String>()
        var parent = root
        for (i in 0 until (if (folder) parts.size else parts.lastIndex)) {
            val part = parts[i]
            val explicit = folder && i == parts.lastIndex
            val current = parent.children[part]
            if (current == null || (explicit && current.explicit)) {
                check(++directoryCount <= 50_000) { "解压目录过多" }
                val child = Directory(parent.names.reserve(part, true), explicit)
                parent.children[part] = child
                path.add(child.name)
                makeFolder(path.toList())
                parent = child
            } else {
                if (explicit) current.explicit = true
                path.add(current.name)
                parent = current
            }
        }
        if (folder) return
        openFile(path + parent.names.reserve(parts.last(), false)).use { output ->
            while (true) {
                val count = data.read(buffer)
                if (count < 0) break
                remaining -= count
                check(remaining >= 0) { "解压体积超出 512 MiB 上限" }
                output.write(buffer, 0, count)
            }
        }
    }
    val lower = name.lowercase()
    val stream = input.buffered()
    when {
        lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
            val tar = if (lower.endsWith(".tar")) stream else GZIPInputStream(stream)
            TarArchiveInputStream(tar).use {
                while (true) {
                    val item = it.nextEntry ?: break
                    require(item.isCheckSumOK && !item.isLink && !item.isSymbolicLink &&
                        (item.isFile || item.isDirectory)) { "TAR 条目损坏或包含不支持的链接、特殊文件" }
                    entry(item.name, item.isDirectory, it)
                }
            }
        }
        lower.endsWith(".gz") -> GZIPInputStream(stream).use {
            entry(name.dropLast(3).ifEmpty { "extracted_file" }, false, it)
        }
        else -> {
            require(FileRules.canExtract(name)) { "不支持此压缩格式" }
            ZipInputStream(stream).use {
                while (true) {
                    val item = it.nextEntry ?: break
                    entry(item.name, item.isDirectory, it)
                    it.closeEntry()
                }
            }
        }
    }
    require(entries > 0) { "压缩包为空或格式无效" }
}
