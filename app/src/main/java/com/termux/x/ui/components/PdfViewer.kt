package com.termux.x.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.termux.x.Storage
import io.legere.pdfiumandroid.PdfDocument
import io.legere.pdfiumandroid.PdfiumCore
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

private class PdfPages(private val renderer: PdfDocument) {
    val count = renderer.getPageCount()
    private val lock = Mutex()
    private var closed = false

    suspend fun close() = lock.withLock {
        closed = true
        renderer.close()
    }

    suspend fun render(index: Int, width: Int): Bitmap = withContext(Dispatchers.IO) {
        lock.withLock {
            if (closed) throw CancellationException()
            renderer.openPage(index).use { page ->
                val ratio = page.getPageHeightPoint().toDouble() / page.getPageWidthPoint()
                val w = minOf(width * 2.0, sqrt(2_000_000.0 / ratio), 4096.0, 4096.0 / ratio)
                val bitmap = Bitmap.createBitmap(w.roundToInt().coerceAtLeast(1),
                    (w * ratio).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                page.renderPageBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, renderAnnot = true)
                bitmap
            }
        }
    }
}

@Composable
internal fun PdfViewer(
    storage: Storage,
    path: List<String>,
    initialPage: Int,
    onPause: (Int) -> Unit,
    onClose: (Int?) -> Unit,
) {
    var pages by remember { mutableStateOf<PdfPages?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val list = rememberLazyListState(initialPage)
    LaunchedEffect(storage, path) {
        var opened: PdfPages? = null
        try {
            withContext(Dispatchers.IO) {
                val descriptor = storage.mediaDescriptor(path)
                val renderer = try {
                    PdfiumCore().newDocument(descriptor)
                } catch (e: Exception) {
                    descriptor.close()
                    throw e
                }
                opened = PdfPages(renderer)
            }
            val document = checkNotNull(opened)
            check(document.count > 0)
            list.requestScrollToItem(initialPage.coerceIn(0, document.count - 1))
            pages = document
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "暂不支持预览"
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { opened?.close() }
        }
    }
    val page by remember {
        derivedStateOf {
            val info = list.layoutInfo
            info.visibleItemsInfo.firstOrNull { it.offset + it.size > info.viewportEndOffset / 2 }?.index
                ?: list.firstVisibleItemIndex
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (pages != null) onPause(page) }
    ViewerDialog({ onClose(if (pages != null) page else null) }) {
        val document = pages
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(path.last(), Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (document != null) Text("${page + 1} / ${document.count}", Modifier.padding(start = 12.dp),
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
                val width = constraints.maxWidth
                if (document == null || width == 0) {
                    if (error == null) CircularProgressIndicator()
                    else Text(error.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    return@BoxWithConstraints
                }
                var zoom by remember(width) { mutableFloatStateOf(1f) }
                var left by remember(width) { mutableFloatStateOf(0f) }
                fun transform(center: Offset, pan: Offset, factor: Float) {
                    val next = (zoom * factor).coerceIn(1f, 3f)
                    val scale = next / zoom
                    left = ((left + center.x) * scale - center.x - pan.x).coerceIn(0f, width * (next - 1f))
                    if (next != zoom || pan.y != 0f) {
                        val anchor = list.layoutInfo.visibleItemsInfo.lastOrNull { it.offset <= center.y }
                        if (anchor != null) {
                            val offset = (center.y - anchor.offset) * scale - center.y - pan.y
                            list.requestScrollToItem(anchor.index, offset.roundToInt())
                        }
                    }
                    zoom = next
                }
                LazyColumn(
                    state = list,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize().pointerInput(width) {
                        detectTapGestures(onDoubleTap = { transform(it, Offset.Zero, if (zoom > 1f) 1f / zoom else 2f) })
                    }.pointerInput(width) {
                        awaitEachGesture {
                            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var panning = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.none { it.pressed }) break
                                val points = event.changes.count { it.pressed && it.previousPressed }
                                if (points == 0) continue
                                if (points >= 2) panning = true
                                if (!panning && zoom > 1f) {
                                    val delta = event.changes.first().position - first.position
                                    if (delta.getDistance() > viewConfiguration.touchSlop) {
                                        if (abs(delta.x) <= abs(delta.y)) return@awaitEachGesture
                                        panning = true
                                    }
                                }
                                if (panning) {
                                    transform(event.calculateCentroid(false), event.calculatePan(), event.calculateZoom())
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    },
                ) {
                    items(document.count) { index ->
                        PdfPage(document, index, width, zoom, left)
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(document: PdfPages, index: Int, width: Int, zoom: Float, left: Float) {
    var failed by remember(document, index, width) { mutableStateOf(false) }
    val image by produceState<Bitmap?>(null, document, index, width) {
        try {
            value = document.render(index, width)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }
    val bitmap = image
    val ratio = if (bitmap == null) 1.414f else bitmap.height.toFloat() / bitmap.width
    Box(Modifier.fillMaxWidth().layout { measurable, constraints ->
        val w = (width * zoom).roundToInt()
        val h = (w * ratio).roundToInt().coerceIn(1, 16382)
        val page = measurable.measure(Constraints.fixed(w, h))
        layout(constraints.maxWidth, h) { page.place(-left.roundToInt(), 0) }
    }.background(Color.White), contentAlignment = Alignment.Center) {
        when {
            bitmap != null -> Image(bitmap.asImageBitmap(), "第 ${index + 1} 页", Modifier.fillMaxSize())
            failed -> Text("暂不支持预览", color = Color.DarkGray)
            else -> CircularProgressIndicator(Modifier.size(24.dp))
        }
    }
}
