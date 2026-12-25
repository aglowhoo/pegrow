package com.pegrow.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pegrow.app.R

/** 設定。テーマ、バックアップ、ライセンス */
@Composable
internal fun SettingsScreen(vm: MainViewModel, onExport: () -> Unit, onImport: () -> Unit) {
    var licenses by rememberSaveable { mutableStateOf(false) }
    if (licenses) {
        LicensesScreen(onClose = { licenses = false })
        return
    }
    BackHandler { vm.closeSettings() }

    Box(Modifier.fillMaxSize()) {
        Page(stringResource(R.string.settings), vm::closeSettings) {
            SectionTitle(stringResource(R.string.section_display))
            // 長い言葉の欄を広くする
            ChoiceRow(
                title = stringResource(R.string.theme),
                options = ThemeMode.entries,
                selected = vm.theme,
                label = { it.label() },
                weight = { if (it == ThemeMode.SYSTEM) 1.5f else 1f },
                onSelect = vm::changeTheme,
            )
            ChoiceRow(
                title = stringResource(R.string.color_style),
                options = ColorStyle.entries,
                selected = vm.colorStyle,
                label = { it.label() },
                onSelect = vm::changeColorStyle,
            )

            SectionTitle(stringResource(R.string.section_backup))
            ActionRow(stringResource(R.string.export_title), stringResource(R.string.export_summary), onExport)
            ActionRow(stringResource(R.string.import_title), stringResource(R.string.import_summary), onImport)

            SectionTitle(stringResource(R.string.section_other))
            ActionRow(stringResource(R.string.licenses), stringResource(R.string.licenses_summary)) { licenses = true }

            Footer(vm.appVersion)
        }
        vm.notice?.let {
            NoticeBar(
                it,
                vm::dismissNotice,
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
    }
}

/** 左に戻るボタンのある見出しと、その下の縦に送る中身 */
@Composable
internal fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalDotColors.current
    Column(Modifier.fillMaxSize().background(colors.paper).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(DotIcons.Back, contentDescription = stringResource(R.string.back), tint = colors.ink)
            }
            Text(
                title,
                color = colors.ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), content = content)
    }
}

@Composable
internal fun SectionTitle(title: String) {
    Text(
        title,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    onSelect: (T) -> Unit,
    weight: (T) -> Float = { 1f },
) {
    val colors = LocalDotColors.current
    val buttonColors = SegmentedButtonDefaults.colors(
        activeContainerColor = MaterialTheme.colorScheme.primary,
        activeContentColor = colors.paper,
        activeBorderColor = colors.faint,
        inactiveContainerColor = colors.paper,
        inactiveContentColor = colors.sub,
        inactiveBorderColor = colors.faint,
    )
    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(title, color = colors.ink, fontSize = 15.sp)
        // 文字が大きくて1つが2行になっても、高さをそろえる
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp).height(IntrinsicSize.Min)) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    colors = buttonColors,
                    icon = {},
                    modifier = Modifier.weight(weight(option)).fillMaxHeight(),
                ) {
                    Text(stringResource(label(option)), fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun ThemeMode.label(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun ColorStyle.label(): Int = when (this) {
    ColorStyle.LIST -> R.string.color_style_list
    ColorStyle.MONO -> R.string.color_style_mono
}

@Composable
private fun ActionRow(title: String, summary: String, onClick: () -> Unit) {
    val colors = LocalDotColors.current
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(title, color = colors.ink, fontSize = 15.sp)
        Text(
            summary,
            color = colors.sub,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            // 最後の行に1文字だけ残らないようにする
            style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
            modifier = Modifier.padding(top = 2.dp),
        )
    }
    HorizontalDivider(color = colors.faint.copy(alpha = 0.3f), modifier = Modifier.padding(horizontal = 20.dp))
}

@Composable
private fun Footer(version: String) {
    val colors = LocalDotColors.current
    Column(
        Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("PEGROW", color = colors.sub, fontSize = 12.sp, letterSpacing = 3.sp)
        Text("ver $version", color = colors.sub, fontSize = 11.sp)
    }
}
