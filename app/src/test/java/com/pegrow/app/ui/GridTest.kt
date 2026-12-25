package com.pegrow.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GridTest {
    private val densities = listOf(1f, 2f, 2.5f, 2.625f, 2.75f, 2.8125f, 3f, 3.5f)
    private val scales = listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 1.8f, 2f)

    @Test
    fun rowsStayOnTheDots() {
        for (d in densities) for (s in scales) {
            val g = Grid.of(d, 16f * d * s)
            for (lines in 1..5) {
                assertEquals("高さ d=$d s=$s", 0, g.rowHeight(lines) % g.cell)
            }
            // 1行目の中心が点の上
            assertEquals("中心 d=$d s=$s", g.cell, g.textTop + g.line / 2)
        }
    }

    @Test
    fun oneLineRowIs48dp() {
        val g = Grid.of(2.625f, 16f * 2.625f)
        assertEquals(64, g.cell)
        assertEquals(128, g.rowHeight(1))
        assertEquals(192, g.rowHeight(2))
    }

    @Test
    fun largeTextUsesTwoCells() {
        val g = Grid.of(2f, 16f * 2f * 1.5f)
        assertEquals(g.cell * 2, g.line)
        assertEquals(g.cell * 2, g.rowHeight(1))
    }

    @Test
    fun countsLines() {
        val g = Grid(48, 48)
        assertEquals(1, g.lines(0))
        assertEquals(1, g.lines(48))
        assertEquals(3, g.lines(145))
    }
}
