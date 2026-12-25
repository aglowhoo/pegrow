package com.pegrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.pegrow.app.R
import com.pegrow.app.data.ListColor
import kotlinx.coroutines.flow.first

/**
 * リストの名前と色を決める画面。足すときと直すときで同じもの。
 * [focusName] なら、開いたときに名前の欄にカーソルを置く（足すとき）
 */
@Composable
internal fun ListDialog(
    initialName: String,
    initialColor: ListColor,
    focusName: Boolean,
    style: ColorStyle,
    onDecide: (String, ListColor) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialName, TextRange(initialName.length)))
    }
    var color by rememberSaveable { mutableStateOf(initialColor) }
    val ready = name.text.isNotBlank()

    fun decide() {
        if (ready) onDecide(name.text, color)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = ::decide, enabled = ready) { Text(stringResource(R.string.decide)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 名前の欄の枠とカーソルは、今選んでいる色にする
                val picked = color.accent(LocalDotColors.current.dark, style)
                NameField(name, focusName, picked, { name = it.copy(text = it.text.replace("\n", "")) }, ::decide)
                // モノクロームでは色が画面に出ないので、選ばせない。今の色は覚えたままにする
                if (style == ColorStyle.LIST) ColorRow(color) { color = it }
            }
        },
    )
}

@Composable
private fun NameField(
    value: TextFieldValue,
    focus: Boolean,
    accent: Color,
    onChange: (TextFieldValue) -> Unit,
    onDone: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // ここで読む窓は、この小さい画面の窓。入力を受けられるようになってからキーボードを出す
    val windowInfo = LocalWindowInfo.current
    val label = stringResource(R.string.list_name)

    LaunchedEffect(Unit) {
        if (!focus) return@LaunchedEffect
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        requester.requestFocus()
        keyboard?.show()
    }

    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent,
            cursorColor = accent,
            selectionColors = TextSelectionColors(handleColor = accent, backgroundColor = accent.copy(alpha = 0.4f)),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(requester)
            .semantics { contentDescription = label },
    )
}

@Composable
private fun ColorRow(selected: ListColor, onSelect: (ListColor) -> Unit) {
    val colors = LocalDotColors.current
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        ListColor.entries.forEach { color ->
            val on = color == selected
            val label = stringResource(color.label())
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(color) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                // 選んでいる色は、輪で囲む
                if (on) Box(Modifier.size(34.dp).border(2.dp, color.color(colors.dark), CircleShape))
                Box(Modifier.size(24.dp).clip(CircleShape).background(color.color(colors.dark)))
            }
        }
    }
}

private fun ListColor.label(): Int = when (this) {
    ListColor.AI -> R.string.color_ai
    ListColor.KOKE -> R.string.color_koke
    ListColor.AZUKI -> R.string.color_azuki
    ListColor.KARASHI -> R.string.color_karashi
    ListColor.FUJINEZU -> R.string.color_fujinezu
    ListColor.SUMI -> R.string.color_sumi
}
