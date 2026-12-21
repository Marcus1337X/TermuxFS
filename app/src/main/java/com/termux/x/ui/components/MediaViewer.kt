package com.termux.x.ui.components

import android.content.res.AssetFileDescriptor
import android.graphics.ImageDecoder
import android.graphics.SurfaceTexture
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.graphics.drawable.PictureDrawable
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlin.math.abs
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.caverock.androidsvg.SVG
import com.termux.x.Storage
import com.termux.x.ui.model.FileTypeFilter
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.formatFileSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.termux.x.ui.theme.AppColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.concurrent.Callable
import kotlin.math.min
import kotlin.math.roundToInt

internal fun isTransportStream(input: InputStream): Boolean {
    val header = ByteArray(377)
    var offset = 0
    while (offset < header.size) {
        val count = input.read(header, offset, header.size - offset)
        if (count < 0) return false
        offset += count
    }
    return header[0] == 0x47.toByte() && header[188] == header[0] && header[376] == header[0]
}

internal data class MediaGallery(val entries: List<MediaEntry>, val initial: Int, val startMs: Int = 0)

internal fun swipePage(dx: Float, dy: Float, threshold: Float): Int = when {
    abs(dx) < threshold || abs(dx) <= abs(dy) * 1.4f -> 0
    dx < 0 -> 1
    else -> -1
}

private class GalleryState(val gallery: MediaGallery) {
    var position by mutableIntStateOf(gallery.startMs)
    private var selected by mutableIntStateOf(gallery.initial)
    var index: Int
        get() = selected
        set(value) {
            if (value != selected) position = 0
            selected = value
        }
    val current get() = gallery.entries[index]
    var properties by mutableStateOf(false)
    fun move(delta: Int) {
        if (index + delta in gallery.entries.indices) index += delta
    }
}

private val viewerBackground = Color(0xFFF7F8FA)

@Composable
internal fun MediaViewer(
    storage: Storage, thumbnails: MediaThumbnails, gallery: MediaGallery,
    onPause: (List<String>, Int) -> Unit, onClose: () -> Unit, onEdit: (List<String>) -> Unit,
) {
    val state = remember(gallery) { GalleryState(gallery) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { onPause(state.current.path, state.position) }
    ViewerDialog(onClose) {
        CompositionLocalProvider(LocalThumbnails provides thumbnails) {
            val entry = state.current
            key(entry.path) {
                if (entry.type == FileTypeFilter.Image) Photo(storage, state) { onEdit(entry.path) }
                else Video(storage, state)
            }
            if (state.properties) {
                val name = entry.path.last()
                val node = FileNode(name, name, FileEntryType.File, entry.size, modifiedAtMs = entry.modified, permissions = "未知")
                FilePropertiesSheet(node, entry.path.dropLast(1)) { state.properties = false }
            }
        }
    }
}

@Composable
internal fun ViewerDialog(onClose: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as DialogWindowProvider).window
            val bars = WindowCompat.getInsetsController(window, view)
            bars.isAppearanceLightStatusBars = true
            bars.isAppearanceLightNavigationBars = true
            window.isNavigationBarContrastEnforced = false
        }
        MaterialTheme(colorScheme = AppColors.lightScheme) {
            CompositionLocalProvider(LocalIndication provides PressHighlight(AppColors.lightScheme.onSurface)) {
                Box(Modifier.fillMaxSize().background(viewerBackground).systemBarsPadding().displayCutoutPadding()) {
                    content()
                }
            }
        }
    }
}

private fun Modifier.pageSwipe(state: GalleryState, enabled: Boolean): Modifier {
    if (!enabled || state.gallery.entries.size < 2) return this
    return pointerInput(state) {
        val edge = 24.dp.toPx()
        val threshold = 56.dp.toPx()
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (first.position.x < edge || first.position.x > size.width - edge) return@awaitEachGesture
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.singleOrNull() ?: return@awaitEachGesture
                if (change.id != first.id) return@awaitEachGesture
                if (!change.pressed) {
                    val delta = change.position - first.position
                    val step = swipePage(delta.x, delta.y, threshold)
                    if (step != 0) {
                        change.consume()
                        state.move(step)
                    }
                    break
                }
            }
        }
    }
}

@Composable
private fun Filmstrip(state: GalleryState) {
    val entries = state.gallery.entries
    val scroll = rememberLazyListState(initialFirstVisibleItemIndex = (state.index - 2).coerceAtLeast(0))
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(state.index) {
        val width = scroll.layoutInfo.viewportSize.width
        if (width > 0) scroll.scrollToItem(state.index, -width / 2 + width / 16)
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        state = scroll, contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
    ) {
        items(entries.size, key = { it }) { i ->
            val entry = entries[i]
            val selected = i == state.index
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(11.dp))
                    .then(if (selected) Modifier.border(2.dp, colors.primary, RoundedCornerShape(11.dp)) else Modifier)
                    .semantics { contentDescription = entry.path.last() }
                    .clickable(role = Role.Button) { state.index = i }.padding(4.dp),
            ) {
                MediaArtwork(entry, Modifier.fillMaxSize(), compact = true)
            }
        }
    }
}

