package com.termux.x.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.termux.x.R
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileToolSection

@Composable
internal fun StorageArtwork(section: FileToolSection, iconSize: Dp) {
    val resource = when (section) {
        FileToolSection.Directory -> R.drawable.entry_home
        FileToolSection.SystemStorage -> R.drawable.entry_disk
        FileToolSection.Project -> R.drawable.entry_project
    }
    Image(painterResource(resource), null, Modifier.size(iconSize))
}

@Composable
internal fun EntryArtwork(
    type: FileEntryType = FileEntryType.File,
    iconSize: Dp = WorkspaceIconSize,
    name: String = "",
) {
    val resource = remember(type, name) {
        when (type) {
            FileEntryType.ProjectFolder -> R.drawable.entry_project
            FileEntryType.Folder -> R.drawable.entry_folder
            FileEntryType.File -> fileArtwork(name.lowercase())
        }
    }
    if (resource != null) {
        Image(painterResource(resource), null, Modifier.size(iconSize))
    } else {
        ExtensionArtwork(name.substringAfterLast('.').lowercase(), iconSize)
    }
}

private fun fileArtwork(name: String): Int? {
    when {
        name.isEmpty() -> return R.drawable.entry_note
        name.endsWith(".gradle.kts") -> return R.drawable.entry_gradle
        name == ".env" || name.startsWith(".env.") -> return R.drawable.entry_env
        name == "cmakelists.txt" || name == "makefile" -> return R.drawable.entry_make
        name == "license" || name == "copying" || name == "notice" -> return R.drawable.entry_license
        name == "readme" -> return R.drawable.entry_text
    }
    val suffix = name.substringAfterLast('.', "")
    if (suffix.isEmpty()) return R.drawable.entry_plain
    return when (suffix) {
        "sh", "bash", "zsh", "fish" -> R.drawable.entry_terminal
        "gitignore", "gitattributes", "gitmodules", "gitconfig" -> R.drawable.entry_git
        "env" -> R.drawable.entry_env
        "bashrc", "zshrc", "profile", "bash_profile" -> R.drawable.entry_rc
        "properties", "ini", "conf", "cfg", "config" -> R.drawable.entry_settings
        "lnk", "url", "link" -> R.drawable.entry_link
        "log" -> R.drawable.entry_log
        "jks", "keystore", "pem", "key", "crt", "cer", "p12" -> R.drawable.entry_key
        "apk" -> R.drawable.entry_apk
        "apks", "apkm", "hap" -> R.drawable.entry_apks
        "xapk" -> R.drawable.entry_xapk
        "aab" -> R.drawable.entry_aab
        "ipa" -> R.drawable.entry_ipa
        "deb", "rpm", "pkg" -> R.drawable.entry_package
        "zip" -> R.drawable.entry_zip
        "rar" -> R.drawable.entry_rar
        "7z" -> R.drawable.entry_seven_zip
        "tar" -> R.drawable.entry_tar
        "tgz" -> R.drawable.entry_tgz
        "bz2" -> R.drawable.entry_bz2
        "xz" -> R.drawable.entry_xz
        "zst" -> R.drawable.entry_zst
        "lz4" -> R.drawable.entry_lz4
        "txz" -> R.drawable.entry_txz
        "tbz2" -> R.drawable.entry_tbz2
        "cab" -> R.drawable.entry_cab
        "gz" -> R.drawable.entry_gz
        "iso" -> R.drawable.entry_iso
        "img" -> R.drawable.entry_img
        "dmg" -> R.drawable.entry_dmg
        "txt", "text" -> R.drawable.entry_text
        "md", "markdown", "mdx" -> R.drawable.entry_markdown
        "pdf" -> R.drawable.entry_pdf
        "doc", "docx", "odt", "wps" -> R.drawable.entry_word
        "xls", "xlsx", "ods", "et" -> R.drawable.entry_excel
        "ppt", "pptx", "odp", "dps" -> R.drawable.entry_slides
        "epub", "mobi", "azw3" -> R.drawable.entry_book
        "note", "org" -> R.drawable.entry_note
        "rtf" -> R.drawable.entry_rtf
        "tsv" -> R.drawable.entry_tsv
        "csv" -> R.drawable.entry_csv
        "tex", "latex" -> R.drawable.entry_tex
        "license", "copying", "notice" -> R.drawable.entry_license
        "jpg", "jpeg", "png", "webp", "avif", "heic", "heif", "bmp", "tiff", "tif" -> R.drawable.entry_photo
        "svg", "svgz" -> R.drawable.entry_vector
        "mp4", "mkv", "mov", "webm", "avi", "m4v", "flv", "wmv", "3gp", "m2ts", "mpg", "mpeg" -> R.drawable.entry_video
        "mp3", "flac", "m4a", "ogg", "aac", "wma", "mid", "midi", "aiff" -> R.drawable.entry_music
        "wav", "pcm", "amr", "opus" -> R.drawable.entry_wave
        "srt", "ass", "vtt", "lrc" -> R.drawable.entry_subtitle
        "ttf", "otf", "woff", "woff2", "ttc" -> R.drawable.entry_font
        "psd", "ai", "fig", "sketch", "xcf" -> R.drawable.entry_layers
        "gif", "apng" -> R.drawable.entry_gif
        "ico", "icns" -> R.drawable.entry_ico
        "raw", "dng", "arw", "cr2", "nef" -> R.drawable.entry_raw
        "glb", "gltf", "obj", "fbx", "stl" -> R.drawable.entry_model
        "html", "htm", "xhtml" -> R.drawable.entry_html
        "css", "scss", "sass", "less" -> R.drawable.entry_css
        "xml", "xsl", "xsd" -> R.drawable.entry_xml
        "json", "jsonc", "jsonl" -> R.drawable.entry_json
        "yaml", "yml" -> R.drawable.entry_yaml
        "toml" -> R.drawable.entry_toml
        "db", "sqlite", "sqlite3" -> R.drawable.entry_database
        "sql" -> R.drawable.entry_sql
        "js", "mjs", "cjs" -> R.drawable.entry_js
        "ts", "mts", "cts" -> R.drawable.entry_ts
        "tsx" -> R.drawable.entry_tsx
        "jsx" -> R.drawable.entry_jsx
        "vue" -> R.drawable.entry_vue
        "py", "pyw", "pyi" -> R.drawable.entry_python
        "kt", "kts" -> R.drawable.entry_kotlin
        "java" -> R.drawable.entry_java
        "c" -> R.drawable.entry_c
        "cpp", "cc", "cxx" -> R.drawable.entry_cpp
        "h", "hpp", "hh" -> R.drawable.entry_header
        "cs" -> R.drawable.entry_csharp
        "rs" -> R.drawable.entry_rust
        "go" -> R.drawable.entry_go
        "dart" -> R.drawable.entry_dart
        "php" -> R.drawable.entry_php
        "lua" -> R.drawable.entry_lua
        "gradle" -> R.drawable.entry_gradle
        "makefile", "mk" -> R.drawable.entry_make
        "jar", "war" -> R.drawable.entry_jar
        "aar" -> R.drawable.entry_aar
        "dll" -> R.drawable.entry_dll
        "dylib" -> R.drawable.entry_dylib
        "so" -> R.drawable.entry_so
        "odex" -> R.drawable.entry_odex
        "dex" -> R.drawable.entry_dex
        "bin", "dat", "class", "o" -> R.drawable.entry_binary
        "elf" -> R.drawable.entry_elf
        "exe" -> R.drawable.entry_exe
        "patch", "diff" -> R.drawable.entry_patch
        "old" -> R.drawable.entry_old
        "bak", "backup" -> R.drawable.entry_backup
        else -> null
    }
}

