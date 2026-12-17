package com.termux.x.ui.components

import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.caverock.androidsvg.SVG
import com.termux.x.Storage
import com.termux.x.ui.model.FileTypeFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.Callable

internal data class MediaThumbnail(val bitmap: Bitmap, val video: Boolean, val durationMs: Long = 0)

internal class MediaThumbnails(private val storage: Storage) {
    private val slots = Semaphore(2)
    private val cache = object : LruCache<String, MediaThumbnail>(3 * 1024 * 1024) {
        override fun sizeOf(key: String, value: MediaThumbnail) = value.bitmap.allocationByteCount
    }

    suspend fun load(
        path: List<String>,
        sizeBytes: Long,
        modifiedAtMs: Long,
        type: FileTypeFilter,
    ): MediaThumbnail? {
        if (type != FileTypeFilter.Image && type != FileTypeFilter.Video) return null
        val key = "${path.joinToString("/")}|$sizeBytes|$modifiedAtMs|$type"
        cache.get(key)?.let { return it }
        return slots.withPermit {
            withContext(Dispatchers.IO) {
                cache.get(key)?.let { return@withContext it }
                try {
                    val fileName = path.lastOrNull() ?: return@withContext null
                    val result = if (type == FileTypeFilter.Image) {
                        val bitmap = if (fileName.endsWith(".svg", true)) decodeSvg(path) else decodeImage(path)
                        MediaThumbnail(centerCrop(bitmap), false)
                    } else {
                        decodeVideo(path, fileName)
                    } ?: return@withContext null
                    cache.put(key, result)
                    result
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    private fun decodeImage(path: List<String>): Bitmap {
        val source = ImageDecoder.createSource(Callable {
            AssetFileDescriptor(storage.mediaDescriptor(path), 0, AssetFileDescriptor.UNKNOWN_LENGTH)
        })
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = minOf(1.0, 256.0 / minOf(info.size.width, info.size.height), 1024.0 / maxOf(info.size.width, info.size.height))
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1),
            )
        }
    }

    private fun decodeSvg(path: List<String>): Bitmap {
        val bytes = storage.binaryInput(path).use { it.readLimited(8 * 1024 * 1024) }
        SVG.setInternalEntitiesEnabled(false)
        val picture = SVG.getFromInputStream(bytes.inputStream()).renderToPicture(256, 256)
        return Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).also {
            Canvas(it).drawPicture(picture)
        }
    }

    private fun decodeVideo(path: List<String>, fileName: String): MediaThumbnail? {
        if (fileName.endsWith(".ts", true) && !storage.binaryInput(path).use(::isTransportStream)) return null
        val retriever = MediaMetadataRetriever()
        try {
            storage.mediaDescriptor(path).use { retriever.setDataSource(it.fileDescriptor) }
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val frame = retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 448, 448)
                ?: return null
            return MediaThumbnail(centerCrop(frame), true, duration)
        } finally {
            retriever.release()
        }
    }

    private fun centerCrop(source: Bitmap): Bitmap {
        if (source.width == source.height && source.width <= 256) return source
        val side = minOf(source.width, source.height)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        val result = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        Canvas(result).drawBitmap(source, Rect(left, top, left + side, top + side), Rect(0, 0, 256, 256), Paint(Paint.FILTER_BITMAP_FLAG))
        if (result !== source) source.recycle()
        return result
    }

    private fun InputStream.readLimited(limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            check(output.size() + count <= limit)
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
