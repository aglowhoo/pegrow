package com.pegrow.app.ui

import com.pegrow.app.data.ListColor
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTest {
    @Test
    fun colorStyleFallsBackToListColors() {
        assertEquals(ColorStyle.LIST, ColorStyle.of(null))
        assertEquals(ColorStyle.LIST, ColorStyle.of("?"))
        assertEquals(ColorStyle.MONO, ColorStyle.of("MONO"))
    }

    @Test
    fun monochromeUsesOneColorForEveryList() {
        for (dark in listOf(false, true)) {
            assertEquals(1, ListColor.entries.map { it.accent(dark, ColorStyle.MONO) }.toSet().size)
            ListColor.entries.forEach { assertEquals(it.color(dark), it.accent(dark, ColorStyle.LIST)) }
        }
    }
}
