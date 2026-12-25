package com.pegrow.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookTest {
    private var counter = 0
    private val id = { "n${++counter}" }

    private fun book(vararg texts: String, done: Set<String> = emptySet()) =
        Book(listOf(ItemList("L", "買うもの", ListColor.AI, texts.map { Item(it, it, it in done) })))

    private fun Book.texts() = list("L")!!.items.map { it.text }

    @Test
    fun appendTrimsAndSkipsBlank() {
        val b = book().append("L", "  牛乳　", id).append("L", "   ", id).append("L", "", id)
        assertEquals(listOf("牛乳"), b.texts())
    }

    @Test
    fun appendSplitsLines() {
        val b = book("a").append("L", "b\r\n\r\nc\nd\re\n", id)
        assertEquals(listOf("a", "b", "c", "d", "e"), b.texts())
    }

    @Test
    fun enterInTheMiddleSplitsAndFocusesTheSecondHalf() {
        val s = book("abcdef", "z").splitItem("L", "abcdef", "abc\ndef", 4, id)!!
        assertEquals(listOf("abc", "def", "z"), s.book.texts())
        assertEquals("n1", s.focusId)
        assertEquals(0, s.cursor)
        // 1行目は元の項目のまま
        assertEquals("abcdef", s.book.list("L")!!.items[0].id)
    }

    @Test
    fun enterAtTheEndMakesAnEmptyRowBelow() {
        val s = book("a", "z").splitItem("L", "a", "a\n", 2, id)!!
        assertEquals(listOf("a", "", "z"), s.book.texts())
        assertEquals("n1", s.focusId)
        assertEquals(0, s.cursor)
    }

    @Test
    fun enterAtTheStartKeepsTheCursorRow() {
        val s = book("abc").splitItem("L", "abc", "\nabc", 1, id)!!
        assertEquals(listOf("abc"), s.book.texts())
        assertEquals("abc", s.focusId)
        assertEquals(0, s.cursor)
    }

    @Test
    fun pasteKeepsTheCursorAtTheEndOfThePaste() {
        val s = book("x").splitItem("L", "x", "x1\n\n22\n333", 10, id)!!
        assertEquals(listOf("x1", "22", "333"), s.book.texts())
        assertEquals(s.book.list("L")!!.items[2].id, s.focusId)
        assertEquals(3, s.cursor)
    }

    @Test
    fun pasteWithWindowsNewlinesPlacesTheCursor() {
        val s = book("x").splitItem("L", "x", "a\r\nbb", 5, id)!!
        assertEquals(listOf("a", "bb"), s.book.texts())
        assertEquals(2, s.cursor)
    }

    @Test
    fun splitOfUnknownItemIsNull() {
        assertNull(book("a").splitItem("L", "nope", "a\nb", 0, id))
    }

    @Test
    fun toggleDoesNotMove() {
        val b = book("a", "b", "c").toggle("L", "b")
        assertEquals(listOf("a", "b", "c"), b.texts())
        assertEquals(listOf(false, true, false), b.list("L")!!.items.map { it.done })
        assertEquals(book("a", "b", "c"), b.toggle("L", "b"))
    }

    @Test
    fun move() {
        val b = book("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), b.move("L", 0, 2).texts())
        assertEquals(listOf("d", "a", "b", "c"), b.move("L", 3, 0).texts())
        assertEquals(b, b.move("L", 1, 1))
        assertEquals(b, b.move("L", 1, 9))
    }

    @Test
    fun removeAndRestore() {
        val b = book("a", "b", "c", "d", done = setOf("b", "d"))
        val (after, removed) = b.removeDone("L")
        assertEquals(listOf("a", "c"), after.texts())
        assertEquals(b, after.restore(removed))
    }

    @Test
    fun restoreKeepsItemsAddedAfterRemoval() {
        val (after, removed) = book("a", "b").remove("L", setOf("a"))
        val restored = after.append("L", "new", id).restore(removed)
        assertEquals(listOf("a", "b", "new"), restored.texts())
        // 2回戻しても増えない
        assertEquals(restored, restored.restore(removed))
    }

    @Test
    fun lists() {
        val b = book("a").addList("観たい", ListColor.AZUKI, "M").updateList("M", "欲しいもの", ListColor.KOKE)
        assertEquals(listOf("買うもの", "欲しいもの"), b.lists.map { it.name })
        assertEquals(ListColor.KOKE, b.list("M")!!.color)
        assertEquals(listOf("a"), b.texts())
    }

    @Test
    fun removeListAndRestore() {
        val b = book("a").addList("観たい", ListColor.AZUKI, "M").addList("欲しい", ListColor.KOKE, "N")
        val (after, removed) = b.removeList("M")!!
        assertEquals(listOf("L", "N"), after.lists.map { it.id })
        assertEquals(b, after.restore(removed))
        // 2回戻しても増えない
        assertEquals(b, after.restore(removed).restore(removed))
    }

    @Test
    fun restoredListStaysInRangeAfterAnotherRemoval() {
        val b = book("a").addList("観たい", ListColor.AZUKI, "M").addList("欲しい", ListColor.KOKE, "N")
        val (after, removed) = b.removeList("N")!!
        val shorter = after.removeList("M")!!.first
        assertEquals(listOf("L", "N"), shorter.restore(removed).lists.map { it.id })
    }

    @Test
    fun theLastListStays() {
        assertNull(book("a").removeList("L"))
        assertNull(book("a").addList("観たい", ListColor.AZUKI, "M").removeList("nope"))
    }

    @Test
    fun nextColorPrefersUnusedThenLeastUsed() {
        var b = book()
        assertEquals(ListColor.KOKE, b.nextColor())
        ListColor.entries.drop(1).forEach { b = b.addList(it.key, it, it.key) }
        assertEquals(ListColor.AI, b.nextColor())
        b = b.addList("2つめ", ListColor.AI, "x")
        assertEquals(ListColor.KOKE, b.nextColor())
    }

    @Test
    fun blankItemsAreNotSaved() {
        val s = book("a").splitItem("L", "a", "a\n", 2, id)!!
        assertEquals(listOf("a"), s.book.withoutBlankItems().texts())
    }
}
