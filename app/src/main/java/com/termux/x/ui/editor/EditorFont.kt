package com.termux.x.ui.editor

import android.content.Context
import android.graphics.Typeface
import org.tukaani.xz.SingleXZInputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal object EditorFont {
    @Volatile
    var cached: Typeface? = null
        private set

    fun cachedFile(context: Context) = File(context.codeCacheDir, "maple-mono-62a707a1.ttf")

    @Synchronized
    fun load(context: Context): Typeface {
        cached?.let { return it }
        val file = cachedFile(context)
        if (!file.exists()) {
            val temp = File.createTempFile("maple", ".tmp", context.codeCacheDir)
            try {
                context.assets.open("maple_mono_nf_cn_semibold.ttf.xz").use { asset ->
                    SingleXZInputStream(asset).use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } finally {
                temp.delete()
            }
        }
        val font = Typeface.Builder(file).build() ?: throw IOException("字体格式无效")
        cached = font
        return font
    }
}
