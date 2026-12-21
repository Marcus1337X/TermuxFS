package com.termux.x.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.notesRoot
import com.termux.x.ui.model.*

internal data class MediaEntry(
    val path: List<String>,
    val size: Long,
    val modified: Long,
    val type: FileTypeFilter,
)

internal fun FileNode.mediaEntry(parent: List<String>): MediaEntry? {
    if (isDirectory) return null
    val kind = FileTypeFilter.mediaType(name) ?: return null
    return MediaEntry(parent + name, sizeBytes, modifiedAtMs, kind)
}

internal fun NoteItem.mediaEntry(): MediaEntry? {
    val kind = FileTypeFilter.mediaType(name) ?: return null
    return MediaEntry(notesRoot + name, sizeBytes, modifiedAtMs, kind)
}

internal val LocalThumbnails = staticCompositionLocalOf<MediaThumbnails> { error("缺少缩略图加载器") }

@Composable
internal fun MediaArtwork(entry: MediaEntry, modifier: Modifier, grid: Boolean = false, compact: Boolean = false) {
    val loader = LocalThumbnails.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    key(entry, loader) {
        val thumbnail by produceState<MediaThumbnail?>(null) {
            value = loader.load(entry.path, entry.size, entry.modified, entry.type)
        }
        val result = thumbnail
        val video = entry.type == FileTypeFilter.Video
        Box(modifier.clip(shape).background(colors.surfaceContainerHighest)
            .border(0.75.dp, colors.onSurface.copy(alpha = 0.1f), shape), contentAlignment = Alignment.Center) {
            if (result == null) {
                Icon(if (video) Icons.Outlined.Movie else Icons.Outlined.Image, null, Modifier.size(24.dp), colors.onSurfaceVariant)
            } else {
                Image(result.bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (result.video) {
                    Row(
                        Modifier.align(Alignment.BottomStart)
                            .padding(if (grid) 6.dp else 0.dp)
                            .background(Color.Black.copy(alpha = 0.65f), if (grid) RoundedCornerShape(5.dp) else RoundedCornerShape(topEnd = 5.dp))
                            .padding(horizontal = 3.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(if (grid) 15.dp else 12.dp), Color.White)
                        if (!compact && result.durationMs > 0L) {
                            Text(timeLabel(result.durationMs.toInt()), color = Color.White,
                                fontSize = if (grid) 11.sp else 10.sp, lineHeight = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RowScope.EntryIcon(name: String, media: MediaEntry?, type: FileEntryType = FileEntryType.File) {
    Box(Modifier.padding(end = 12.dp).size(EntryIconSize), contentAlignment = Alignment.Center) {
        if (media == null) EntryArtwork(type, name = name)
        else MediaArtwork(media, Modifier.fillMaxSize())
    }
}

@Composable
internal fun MediaTile(entry: MediaEntry, name: AnnotatedString, detail: String, trailing: @Composable () -> Unit) {
    MediaArtwork(entry, Modifier.fillMaxWidth().aspectRatio(1f), grid = true)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}
