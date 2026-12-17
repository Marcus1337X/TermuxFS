package com.termux.x

import com.termux.x.ui.components.isTransportStream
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

    @Test fun typeScriptIsNotTransportStreamVideo() {
        assertFalse(isTransportStream("export const a = 3".byteInputStream()))
        assertFalse(isTransportStream("Git".repeat(200).byteInputStream()))
        val stream = ByteArray(564) { if (it % 188 == 0) 0x47 else 0 }
        assertTrue(isTransportStream(stream.inputStream()))
    }
}
