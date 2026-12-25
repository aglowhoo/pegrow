package com.pegrow.app.ui

import android.app.UiModeManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pegrow.app.data.ListColor

/** 設定で選ぶテーマ */
enum class ThemeMode(val night: Int) {
    SYSTEM(UiModeManager.MODE_NIGHT_AUTO),
    LIGHT(UiModeManager.MODE_NIGHT_NO),
    DARK(UiModeManager.MODE_NIGHT_YES),
    ;

    companion object {
        fun of(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/** 設定で選ぶ配色。[MONO] はリストの色を使わず、白黒と灰色にする */
enum class ColorStyle {
    LIST,
    MONO,
    ;

    companion object {
        fun of(name: String?): ColorStyle = entries.firstOrNull { it.name == name } ?: LIST
    }
}

/** 画面の色 */
@Immutable
data class DotColors(
    val paper: Color,
    val ink: Color,
    val sub: Color,
    val faint: Color,
    val lift: Color,
    val swipeBackground: Color,
    val swipeInk: Color,
    /** 点の色。地にリストの色を混ぜる割合 */
    val dotMix: Float,
    val dotRadius: Dp,
    val dark: Boolean,
) {
    /** 見本と同じ色になるように、sRGB のまま重ねる（lerp は Oklab で混ぜるので、違う色になる） */
    fun dot(accent: Color): Color = accent.copy(alpha = dotMix).compositeOver(paper)
}

/** リストの色の値 */
fun ListColor.color(dark: Boolean): Color = when (this) {
    ListColor.AI -> if (dark) Color(0xFF9DB8D8) else Color(0xFF3F5A7A)
    ListColor.KOKE -> if (dark) Color(0xFFA9C29D) else Color(0xFF5A7152)
    ListColor.AZUKI -> if (dark) Color(0xFFDBA0A7) else Color(0xFF8A4A52)
    ListColor.KARASHI -> if (dark) Color(0xFFD6B666) else Color(0xFF92732A)
    ListColor.FUJINEZU -> if (dark) Color(0xFFB9B1D4) else Color(0xFF6C6488)
    ListColor.SUMI -> if (dark) Color(0xFFB6BAC2) else Color(0xFF4A4F57)
}

/** 「-」「+」やタブの丸など、リストの色で描くところの色。モノクロームでは文字の色にする */
fun ListColor.accent(dark: Boolean, style: ColorStyle): Color = when (style) {
    ColorStyle.LIST -> color(dark)
    ColorStyle.MONO -> if (dark) Dark.ink else Light.ink
}

private val Light = DotColors(
    paper = Color(0xFFFFFFFF),
    ink = Color(0xFF202226),
    sub = Color(0xFF6D7076),
    faint = Color(0xFFA3A6AC),
    lift = Color(0xFFFFFFFF),
    swipeBackground = Color(0xFFF3DEDE),
    swipeInk = Color(0xFF86343A),
    dotMix = 0.26f,
    dotRadius = 1.dp,
    dark = false,
)

private val Dark = DotColors(
    paper = Color(0xFF000000),
    ink = Color(0xFFDEDFE2),
    sub = Color(0xFF8B8E95),
    faint = Color(0xFF55585F),
    lift = Color(0xFF17181B),
    swipeBackground = Color(0xFF2C1518),
    swipeInk = Color(0xFFE3A3A8),
    // 見本（16%、0.9dp）は実機の液晶で見えなかったので、濃くした
    dotMix = 0.30f,
    dotRadius = 1.dp,
    dark = true,
)

val LocalDotColors = staticCompositionLocalOf { Light }

// モノクロームの点は、色を混ぜたときと同じくらいの明るさになる割合にする
private val MonoLight = Light.copy(dotMix = 0.20f)
private val MonoDark = Dark.copy(dotMix = 0.24f)

/** [accent] は今のリストの色（モノクロームでは文字の色） */
@Composable
fun PegrowTheme(dark: Boolean, style: ColorStyle, accent: Color, content: @Composable () -> Unit) {
    val c = when (style) {
        ColorStyle.LIST -> if (dark) Dark else Light
        ColorStyle.MONO -> if (dark) MonoDark else MonoLight
    }
    // メニューやダイアログが Material の既定色（薄紫）にならないよう、面の色をそろえる
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = accent, onPrimary = c.paper,
        background = c.paper, onBackground = c.ink,
        surface = c.lift, onSurface = c.ink, onSurfaceVariant = c.sub,
        surfaceVariant = c.lift,
        surfaceContainerLowest = c.lift, surfaceContainerLow = c.lift, surfaceContainer = c.lift,
        surfaceContainerHigh = c.lift, surfaceContainerHighest = c.lift,
        surfaceTint = c.lift,
        outline = c.faint,
    )
    CompositionLocalProvider(LocalDotColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
