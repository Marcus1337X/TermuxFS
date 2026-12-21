package com.termux.x

import com.termux.x.ui.components.WorkspaceSearch
import com.termux.x.ui.components.compactPropertyPath
import com.termux.x.ui.components.restoredRow
import com.termux.x.ui.editor.CodeLanguageDetector
import com.termux.x.ui.model.*
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class WorkspaceTest {
    private val file = FileNode("a", "a.txt", FileEntryType.File)
    private val folder = FileNode("b", "b", FileEntryType.Folder)

    @Test fun newFilesLowercaseOnlyTheFinalExtension() {
        assertEquals("MyNote.md", FileRules.normalizeNewFileName("MyNote.MD"))
        assertEquals("App.Debug.apk", FileRules.normalizeNewFileName("App.Debug.ApK"))
        assertEquals(".Config.json", FileRules.normalizeNewFileName(".Config.JsOn"))
        assertEquals(".ENV", FileRules.normalizeNewFileName(".ENV"))
        assertEquals("README", FileRules.normalizeNewFileName("README"))
    }

    @Test fun listRestorationTracksTheItemAfterReorderingAndClampsMissingRows() {
        assertEquals(17, restoredRow(index = 4, item = 17, size = 30, columns = 1))
        assertEquals(8, restoredRow(index = 4, item = 17, size = 30, columns = 2))
        assertEquals(4, restoredRow(index = 4, item = -1, size = 18, columns = 2))
        assertEquals(2, restoredRow(index = 12, item = -1, size = 5, columns = 2))
        assertEquals(0, restoredRow(index = 12, item = -1, size = 0, columns = 1))
    }

    @Test fun propertyPathsKeepWholeDirectoriesAsSpaceAllows() {
        val path = "/storage/emulated/0/Documents/TermuxFS/README.md"
        fun atWidth(width: Int) = compactPropertyPath(path) { it.length <= width }
        val expanded = "…/Documents/TermuxFS/README.md"
        assertEquals(path, atWidth(path.length))
        assertEquals(expanded, atWidth(expanded.length))
        assertEquals("…/TermuxFS/README.md", atWidth(expanded.length - 1))
        assertEquals("…/TermuxFS/README.md", atWidth(5))
    }

    @Test fun rootsAreDistinctFromOrdinaryFolders() {
        val items = listOf(file, folder)
        assertEquals(listOf(folder), visibleEntries(projectsRoot, items))
        assertEquals(listOf(file), visibleEntries(notesRoot, items))
        assertEquals(items, visibleEntries(projectsRoot + "b", items))
        assertEquals(items, visibleEntries(emptyList(), items))
    }

    @Test fun specialFoldersAreHiddenOnlyAtHome() {
        val hidden = listOf("project-storage", "editor-storage", "storage").map { folder.copy(id = it, name = it) }
        val ordinary = listOf(folder, file.copy(name = "storage"))
        val items = hidden + ordinary
        assertEquals(ordinary, visibleEntries(emptyList(), items))
        assertEquals(items, visibleEntries(listOf("src"), items))
        val shared = FileRules.toHomeSegments(FileToolSection.SystemStorage, emptyList())
        assertEquals(items, visibleEntries(shared, items))
    }

    @Test fun virtualPathsStayRelativeToTheirOwnRoot() {
        val roots = listOf("/home", "/sdcard", "/project-storage")
        FileToolSection.entries.forEachIndexed { i, section ->
            val path = FileRules.toHomeSegments(section, listOf("src", "a"))
            assertEquals(section, FileRules.sectionOf(path))
            assertEquals(roots[i] + "/src/a", FileRules.toDisplayPath(path))
        }
    }

    @Test fun packageAndArchiveArtworkRecognizesMixedCaseExtensions() {
        for (name in listOf("release.APK", "bundle.apks", "demo.XAPK", "test.apkm", "app.aab", "app.ipa", "app.hap")) {
            assertTrue(FileTypeFilter.isAppPackage(name))
            assertFalse(FileTypeFilter.isArchiveFileName(name))
        }
        for (name in listOf("files.ZIP", "data.tar.gz", "test.7z", "assets.rar", "lib.jar")) {
            assertTrue(FileTypeFilter.isArchiveFileName(name))
            assertFalse(FileTypeFilter.isAppPackage(name))
        }
        assertFalse(FileTypeFilter.isAppPackage("app.apk.txt"))
        assertFalse(FileTypeFilter.isArchiveFileName("zip"))
    }

    @Test fun noteNamesAreReservedWithinTheDestinationGroup() {
        val original = file.copy(id = "X.txt", name = "X.txt")
        val catalog = NoteFiles(listOf(original), emptyMap())
        val work = catalog.Destinations("work", { "" }) {}
        val first = work.reserve("X.txt")
        assertEquals("X.txt", first.last())
        assertNotEquals(notesRoot + "X.txt", first)
        assertEquals(first, notePath(noteId(first)))
        assertEquals("X（1）.txt", work.reserve("X.txt").last())
        val ungrouped = catalog.Destinations("", { "work" }) {}
        assertEquals("X.txt", ungrouped.reserve("X.txt").last())
    }

    @Test fun sameNameNotesKeepSeparateIdentitiesAndRegroupWithoutOverwriting() {
        val original = file.copy(id = "X.txt", name = "X.txt")
        val catalog = NoteFiles(listOf(original), mapOf("other" to listOf(original)))
        val copy = catalog.files.last()
        assertEquals(listOf("X.txt", "other/X.txt"), catalog.files.map { it.id })
        fun groupOf(id: String) = if (id == original.id) "" else "work"
        val ungrouped = catalog.Destinations("", ::groupOf) { error("不需要新目录") }
        assertEquals(notesRoot + listOf("other", "X（1）.txt"), ungrouped.reserve(copy.name, copy))
        val another = catalog.Destinations("another", ::groupOf) { error("不应移动文件") }
        assertEquals(notePath(copy.id), another.reserve(copy.name, copy))
        assertEquals("X（1）.txt", another.reserve(original.name, original).last())
        val state = NotesStoreState(notes = catalog.files.map { NoteItem(it.id, it.name, groupOf(it.id)) })
        assertEquals(2, state.filteredAndSortedNotes("X.txt").size)
        assertEquals(copy.id, state.filteredAndSortedNotes("正文", contentMatches = setOf(copy.id)).single().id)
    }

    @Test fun allIncludesUngroupedAndCustomGroupsInCountsAndSearch() {
        val work = NoteGroup("work", "工作")
        val personal = NoteItem("a", "a.txt")
        val grouped = NoteItem("b", "b.md", work.id)
        val state = NotesStoreState(groups = listOf(work), notes = listOf(personal, grouped), sortOrder = EntrySortOrder.NameAsc)
        assertEquals(listOf("全部", "工作"), state.visibleGroups().map { it.name })
        assertEquals("全部", state.currentGroupName())
        assertEquals(2, state.countForGroup(NoteGroup.All.id))
        assertEquals(1, state.countForGroup(work.id))
        assertEquals(listOf(personal, grouped), state.filteredAndSortedNotes(""))
        assertEquals(listOf(grouped), state.filteredAndSortedNotes("b.md"))
        assertEquals(listOf(grouped), state.filteredAndSortedNotes("正文", contentMatches = setOf(grouped.id)))
        val scoped = state.copy(selectedGroupId = work.id)
        assertEquals(listOf(grouped), scoped.notesInScope(EditSearchScope.InGroup))
        assertEquals(listOf(personal), scoped.filteredAndSortedNotes("a.txt", EditSearchScope.Global))
        assertEquals(listOf(grouped), scoped.filteredAndSortedNotes("", EditSearchScope.Global))
    }

    @Test fun searchWaitsForInputAndNeverRestoresACancelledQuery() = runBlocking {
        var dismissals = 0
        val search = WorkspaceSearch { dismissals++ }
        search.focusChanged(true)
        assertTrue(search.waitingForQuery)
        search.edit("old")
        val pending = launch(start = CoroutineStart.UNDISPATCHED) { search.searchAfterPause() }
        search.edit("new")
        assertTrue(search.waitingForQuery)
        search.searchAfterPause()
        pending.join()
        assertEquals("new", search.query)
        assertEquals(0, dismissals)
        search.edit("")
        assertTrue(search.waitingForQuery)
        search.edit("  README ")
        search.submit()
        assertEquals("README", search.query)
        assertEquals(1, dismissals)
        search.edit("cancel")
        val cancelled = launch(start = CoroutineStart.UNDISPATCHED) { search.searchAfterPause() }
        search.close()
        cancelled.join()
        assertEquals("", search.query)
        assertEquals("", search.draft)
    }

    @Test fun onlyAnExtraBackspaceInTheEmptyFieldExitsSearch() {
        var dismissals = 0
        val search = WorkspaceSearch { dismissals++ }
        search.focusChanged(true)
        search.edit("字")
        assertFalse(search.backspaceOnEmpty())
        search.edit("")
        assertTrue(search.waitingForQuery)
        assertEquals(0, dismissals)
        assertTrue(search.backspaceOnEmpty())
        assertFalse(search.active)
        assertFalse(search.backspaceOnEmpty())
        assertEquals(1, dismissals)
    }

    @Test fun oneTapOpensReadyResultsAndCancelClearsSearch() = runBlocking {
        val search = WorkspaceSearch {}
        var opened = 0
        search.focusChanged(true)
        search.edit("draft")
        search.onResultTap { opened++ }
        assertEquals(0, opened)
        assertTrue(search.waitingForQuery)
        search.searchAfterPause()
        search.onResultTap { opened++ }
        assertEquals(1, opened)
        assertFalse(search.focused)
        assertEquals("draft", search.query)
        search.edit("final")
        search.submit()
        search.onResultTap { opened++ }
        assertEquals(2, opened)
        assertTrue(search.active)
        search.close()
        assertFalse(search.active)
        assertEquals("", search.query)
        search.onResultTap { opened++ }
        assertEquals(3, opened)
    }

    @Test fun fileSearchPublishesEarlyMatchesAndKeepsNestedPaths() = runBlocking {
        val root = FileRules.toHomeSegments(FileToolSection.SystemStorage, listOf("Documents"))
        val batches = searchFiles(root, "  TXT ", FileSearchExcludeMode.ExcludeDirectories, FileTypeFilter.All) { path ->
            if (path == root) listOf(file, folder) else listOf(file)
        }.toList()
        assertEquals(root, batches.first().single().parentHomeSegments)
        assertEquals(setOf(root, root + folder.name), batches.last().map { it.parentHomeSegments }.toSet())
        assertEquals(2, batches.last().distinctBy { it.node.id }.size)
    }

    @Test fun searchRanksFilesBeforeFoldersAndUsesScoreWithinEachKind() {
        val hits = listOf(
            FileSearchHit(folder, emptyList(), "/home", 10000),
            FileSearchHit(file, emptyList(), "/home", 4000),
            FileSearchHit(file.copy(name = "better.txt"), emptyList(), "/home", 7000),
        )
        assertEquals(listOf("better.txt", file.name, folder.name),
            hits.sortedWith(FileRules.SEARCH_HIT_COMPARATOR).map { it.node.name })
    }

    @Test fun projectSearchFindsDeepFilesAndSkipsUnreadableSiblings() = runBlocking {
        val batches = searchFiles(projectsRoot, "记录", FileSearchExcludeMode.None, FileTypeFilter.All) { path ->
            when {
                path == projectsRoot -> listOf(folder.copy(name = "受限"), folder)
                path.last() == "受限" -> throw java.io.IOException()
                path.size < 34 -> listOf(folder)
                else -> listOf(file.copy(name = "记录.md"))
            }
        }.toList()
        assertEquals("记录.md", batches.last().single().node.name)
    }

    @Test fun fileNameSearchRespectsSelectedGroup() {
        val a = NoteItem("a", "a.txt", "work")
        val b = NoteItem("b", "b.md")
        val state = NotesStoreState(notes = listOf(a, b), selectedGroupId = "work")
        assertEquals(listOf(a), state.filteredAndSortedNotes(""))
        assertTrue(state.filteredAndSortedNotes(".md").isEmpty())
        assertEquals(listOf(a), state.filteredAndSortedNotes(".txt"))
        assertEquals(setOf(a, b), state.copy(selectedGroupId = NoteGroup.All.id).filteredAndSortedNotes("").toSet())
    }

    @Test fun terminalOnlyOpensOneProjectFromProjectsTab() {
        val project = folder.copy(name = "项目 A & B", type = FileEntryType.ProjectFolder)
        val tab = FileToolSection.Project
        assertEquals(project.name, FileRules.terminalProject(tab, projectsRoot, listOf(project)))
        assertNull(FileRules.terminalProject(tab, projectsRoot, listOf(project, project.copy(name = "other"))))
        assertNull(FileRules.terminalProject(tab, projectsRoot + project.name, listOf(folder)))
        assertNull(FileRules.terminalProject(tab, projectsRoot, listOf(file)))
        assertNull(FileRules.terminalProject(FileToolSection.Directory, projectsRoot, listOf(project)))
    }

    @Test fun directoryPickerOrderFollowsActiveRoot() {
        val home = FileToolSection.Directory
        val phone = FileToolSection.SystemStorage
        val projects = FileToolSection.Project
        assertEquals(listOf(projects, phone), FileRules.pinnedLocations(home, false, false, true))
        assertEquals(listOf(projects, home), FileRules.pinnedLocations(phone, false, true, true))
        assertTrue(FileRules.pinnedLocations(home, false, false, atStart = false).isEmpty())
        assertTrue(FileRules.pinnedLocations(phone, false, true, atStart = false).isEmpty())
        for (systemRoot in listOf(false, true)) {
            val order = if (systemRoot) listOf(projects, home, phone) else listOf(projects, phone, home)
            assertEquals(order, FileRules.pinnedLocations(projects, false, systemRoot, true))
            assertEquals(order, FileRules.pinnedLocations(home, true, systemRoot, true))
            assertTrue(FileRules.pinnedLocations(home, true, systemRoot, false).isEmpty())
            assertTrue(FileRules.pinnedLocations(projects, false, systemRoot, false).isEmpty())
        }
    }

    @Test fun editorImportsRecognizeTextNamesAndRejectBinaryExtensions() {
        for (name in listOf("笔记.TXT", "index.HTML", "build.gradle.kts", "README", ".env", ".gitignore", "data.yaml", "a.md")) {
            assertTrue(name, CodeLanguageDetector.isTextFile(name))
        }
        for (name in listOf("a.apk", "a.zip", "x.pdf", "a.docx", "a.md.png", "a.mp4", "a.bin", "a.unknown")) {
            assertFalse(name, CodeLanguageDetector.isTextFile(name))
        }
    }

    @Test fun addStartsInOppositeStorageOrAtProjects() {
        assertEquals(FileToolSection.SystemStorage, FileRules.addStart(FileToolSection.Directory))
        assertEquals(FileToolSection.Directory, FileRules.addStart(FileToolSection.SystemStorage))
        assertEquals(FileToolSection.Project, FileRules.addStart(FileToolSection.Project))
    }

    @Test fun conflictsKeepExtensionsAndReserveNamesAcrossTheBatch() {
        val names = EntryNames(listOf("X.txt", "X（2）.txt", "X", "docs.v1", "app.tar.gz", ".env"))
        assertEquals("X（1）.txt", names.reserve("X.txt", false))
        assertEquals("X（3）.txt", names.reserve("X.txt", false))
        assertEquals("X（4）.txt", names.reserve("X（1）.txt", false))
        assertEquals("X.md", names.reserve("X.md", false))
        assertEquals("X（1）", names.reserve("X", true))
        assertEquals("X（2）", names.reserve("X", true))
        assertEquals("docs.v1（1）", names.reserve("docs.v1", true))
        assertEquals("app（1）.tar.gz", names.reserve("app.tar.gz", false))
        assertEquals(".env（1）", names.reserve(".env", false))
        assertEquals("x.txt", names.reserve("x.txt", false))
        val shared = EntryNames(listOf("X.txt"), shared = true)
        assertEquals("x（1）.TXT", shared.reserve("x.TXT", false))
    }

    @Test fun addValidatesTheWholeSelectionBeforeCopying() {
        val phone = FileRules.toHomeSegments(FileToolSection.SystemStorage, emptyList())
        val source = phone + "Downloads"
        val note = listOf("work", "readme.md")
        val target = projectsRoot + "app"
        assertNull(FileRules.additionError(setOf(source, note), target, false))
        assertNull(FileRules.additionError(setOf(source, note), target, true))
        assertNotNull(FileRules.additionError(setOf(source, source + "file"), target, false))
        assertNotNull(FileRules.additionError(setOf(source), phone + listOf("downloads", "src"), false))
        assertNull(FileRules.additionError(setOf(source + "readme.md", note), target, false))
        assertNotNull(FileRules.additionError(setOf(target), emptyList(), true))
        assertNull(FileRules.additionError(setOf(target), emptyList(), false))
    }

    @Test fun transferProtectsProjectRootAndDescendants() {
        for (dest in listOf(projectsRoot, listOf("b", "src"))) {
            assertNotNull(FileRules.validateTransferTargetEntries(DirectoryPickerPurpose.Move,
                emptyList(), listOf(folder), dest))
        }
    }
}
