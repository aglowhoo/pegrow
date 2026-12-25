package com.pegrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pegrow.app.R
import com.pegrow.app.data.Removal
import com.pegrow.app.data.RemovedList
import kotlinx.coroutines.delay

/** 帯を出しておく時間。リストは中身ごと消えるので、長めに出す */
private const val SHOW_MS = 5_000L
private const val SHOW_LIST_MS = 10_000L

/** 消したあとに、タブの上に出る帯 */
@Composable
internal fun RemovedBar(removed: Removal, onUndo: () -> Unit, onTimeout: (Removal) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDotColors.current
    LaunchedEffect(removed) {
        delay(if (removed is RemovedList) SHOW_LIST_MS else SHOW_MS)
        onTimeout(removed)
    }
    Row(
        modifier
            .padding(start = 12.dp + SIDE_INSET, end = 12.dp + SIDE_INSET, bottom = 8.dp)
            .fillMaxWidth()
            .height(48.dp)
            .background(colors.ink, RoundedCornerShape(8.dp))
            // 帯を押しても、後ろのリストには伝えない
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.deleted), color = colors.paper, fontSize = 14.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onUndo) {
            Icon(DotIcons.Undo, contentDescription = stringResource(R.string.undo), tint = colors.paper)
        }
    }
}

/** 設定の画面の下に出る知らせ */
@Composable
internal fun NoticeBar(notice: Notice, onTimeout: (Notice) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDotColors.current
    LaunchedEffect(notice) {
        delay(SHOW_MS)
        onTimeout(notice)
    }
    Box(
        modifier
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            .fillMaxWidth()
            .background(colors.ink, RoundedCornerShape(8.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(notice.text, color = colors.paper, fontSize = 14.sp)
    }
}
