package com.termux.x.ui.editor

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import java.io.ByteArrayInputStream

private const val origin = "https://preview.termuxfs.invalid/"

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun DiagramPreview(source: String, math: Boolean) {
    val page = remember(source, math) { buildPreviewDocument(source, math) }
    var height by remember(page) { mutableIntStateOf(if (math) 84 else 240) }
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(height.dp),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.rgb(26, 27, 38))
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
                        previewAsset(context, request.url.toString())
                }
                webChromeClient = object : android.webkit.WebChromeClient() {
                    override fun onReceivedTitle(view: WebView, title: String?) {
                        title?.removePrefix("height=")?.toIntOrNull()?.let { height = it.coerceIn(56, 600) }
                    }
                }
            }
        },
        onReset = null,
        onRelease = { it.destroy() },
        update = { view ->
            if (view.tag != page) {
                view.tag = page
                view.loadDataWithBaseURL(origin, page, "text/html", "UTF-8", null)
            }
        },
    )
}

private fun previewAsset(context: Context, url: String): WebResourceResponse {
    val path = url.removePrefix(origin)
    val assets = context.assets
    if (url.startsWith(origin)) {
        when (path) {
            "mermaid.tiny.min.js", "katex.min.js" -> return WebResourceResponse("text/javascript", "UTF-8", assets.open("preview/$path"))
            "katex.min.css" -> return WebResourceResponse("text/css", "UTF-8", assets.open("preview/$path"))
            "maple.ttf" -> {
                EditorFont.load(context)
                return WebResourceResponse("font/ttf", null, EditorFont.cachedFile(context).inputStream())
            }
        }
        if (path.matches(Regex("""fonts/KaTeX_[a-zA-Z-]+\.woff2"""))) {
            return WebResourceResponse("font/woff2", null, assets.open("preview/katex/$path"))
        }
    }
    return WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))
}

private fun buildPreviewDocument(source: String, math: Boolean): String {
    val sourceJson = JSONObject.quote(source).replace("<", "\\u003c")
    val commonStyle = """
        :root{color-scheme:dark;background:#1a1b26;color:#c0caf5;font-family:Maple,monospace}
        *{box-sizing:border-box}html,body{margin:0;background:#1a1b26;color:#c0caf5}
        body{padding:16px;font-family:Maple,monospace;font-size:14px;overflow:auto}
        #content{width:max-content;min-width:100%;display:flex;justify-content:center;align-items:flex-start}
        #error{color:#f7768e;white-space:pre-wrap;overflow-wrap:anywhere}
        svg{max-width:100%;height:auto}
        @font-face{font-family:Maple;src:url(maple.ttf) format('truetype');font-weight:600;font-style:normal}
    """.trimIndent()
    val runtime = if (math) {
        """
            <link rel="stylesheet" href="katex.min.css">
            <script src="katex.min.js"></script>
            <script>
            const input=$sourceJson;
            try{katex.render(input,document.getElementById('content'),{displayMode:true,throwOnError:true,trust:false});}
            catch(e){document.getElementById('error').textContent=e.message||'公式无法渲染';}
            </script>
        """.trimIndent()
    } else {
        """
            <script src="mermaid.tiny.min.js"></script>
            <script>
            const input=$sourceJson;
            mermaid.initialize({startOnLoad:false,securityLevel:'strict',suppressErrorRendering:true,theme:'dark',themeVariables:{background:'#1a1b26',primaryColor:'#24283b',primaryTextColor:'#c0caf5',primaryBorderColor:'#414868',lineColor:'#7aa2f7',secondaryColor:'#292e42',tertiaryColor:'#24283b',fontFamily:'Maple,monospace',mainBkg:'#24283b',nodeBorder:'#7aa2f7',clusterBkg:'#24283b',clusterBorder:'#414868',titleColor:'#c0caf5',edgeLabelBackground:'#1a1b26'}});
            mermaid.render('diagram',input).then(({svg})=>{document.getElementById('content').innerHTML=svg}).catch(e=>{document.getElementById('error').textContent=e.message||'图表无法渲染'});
            </script>
        """.trimIndent()
    }
    return """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; font-src 'self'; img-src data:; connect-src 'none'; object-src 'none'">
        <style>$commonStyle</style></head><body><main id="content"></main><pre id="error"></pre>$runtime
        <script>new ResizeObserver(()=>{document.title='height='+Math.ceil(document.body.getBoundingClientRect().height)}).observe(document.body)</script>
        </body></html>
    """.trimIndent()
}