@Composable
private fun MediaFrame(
    state: GalleryState,
    detail: String,
    error: String?,
    tools: @Composable RowScope.() -> Unit,
    swipeEnabled: Boolean = true,
    timeline: @Composable () -> Unit = {},
    extra: @Composable () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.current.path.last(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detail.isNotEmpty()) Text(detail, fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 1)
            }
            extra()
            Box(
                Modifier.size(48.dp).semantics { contentDescription = "属性" }
                    .clickable(role = Role.Button) { state.properties = true },
                contentAlignment = Alignment.Center,
            ) { OpInfoIcon(colors.onSurfaceVariant, Modifier.size(20.dp)) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().pageSwipe(state, swipeEnabled), contentAlignment = Alignment.Center) {
            if (error != null) Text(error, color = colors.onSurfaceVariant, modifier = Modifier.padding(18.dp))
            else content()
        }
        timeline()
        if (state.gallery.entries.size > 1 && androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp > 500) {
            Filmstrip(state)
        }
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().height(60.dp), content = tools)
    }
}

@Composable
private fun RowScope.Action(label: String, icon: ImageVector, enabled: Boolean = true, primary: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (primary) colors.primary else colors.onSurface
    Column(
        Modifier.weight(1f).fillMaxHeight().clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        val color = tint.copy(alpha = if (enabled) 1f else 0.38f)
        Icon(icon, null, Modifier.size(25.dp), color)
        Text(label, color = color, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1)
    }
}

private data class PhotoData(val drawable: Drawable, val width: Int, val height: Int)

private fun loadPhoto(storage: Storage, file: List<String>, svg: Boolean): PhotoData {
    if (svg) {
        SVG.setInternalEntitiesEnabled(false)
        val image = storage.binaryInput(file).use { SVG.getFromInputStream(it) }
        val picture = image.renderToPicture()
        return PhotoData(PictureDrawable(picture), picture.width, picture.height)
    }
    val source = ImageDecoder.createSource(Callable {
        AssetFileDescriptor(storage.mediaDescriptor(file), 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    })
    var width = 0
    var height = 0
    val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
        width = info.size.width
        height = info.size.height
        val ratio = min(1.0, 4096.0 / maxOf(width, height))
        if (ratio < 1.0) decoder.setTargetSize((width * ratio).roundToInt().coerceAtLeast(1), (height * ratio).roundToInt().coerceAtLeast(1))
    }
    return PhotoData(drawable, width, height)
}

