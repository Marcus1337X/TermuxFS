package com.termux.x.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.termux.x.ui.model.FileViewMode

@Composable
internal fun rememberViewMode(section: String): MutableState<FileViewMode> {
    val prefs = LocalContext.current.getSharedPreferences("workspace", 0)
    val mode = remember(section) {
        mutableStateOf(if (prefs.getBoolean("grid-$section", false)) FileViewMode.Grid else FileViewMode.List)
    }
    LaunchedEffect(section, mode.value) {
        prefs.edit().putBoolean("grid-$section", mode.value == FileViewMode.Grid).apply()
    }
    return mode
}

internal fun restoredRow(index: Int, item: Int, size: Int, columns: Int): Int =
    if (size == 0) 0 else if (item >= 0) item / columns else index.coerceIn(0, (size - 1) / columns)

@Composable
internal fun <T> rememberListingPosition(
    section: String,
    location: String,
    mode: FileViewMode,
    searching: Boolean,
    entries: List<T>,
    id: (T) -> String,
): LazyListState {
    val prefs = LocalContext.current.getSharedPreferences("workspace", 0)
    val columns = if (mode == FileViewMode.Grid) 2 else 1
    val prefix = "list-$section"
    val state = remember(prefix, location, columns, searching, entries.isEmpty()) {
        if (searching || entries.isEmpty() || prefs.getString("$prefix-location", null) != location) {
            LazyListState()
        } else {
            val name = prefs.getString("$prefix-name", null)
            val item = entries.indexOfFirst { id(it) == name }
            val row = restoredRow(prefs.getInt("$prefix-row", 0), item, entries.size, columns)
            LazyListState(row, if (prefs.getInt("$prefix-columns", 1) == columns) prefs.getInt("$prefix-offset", 0) else 0)
        }
    }
    if (!searching && entries.isNotEmpty()) key(state) {
        val current by rememberUpdatedState(entries)
        LifecycleResumeEffect(state) {
            onPauseOrDispose {
                val row = state.firstVisibleItemIndex
                val first = current.getOrNull(row * columns) ?: return@onPauseOrDispose
                prefs.edit().putString("$prefix-location", location)
                    .putString("$prefix-name", id(first)).putInt("$prefix-row", row)
                    .putInt("$prefix-columns", columns).putInt("$prefix-offset", state.firstVisibleItemScrollOffset).apply()
            }
        }
    }
    return state
}
