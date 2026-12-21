package com.termux.x

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.termux.x.ui.components.*
import com.termux.x.ui.editor.CodeEditorOverlay
import com.termux.x.ui.editor.EditorColors
import com.termux.x.ui.editor.EditorPosition
import com.termux.x.ui.editor.EditorLiveSettingsSheet
import com.termux.x.ui.model.*
import com.termux.x.ui.theme.*
import kotlinx.coroutines.*
import java.io.File
import org.json.JSONArray
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppColors.configure(this)
        enableEdgeToEdge()
        setContent {
            TermuxFSTheme {
                var document by remember { mutableStateOf<Document?>(null) }
                Box(Modifier.fillMaxSize().background(if (document == null) AppColors.Surface else EditorColors.SurfaceContainer)) {
                    Box(Modifier.fillMaxSize().systemBarsPadding().displayCutoutPadding()) {
                        CompositionLocalProvider(LocalIndication provides WorkspacePress) {
                            Workspace(document) { document = it }
                        }
                    }
                    if (document != null) {
                        DisposableEffect(window) {
                            val controller = WindowCompat.getInsetsController(window, window.decorView)
                            val previous = controller.isAppearanceLightStatusBars
                            val previousNavigation = controller.isAppearanceLightNavigationBars
                            controller.isAppearanceLightStatusBars = false
                            controller.isAppearanceLightNavigationBars = false
                            onDispose {
                                controller.isAppearanceLightStatusBars = previous
                                controller.isAppearanceLightNavigationBars = previousNavigation
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val RUN_COMMAND_PERMISSION = "com.termux.permission.RUN_COMMAND"

private fun Context.openTermux(directory: String) {
    val launcher = packageManager.getLaunchIntentForPackage("com.termux") ?: error("无法打开 Termux")
    val command = Intent("com.termux.RUN_COMMAND").apply {
        setClassName("com.termux", "com.termux.app.RunCommandService")
        putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/login")
        putExtra("com.termux.RUN_COMMAND_WORKDIR", directory)
        putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
        putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "2")
    }
    checkNotNull(startService(command)) { "无法启动 Termux 服务" }
    startActivity(launcher)
}

private data class Document(val path: List<String>, val text: String, val position: EditorPosition? = null)
private enum class Panel { Add, New, EditorSettings, Groups, Assign, Rename, Delete, Properties, Copy, Move, Archive, Extract, ArchiveTarget, ExtractTarget }

@Composable
private fun Workspace(document: Document?, onDocumentChange: (Document?) -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val prefs = remember { context.getSharedPreferences("workspace", 0) }
    val library = remember { Library(prefs) }
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    var home by remember {
        mutableStateOf(resolver.persistedUriPermissions.firstOrNull {
            it.isReadPermission && it.isWritePermission && Storage.isHome(it.uri)
        }?.uri)
    }
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose {}
    }
    val authorize = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            if (Storage.isHome(uri)) {
                try {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    home = uri
                    revision++
                } catch (e: SecurityException) {
                    message(e.message ?: "无法保存访问权限")
                }
            } else message("请选择 Termux 主目录")
        }
    }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val shared = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Environment.isExternalStorageManager()) pending?.invoke() else message("未授权访问系统存储")
        pending = null
    }
    fun system(action: () -> Unit) {
        if (Environment.isExternalStorageManager()) action() else {
            pending = action
            shared.launch(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName)))
        }
    }

    val storage = remember(home) { Storage(context, home) }
    val thumbnails = remember(storage) { MediaThumbnails(storage) }
    var tab by remember {
        mutableStateOf(ToolsSubTool.entries.firstOrNull { it.name == prefs.getString("active-tab", null) } ?: ToolsSubTool.Files)
    }
    var systemRoot by remember { mutableStateOf(prefs.getBoolean("system-root", false) && Environment.isExternalStorageManager()) }
    val editing = tab == ToolsSubTool.Notes
    val section = when {
        tab == ToolsSubTool.Projects -> FileToolSection.Project
        tab == ToolsSubTool.Files && systemRoot -> FileToolSection.SystemStorage
        else -> FileToolSection.Directory
    }
    val paths = remember {
        mutableStateMapOf<FileToolSection, List<String>>().apply {
            FileToolSection.entries.forEach { key ->
                this[key] = prefs.getString("path-$key", null)?.takeIf { it.isNotEmpty() }?.split('/') ?: emptyList()
            }
        }
    }
    val restoring = remember { paths.filterValues { it.isNotEmpty() }.keys.toMutableSet() }
    val relative = paths[section].orEmpty()
    val path = if (editing) notesRoot else FileRules.toHomeSegments(section, relative)
    var sort by remember(tab, section) {
        mutableStateOf(EntrySortOrder.valueOf(prefs.getString("sort-$tab-$section", "NewestFirst")!!))
    }
    fun order(value: EntrySortOrder) {
        sort = value
        prefs.edit().putString("sort-$tab-$section", value.name).apply()
    }
    var group by remember { mutableStateOf(library.savedGroup()) }
    var filter by remember(section) {
        mutableStateOf(FileTypeFilter.entries.firstOrNull { it.name == prefs.getString("filter-$section", null) } ?: FileTypeFilter.All)
    }
    LaunchedEffect(tab, systemRoot, relative, group, filter) {
        val edit = prefs.edit().putString("active-tab", tab.name).putBoolean("system-root", systemRoot)
            .putString("active-group", group)
        if (!editing) edit.putString("path-$section", relative.joinToString("/")).putString("filter-$section", filter.name)
        edit.apply()
    }
    var selected by remember(tab, path) { mutableStateOf(emptySet<String>()) }
    var entries by remember(path, editing) { mutableStateOf(emptyList<FileNode>()) }
    var loading by remember(path) { mutableStateOf(true) }
    var failure by remember(path) { mutableStateOf<String?>(null) }
    var settings by remember { mutableStateOf(prefs.editorSettings()) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var archiveOutput by remember { mutableStateOf("") }
    var source by remember { mutableStateOf(emptyList<String>()) }
    var targets by remember { mutableStateOf(emptyList<FileNode>()) }
    var busy by remember { mutableStateOf(false) }
    val jobs = rememberCoroutineScope()
    fun runIo(done: () -> Unit = {}, work: () -> Unit) {
        if (busy) return
        busy = true
        jobs.launch {
            try {
                withContext(Dispatchers.IO) { work() }
                done()
                selected = emptySet()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message(e.message ?: "操作失败")
            } finally {
                busy = false
                revision++
            }
        }
    }

    var pendingProject by rememberSaveable { mutableStateOf<String?>(null) }
    fun openProject(project: String) {
        lateinit var directory: String
        runIo({ context.openTermux(directory) }) { directory = storage.terminalDirectory(project) }
    }
    val terminalPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val project = pendingProject
        pendingProject = null
        if (!granted) message("请授予 Termux 命令执行权限")
        else if (project != null) openProject(project)
    }

    LaunchedEffect(storage, section, path, revision, editing) {
        if (home == null && section != FileToolSection.SystemStorage) return@LaunchedEffect
        loading = true
        failure = null
        try {
            entries = withContext(Dispatchers.IO) {
                if (section != FileToolSection.SystemStorage && (path.isEmpty() || path == notesRoot || path == projectsRoot)) storage.initialize()
                if (editing) storage.noteFiles().files else visibleEntries(path, storage.list(path))
            }
            if (!editing) restoring.remove(section)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            entries = emptyList()
            if (!editing && section in restoring && relative.isNotEmpty()) {
                paths[section] = relative.dropLast(1)
            } else {
                restoring.remove(section)
                failure = e.message ?: "无法读取目录"
            }
        } finally {
            loading = false
        }
    }

    fun switchRoot() {
        if (systemRoot) {
            systemRoot = false
            paths[FileToolSection.Directory] = emptyList()
        } else system {
            systemRoot = true
            paths[FileToolSection.SystemStorage] = emptyList()
        }
    }
    var media by remember { mutableStateOf<MediaGallery?>(null) }
    var pdf by remember { mutableStateOf<List<String>?>(null) }
    fun clearReader() {
        prefs.edit().remove("reader-path").apply()
    }
    LaunchedEffect(storage) {
        if (home == null) return@LaunchedEffect
        val saved = prefs.getString("reader-path", null) ?: return@LaunchedEffect
        val parts = JSONArray(saved)
        val file = List(parts.length()) { parts.getString(it) }
        busy = true
        try {
            if (file.last().endsWith(".pdf", true)) {
                pdf = file
            } else if (prefs.getBoolean("reader-media", false)) {
                val parent = file.dropLast(1)
                val items = withContext(Dispatchers.IO) {
                    val nodes = storage.list(parent)
                    val gallery = if (editing) {
                        val notes = library.snapshot(storage.noteFiles().files, group, sort)
                        notes.filteredAndSortedNotes("").mapNotNull { it.mediaEntry() }
                    } else {
                        FileRules.sortNodes(nodes.filter(filter::matches), sort).mapNotNull { it.mediaEntry(parent) }
                    }
                    val candidates = if (gallery.any { it.path == file }) gallery else {
                        nodes.filter { it.name == file.last() }.mapNotNull { it.mediaEntry(parent) }
                    }
                    candidates.filter { !it.path.last().endsWith(".ts", true) || storage.binaryInput(it.path).use(::isTransportStream) }
                }
                val index = items.indexOfFirst { it.path == file }
                check(index >= 0)
                media = MediaGallery(items, index, prefs.getInt("reader-time", 0))
            } else {
                val text = withContext(Dispatchers.IO) { storage.read(file) }
                val position = EditorPosition(
                    prefs.getInt("reader-top", 0), prefs.getFloat("reader-y", 0f),
                    prefs.getInt("reader-x", 0), prefs.getInt("reader-cursor", 0),
                )
                onDocumentChange(Document(file, text, position))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            clearReader()
            message("无法恢复上次打开的文件")
        } finally {
            busy = false
        }
    }
    fun openText(file: List<String>) {
        var text = ""
        runIo({ onDocumentChange(Document(file, text)) }) { text = storage.read(file) }
    }
    var stagedApk by rememberSaveable { mutableStateOf<String?>(null) }
    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        stagedApk?.let { File(context.cacheDir, "install/$it").delete() }
        stagedApk = null
    }
    fun action(next: Panel, parent: List<String>, nodes: List<FileNode>) {
        source = parent
        targets = nodes
        panel = next
    }
    fun open(file: List<String>, gallery: List<MediaEntry>) {
        val name = file.last()
        if (name.endsWith(".pdf", ignoreCase = true)) {
            pdf = file
            return
        }
        if (name.endsWith(".apk", ignoreCase = true)) {
            lateinit var apk: File
            runIo({
                stagedApk = apk.name
                try {
                    installer.launch(ApkProvider.installIntent(context, apk))
                } catch (e: ActivityNotFoundException) {
                    apk.delete()
                    stagedApk = null
                    message("未找到安装程序")
                }
            }) {
                apk = ApkProvider.prepare(context, storage, file)
            }
            return
        }
        if (FileTypeFilter.isArchiveFileName(name)) {
            if (FileRules.opensExtractionDialog(name)) {
                action(Panel.Extract, file.dropLast(1), listOf(FileNode(name, name, FileEntryType.File)))
            } else {
                message("不支持此压缩格式")
            }
            return
        }
        if (gallery.isEmpty()) {
            openText(file)
            return
        }
        if (gallery.none { it.path.last().endsWith(".ts", true) }) {
            media = MediaGallery(gallery, gallery.indexOfFirst { it.path == file })
            return
        }
        var filtered = emptyList<MediaEntry>()
        var text: String? = null
        runIo({
            val source = text
            if (source != null) onDocumentChange(Document(file, source))
            else media = MediaGallery(filtered, filtered.indexOfFirst { it.path == file })
        }) {
            filtered = gallery.filter { entry ->
                !entry.path.last().endsWith(".ts", true) || storage.binaryInput(entry.path).use(::isTransportStream)
            }
            if (filtered.none { it.path == file }) text = storage.read(file)
        }
    }
    val state = remember(entries, group, sort, revision, editing) {
        if (editing) library.snapshot(entries, group, sort) else NotesStoreState()
    }
    fun noteAction(next: Panel, notes: List<NoteItem>) {
        val ids = notes.mapTo(hashSetOf()) { it.id }
        action(next, notesRoot, entries.filter { it.id in ids })
    }
    fun targetPath(item: FileNode) = if (source == notesRoot) notePath(item.id) else source + item.name
    var addTarget by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    fun startAdd() {
        val destination = ArrayList(path)
        if (!editing && FileRules.addStart(section) == FileToolSection.SystemStorage) {
            system { addTarget = destination }
        } else addTarget = destination
    }
    val dismiss = { panel = null; addTarget = null }
    val extract = panel == Panel.Extract || panel == Panel.ExtractTarget
    fun saveArchive(destination: List<String>, name: String) {
        dismiss()
        runIo({ message(if (extract) "已解压" else "已压缩") }) {
            storage.archive(source, targets, destination, name, extract)
        }
    }

    if (home == null || (failure != null && relative.isEmpty() && section == FileToolSection.Directory)) {
        Column(Modifier.fillMaxSize().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            ProjectFolderIcon(MaterialTheme.colorScheme.primary, Modifier.size(68.dp))
            Spacer(Modifier.height(20.dp))
            Text("TermuxFS", style = MaterialTheme.typography.headlineMedium, color = AppColors.OnSurface)
            Text(failure ?: "从侧栏选择 Termux 主目录", Modifier.padding(vertical = 20.dp), color = AppColors.OnSurfaceVariant)
            PressSurface(Modifier, ButtonDefaults.shape) { modifier, interaction ->
                Button(onClick = { authorize.launch(null) }, modifier = modifier, interactionSource = interaction) {
                    Text("授权 Termux 主目录")
                }
            }
        }
        return
    }

    var listHeightPx by remember { mutableIntStateOf(0) }
    val dockHeightPx = with(LocalDensity.current) { workspaceDockHeightPx() }
    val listModifier = Modifier.onGloballyPositioned { list ->
        val page = list.parentLayoutCoordinates ?: return@onGloballyPositioned
        listHeightPx = (page.size.height - list.positionInParent().y.roundToInt() - dockHeightPx).coerceAtLeast(0)
    }
    BackHandler(selected.isNotEmpty()) { selected = emptySet() }
    CompositionLocalProvider(LocalThumbnails provides thumbnails) {
        if (editing) {
            NotesToolScreen(
                state, selected, { selected = it }, { tab = it }, ::order,
                { notes, q -> storage.searchContent(notes, q) { message("$it 个文件无法搜索正文") } },
                ::open, { panel = Panel.New }, ::startAdd, { panel = Panel.Groups },
                { noteAction(Panel.Rename, listOf(it)) }, { noteAction(Panel.Assign, it) },
                { noteAction(Panel.Copy, it) }, { noteAction(Panel.Delete, it) }, 0.dp,
                listModifier = listModifier,
                onEditorSettings = { panel = Panel.EditorSettings },
                onProperties = { noteAction(Panel.Properties, listOf(it)) },
            )
            if (failure != null) Text(failure!!, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        } else {
            FileToolScreen(
                section, revision, entries, loading, failure, storage::list, relative, sort, filter, selected,
                ::switchRoot, { paths[section] = it },
                { paths[section] = if (section == FileToolSection.Directory) it else it.drop(1) },
                ::order, { filter = it }, { selected = it }, { tab = it },
                ::open, { panel = Panel.New }, ::startAdd,
                { op, parent, nodes -> action(Panel.valueOf(op.name), parent, nodes) }, 0.dp,
                listModifier = listModifier,
                onOpenTerminal = { project ->
                    if (context.checkSelfPermission(RUN_COMMAND_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
                        openProject(project)
                    } else {
                        pendingProject = project
                        terminalPermission.launch(RUN_COMMAND_PERMISSION)
                    }
                },
            )
        }
    }

    when (if (addTarget != null) Panel.Add else panel) {
        Panel.New -> if (editing) {
            CreateNoteSheet({}, dismiss) { name ->
                dismiss()
                lateinit var created: List<String>
                runIo({
                    library.assign(listOf(noteId(created)), group)
                    onDocumentChange(Document(created, ""))
                }) {
                    created = library.destinations(storage, group).reserve(name)
                    storage.create(created, false)
                }
            }
        } else CreateFileEntryModal(path == projectsRoot, {}, dismiss) { name, type ->
            dismiss()
            runIo { storage.createNew(path, name, type != FileEntryType.File) }
        }
        Panel.EditorSettings -> EditorLiveSettingsSheet(
            prefs = settings,
            onUpdate = { settings = it; prefs.saveEditor(it) },
            onDismiss = dismiss,
        )
        Panel.Groups -> NotesGroupManagerSheet(
            state, { group = it; dismiss() },
            { library.nameGroup(it); revision++ },
            { id, name -> library.nameGroup(name, id); revision++ },
            { id, _ ->
                runIo({
                    if (group == id) group = NoteGroup.DEFAULT_ID
                    message("已删除分组")
                }) { library.removeGroup(storage, id) }
            }, {}, {}, dismiss
        )
        Panel.Assign -> MoveNotesGroupSheet(state.groups, targets.size, { id ->
            dismiss()
            runIo { library.regroup(storage, targets.mapTo(hashSetOf()) { it.id }, id) }
        }, dismiss)
        Panel.Rename -> FileRenameDialog(targets.single(), {}, dismiss) { name ->
            dismiss()
            val item = targets.single()
            runIo {
                if (source == notesRoot) library.renameNote(storage, item, name)
                else storage.rename(source + item.name, name)
            }
        }
        Panel.Delete -> FileDeleteConfirmDialog(targets, null, dismiss) {
            dismiss()
            runIo {
                for (item in targets) {
                    storage.delete(targetPath(item))
                    if (source == notesRoot) library.assign(listOf(item.id), NoteGroup.DEFAULT_ID)
                }
            }
        }
        Panel.Properties -> CompositionLocalProvider(LocalThumbnails provides thumbnails) {
            FilePropertiesSheet(targets.single(), targetPath(targets.single()).dropLast(1), onDismiss = dismiss)
        }
        Panel.Archive, Panel.Extract -> {
            val choose = FileRules.isProjectStorageRoot(source) || editing
            val siblings by produceState<Set<String>?>(null, source, extract) {
                try {
                    value = if (extract || choose) emptySet() else withContext(Dispatchers.IO) {
                        storage.list(source).mapTo(hashSetOf()) { it.name }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    dismiss()
                    message(e.message ?: "无法读取目录")
                }
            }
            siblings?.let { names ->
                ArchiveDialog(
                    targets, extract, choose, names, FileRules.sectionOf(source) == FileToolSection.SystemStorage,
                    onCurrent = { saveArchive(source, it) },
                    onChooseDirectory = {
                        archiveOutput = it
                        panel = if (extract) Panel.ExtractTarget else Panel.ArchiveTarget
                    },
                    onDismiss = dismiss,
                )
            }
        }
        Panel.Add, Panel.Copy, Panel.Move, Panel.ArchiveTarget, Panel.ExtractTarget -> {
            val destination = addTarget
            val move = panel == Panel.Move
            val archive = panel == Panel.ArchiveTarget || panel == Panel.ExtractTarget
            val purpose = when {
                destination != null -> DirectoryPickerPurpose.Add
                move -> DirectoryPickerPurpose.Move
                !archive -> DirectoryPickerPurpose.Copy
                extract -> DirectoryPickerPurpose.Extract
                else -> DirectoryPickerPurpose.Compress
            }
            TargetDirectoryPickerSheet(
                purpose, if (archive) archiveOutput else null, revision,
                { withContext(Dispatchers.IO) { storage.list(it) } }, section, editing, systemRoot, ::system, destination ?: source, targets,
                isTypeScript = { file ->
                    withContext(Dispatchers.IO) { !storage.binaryInput(file).use(::isTransportStream) }
                },
                onAdd = { paths, removeOriginals ->
                    val dest = checkNotNull(destination)
                    check(path == dest) { "目标目录已更改" }
                    val result = withContext(Dispatchers.IO) {
                        val destinationForNote = if (editing) library.destinations(storage, group) else null
                        storage.add(paths, dest, removeOriginals, destinationForNote)
                    }
                    if (editing) library.assign(result.ids, group)
                    revision++
                    dismiss()
                    message(result.warning ?: "已添加 ${paths.size} 项")
                },
                listHeightPx = listHeightPx,
                onCreateFolderAt = { parent, name -> withContext(Dispatchers.IO) { storage.createNew(parent, name, true) } },
                onConfirmTarget = { dest ->
                    if (archive) {
                        saveArchive(dest, archiveOutput)
                        return@TargetDirectoryPickerSheet
                    }
                    dismiss()
                    runIo({ message(if (move) "已移动" else "已复制") }) {
                        val names = storage.namesAt(dest)
                        for (item in targets) {
                            storage.transfer(targetPath(item), dest, move, names)
                            if (move && source == notesRoot) library.assign(listOf(item.id), NoteGroup.DEFAULT_ID)
                        }
                    }
                },
                onRequestShowImeWindowMode = {}, onLockImeHidden = {}, onDismiss = dismiss
            )
        }
        null -> Unit
    }
    if (busy) androidx.compose.ui.window.Dialog(onDismissRequest = {}) { CircularProgressIndicator() }
    pdf?.let { file ->
        val savedPath = remember(file) { JSONArray(file).toString() }
        val pageKey = "pdf-page:$savedPath"
        PdfViewer(
            storage, file, remember(file) { prefs.getInt(pageKey, 0) },
            onPause = { page ->
                prefs.edit().putString("reader-path", savedPath).putInt(pageKey, page).apply()
            },
            onClose = { page ->
                if (page != null) prefs.edit().putInt(pageKey, page).apply()
                clearReader()
                pdf = null
            },
        )
    }
    media?.let { gallery ->
        MediaViewer(storage, thumbnails, gallery, onPause = { path, time ->
            prefs.edit().putString("reader-path", JSONArray(path).toString()).putBoolean("reader-media", true)
                .putInt("reader-time", time).apply()
        }, onClose = { clearReader(); media = null }, onEdit = { file ->
            clearReader()
            media = null
            openText(file)
        })
    }
    document?.let { file ->
        CodeEditorOverlay(file.path.joinToString("/"), storage, file.path, file.path.last(), file.text, settings,
            {}, {},
            { text -> withContext(Dispatchers.IO) { storage.write(file.path, text) } },
            { clearReader(); onDocumentChange(null); revision++ },
            file.position,
            { position ->
                prefs.edit().putString("reader-path", JSONArray(file.path).toString()).putBoolean("reader-media", false)
                    .putInt("reader-top", position.offset).putFloat("reader-y", position.screenY)
                    .putInt("reader-x", position.horizontal).putInt("reader-cursor", position.cursor).apply()
            })
    }
}

