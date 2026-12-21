package com.termux.x.ui.model

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.TimeZone
import java.util.Date
import java.util.Locale
enum class FileToolSection(
    val title: String,
    val rootDisplayPath: String,
) {
    Directory(title = "应用存储", rootDisplayPath = "/home"),
    SystemStorage(title = "系统存储", rootDisplayPath = "/sdcard"),
    Project(title = "项目", rootDisplayPath = "/project-storage"),
}

enum class FileViewMode {
    List,
    Grid,
}

enum class FileSearchExcludeMode(val label: String) {
    None("全部"),
    ExcludeDirectories("文件"),
    ExcludeFiles("目录");

    fun next(): FileSearchExcludeMode = when (this) {
        None -> ExcludeDirectories
        ExcludeDirectories -> ExcludeFiles
        ExcludeFiles -> None
    }

}

@Immutable
data class FileSearchHit(
    val node: FileNode,
    val parentHomeSegments: List<String>,
    val displayParentPath: String,
    val matchScore: Int = 0,
)

enum class EntrySortOrder(val label: String) {
    NewestFirst("时间降序"),
    OldestFirst("时间升序"),
    NameAsc("名称升序"),
    NameDesc("名称降序"),
    SizeDesc("大小降序"),
    SizeAsc("大小升序"),
}

enum class FileTypeFilter(val label: String) {
    All("全部"),
    Image("图片"),
    Video("视频"),
    Audio("音频"),
    Document("文档"),
    Archive("压缩包"),
    Other("其他");

    fun matches(node: FileNode): Boolean {
        if (this == All) return true
        if (node.isDirectory) return false
        val ext = extractExtension(node.name)
        return when (this) {
            All -> true
            Image -> ext in IMAGE_EXTENSIONS
            Video -> ext in VIDEO_EXTENSIONS
            Audio -> ext in AUDIO_EXTENSIONS
            Document -> ext in DOCUMENT_EXTENSIONS
            Archive -> ext in ARCHIVE_EXTENSIONS
            Other -> ext !in IMAGE_EXTENSIONS &&
                ext !in VIDEO_EXTENSIONS &&
                ext !in AUDIO_EXTENSIONS &&
                ext !in DOCUMENT_EXTENSIONS &&
                ext !in ARCHIVE_EXTENSIONS
        }
    }

    companion object {
        private val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif",
            "svg", "ico", "avif", "tiff", "tif", "raw", "dng",
        )
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "mov", "avi", "webm", "flv", "wmv", "m4v",
            "3gp", "ts", "m2ts", "mpg", "mpeg",
        )
        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma",
            "amr", "mid", "midi", "aiff",
        )
        private val DOCUMENT_EXTENSIONS = setOf(
            "md", "markdown", "txt", "pdf", "doc", "docx", "xls", "xlsx",
            "ppt", "pptx", "csv", "rtf", "odt", "ods", "odp", "wps",
            "et", "dps", "epub", "log",
        )
        private val ARCHIVE_EXTENSIONS = setOf(
            "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz2",
            "xz", "txz", "zst", "lz4", "cab", "iso",
        )

        private val PACKAGE_EXTENSIONS = setOf("apk", "apks", "xapk", "apkm", "aab", "ipa", "hap")

        internal fun isAppPackage(fileName: String): Boolean = extractExtension(fileName) in PACKAGE_EXTENSIONS

        internal fun mediaType(name: String): FileTypeFilter? = when (extractExtension(name)) {
            in IMAGE_EXTENSIONS -> Image
            in VIDEO_EXTENSIONS -> Video
            else -> null
        }

        fun isArchiveFileName(fileName: String): Boolean =
            extractExtension(fileName) in ARCHIVE_EXTENSIONS || fileName.endsWith(".jar", ignoreCase = true)

        private fun extractExtension(fileName: String): String {
            val dot = fileName.lastIndexOf('.')
            return if (dot > 0 && dot < fileName.lastIndex) {
                fileName.substring(dot + 1).lowercase(Locale.ROOT)
            } else {
                ""
            }
        }
    }
}

