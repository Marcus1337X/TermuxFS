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

    @Test fun repeatedPathsAreExtractedWithoutOverwritingEarlierEntries() {
        val data = ByteArrayOutputStream()
        ZipOutputStream(data).use { zip ->
            for (name in listOf("X.txt", "./X.txt", "X.txt/a", "X.txt/b", "X.txt/", "./X.txt/", "X.txt/c")) {
                zip.putNextEntry(ZipEntry(name))
                zip.closeEntry()
            }
        }
        val folders = mutableListOf<String>()
        val files = mutableListOf<String>()
        unpack("demo.zip", data.toByteArray().inputStream(),
            { folders.add(it.joinToString("/")) },
            { files.add(it.joinToString("/")); ByteArrayOutputStream() })
        assertEquals(listOf("X.txt（1）", "X.txt（2）"), folders)
        assertEquals(listOf("X.txt", "X（1）.txt", "X.txt（1）/a", "X.txt（1）/b", "X.txt（2）/c"), files)
    }

    @Test fun unsafePathsAreRejectedBeforeWriting() {
        for (name in listOf("../escape", "/absolute", "src/../../bad")) {
            assertThrows(IllegalArgumentException::class.java) {
                unpack("test.zip", zip(name).inputStream(), { fail() }, { error("不应写入文件") })
            }
        }
    }

    @Test fun tapOpensExtractionWhileSelectionKeepsCompression() {
        for (name in listOf("demo.ZIP", "demo.jar", "demo.tar", "demo.TAR.GZ", "demo.tgz", "demo.gz")) {
            assertTrue(FileRules.opensExtractionDialog(name))
        }
        for (name in listOf("demo.APK", "demo.rar", "demo.7z", "demo.zip.txt")) {
            assertFalse(FileRules.opensExtractionDialog(name))
        }
        val item = FileNode("1", "demo.TAR.GZ", FileEntryType.File)
        assertTrue(FileRules.computeActionAvailability(listOf(item), emptyList()).archive)
        assertEquals("demo", FileRules.defaultArchiveName(listOf(item)))
    }
}
