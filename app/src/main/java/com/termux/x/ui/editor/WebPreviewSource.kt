package com.termux.x.ui.editor

import org.apache.commons.io.input.CharSequenceInputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.nio.CharBuffer
import java.util.Collections

private val consoleBridge = """
        <script>
        (function() {
          function fmt(args) {
            return Array.prototype.slice.call(args).map(function(a) {
              if (typeof a === 'object' && a !== null) {
                try { return JSON.stringify(a); } catch (e) { return String(a); }
              }
              return String(a);
            }).join(' ');
          }
          ['log', 'warn', 'error', 'info'].forEach(function(lvl) {
            var orig = console[lvl];
            console[lvl] = function() {
              try { TermuxXConsole.postLog(lvl, fmt(arguments)); } catch (e) {}
              if (orig) orig.apply(console, arguments);
            };
          });
          window.onerror = function(msg, src, line) {
            try { TermuxXConsole.postLog('error', msg + ' (L' + line + ')'); } catch (e) {}
          };
        })();
        </script>
    """.trimIndent()

internal fun previewStream(kind: EditorPreviewKind, raw: String): InputStream {
    if (kind == EditorPreviewKind.JavaScript) {
        val safeJs = raw.replace("</script>", "<\\/script>")
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                body { margin: 0; padding: 20px; background: #1A1B26; color: #A9B1D6; font-family: monospace; font-size: 13px; }
                .box { padding: 14px; border-radius: 12px; background: #282E3D; border: 1px solid #7AA2F7; color: #E6EDF7; }
              </style>
              $consoleBridge
            </head>
            <body>
              <div class="box">JavaScript 预览</div>
              <script>
                try {
                  $safeJs
                } catch (err) {
                  console.error(err && err.stack ? err.stack : String(err));
                }
              </script>
            </body>
            </html>
        """.trimIndent().byteInputStream()
    }

    fun source(start: Int, end: Int): InputStream = CharSequenceInputStream.builder()
        .setCharSequence(CharBuffer.wrap(raw, start, end))
        .setCharset(Charsets.UTF_8)
        .setBufferSize(32768)
        .get()

    val head = raw.indexOf("<head", ignoreCase = true)
    val split = if (head >= 0) raw.indexOf('>', head) + 1 else 0
    val parts = if (split > 0) {
        listOf(source(0, split), consoleBridge.byteInputStream(), source(split, raw.length))
    } else {
        listOf(
            """<!DOCTYPE html><html><head><meta charset="UTF-8" /><meta name="viewport" content="width=device-width, initial-scale=1.0" />$consoleBridge</head><body>""".byteInputStream(),
            source(0, raw.length),
            "</body></html>".byteInputStream(),
        )
    }
    return SequenceInputStream(Collections.enumeration(parts))
}