enum class FileEntryType {
    Folder,
    ProjectFolder,
    File,
}

enum class FileOperation {
    Archive,
    Properties,
    Copy,
    Move,
    Rename,
    Delete,
}

enum class DirectoryPickerPurpose {
    Add,
    Compress,
    Extract,
    Copy,
    Move,
}

@Immutable
data class FileActionAvailability(
    val archive: Boolean = false,
    val extract: Boolean = false,
    val copy: Boolean = false,
    val move: Boolean = false,
    val rename: Boolean = false,
    val delete: Boolean = false,
)

@Immutable
data class FileNode(
    val id: String,
    val name: String,
    val type: FileEntryType,
    val sizeBytes: Long = 0L,
    val sizeText: String = "",
    val modifiedTime: String = "",
    val modifiedAtMs: Long = 0L,
    val permissions: String = if (type == FileEntryType.File) "rw-r--r-- (0644)" else "rwxr-xr-x (0755)",
    val content: String = "",
    val knownChildCount: Int? = null,
    val childrenUnlisted: Boolean = false,
) {
    val isDirectory: Boolean
        get() = type == FileEntryType.Folder || type == FileEntryType.ProjectFolder

    val displayTime: String
        get() = formatSmartEntryTimestamp(resolveTimestampMs())

    val fullModifiedTime: String
        get() = if (modifiedTime.isEmpty() && modifiedAtMs > 0L) {
            formatFullEntryTimestamp(modifiedAtMs)
        } else {
            modifiedTime
        }

    val itemCount: Int
        get() = knownChildCount ?: 0

    val displaySize: String
        get() = if (isDirectory) {
            if (childrenUnlisted && knownChildCount == null) "" else "$itemCount 项"
        } else {
            sizeText.ifEmpty { formatFileSize(sizeBytes) }
        }

    private fun resolveTimestampMs(): Long {
        if (modifiedAtMs > 0L) return modifiedAtMs
        return parseFullEntryTimestamp(modifiedTime) ?: System.currentTimeMillis()
    }

    val typeLabel: String
        get() = when (type) {
            FileEntryType.Folder -> "目录"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> "普通文件"
        }

    val shortTypeLabel: String
        get() = when (type) {
            FileEntryType.Folder -> "目录"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> "文件"
        }
}

private class SmartTimestampCache {
    var cachedOffsetMs: Long = 0L
    var cachedZoneCheckMs: Long = 0L
    var cachedNowDay: Long = Long.MIN_VALUE
    var cachedNowYear: Int = 0
}

private val entryTimestampCache = object : ThreadLocal<SmartTimestampCache>() {
    override fun initialValue(): SmartTimestampCache = SmartTimestampCache()
}

private const val MILLIS_PER_DAY = 86_400_000L

private fun epochDayToYearMonthDay(epochDay: Long): Long {
    val z = epochDay + 719468L
    val era = (if (z >= 0L) z else z - 146096L) / 146097L
    val doe = z - era * 146097L
    val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
    var y = yoe + era * 400L
    val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * doy + 2L) / 153L
    val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
    val m = (mp + if (mp < 10L) 3L else -9L).toInt()
    if (m <= 2) y += 1L
    return (y shl 16) or ((m.toLong() and 0xFFL) shl 8) or (d.toLong() and 0xFFL)
}

private val fullDateTimeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