@Composable
private fun Photo(storage: Storage, state: GalleryState, onEdit: () -> Unit) {
    val file = state.current.path
    val svg = file.last().endsWith(".svg", true)
    var photo by remember { mutableStateOf<PhotoData?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableIntStateOf(0) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(file) {
        try {
            photo = withContext(Dispatchers.IO) { loadPhoto(storage, file, svg) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "无法显示图片"
        }
    }
    val image = photo
    val ready = image != null
    val swapped = rotation % 180 != 0
    val w = (if (swapped) image?.height else image?.width)?.coerceAtLeast(1) ?: 1
    val h = (if (swapped) image?.width else image?.height)?.coerceAtLeast(1) ?: 1
    val fit = min(viewport.width.toFloat() / w, viewport.height.toFloat() / h)
    fun transform(value: Float, pan: Offset = Offset.Zero, pivot: Offset = Offset.Zero) {
        val previous = zoom
        zoom = value.coerceIn(1f, 8f)
        val next = pivot + (offset - pivot) * (zoom / previous) + pan
        val x = ((w * fit * zoom - viewport.width) / 2).coerceAtLeast(0f)
        val y = ((h * fit * zoom - viewport.height) / 2).coerceAtLeast(0f)
        offset = Offset(next.x.coerceIn(-x, x), next.y.coerceIn(-y, y))
    }
    fun reset() {
        zoom = 1f
        offset = Offset.Zero
    }
    val animation = image?.drawable as? Animatable
    LifecycleResumeEffect(animation) {
        animation?.start()
        onPauseOrDispose { animation?.stop() }
    }
    MediaFrame(state, image?.let { "${it.width} × ${it.height}  ·  ${(zoom * 100).roundToInt()}%" } ?: "", error, swipeEnabled = zoom == 1f,
        tools = {
            Action("旋转", Icons.Outlined.RotateRight, ready) { rotation = (rotation + 90) % 360; reset() }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Action(if (zoom > 1f) "缩小" else "放大", if (zoom > 1f) Icons.Outlined.ZoomOut else Icons.Outlined.ZoomIn, ready, primary = true) {
                transform(if (zoom > 1f) 1f else 2f)
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Action("复位", Icons.Outlined.RestartAlt, ready && (zoom != 1f || rotation != 0)) { rotation = 0; reset() }
        },
        extra = { if (svg) TextButton(onClick = onEdit) { Text("编辑源码") } },
    ) {
        if (image == null) CircularProgressIndicator() else Box(
            Modifier.fillMaxSize().onSizeChanged { viewport = it; reset() }
                .pointerInput(viewport, rotation) {
                    detectTapGestures(onDoubleTap = { point ->
                        transform(if (zoom > 1f) 1f else 2f, pivot = point - Offset(size.width / 2f, size.height / 2f))
                    })
                }
                .pointerInput(viewport, rotation) {
                    detectTransformGestures { center, pan, scale, _ ->
                        transform(zoom * scale, pan, center - Offset(size.width / 2f, size.height / 2f))
                    }
                }
        ) {
            AndroidView(
                factory = { context -> ImageView(context).apply {
                    contentDescription = file.last()
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageDrawable(image.drawable)
                } },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val original = min(size.width / image.width.coerceAtLeast(1), size.height / image.height.coerceAtLeast(1))
                    val scale = if (original > 0f) fit * zoom / original else 1f
                    scaleX = scale
                    scaleY = scale
                    rotationZ = rotation.toFloat()
                    translationX = offset.x
                    translationY = offset.y
                },
            )
        }
    }
}

internal fun timeLabel(ms: Int): String {
    val seconds = ms / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

@Composable
private fun Video(storage: Storage, state: GalleryState) {
    val file = state.current.path
    val player = remember { MediaPlayer() }
    var ready by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var duration by remember { mutableIntStateOf(0) }
    var target by remember { mutableStateOf<Int?>(null) }
    var dimensions by remember { mutableStateOf(IntSize.Zero) }
    var surface by remember { mutableStateOf<Surface?>(null) }
    var released by remember { mutableStateOf(false) }
    fun failed() {
        playing = false
        ready = false
        error = "无法播放视频"
    }
    fun pause() {
        if (playing && !released) {
            player.pause()
            playing = false
        }
    }
    fun seek(ms: Int) {
        state.position = ms.coerceIn(0, duration)
        player.seekTo(state.position.toLong(), MediaPlayer.SEEK_CLOSEST)
    }
    fun play() {
        if (state.position >= duration && duration > 0) seek(0)
        player.start()
        playing = true
    }
    DisposableEffect(player) {
        player.setOnPreparedListener {
            duration = it.duration.coerceAtLeast(0)
            dimensions = IntSize(it.videoWidth, it.videoHeight)
            ready = true
            seek(state.position)
        }
        player.setOnVideoSizeChangedListener { _, w, h -> dimensions = IntSize(w, h) }
        player.setOnCompletionListener { playing = false; state.position = duration }
        player.setOnErrorListener { _, _, _ -> failed(); true }
        onDispose {
            released = true
            player.release()
            surface?.release()
            surface = null
        }
    }
    LifecycleResumeEffect(player) { onPauseOrDispose { pause() } }
    LaunchedEffect(file) {
        try {
            withContext(Dispatchers.IO) {
                storage.mediaDescriptor(file).use { descriptor ->
                    withContext(Dispatchers.Main.immediate) {
                        player.setDataSource(descriptor.fileDescriptor)
                        player.prepareAsync()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed()
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            state.position = player.currentPosition.coerceIn(0, duration)
            delay(250)
        }
    }
    val detail = if (dimensions.height > 0) "${dimensions.width} × ${dimensions.height}  ·  ${formatFileSize(state.current.size)}" else ""
    LaunchedEffect(state.properties) { if (state.properties) pause() }
    val enabled = ready && surface != null
    MediaFrame(state, detail, error,
        tools = {
            Action("回退", Icons.Outlined.Replay10, enabled && duration > 0) { seek(state.position - 10000) }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Action(if (playing) "暂停" else "播放", if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, enabled, primary = true) {
                if (playing) pause() else play()
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Action("前进", Icons.Outlined.Forward10, enabled && duration > 0) { seek(state.position + 10000) }
        },
        timeline = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(timeLabel(target ?: state.position), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = (target ?: state.position).toFloat(), onValueChange = { target = it.roundToInt() },
                    onValueChangeFinished = { target?.let { seek(it) }; target = null },
                    enabled = enabled && duration > 0, valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                Text(timeLabel(duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    ) {
        val ratio = if (dimensions.width > 0 && dimensions.height > 0) dimensions.width.toFloat() / dimensions.height else 16f / 9f
        AndroidView(
            modifier = Modifier.aspectRatio(ratio),
            factory = { context -> TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                        if (released) return
                        surface = Surface(texture)
                        player.setSurface(surface)
                    }
                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        if (!released) {
                            pause()
                            player.setSurface(null)
                            surface?.release()
                            surface = null
                        }
                        return true
                    }
                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                }
            } },
            update = { it.keepScreenOn = playing },
        )
        if (!ready) CircularProgressIndicator()
        else if (!playing && enabled) {
            Box(
                Modifier.size(56.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f))
                    .semantics { contentDescription = "播放" }
                    .clickable(role = Role.Button, onClick = ::play),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(32.dp), Color.White) }
        }
    }
}
