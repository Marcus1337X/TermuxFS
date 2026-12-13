package com.termux.x.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun FileFolderIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Folder, null, modifier, tint = color)
}

@Composable
fun ProjectFolderIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.FolderSpecial, null, modifier, tint = color)
}

@Composable
fun FileDocumentIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Description, null, modifier, tint = color)
}

@Composable
fun SystemStorageIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Smartphone, null, modifier, tint = color)
}

@Composable
fun HomeHouseIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Home, null, modifier, tint = color)
}

@Composable
fun GridToggleIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.GridView, null, modifier, tint = color)
}

@Composable
fun ListToggleIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Outlined.ViewList, null, modifier, tint = color)
}

@Composable
fun ChevronRightSmallIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.ChevronRight, null, modifier, tint = color)
}

@Composable
fun ReturnUpLevelIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.SubdirectoryArrowLeft, null, modifier, tint = color)
}

@Composable
fun PlusActionIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Add, null, modifier, tint = color)
}

@Composable
fun SelectAllIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.SelectAll, null, modifier, tint = color)
}

@Composable
fun CancelCrossSmallIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Close, null, modifier, tint = color)
}

@Composable
fun OpCompressIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.FolderZip, null, modifier, tint = color)
}

@Composable
fun OpExtractIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Unarchive, null, modifier, tint = color)
}

@Composable
fun OpInfoIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Info, null, modifier, tint = color)
}

@Composable
fun OpCopyIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.ContentCopy, null, modifier, tint = color)
}

@Composable
fun OpMoveScissorsIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null, modifier, tint = color)
}

@Composable
fun OpRenamePencilIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.DriveFileRenameOutline, null, modifier, tint = color)
}

@Composable
fun OpDeleteTrashIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Delete, null, modifier, tint = color)
}

@Composable
fun EditorGearIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Settings, null, modifier, tint = color)
}

@Composable
fun EditToolIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Edit, null, modifier, tint = color)
}

@Composable
fun NotesSortIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Outlined.Sort, null, modifier, tint = color)
}

@Composable
fun NotesSearchIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Search, null, modifier, tint = color)
}

@Composable
fun FileFilterIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.FilterList, null, modifier, tint = color)
}

@Composable
fun GroupIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.FolderCopy, null, modifier, tint = color)
}

@Composable
fun SelectionCircleIndicator(
    isSelected: Boolean,
    selectedFill: Color,
    unselectedFill: Color,
    modifier: Modifier = Modifier,
) {
    Icon(
        if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
        null, modifier, tint = if (isSelected) selectedFill else unselectedFill,
    )
}