fun formatSmartEntryTimestamp(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val cache = checkNotNull(entryTimestampCache.get())
    if (kotlin.math.abs(nowMillis - cache.cachedZoneCheckMs) > 60_000L || cache.cachedNowDay == Long.MIN_VALUE) {
        val tz = TimeZone.getDefault()
        cache.cachedOffsetMs = tz.getOffset(nowMillis).toLong()
        cache.cachedZoneCheckMs = nowMillis
        val nowLocal = nowMillis + cache.cachedOffsetMs
        val nowDay = Math.floorDiv(nowLocal, MILLIS_PER_DAY)
        if (nowDay != cache.cachedNowDay) {
            cache.cachedNowDay = nowDay
            cache.cachedNowYear = (epochDayToYearMonthDay(nowDay) ushr 16).toInt()
        }
    }
    val localMs = millis + cache.cachedOffsetMs
    val day = Math.floorDiv(localMs, MILLIS_PER_DAY)
    if (day == cache.cachedNowDay) {
        val rem = Math.floorMod(localMs, MILLIS_PER_DAY)
        val hour = (rem / 3_600_000L).toInt()
        val minute = ((rem % 3_600_000L) / 60_000L).toInt()
        val chars = CharArray(5)
        chars[0] = ('0'.code + hour / 10).toChar()
        chars[1] = ('0'.code + hour % 10).toChar()
        chars[2] = ':'
        chars[3] = ('0'.code + minute / 10).toChar()
        chars[4] = ('0'.code + minute % 10).toChar()
        return String(chars)
    }
    val packed = epochDayToYearMonthDay(day)
    val year = (packed ushr 16).toInt()
    val month = ((packed ushr 8) and 0xFFL).toInt()
    val dom = (packed and 0xFFL).toInt()
    val chars = CharArray(10)
    var p = 0
    if (year != cache.cachedNowYear) {
        var y = year
        if (y in 1000..9999) {
            chars[p++] = ('0'.code + y / 1000).toChar()
            y %= 1000
            chars[p++] = ('0'.code + y / 100).toChar()
            y %= 100
            chars[p++] = ('0'.code + y / 10).toChar()
            chars[p++] = ('0'.code + y % 10).toChar()
            chars[p++] = '/'
        } else {
            return "$year/$month/${if (dom < 10) "0$dom" else "$dom"}"
        }
    }
    if (month >= 10) {
        chars[p++] = ('0'.code + month / 10).toChar()
        chars[p++] = ('0'.code + month % 10).toChar()
    } else {
        chars[p++] = ('0'.code + month).toChar()
    }
    chars[p++] = '/'
    chars[p++] = ('0'.code + dom / 10).toChar()
    chars[p++] = ('0'.code + dom % 10).toChar()
    return String(chars, 0, p)
}

fun formatFullEntryTimestamp(millis: Long): String = synchronized(fullDateTimeFormatter) {
    fullDateTimeFormatter.format(Date(millis))
}

fun parseFullEntryTimestamp(raw: String): Long? {
    if (raw.isBlank() || raw == "刚刚") return null
    return synchronized(fullDateTimeFormatter) {
        runCatching { fullDateTimeFormatter.parse(raw)?.time }.getOrNull()
    }
}

fun formatFileSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}
object FileRules {
    const val REAL_HOME_PATH = "/data/data/com.termux/files/home"
    const val PROJECT_STORAGE_DIR_NAME = "project-storage"

