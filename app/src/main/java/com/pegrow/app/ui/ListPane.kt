package com.pegrow.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.pegrow.app.R
import kotlinx.coroutines.flow.first

// 項目の id は文字なので、数にすれば重ならない
private const val ADD_KEY = 0
private const val CLEAR_KEY = 1

/** 今のリスト。点の方眼は、この中だけに敷く */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ListPane(vm: MainViewModel, accent: Color, modifier: Modifier = Modifier) {
    val colors = LocalDotColors.current
    val density = LocalDensity.current
    val grid = remember(density) { Grid.of(density.density, with(density) { ITEM_FONT.toPx() }) }
    val list = vm.current
    val items = list.items
    // 起動したときは、末尾の「+」の行が見える位置から始める
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = items.size)
    val reorder = rememberReorderState(
        listState,
        isItem = { key -> key != ADD_KEY && key != CLEAR_KEY },
        move = vm::move,
        maxStep = with(density) { 12.dp.toPx() },
    )

    FollowPosition(vm, listState, list.id, items.size)

    // 末尾の行に打つときは、キーボードが出る間も、いちばん下（「チェック済みを削除」まで）を見せる
    var addFocused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(density)
    LaunchedEffect(keyboardHeight) {
        val last = listState.layoutInfo.totalItemsCount - 1
        if (addFocused && keyboardHeight > 0 && last >= 0) listState.scrollToItem(last)
    }

    val editingId = vm.editing?.itemId
    LaunchedEffect(editingId) {
        // 直す行が画面の外にできたとき（改行で下に足したとき）は、見える所まで送る
        val index = items.indexOfFirst { it.id == editingId }.takeIf { it >= 0 }
            ?: vm.current.items.indexOfFirst { it.id == editingId }
        if (index < 0) return@LaunchedEffect
        val info = listState.layoutInfo
        val row = info.visibleItemsInfo.firstOrNull { it.index == index }
        val bottom = info.viewportEndOffset - info.afterContentPadding
        if (row == null || row.offset + row.size > bottom || row.offset < 0) {
            listState.scrollToItem(index, -maxOf(0, bottom - grid.rowHeight(1)))
        }
    }

    val overscroll = rememberOverscrollEffect()
    Box(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            // 端の引っぱりで、文字と点が一緒に動くようにする
            .overscroll(overscroll)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // スクロールしているときだけ、上の端をぼかす
                if (listState.canScrollBackward) {
                    val height = grid.cell.toFloat()
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = height),
                        size = Size(size.width, height),
                        blendMode = BlendMode.DstIn,
                    )
                }
            }
            .dotGrid(grid.cell, { listState.firstVisibleItemScrollOffset }, colors.dot(accent), colors)
            // 行やボタンのない空いた所を押しても、末尾の行ですぐ書ける
            .pointerInput(Unit) { detectTapGestures { vm.requestAddFocus() } },
    ) {
        val toggleLabel = stringResource(R.string.toggle_done)
        val deleteLabel = stringResource(R.string.delete)
        LazyColumn(
            state = listState,
            overscrollEffect = overscroll?.withoutVisualEffect(),
            contentPadding = PaddingValues(bottom = with(density) { grid.cell.toDp() }),
            modifier = Modifier.fillMaxSize().reorderable(reorder),
        ) {
            items(items, key = { it.id }) { item ->
                val dragging = reorder.draggingKey == item.id
                val editing = vm.editing?.takeIf { it.itemId == item.id }?.value
                val place = if (dragging) {
                    val shape = RoundedCornerShape(10.dp)
                    Modifier
                        .zIndex(1f)
                        .graphicsLayer {
                            translationY = reorder.translation(item.id)
                            translationX = 6.dp.toPx()
                            scaleX = 1.02f
                            scaleY = 1.02f
                            shadowElevation = 6.dp.toPx()
                            this.shape = shape
                        }
                        .background(colors.lift, shape)
                } else {
                    Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                }
                ItemRow(
                    item = item,
                    editing = editing,
                    grid = grid,
                    accent = accent,
                    lifted = dragging,
                    // 直している行と、並べ替えの間は、横に払えない
                    swipeEnabled = editing == null && reorder.draggingKey == null,
                    toggleLabel = toggleLabel,
                    deleteLabel = deleteLabel,
                    onToggle = { vm.toggle(item.id) },
                    onDelete = { vm.delete(item.id) },
                    onStartEdit = { at -> vm.startEdit(item.id, at) },
                    onChange = { vm.changeEdit(item.id, it) },
                    onEnter = { vm.enterInEdit(item.id) },
                    onFocusLost = { vm.endEdit(item.id) },
                    modifier = place,
                )
            }
            item(key = ADD_KEY) {
                AddRow(vm, grid, accent, { addFocused = it }, Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null))
            }
            if (items.any { it.done }) {
                item(key = CLEAR_KEY) {
                    ClearRow(grid, vm::removeDone)
                }
            }
        }
    }
}

