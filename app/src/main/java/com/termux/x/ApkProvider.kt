package com.termux.x

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

class ApkProvider : FileProvider() {
    companion object {
        fun prepare(context: Context, storage: Storage, path: List<String>): File {
            val directory = File(context.cacheDir, "install")
            check(directory.isDirectory || directory.mkdirs()) { "无法创建安装缓存" }
            directory.listFiles()?.forEach { it.delete() }
            val apk = File.createTempFile("package-", ".apk", directory)
            try {
                storage.binaryInput(path).use { input ->
                    apk.outputStream().use { output -> input.copyTo(output, 128 * 1024) }
                }
                return apk
            } catch (e: Exception) {
                apk.delete()
                throw e
            }
        }

        fun installIntent(context: Context, apk: File): Intent {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".apk", apk)
            return Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
