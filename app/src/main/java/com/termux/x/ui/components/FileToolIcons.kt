package com.termux.x.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.termux.x.R

@Composable
internal fun FluentIcon(resource: Int, color: Color, modifier: Modifier) {
    Icon(painterResource(resource), null, modifier, tint = color)
}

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
fun ReturnRootIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(painterResource(R.drawable.return_root), null, modifier, tint = color)
}

@Composable
fun ReturnUpLevelIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(painterResource(R.drawable.return_up_level), null, modifier, tint = color)
}

@Composable
fun PlusActionIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_add, color, modifier)
}

@Composable
fun SelectAllIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_select_all, color, modifier)
}

@Composable
fun CancelCrossSmallIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_dismiss, color, modifier)
}

@Composable
fun OpCompressIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_folder_zip, color, modifier)
}

@Composable
fun OpExtractIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_archive_arrow_back, color, modifier)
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
    FluentIcon(R.drawable.fluent_folder_move, color, modifier)
}

@Composable
fun OpRenamePencilIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_edit, color, modifier)
}

@Composable
fun OpDeleteTrashIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_delete, color, modifier)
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
    Icon(Icons.Outlined.SwapVert, null, modifier, tint = color)
}

@Composable
fun NotesSearchIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Search, null, modifier, tint = color)
}

@Composable
fun FileFilterIcon(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.Tune, null, modifier, tint = color)
}

@Composable
fun GroupIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_folder_open, color, modifier)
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
