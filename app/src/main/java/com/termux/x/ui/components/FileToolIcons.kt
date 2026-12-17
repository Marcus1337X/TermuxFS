package com.termux.x.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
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
    FluentIcon(R.drawable.fluent_folder, color, modifier)
}

@Composable
fun ProjectFolderIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_folder_multiple, color, modifier)
}

@Composable
fun FileDocumentIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_document_text, color, modifier)
}

@Composable
fun SystemStorageIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_phone, color, modifier)
}

@Composable
fun HomeHouseIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_home, color, modifier)
}

@Composable
fun GridToggleIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_grid, color, modifier)
}

@Composable
fun ListToggleIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_text_bullet_list, color, modifier)
}

@Composable
fun ChevronRightSmallIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_chevron_right, color, modifier)
}

@Composable
fun ReturnUpLevelIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_arrow_up, color, modifier)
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
    FluentIcon(R.drawable.fluent_info, color, modifier)
}

@Composable
fun OpCopyIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_copy, color, modifier)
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
    FluentIcon(R.drawable.fluent_edit, color, modifier)
}

@Composable
fun NotesSortIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_arrow_sort, color, modifier)
}

@Composable
fun NotesSearchIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_search, color, modifier)
}

@Composable
fun FileFilterIcon(color: Color, modifier: Modifier = Modifier) {
    FluentIcon(R.drawable.fluent_filter, color, modifier)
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
    FluentIcon(
        if (isSelected) R.drawable.fluent_checkmark_circle else R.drawable.fluent_circle,
        if (isSelected) selectedFill else unselectedFill,
        modifier,
    )
}
