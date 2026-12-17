package com.termux.x.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.theme.AppColors

@Composable
internal fun EntryArtwork(type: FileEntryType = FileEntryType.File, iconSize: Dp = 29.dp) {
    val modifier = Modifier.size(iconSize)
    when (type) {
        FileEntryType.File -> FileDocumentIcon(AppColors.OnSurface, modifier)
        FileEntryType.Folder -> FileFolderIcon(AppColors.OnSurface, modifier)
        FileEntryType.ProjectFolder -> ProjectFolderIcon(AppColors.OnSurface, modifier)
    }
}
