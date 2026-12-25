package com.pegrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pegrow.app.R

@Composable
fun MainScreen(vm: MainViewModel, accent: Color) {
    val colors = LocalDotColors.current
    val focus = LocalFocusManager.current
    // 名前と色の画面。null は閉じている。空の文字は、足すとき。ほかは直すリストの id
    var editingList by rememberSaveable { mutableStateOf<String?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.paper)
            // 下はナビゲーションとキーボードの大きいほう。タブはキーボードの上に乗る
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        AppBar(
            vm.current.name,
            hasDone = vm.current.items.any { it.done },
            canDelete = vm.book.lists.size > 1,
            onNameAndColor = { editingList = vm.current.id },
            onRemoveDone = vm::removeDone,
            onDeleteList = { vm.deleteList(vm.current.id) },
            onSettings = {
                // 設定の画面にキーボードを持ち越さない
                focus.clearFocus()
                vm.openSettings()
            },
        )
        // ここには点を敷かない。スクロールしても残る
        Spacer(Modifier.height(12.dp))
        Box(Modifier.weight(1f)) {
            ListPane(vm, accent, Modifier.fillMaxSize())
            vm.removed?.let {
                RemovedBar(it, vm::undoRemove, vm::dismissRemoved, Modifier.align(Alignment.BottomCenter))
            }
        }
        TabBar(vm.book.lists, vm.current.id, vm.colorStyle, vm::select, onAdd = { editingList = "" })
    }

    val target = editingList ?: return
    val list = vm.book.list(target)
    if (target.isNotEmpty() && list == null) return
    ListDialog(
        initialName = list?.name.orEmpty(),
        initialColor = list?.color ?: vm.book.nextColor(),
        focusName = list == null,
        style = vm.colorStyle,
        onDecide = { name, color ->
            editingList = null
            if (list == null) vm.addList(name, color) else vm.updateList(list.id, name, color)
        },
        onDismiss = { editingList = null },
    )
}

/** 上の、今のリストの名前と「⋮」 */
@Composable
private fun AppBar(
    title: String,
    hasDone: Boolean,
    canDelete: Boolean,
    onNameAndColor: () -> Unit,
    onRemoveDone: () -> Unit,
    onDeleteList: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = LocalDotColors.current
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(start = 20.dp + SIDE_INSET, end = 6.dp + SIDE_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 名前を押しても「名前と色」を開く。押せるのは名前の幅だけ
        Box(Modifier.weight(1f)) {
            Text(
                title,
                color = colors.ink,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clickable(onClickLabel = stringResource(R.string.name_and_color), onClick = onNameAndColor)
                    .heightIn(min = 48.dp)
                    .wrapContentHeight(),
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(DotIcons.More, contentDescription = stringResource(R.string.menu), tint = colors.sub)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.name_and_color)) },
                    onClick = {
                        menu = false
                        onNameAndColor()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.clear_done)) },
                    enabled = hasDone,
                    onClick = {
                        menu = false
                        onRemoveDone()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete_list)) },
                    enabled = canDelete,
                    onClick = {
                        menu = false
                        onDeleteList()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.settings)) },
                    onClick = {
                        menu = false
                        onSettings()
                    },
                )
            }
        }
    }
}
