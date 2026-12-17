package com.termux.x

import com.termux.x.ui.components.isTransportStream
import com.termux.x.ui.components.swipePage
import com.termux.x.ui.components.mediaEntry
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileTypeFilter
import org.junit.Assert.*
import org.junit.Test

class MediaTest {
    @Test fun filesUseTheSameTypesAsFiltering() {
        assertEquals(FileTypeFilter.Image, FileTypeFilter.mediaType("截图.WeBP"))
        assertEquals(FileTypeFilter.Image, FileTypeFilter.mediaType("logo.svg"))
        assertEquals(FileTypeFilter.Video, FileTypeFilter.mediaType("clip.MP4"))
        assertNull(FileTypeFilter.mediaType("clip.mp4.md"))
    }

    @Test fun horizontalSwipesIgnoreShortAndDiagonalMovements() {
        assertEquals(1, swipePage(-80f, 10f, 56f))
        assertEquals(-1, swipePage(80f, -10f, 56f))
        assertEquals(0, swipePage(-44f, 0f, 56f))
        assertEquals(0, swipePage(80f, 75f, 56f))
    }

    @Test fun mediaUsesTheRealParentAndSkipsDirectoriesAndDocuments() {
        val photo = FileNode("1", "lake.jpg", FileEntryType.File, 125L)
        val parent = listOf("project-storage", "demo", "img")
        assertEquals(parent + "lake.jpg", photo.mediaEntry(parent)?.path)
        assertNull(photo.copy(type = FileEntryType.Folder).mediaEntry(parent))
        assertNull(photo.copy(name = "readme.md").mediaEntry(parent))
    }

    @Test fun typeScriptIsNotTransportStreamVideo() {
        assertFalse(isTransportStream("export const a = 3".byteInputStream()))
        assertFalse(isTransportStream("Git".repeat(200).byteInputStream()))
        val stream = ByteArray(564) { if (it % 188 == 0) 0x47 else 0 }
        assertTrue(isTransportStream(stream.inputStream()))
    }
}
