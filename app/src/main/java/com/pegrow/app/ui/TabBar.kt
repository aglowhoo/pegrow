package com.pegrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pegrow.app.R
import com.pegrow.app.data.ItemList

/** 末尾の「＋」の目印。リストの id は文字なので、数にすれば重ならない */
private const val ADD_TAB_KEY = 0

/** 下に並ぶタブ。1つのタブが1つのリスト */
@Composable
internal fun TabBar(
    lists: List<ItemList>,
    currentId: String,
    style: ColorStyle,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDotColors.current
    val state = rememberLazyListState()
    val current = lists.indexOfFirst { it.id == currentId }

    // 横にあふれたら、選んでいるタブが見える位置まで送る。最後のリストなら、その後ろの「＋」まで見せる
    LaunchedEffect(current, lists.size) {
        if (current < 0) return@LaunchedEffect
        val target = if (current == lists.lastIndex) lists.size else current
        val info = state.layoutInfo
        val tab = info.visibleItemsInfo.firstOrNull { it.index == target }
        if (tab == null || tab.offset < info.viewportStartOffset || tab.offset + tab.size > info.viewportEndOffset) {
            state.animateScrollToItem(target)
        }
    }

    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 8.dp + SIDE_INSET),
        modifier = modifier.fillMaxWidth().height(52.dp),
    ) {
        itemsIndexed(lists, key = { _, list -> list.id }) { _, list ->
            val on = list.id == currentId
            Row(
                Modifier
                    .height(52.dp)
                    .selectable(selected = on, role = Role.Tab) { onSelect(list.id) }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 選んでいるタブは丸が大きい
                Box(
                    Modifier
                        .size(if (on) 11.dp else 8.dp)
                        .clip(CircleShape)
                        .background(list.color.accent(colors.dark, style).copy(alpha = if (on) 1f else 0.4f)),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    list.name,
                    color = if (on) colors.ink else colors.sub,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            }
        }
        item(key = ADD_TAB_KEY) {
            val label = stringResource(R.string.add_tab)
            Box(
                Modifier
                    .height(52.dp)
                    .widthIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onAdd)
                    .semantics { contentDescription = label }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("＋", color = colors.sub, fontSize = 18.sp, modifier = Modifier.clearAndSetSemantics {})
            }
        }
    }
}