private val extensionColors = intArrayOf(
    R.drawable.entry_custom_blue,
    R.drawable.entry_custom_teal,
    R.drawable.entry_custom_mint,
    R.drawable.entry_custom_sky,
    R.drawable.entry_custom_purple,
    R.drawable.entry_custom_indigo,
    R.drawable.entry_custom_slate,
    R.drawable.entry_custom_dark,
    R.drawable.entry_custom_orange,
    R.drawable.entry_custom_gold,
    R.drawable.entry_custom_red,
    R.drawable.entry_custom_rose,
)

@Composable
private fun ExtensionArtwork(extension: String, iconSize: Dp) {
    val background = remember(extension) {
        extensionColors[extension.fold(0) { hash, c -> (hash * 31 + c.code) % extensionColors.size }]
    }
    val modifier = Modifier.size(iconSize).drawWithCache {
        val label = extension.uppercase().let { it.substring(0, it.offsetByCodePoints(0, minOf(5, it.codePointCount(0, it.length)))) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            textSize = size.width * minOf(16f, 51f / label.length) / 64f
            textSize *= minOf(1f, size.width * 0.56f / measureText(label))
        }
        onDrawWithContent {
            drawContent()
            drawContext.canvas.nativeCanvas.drawText(
                label, size.width * 26f / 64f,
                size.height * (40.5f + minOf(5.6f, 18f / label.length)) / 64f, paint,
            )
        }
    }
    Image(painterResource(background), null, modifier)
}
