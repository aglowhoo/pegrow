package com.pegrow.app.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.pegrow.app.data.Item
import kotlin.math.roundToInt

/** 項目の文字の大きさ */
val ITEM_FONT = 16.sp

/** リストの左右に足す余白。行の中身と点の方眼を、同じだけ内側に寄せる */
internal val SIDE_INSET = 8.dp

/** 横にこれだけ払ったら削除する */
private val SWIPE_DELETE = 96.dp

/** 項目の文字の形。直している間と読んでいる間で、折り返しが変わらないように同じものを使う */
@Composable
internal fun itemTextStyle(grid: Grid, color: Color): TextStyle {
    // 文字の大きさとの比（em）で指定する。px を sp に直して渡すと、端末の文字を大きくしたときに
    // 値が変わって、行が方眼から外れる。ちょうどにすると誤差で 1px 増えることがあるので、少し引く
    val lineHeight = with(LocalDensity.current) { ((grid.line - 0.01f) / ITEM_FONT.toPx()).em }
    return TextStyle(
        color = color,
        fontSize = ITEM_FONT,
        lineHeight = lineHeight,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        lineBreak = LineBreak.Simple,
    )
}

/** 文字の高さを、方眼に合う項目の高さにする */
internal fun Modifier.gridRows(grid: Grid): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(placeable.width, grid.rowHeight(grid.lines(placeable.height))) {
        placeable.place(0, grid.textTop)
    }
}

/** 文字の後ろの点を、地の色で消す */
internal fun Modifier.hideDots(layout: () -> TextLayoutResult?, paper: Color): Modifier = drawBehind {
    val result = layout() ?: return@drawBehind
    if (result.layoutInput.text.isEmpty()) return@drawBehind
    for (line in 0 until result.lineCount) {
        val left = result.getLineLeft(line) - 4.dp.toPx()
        val right = result.getLineRight(line) + 8.dp.toPx()
        val top = result.getLineTop(line)
        drawRect(paper, Offset(left, top), Size(right - left, result.getLineBottom(line) - top))
    }
}

/** 完了した行の線。文字と同じ色で、文字の上に引く（見本のまま） */
private fun Modifier.strike(layout: () -> TextLayoutResult?, color: Color): Modifier = drawWithContent {
    drawContent()
    val result = layout() ?: return@drawWithContent
    val thickness = 1.5.dp.toPx()
    for (line in 0 until result.lineCount) {
        val left = result.getLineLeft(line)
        val y = result.getLineBaseline(line) - ITEM_FONT.toPx() * 0.32f
        drawRect(color, Offset(left, y - thickness / 2), Size(result.getLineRight(line) - left, thickness))
    }
}

/** 行の左の「-」。末尾の行は「+」。中心は方眼の点に重ねる */
@Composable
internal fun Mark(plus: Boolean, color: Color, grid: Grid, label: String, onClick: () -> Unit) {
    val side = with(LocalDensity.current) { (grid.cell * 2).toDp() }
    Box(
        Modifier
            .size(side)
            .clickable(interactionSource = null, indication = ripple(bounded = false, radius = 20.dp), onClick = onClick)
            .semantics { contentDescription = label }
            .drawBehind {
                val length = 14.dp.toPx()
                val width = 2.4.dp.toPx()
                val radius = CornerRadius(2.dp.toPx())
                val center = grid.cell.toFloat()
                drawRoundRect(color, Offset(center - length / 2, center - width / 2), Size(length, width), radius)
                if (plus) {
                    drawRoundRect(color, Offset(center - width / 2, center - length / 2), Size(width, length), radius)
                }
            },
    )
}

/**
 * 項目の1行。[editing] があるときは入力欄になる。左に払うと削除する。
 * [lifted] は持ち上げている行で、文字の後ろを塗らない
 */
