package com.termux.x.ui.editor

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.SequenceInputStream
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

internal class WebPreviewSource(kind: EditorPreviewKind, raw: String) {
    private val page: () -> InputStream by lazy {
        if (kind == EditorPreviewKind.JavaScript) {
            val bytes = scriptPage(raw).toByteArray()
            return@lazy { bytes.inputStream() }
        }
        val bytes = raw.toByteArray()
        val head = raw.indexOf("<head", ignoreCase = true)
        val split = if (head >= 0) raw.indexOf('>', head) + 1 else 0
        val offset = raw.substring(0, split).toByteArray().size
        val open: () -> InputStream = {
            val parts = if (split > 0) {
                listOf(
                    ByteArrayInputStream(bytes, 0, offset),
                    consoleBridge.byteInputStream(),
                    ByteArrayInputStream(bytes, offset, bytes.size - offset),
                )
            } else {
                listOf(
                    """<!DOCTYPE html><html><head><meta charset="UTF-8" /><meta name="viewport" content="width=device-width, initial-scale=1.0" />$consoleBridge</head><body>""".byteInputStream(),
                    bytes.inputStream(),
                    "</body></html>".byteInputStream(),
                )
            }
            SequenceInputStream(Collections.enumeration(parts))
        }
        open
    }

    fun open(): InputStream = page()

    private fun scriptPage(raw: String): String {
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
        """.trimIndent()
    }
}
