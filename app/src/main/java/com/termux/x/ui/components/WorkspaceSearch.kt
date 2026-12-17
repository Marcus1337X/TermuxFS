package com.termux.x.ui.components

import android.view.inputmethod.InputConnectionWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.R
import com.termux.x.ui.theme.AppColors
import kotlinx.coroutines.delay

internal class WorkspaceSearch(private val hideKeyboard: () -> Unit) {
    val focus = FocusRequester()
    var focused by mutableStateOf(false)
        private set
    private var inputMode by mutableStateOf(false)
    var draft by mutableStateOf("")
        private set
    var query by mutableStateOf("")
        private set
    val active get() = inputMode || draft.isNotEmpty()
    val waitingForQuery get() = active && query.isEmpty()

    fun focusChanged(value: Boolean) {
        focused = value
        if (value) inputMode = true
    }

    fun onResultTap(open: () -> Unit) {
        if (waitingForQuery) return
        if (inputMode) submit()
        open()
    }

    fun edit(text: String) {
        draft = text
        query = ""
    }

    fun submit() {
        if (draft.isBlank()) return
        query = draft.trim()
        inputMode = false
        focused = false
        hideKeyboard()
    }

    suspend fun searchAfterPause() {
        val text = draft
        if (text.isBlank() || query.isNotEmpty()) return
        delay(350L)
        if (draft == text && query.isEmpty()) query = text.trim()
    }

    fun backspaceOnEmpty(): Boolean {
        if (!focused || draft.isNotEmpty()) return false
        close()
        return true
    }

    fun close() {
        inputMode = false
        focused = false
        edit("")
        hideKeyboard()
    }
}

@Composable
internal fun rememberWorkspaceSearch(key: Any): WorkspaceSearch {
    val manager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(key, manager, keyboard) {
        WorkspaceSearch {
            manager.clearFocus(force = true)
            keyboard?.hide()
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun WorkspaceSearchField(
    search: WorkspaceSearch,
    label: String,
    clearSelection: () -> Unit,
    scope: @Composable RowScope.() -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(search, search.draft) { search.searchAfterPause() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = WorkspaceMargin).height(44.dp)
            .explorerField(search.focused)
            .clickable(remember { MutableInteractionSource() }, null) {
                search.focus.requestFocus()
                keyboard?.show()
            }
            .padding(start = WorkspaceInset, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WorkspaceIconSlot { NotesSearchIcon(AppColors.OnSurfaceVariant, Modifier.size(26.dp)) }
        val interceptor = remember(search) {
            PlatformTextInputInterceptor { request, next ->
                next.startInputMethod { info ->
                    object : InputConnectionWrapper(request.createInputConnection(info), false) {
                        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
                            (beforeLength > 0 && afterLength == 0 && search.backspaceOnEmpty()) ||
                                super.deleteSurroundingText(beforeLength, afterLength)

                        override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean =
                            (beforeLength > 0 && afterLength == 0 && search.backspaceOnEmpty()) ||
                                super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
                    }
                }
            }
        }
        InterceptPlatformTextInput(interceptor) {
            BasicTextField(
                value = search.draft,
                onValueChange = {
                    search.edit(it)
                    clearSelection()
                },
                modifier = Modifier.weight(1f).focusRequester(search.focus)
                    .onPreviewKeyEvent {
                        it.type == KeyEventType.KeyDown && it.key == Key.Backspace && search.backspaceOnEmpty()
                    }
                    .semantics { contentDescription = label }
                    .onFocusChanged {
                        search.focusChanged(it.isFocused)
                        if (it.isFocused) clearSelection()
                    },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search.submit() }),
                textStyle = TextStyle(
                    color = AppColors.OnSurface,
                    fontFamily = AppColors.UiFontFamily,
                    fontSize = 14.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                cursorBrush = SolidColor(AppColors.Primary),
            )
        }
        Spacer(Modifier.width(6.dp))
        scope()
    }
}

@Composable
internal fun SearchCapsule(search: WorkspaceSearch) {
    if (!search.active) return
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val ime = WindowInsets.ime.getBottom(density)
    val navigation = WindowInsets.navigationBars.getBottom(density)
    val resting = sheetRestingLift(LocalConfiguration.current.screenHeightDp) +
        UnifiedSheetTokens.DialogLift + UnifiedSheetTokens.BottomPadding
    val bottom = maxOf(resting, with(density) { (ime - navigation).toDp() } + 12.dp)
    Box(Modifier.fillMaxSize().padding(bottom = bottom), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.height(UnifiedSheetTokens.ActionButtonHeight)
                .shadow(5.dp, CircleShape).clip(CircleShape)
                .background(AppColors.SurfaceContainer).border(1.dp, AppColors.DockOutline, CircleShape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchKey("取消", search::close) { tint, size -> CancelCrossSmallIcon(tint, size) }
            DockDivider()
            SearchKey("清除", {
                search.edit("")
                search.focus.requestFocus()
                keyboard?.show()
            }) { tint, size -> FluentIcon(R.drawable.fluent_eraser, tint, size) }
            DockDivider()
            SearchKey("搜索", search::submit, enabled = search.draft.isNotBlank()) { tint, size ->
                NotesSearchIcon(tint, size)
            }
        }
    }
}

@Composable
private fun SearchKey(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    DockItem(
        label = label,
        tint = if (enabled) AppColors.OnSurface else AppColors.OnSurface.copy(alpha = 0.38f),
        modifier = Modifier.width(64.dp).fillMaxHeight().clickable(
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        ),
        icon = icon,
    )
}
