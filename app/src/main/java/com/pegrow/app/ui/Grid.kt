package com.pegrow.app.ui

import kotlin.math.roundToInt

/**
 * 点の方眼の寸法。行の高さや点の間隔を px の整数でそろえて、下に行くほどずれないようにする。
 * [cell] は点の間隔（24dp）、[line] は文字1行の高さ
 */
data class Grid(val cell: Int, val line: Int) {
    /** 行の中で文字を置き始める高さ。1行目の中心が、上から [cell] の位置（点の上）になる */
    val textTop: Int get() = cell - line / 2

    /** 文字の高さから行数を出す */
    fun lines(textHeight: Int): Int = maxOf(1, (textHeight.toFloat() / line).roundToInt())

    /** 項目の高さ。1行は 48dp、増えるごとに 1行の高さずつ増える */
    fun rowHeight(lines: Int): Int = textTop * 2 + line * lines

    companion object {
        /**
         * [fontPx] は文字の大きさ。端末の文字を大きくして 24dp の行に入らなくなったら、
         * 行の高さを 48dp（点2つ分）にする
         */
        fun of(density: Float, fontPx: Float): Grid {
            // 偶数にそろえると、行の中心が px の整数になる
            val cell = (12f * density).roundToInt() * 2
            return Grid(cell, if (fontPx * 1.15f <= cell) cell else cell * 2)
        }
    }
}
