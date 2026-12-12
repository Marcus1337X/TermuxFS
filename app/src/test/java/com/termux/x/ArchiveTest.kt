package com.termux.x

import com.termux.x.ui.model.*
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.*

class ArchiveTest {
    private val text = "测试记录".toByteArray()

    private fun zip(path: String) = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use {
            it.putNextEntry(ZipEntry(path))
            it.write(text)
        }
    }.toByteArray()

    private fun gzip(bytes: ByteArray) = ByteArrayOutputStream().apply {
        GZIPOutputStream(this).use { it.write(bytes) }
    }.toByteArray()

    private fun checkFile(name: String, bytes: ByteArray, path: String) {
        val output = ByteArrayOutputStream()
        unpack(name, bytes.inputStream(), {}, {
            assertEquals(path, it.joinToString("/"))
            output
        })
        assertArrayEquals(text, output.toByteArray())
    }

    @Test fun supportedArchives() {
        val path = "src/笔记.txt"
        val tar = ByteArrayOutputStream().apply {
            TarArchiveOutputStream(this, "UTF-8").use {
                it.putArchiveEntry(TarArchiveEntry(path).apply { size = text.size.toLong() })
                it.write(text)
                it.closeArchiveEntry()
            }
        }.toByteArray()
        for (ext in listOf("ZIP", "apk", "jar")) checkFile("test.$ext", zip(path), path)
        checkFile("test.tar", tar, path)
        checkFile("test.tar.gz", gzip(tar), path)
        checkFile("test.tgz", gzip(tar), path)
        checkFile("note.txt.gz", gzip(text), "note.txt")
    }

    @Test fun unsafePathsAreRejectedBeforeWriting() {
        for (name in listOf("../escape", "/absolute", "src/../../bad")) {
            assertThrows(IllegalArgumentException::class.java) {
                unpack("test.zip", zip(name).inputStream(), { fail() }, { error("不应写入文件") })
            }
        }
    }

    @Test fun selectionControlsArchiveAction() {
        val item = FileNode("1", "demo.TAR.GZ", FileEntryType.File)
        val folder = item.copy(type = FileEntryType.Folder)
        assertTrue(FileRules.shouldExtract(listOf(item)))
        assertFalse(FileRules.shouldExtract(listOf(folder)))
        assertFalse(FileRules.shouldExtract(listOf(item, folder)))
        assertEquals("demo", FileRules.defaultArchiveName(listOf(item)))
    }
}