@Composable
internal fun ItemRow(
    item: Item,
    editing: TextFieldValue?,
    grid: Grid,
    accent: Color,
    lifted: Boolean,
    swipeEnabled: Boolean,
    toggleLabel: String,
    deleteLabel: String,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onStartEdit: (Int) -> Unit,
    onChange: (TextFieldValue) -> Unit,
    onEnter: () -> Unit,
    onFocusLost: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDotColors.current
    var offset by remember { mutableFloatStateOf(0f) }
    val swiping by remember { derivedStateOf { offset < 0f } }
    val delete by rememberUpdatedState(onDelete)
    val threshold = with(LocalDensity.current) { SWIPE_DELETE.toPx() }

    Box(
        modifier
            .fillMaxWidth()
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = swipeEnabled,
                state = rememberDraggableState { delta -> offset = (offset + delta).coerceAtMost(0f) },
                onDragStopped = { velocity ->
                    // 十分に払ったか、勢いよく払ったときは削除。そうでなければ戻す
                    val flung = velocity < -threshold * 12 && offset < -threshold / 3
                    if (offset <= -threshold || flung) {
                        delete()
                        offset = 0f
                    } else {
                        animate(offset, 0f) { value, _ -> offset = value }
                    }
                },
            )
            .semantics {
                customActions = listOf(CustomAccessibilityAction(deleteLabel) { delete(); true })
            },
    ) {
        if (swiping) {
            val cell = with(LocalDensity.current) { grid.cell.toDp() }
            Box(Modifier.matchParentSize().background(colors.swipeBackground)) {
                Icon(
                    DotIcons.Delete,
                    contentDescription = null,
                    tint = colors.swipeInk,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = cell - 11.dp, end = SWIPE_DELETE / 2 - 11.dp)
                        .size(22.dp),
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(offset.roundToInt(), 0) }
                // 払っている行は、点を敷かない地にする
                .then(if (swiping) Modifier.background(colors.paper) else Modifier)
                // 払ったときの地は端まで出すので、余白は行の中身にだけ足す
                .padding(start = SIDE_INSET),
        ) {
            Mark(false, if (item.done) colors.faint else accent, grid, toggleLabel, onToggle)
            ItemText(item, editing, grid, accent, lifted, onStartEdit, onChange, onEnter, onFocusLost, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ItemText(
    item: Item,
    editing: TextFieldValue?,
    grid: Grid,
    accent: Color,
    lifted: Boolean,
    onStartEdit: (Int) -> Unit,
    onChange: (TextFieldValue) -> Unit,
    onEnter: () -> Unit,
    onFocusLost: () -> Unit,
    modifier: Modifier,
) {
    val colors = LocalDotColors.current
    val style = itemTextStyle(grid, if (item.done) colors.faint else colors.ink)
    val paper = if (lifted) Color.Transparent else colors.paper
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val startEdit by rememberUpdatedState(onStartEdit)

    val tap = if (editing != null) {
        Modifier
    } else {
        // 文字の行より広い範囲で受けて、押した位置にカーソルを置く
        Modifier
            .pointerInput(item.id, item.text) {
                detectTapGestures { position ->
                    val at = layout?.getOffsetForPosition(position - Offset(0f, grid.textTop.toFloat()))
                    startEdit(at ?: item.text.length)
                }
            }
            .semantics { onClick { startEdit(item.text.length); true } }
    }
    Box(modifier.then(tap).padding(end = 20.dp + SIDE_INSET).gridRows(grid)) {
        if (editing == null) {
            Text(
                item.text,
                style = style,
                onTextLayout = { layout = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .hideDots({ layout }, paper)
                    .then(if (item.done) Modifier.strike({ layout }, colors.faint) else Modifier),
            )
        } else {
            val focus = remember { FocusRequester() }
            var hadFocus by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { focus.requestFocus() }
            BasicTextField(
                value = editing,
                onValueChange = onChange,
                textStyle = style,
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { onEnter() }),
                onTextLayout = { layout = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onFocusChanged {
                        if (it.isFocused) hadFocus = true else if (hadFocus) onFocusLost()
                    }
                    .hideDots({ layout }, paper),
            )
        }
    }
}