    private val SORT_NEWEST_FIRST = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        val timeCmp = b.modifiedAtMs.compareTo(a.modifiedAtMs)
        if (timeCmp != 0) return@Comparator timeCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    private val SORT_OLDEST_FIRST = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        val timeCmp = a.modifiedAtMs.compareTo(b.modifiedAtMs)
        if (timeCmp != 0) return@Comparator timeCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    private val SORT_NAME_ASC = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    private val SORT_NAME_DESC = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        b.name.compareTo(a.name, ignoreCase = true)
    }

    private val SORT_SIZE_DESC = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        val aSize = if (a.isDirectory) a.itemCount.toLong() else a.sizeBytes
        val bSize = if (b.isDirectory) b.itemCount.toLong() else b.sizeBytes
        val sizeCmp = bSize.compareTo(aSize)
        if (sizeCmp != 0) return@Comparator sizeCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    private val SORT_SIZE_ASC = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        val aSize = if (a.isDirectory) a.itemCount.toLong() else a.sizeBytes
        val bSize = if (b.isDirectory) b.itemCount.toLong() else b.sizeBytes
        val sizeCmp = aSize.compareTo(bSize)
        if (sizeCmp != 0) return@Comparator sizeCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    internal val SEARCH_HIT_COMPARATOR = Comparator<FileSearchHit> { a, b ->
        if (a.node.isDirectory != b.node.isDirectory) return@Comparator if (a.node.isDirectory) 1 else -1
        val scoreCmp = b.matchScore.compareTo(a.matchScore)
        if (scoreCmp != 0) return@Comparator scoreCmp
        val lenCmp = a.node.name.length.compareTo(b.node.name.length)
        if (lenCmp != 0) return@Comparator lenCmp
        val timeCmp = b.node.modifiedAtMs.compareTo(a.node.modifiedAtMs)
        if (timeCmp != 0) return@Comparator timeCmp
        val nameCmp = a.node.name.compareTo(b.node.name, ignoreCase = true)
        if (nameCmp != 0) return@Comparator nameCmp
        a.displayParentPath.compareTo(b.displayParentPath)
    }

    fun sortNodes(
        nodes: List<FileNode>,
        sortOrder: EntrySortOrder = EntrySortOrder.NewestFirst,
    ): List<FileNode> {
        if (nodes.size <= 1) return nodes
        val comparator = when (sortOrder) {
            EntrySortOrder.NewestFirst -> SORT_NEWEST_FIRST
            EntrySortOrder.OldestFirst -> SORT_OLDEST_FIRST
            EntrySortOrder.NameAsc -> SORT_NAME_ASC
            EntrySortOrder.NameDesc -> SORT_NAME_DESC
            EntrySortOrder.SizeDesc -> SORT_SIZE_DESC
            EntrySortOrder.SizeAsc -> SORT_SIZE_ASC
        }
        return nodes.sortedWith(comparator)
    }

    private const val SYSTEM_STORAGE_SEGMENT = "\u0000"

    fun addStart(section: FileToolSection): FileToolSection = when (section) {
        FileToolSection.Directory -> FileToolSection.SystemStorage
        FileToolSection.SystemStorage -> FileToolSection.Directory
        FileToolSection.Project -> FileToolSection.Project
    }

    fun additionError(
        sources: Set<List<String>>,
        destination: List<String>,
        existingNames: Collection<String>,
        move: Boolean,
    ): String? {
        val shared = sectionOf(destination) == FileToolSection.SystemStorage
        fun key(name: String) = if (shared) name.lowercase(Locale.ROOT) else name
        val names = existingNames.mapTo(hashSetOf(), ::key)
        for (source in sources) {
            if (move && isProjectStorageRoot(source.dropLast(1))) return "项目根目录仅可复制"
            if (source.size <= destination.size && source.indices.all { source[it].equals(destination[it], shared) }) {
                return "不能添加到自身或子目录"
            }
            if ((1 until source.size).any { source.take(it) in sources }) return "已同时选择父目录与子项"
            if (!names.add(key(source.last()))) return "存在同名项：${source.last()}"
        }
        return null
    }

    fun pinnedLocations(
        section: FileToolSection,
        editing: Boolean,
        systemRoot: Boolean,
        atStart: Boolean,
    ): List<FileToolSection> {
        if (!atStart) return emptyList()
        val home = FileToolSection.Directory
        val phone = FileToolSection.SystemStorage
        val projects = FileToolSection.Project
        if (editing || section == projects) {
            return if (systemRoot) listOf(projects, home, phone) else listOf(projects, phone, home)
        }
        return listOf(projects, if (section == home) phone else home)
    }

    fun sectionOf(segments: List<String>): FileToolSection = when (segments.firstOrNull()) {
        PROJECT_STORAGE_DIR_NAME -> FileToolSection.Project
        SYSTEM_STORAGE_SEGMENT -> FileToolSection.SystemStorage
        else -> FileToolSection.Directory
    }

    fun toHomeSegments(section: FileToolSection, sectionSegments: List<String>): List<String> =
        when (section) {
            FileToolSection.Directory -> sectionSegments
            FileToolSection.SystemStorage -> listOf(SYSTEM_STORAGE_SEGMENT) + sectionSegments
            FileToolSection.Project -> listOf(PROJECT_STORAGE_DIR_NAME) + sectionSegments
        }

    fun toDisplayPath(homeSegments: List<String>): String {
        val section = sectionOf(homeSegments)
        val relative = if (section == FileToolSection.Directory) homeSegments else homeSegments.drop(1)
        return if (relative.isEmpty()) section.rootDisplayPath
        else section.rootDisplayPath + "/" + relative.joinToString("/")
    }

    fun terminalProject(section: FileToolSection, parent: List<String>?, selection: List<FileNode>): String? {
        if (section != FileToolSection.Project || parent == null || !isProjectStorageRoot(parent)) return null
        return selection.singleOrNull()?.takeIf { it.type == FileEntryType.ProjectFolder }?.name
    }

    fun isProjectStorageRoot(homeSegments: List<String>): Boolean =
        homeSegments.size == 1 && homeSegments[0] == PROJECT_STORAGE_DIR_NAME

    fun isProtectedProjectStorageDir(parentHomeSegments: List<String>, node: FileNode): Boolean =
        parentHomeSegments.isEmpty() && node.isDirectory && node.name in setOf(PROJECT_STORAGE_DIR_NAME, "editor-storage")

    fun isFirstLevelProjectDir(parentHomeSegments: List<String>, node: FileNode): Boolean =
        isProjectStorageRoot(parentHomeSegments) && node.isDirectory

    fun canExtract(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase(Locale.ROOT) in setOf("zip", "jar", "apk", "tar", "gz", "tgz")

    fun shouldExtract(nodes: List<FileNode>): Boolean =
        nodes.singleOrNull()?.let { !it.isDirectory && canExtract(it.name) } == true

    fun defaultArchiveName(nodes: List<FileNode>): String {
        val node = nodes.singleOrNull() ?: return "压缩包"
        if (node.isDirectory) return node.name
        if (node.name.endsWith(".tar.gz", true)) return node.name.dropLast(7).ifEmpty { "解压文件" }
        val base = node.name.substringBeforeLast('.')
        return base.ifEmpty { node.name + "_extracted" }
    }

    fun computeActionAvailability(
        selectedNodes: List<FileNode>,
        parentHomeSegments: List<String>,
    ): FileActionAvailability {
        val count = selectedNodes.size
        if (count == 0) return FileActionAvailability()

        val hasFirstLevelProject = selectedNodes.any { isFirstLevelProjectDir(parentHomeSegments, it) }
        val hasProtectedRoot = selectedNodes.any { isProtectedProjectStorageDir(parentHomeSegments, it) }

        return FileActionAvailability(
            archive = !hasProtectedRoot,
            extract = shouldExtract(selectedNodes),
            copy = !hasProtectedRoot,
            move = !hasFirstLevelProject && !hasProtectedRoot,
            rename = count == 1 && !hasProtectedRoot,
            delete = !hasProtectedRoot,
        )
    }

    private fun indexOfAsciiIgnoreCase(name: String, queryLower: String): Int {
        val qLen = queryLower.length
        val maxStart = name.length - qLen
        if (maxStart < 0) return -1
        val firstLower = queryLower[0].code
        val firstUpper = if (firstLower in 'a'.code..'z'.code) firstLower - 32 else firstLower
        var i = 0
        while (i <= maxStart) {
            val c = name[i].code
            if (c == firstLower || c == firstUpper) {
                var j = 1
                while (j < qLen) {
                    var nc = name[i + j].code
                    if (nc in 'A'.code..'Z'.code) nc += 32
                    if (nc != queryLower[j].code) break
                    j++
                }
                if (j == qLen) return i
            }
            i++
        }
        return -1
    }

    private fun isPureAscii(s: String): Boolean {
        for (i in 0 until s.length) {
            if (s[i].code >= 128) return false
        }
        return true
    }

    internal fun computeSearchMatchScore(
        name: String,
        isDirectory: Boolean,
        queryLower: String,
        depth: Int,
        asciiQuery: Boolean = isPureAscii(queryLower),
    ): Int {
        val matchIndex = if (asciiQuery) {
            indexOfAsciiIgnoreCase(name, queryLower)
        } else {
            name.indexOf(queryLower, ignoreCase = true)
        }
        if (matchIndex < 0) return -1

        val nameLen = name.length
        val queryLen = queryLower.length
        val dotIndex = if (!isDirectory) name.lastIndexOf('.') else -1
        val stemLen = if (dotIndex > 0) dotIndex else nameLen

        val tierScore = when {
            nameLen == queryLen -> 10_000
            stemLen == queryLen && matchIndex == 0 -> 8_500
            matchIndex == 0 -> 7_000
            matchIndex > 0 && isSearchWordBoundary(name[matchIndex - 1]) -> 5_500
            else -> 4_000
        }
        val coverageBonus = ((queryLen.toFloat() / nameLen.coerceAtLeast(1)) * 500f).toInt()
        val positionPenalty = (matchIndex * 12).coerceAtMost(360)
        val depthPenalty = (depth * 8).coerceAtMost(120)
        return tierScore + coverageBonus - positionPenalty - depthPenalty
    }

    private fun isSearchWordBoundary(c: Char): Boolean =
        c == '_' || c == '-' || c == '.' || c == ' ' || c == '/'

    fun validateSingleEntryName(raw: String): String? {
        if (raw.isEmpty() || raw.isBlank()) return "名称不能为空"
        if (raw == "." || raw == "..") return "名称不能为 . 或 .."
        if (raw.any { it == '/' || it == '\\' || it == '\u0000' }) return "名称含无效字符"
        return null
    }

    fun normalizeNewFileName(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0) return name
        return name.substring(0, dot + 1) + name.substring(dot + 1).lowercase()
    }

    fun hasValidFileExtension(raw: String): Boolean {
        val trimmed = raw.trim()
        val dotIndex = trimmed.lastIndexOf('.')
        return dotIndex > 0 && dotIndex < trimmed.lastIndex && trimmed.substring(dotIndex + 1).isNotBlank()
    }

    fun validateTransferTargetEntries(
        purpose: DirectoryPickerPurpose,
        targetEntries: List<FileNode>,
        sourceParentSegments: List<String>,
        sourceNodes: List<FileNode>,
        targetSegments: List<String>,
        outputName: String? = null,
    ): String? {
        if (sourceNodes.isEmpty()) return "未选择任何对象"

        if (isProjectStorageRoot(targetSegments)) {
            return "请选择项目目录"
        }

        if (purpose == DirectoryPickerPurpose.Move && targetSegments == sourceParentSegments) {
            return "目标目录与原目录相同"
        }

        for (src in sourceNodes) {
            if (src.isDirectory) {
                val srcPath = sourceParentSegments + src.name
                if (isSameOrDescendantPath(srcPath, targetSegments)) {
                    return "目标不能是原目录或其子目录"
                }
            }
        }

        if (purpose == DirectoryPickerPurpose.Compress || purpose == DirectoryPickerPurpose.Extract) {
            return if (targetEntries.any { it.name == outputName }) "目标目录存在同名项" else null
        }

        if (targetEntries.isNotEmpty()) {
            val existingNames = HashSet<String>(targetEntries.size * 2)
            for (entry in targetEntries) existingNames.add(entry.name)
            if (sourceNodes.any { it.name in existingNames }) {
                return "目标目录存在同名项"
            }
        }

        return null
    }

    private fun isSameOrDescendantPath(ancestor: List<String>, candidate: List<String>): Boolean {
        if (candidate.size < ancestor.size) return false
        for (i in ancestor.indices) {
            if (candidate[i] != ancestor[i]) return false
        }
        return true
    }
}
