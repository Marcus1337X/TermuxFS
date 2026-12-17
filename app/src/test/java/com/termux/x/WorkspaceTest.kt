package com.termux.x

import com.termux.x.ui.components.WorkspaceSearch
import com.termux.x.ui.components.compactPropertyPath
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

    @Test fun ungroupedIsDefaultAndGlobalSearchIncludesCustomGroups() {
        val work = NoteGroup("work", "工作")
        val personal = NoteItem("a", "a.txt")
        val grouped = NoteItem("b", "b.md", work.id)
        val state = NotesStoreState(groups = listOf(work), notes = listOf(personal, grouped))
        assertEquals(listOf("未分组", "工作"), state.visibleGroups().map { it.name })
        assertEquals("未分组", state.currentGroupName())
        assertEquals(listOf(personal), state.filteredAndSortedNotes(""))
        assertEquals(listOf(grouped), state.filteredAndSortedNotes("b.md", searchScope = EditSearchScope.Global))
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

    @Test fun singleTapDismissesSearchAndOrdinaryEntriesStillOpen() = runBlocking {
        val search = WorkspaceSearch {}
        var opened = 0
        search.focusChanged(true)
        search.focusChanged(false)
        search.onEntryTap { opened++ }
        assertFalse(search.active)
        assertEquals(0, opened)

        search.focusChanged(true)
        search.edit("draft")
        search.searchAfterPause()
        search.onEntryTap { opened++ }
        assertFalse(search.active)
        assertEquals("", search.query)
        assertEquals(0, opened)

        search.edit("final")
        search.submit()
        search.onEntryTap { opened++ }
        assertFalse(search.active)
        assertEquals(0, opened)
        search.onEntryTap { opened++ }
        assertEquals(1, opened)
    }

    @Test fun openingAResultRequiresAReadyQueryDuringSearch() = runBlocking {
        val search = WorkspaceSearch {}
        var opened = 0
        search.focusChanged(true)
        search.edit("draft")
        search.openResult { opened++ }
        assertEquals(0, opened)
        search.focusChanged(true)
        search.edit("draft")
        search.searchAfterPause()
        search.openResult { opened++ }
        assertEquals(1, opened)
        assertFalse(search.focused)
        search.edit("final")
        search.submit()
        search.openResult { opened++ }
        assertEquals(2, opened)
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
        assertEquals(listOf(b), state.copy(selectedGroupId = "").filteredAndSortedNotes(""))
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
        assertEquals(listOf(phone, projects), FileRules.pinnedLocations(home, false, false, true))
        assertEquals(listOf(home, projects), FileRules.pinnedLocations(phone, false, true, true))
        assertTrue(FileRules.pinnedLocations(home, false, false, atStart = false).isEmpty())
        assertTrue(FileRules.pinnedLocations(phone, false, true, atStart = false).isEmpty())
        for (systemRoot in listOf(false, true)) {
            val order = if (systemRoot) listOf(home, phone) else listOf(phone, home)
            assertEquals(order, FileRules.pinnedLocations(projects, false, systemRoot, true))
            assertEquals(order + projects, FileRules.pinnedLocations(home, true, systemRoot, true))
            assertTrue(FileRules.pinnedLocations(projects, false, systemRoot, false).isEmpty())
        }
    }

    @Test fun transferProtectsProjectRootAndDescendants() {
        for (dest in listOf(projectsRoot, listOf("b", "src"))) {
            assertNotNull(FileRules.validateTransferTargetEntries(DirectoryPickerPurpose.Move,
                emptyList(), emptyList(), listOf(folder), dest))
        }
    }
}