/** リストを切り替えたときや、項目を足したときに、表示の位置を合わせる */
@Composable
private fun FollowPosition(vm: MainViewModel, listState: LazyListState, listId: String, addIndex: Int) {
    var shownList by remember { mutableStateOf(listId) }
    var shownReveal by remember { mutableStateOf(vm.revealAdd) }
    var shownFocus by remember { mutableStateOf(vm.addFocusHandled) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    if (shownList != listId) {
        shownList = listId
        shownReveal = vm.revealAdd
        // キーボードが出ていれば「+」の行へ、しまってあれば先頭へ
        listState.requestScrollToItem(if (keyboard) addIndex else 0)
    } else if (shownReveal != vm.revealAdd) {
        shownReveal = vm.revealAdd
        listState.requestScrollToItem(addIndex)
    } else if (shownFocus != vm.addFocusRequest) {
        shownFocus = vm.addFocusRequest
        listState.requestScrollToItem(addIndex)
    }
}

/** 末尾の「+」の行 */
@Composable
private fun AddRow(
    vm: MainViewModel,
    grid: Grid,
    accent: Color,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDotColors.current
    val style = itemTextStyle(grid, colors.ink)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val windowInfo = LocalWindowInfo.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val writeLabel = stringResource(R.string.write)
    val fieldLabel = stringResource(R.string.new_item)

    fun write() {
        focus.requestFocus()
        keyboard?.show()
    }

    LaunchedEffect(vm.addFocusRequest) {
        val request = vm.addFocusRequest
        if (request == vm.addFocusHandled) return@LaunchedEffect
        focus.requestFocus()
        // 起動の直後は、窓がまだ入力を受けられないことがある
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        keyboard?.show()
        vm.addFocusHandled = request
    }

    Row(modifier.fillMaxWidth().padding(start = SIDE_INSET), verticalAlignment = Alignment.Top) {
        Mark(true, accent, grid, writeLabel, ::write)
        Box(
            Modifier
                .weight(1f)
                .pointerInput(Unit) { detectTapGestures { write() } }
                .padding(end = 20.dp + SIDE_INSET)
                .gridRows(grid),
        ) {
            BasicTextField(
                value = vm.draft,
                onValueChange = vm::changeDraft,
                textStyle = style,
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { vm.commitDraft() }),
                onTextLayout = { layout = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onFocusChanged { onFocusChange(it.isFocused) }
                    .semantics { contentDescription = fieldLabel }
                    .hideDots({ layout }, colors.paper),
            )
        }
    }
}

/** チェックがあるときだけ出る「チェック済みを削除」。高さは方眼3つ分 */
@Composable
private fun ClearRow(grid: Grid, onClick: () -> Unit) {
    val colors = LocalDotColors.current
    val height = with(LocalDensity.current) { (grid.cell * 3).toDp() }
    // 文字を大きくしていると3つ分に入らないので、そのときは伸ばす
    Box(Modifier.fillMaxWidth().heightIn(min = height), contentAlignment = Alignment.TopEnd) {
        Text(
            stringResource(R.string.clear_done),
            color = colors.sub,
            fontSize = 13.sp,
            modifier = Modifier
                .padding(top = 24.dp, end = 16.dp + SIDE_INSET)
                .background(colors.paper)
                .clickable(onClick = onClick)
                .padding(8.dp),
        )
    }
}

/** 点の方眼。[offset] はスクロールの位置で、点を項目と一緒に動かす */
private fun Modifier.dotGrid(cell: Int, offset: () -> Int, color: Color, colors: DotColors): Modifier = drawBehind {
    val radius = colors.dotRadius.toPx()
    var y = -(offset() % cell).toFloat()
    while (y <= size.height + radius) {
        // 「-」と「+」の中心が点に重なるように、行と同じだけずらす
        var x = (SIDE_INSET.roundToPx() % cell).toFloat()
        while (x <= size.width + radius) {
            drawCircle(color, radius, Offset(x, y))
            x += cell
        }
        y += cell
    }
}
