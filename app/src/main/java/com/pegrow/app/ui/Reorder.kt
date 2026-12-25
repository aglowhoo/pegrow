package com.pegrow.app.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback

/** 長押しのドラッグでの並べ替え。動かせるのは項目の行だけで、項目は先頭から順に並んでいること */
internal class ReorderState(
    private val listState: LazyListState,
    private val haptic: HapticFeedback,
    private val isItem: () -> (Any) -> Boolean,
    private val move: () -> (from: Int, to: Int) -> Unit,
) {
    /** 持ち上げている行 */
    var draggingKey by mutableStateOf<Any?>(null)
        private set

    /** 持ち上げている行の、見えている上の端 */
    private var top by mutableFloatStateOf(0f)

    /** 入れ替えを頼んで、まだ並び直していない先 */
    private var movingTo: Int? = null

    private fun visible(key: Any?): LazyListItemInfo? = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun translation(key: Any): Float = if (key != draggingKey) 0f else visible(key)?.let { top - it.offset } ?: 0f

    /** 長押しした場所に項目の行があれば持ち上げる */
    fun start(position: Offset): Boolean {
        val row = listState.layoutInfo.visibleItemsInfo.firstOrNull {
            position.y >= it.offset && position.y < it.offset + it.size && isItem()(it.key)
        } ?: return false
        movingTo = null
        top = row.offset.toFloat()
        draggingKey = row.key
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        return true
    }

    fun drag(delta: Float) {
        if (draggingKey == null) return
        top += delta
        swap()
    }

    fun end() {
        draggingKey = null
    }

    /** ほかの行の真ん中を越えたら入れ替える */
    private fun swap() {
        val me = visible(draggingKey) ?: return
        if (movingTo != null && me.index != movingTo) return
        movingTo = null
        val center = top + me.size / 2f
        val target = listState.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != draggingKey && isItem()(it.key) && center >= it.offset && center < it.offset + it.size
        } ?: return
        val middle = target.offset + target.size / 2f
        val passed = if (target.index > me.index) center > middle else center < middle
        if (!passed) return
        // 一番上の行が入れ替わると、その行を追って表示がずれるので、位置を止める
        val first = listState.firstVisibleItemIndex
        if (me.index == first || target.index == first) {
            listState.requestScrollToItem(first, listState.firstVisibleItemScrollOffset)
        }
        movingTo = target.index
        move()(me.index, target.index)
    }

    /** 端まで持っていったら、送る */
    suspend fun autoScroll(maxStep: Float) {
        while (draggingKey != null) {
            withFrameNanos {}
            val me = visible(draggingKey) ?: continue
            val bottom = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.afterContentPadding
            val over = when {
                top < 0f -> top
                top + me.size > bottom -> top + me.size - bottom
                else -> 0f
            }
            if (over != 0f && listState.scrollBy((over * 0.2f).coerceIn(-maxStep, maxStep)) != 0f) swap()
        }
    }
}

@Composable
internal fun rememberReorderState(
    listState: LazyListState,
    isItem: (Any) -> Boolean,
    move: (from: Int, to: Int) -> Unit,
    maxStep: Float,
): ReorderState {
    val haptic = LocalHapticFeedback.current
    val currentIsItem by rememberUpdatedState(isItem)
    val currentMove by rememberUpdatedState(move)
    val state = remember(listState) { ReorderState(listState, haptic, { currentIsItem }, { currentMove }) }
    LaunchedEffect(state.draggingKey) {
        state.autoScroll(maxStep)
    }
    return state
}

/**
 * 持ち上げたあとの指の動きは、内側より先（Initial）で受け取って使い切る。
 * 後で受け取ると、内側のスクロールや横に払う操作に取られて、並べ替えが始まらない
 */
internal fun Modifier.reorderable(state: ReorderState): Modifier = pointerInput(state) {
    awaitEachGesture {
        // 最初の指は Main で受ける（Initial で受けると、次の Main で内側が使い切った同じ指を見て、長押しをやめる）
        val down = awaitFirstDown(requireUnconsumed = false)
        // 長押しの前に指が動いたら、スクロールや横に払う操作に任せる
        val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
        if (!state.start(press.position)) return@awaitEachGesture
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val moved = change.positionChange().y
                val up = change.changedToUpIgnoreConsumed()
                // 指を離した分も使い切るので、行の「押した」は起きない
                change.consume()
                if (up) break
                state.drag(moved)
            }
        } finally {
            state.end()
        }
    }
}
