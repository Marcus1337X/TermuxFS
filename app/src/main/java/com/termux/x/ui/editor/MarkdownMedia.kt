package com.termux.x.ui.editor

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.Storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

private const val MaxMarkdownImageBytes = 8 * 1024 * 1024
private const val MaxMarkdownImageDimension = 2048

@Composable
internal fun MarkdownImage(
    source: String,
    storage: Storage,
    baseDirectory: List<String>,
    alt: String,
    modifier: Modifier = Modifier,
) {
    val address = remember(source) { Uri.parse(source) }
    val remote = address.scheme.equals("https", ignoreCase = true)
    val remoteHost = if (remote) address.host else null
    var requested by remember(source) { mutableStateOf(!remote) }
    var retry by remember(source) { mutableIntStateOf(0) }
    val imageState = produceState<MarkdownImageState>(MarkdownImageState.Idle, source, storage, baseDirectory, requested, retry) {
        if (!requested) {
            value = MarkdownImageState.Idle
            return@produceState
        }
        value = MarkdownImageState.Loading
        value = withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(source)
                val bytes = when (uri.scheme?.lowercase()) {
                    "https" -> readRemoteMarkdownImage(uri)
                    null, "" -> {
                        val localPath = normalizeMarkdownLocalPath(baseDirectory, uri.encodedPath ?: source)
                            ?: throw IllegalArgumentException("图片路径无效")
                        storage.binaryInput(localPath).use { input -> input.readLimited(MaxMarkdownImageBytes) }
                    }
                    else -> throw IllegalArgumentException("不支持的图片地址")
                }
                MarkdownImageState.Loaded(decodeMarkdownImage(bytes))
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                MarkdownImageState.Failed
            }
        }
    }
    when (val state = imageState.value) {
        is MarkdownImageState.Loaded -> Image(
            bitmap = state.bitmap.asImageBitmap(),
            contentDescription = alt.ifBlank { null },
            modifier = modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Fit,
        )
        else -> Box(
            modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(8.dp))
                .background(EditorColors.SurfaceContainer).padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (state == MarkdownImageState.Loading) {
                Text("正在加载图片", color = EditorColors.TextMuted, fontSize = 12.sp)
            } else {
                val label = if (state == MarkdownImageState.Idle) "加载图片" else "重新加载图片"
                Text(
                    label + remoteHost?.let { " · $it" }.orEmpty(),
                    Modifier.fillMaxWidth().clickable(role = Role.Button) {
                        if (requested) retry++ else requested = true
                    }.padding(10.dp),
                    color = EditorColors.AccentBlue, fontSize = 13.sp, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private sealed interface MarkdownImageState {
    data object Idle : MarkdownImageState
    data object Loading : MarkdownImageState
    data class Loaded(val bitmap: android.graphics.Bitmap) : MarkdownImageState
    data object Failed : MarkdownImageState
}

internal fun openMarkdownLink(
    context: Context,
    href: String,
    baseDirectory: List<String>,
    onOpenLocalPath: (List<String>, String?) -> Unit,
): Boolean {
    val uri = runCatching { Uri.parse(href.trim()) }.getOrNull() ?: return false
    return when (uri.scheme?.lowercase()) {
        "https", "http" -> {
            if (uri.host.isNullOrBlank() || uri.userInfo != null) return false
            openExternalUri(context, Intent.ACTION_VIEW, uri)
        }
        "mailto" -> {
            if ('\n' in href || '\r' in href || uri.schemeSpecificPart.isNullOrBlank()) return false
            openExternalUri(context, Intent.ACTION_SENDTO, uri)
        }
        null, "" -> {
            val path = normalizeMarkdownLocalPath(baseDirectory, uri.encodedPath ?: href.substringBefore('#').substringBefore('?'))
                ?: return false
            onOpenLocalPath(path, uri.fragment)
            true
        }
        else -> false
    }
}

private fun openExternalUri(context: Context, action: String, uri: Uri): Boolean = try {
    context.startActivity(Intent(action, uri))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

private fun normalizeMarkdownLocalPath(baseDirectory: List<String>, encodedPath: String): List<String>? {
    val root = when (baseDirectory.firstOrNull()) {
        "\u0000" -> listOf("\u0000")
        "project-storage" -> listOf("project-storage")
        "editor-storage" -> listOf("editor-storage")
        else -> emptyList()
    }
    val decoded = Uri.decode(encodedPath).replace('\\', '/')
    if (decoded.startsWith('/') || '\u0000' in decoded) return null
    val segments = baseDirectory.toMutableList()
    for (segment in decoded.split('/')) {
        when (segment) {
            "", "." -> Unit
            ".." -> if (segments.size > root.size) segments.removeAt(segments.lastIndex) else return null
            else -> segments += segment
        }
    }
    return segments.takeIf { it.size > root.size }
}

private fun readRemoteMarkdownImage(uri: Uri): ByteArray {
    val url = URL(uri.toString())
    require(url.protocol == "https" && url.userInfo == null)
    val connection = url.openConnection() as HttpURLConnection
    connection.connectTimeout = 5000
    connection.readTimeout = 7000
    connection.instanceFollowRedirects = false
    connection.setRequestProperty("Accept", "image/*")
    connection.setRequestProperty("User-Agent", "TermuxFS")
    try {
        check(connection.responseCode == HttpURLConnection.HTTP_OK) { "图片请求失败" }
        check(connection.contentType?.startsWith("image/", ignoreCase = true) == true) { "响应不是图片" }
        check(connection.contentLengthLong in -1L..MaxMarkdownImageBytes.toLong()) { "图片过大" }
        return connection.inputStream.use { it.readLimited(MaxMarkdownImageBytes) }
    } finally {
        connection.disconnect()
    }
}

private fun java.io.InputStream.readLimited(limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        check(output.size() + count <= limit) { "图片过大" }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

private fun decodeMarkdownImage(bytes: ByteArray): android.graphics.Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    check(bounds.outWidth > 0 && bounds.outHeight > 0) { "图片格式无效" }
    val sample = generateSequence(1) { it * 2 }
        .first { bounds.outWidth / it <= MaxMarkdownImageDimension && bounds.outHeight / it <= MaxMarkdownImageDimension }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)) { "图片格式无效" }
}
