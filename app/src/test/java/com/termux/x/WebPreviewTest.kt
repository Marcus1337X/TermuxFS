package com.termux.x

import com.termux.x.ui.editor.EditorPreviewKind
import com.termux.x.ui.editor.previewStream
import org.junit.Assert.*
import org.junit.Test

class WebPreviewTest {
    @Test fun largeDocumentStreamsExactlyOncePerRequest() {
        val head = "<!doctype html><html><HEAD lang='zh'>"
        val body = "标题🌙</HEAD><body>" + "A".repeat(3_314_837) + "结尾</body></html>"
        val raw = head + body
        repeat(2) {
            previewStream(EditorPreviewKind.Html, raw).bufferedReader().use {
                val page = it.readText()
                assertTrue(page.startsWith(head + "<script>"))
                assertEquals(body, page.substringAfter("</script>"))
            }
        }
    }

    @Test fun fragmentsAndScriptsKeepTheirWrappers() {
        val fragment = "<p>你好</p>"
        val page = previewStream(EditorPreviewKind.Html, fragment).bufferedReader().use { it.readText() }
        assertTrue(page.endsWith("<body>$fragment</body></html>"))
        val js = "console.log('done')"
        val script = previewStream(EditorPreviewKind.JavaScript, js).bufferedReader().use { it.readText() }
        assertTrue(script.contains(js))
        assertTrue(script.contains("TermuxXConsole"))
    }
}
