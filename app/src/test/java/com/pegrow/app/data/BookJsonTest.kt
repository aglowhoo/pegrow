package com.pegrow.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant

class BookJsonTest {
    private val at = Instant.parse("2026-12-25T03:15:30.123Z")

    private val sample = """{"format":"pegrow-backup","formatVersion":1,"savedAt":"2026-12-25T00:00:00Z",""" +
        """"lists":[{"id":"L","name":"n","color":"ai","items":[{"id":"i","text":"t","done":false}]}]}"""

    private fun roundTrip(book: Book) = BookJson.decode(BookJson.encode(book, at, "0.1.0").toByteArray())

    private inline fun <reified T : BookFormatException> rejects(text: String) {
        assertThrows(T::class.java) { BookJson.decode(text) }
    }

    @Test
    fun roundTripKeepsEverything() {
        val book = Book(
            listOf(
                ItemList("L", "買う\"もの\" 🛒", ListColor.SUMI, listOf(Item("1", "　全角　\\ \t", true), Item("2", "🍎"))),
                ItemList("M", "", ListColor.KARASHI),
            ),
        )
        val decoded = roundTrip(book)
        assertEquals(book, decoded.book)
        assertEquals(at, decoded.savedAt)
    }

    @Test
    fun manyItems() {
        val book = Book(listOf(ItemList("L", "n", ListColor.AI, (1..5000).map { Item("$it", "項目$it") })))
        assertEquals(book, roundTrip(book).book)
    }

    @Test
    fun colorKeysAreFixed() {
        assertEquals(listOf("ai", "koke", "azuki", "karashi", "fujinezu", "sumi"), ListColor.entries.map { it.key })
    }

    @Test
    fun writesPegrowAndStillReadsTheOldName() {
        val book = BookJson.decode(sample).book
        assertEquals(true, "\"format\":\"pegrow-backup\"" in BookJson.encode(book, at, "0.1.0"))
        assertEquals(book, BookJson.decode(sample.replace("pegrow-backup", "dot-list-backup")).book)
    }

    /** backup_v1.json は、名前を変える前の目印のまま置いておく */
    @Test
    fun readsVersion1Sample() {
        val bytes = javaClass.getResourceAsStream("/backup_v1.json")!!.use { it.readBytes() }
        val book = BookJson.decode(bytes).book
        assertEquals(listOf("買うもの", "観たい"), book.lists.map { it.name })
        assertEquals(listOf(true, false), book.lists[0].items.map { it.done })
        assertEquals(ListColor.AZUKI, book.lists[1].color)
    }

    @Test
    fun acceptsBomAndUnknownFields() {
        val text = "﻿" + sample.replace("\"done\":false", "\"done\":false,\"extra\":1")
        assertEquals("t", BookJson.decode(text.toByteArray()).book.lists[0].items[0].text)
    }

    @Test
    fun rejectsOtherFiles() {
        rejects<BookFormatException.NotBook>("")
        rejects<BookFormatException.NotBook>("hello")
        rejects<BookFormatException.NotBook>("[]")
        rejects<BookFormatException.NotBook>("""{"format":"meow-task-backup","formatVersion":1}""")
        rejects<BookFormatException.NotBook>(sample.dropLast(5))
        assertThrows(BookFormatException.NotBook::class.java) {
            BookJson.decode(byteArrayOf(0x7b, 0xff.toByte(), 0xfe.toByte()))
        }
    }

    @Test
    fun rejectsNewerVersion() {
        rejects<BookFormatException.NewerVersion>(sample.replace("\"formatVersion\":1", "\"formatVersion\":2"))
    }

    @Test
    fun rejectsInvalidContent() {
        listOf(
            sample.replace("\"formatVersion\":1", "\"formatVersion\":\"1\""),
            sample.replace("\"formatVersion\":1", "\"formatVersion\":0"),
            sample.replace("2026-12-25T00:00:00Z", "きのう"),
            sample.replace("\"color\":\"ai\"", "\"color\":\"pink\""),
            sample.replace("\"done\":false", "\"done\":\"false\""),
            sample.replace("\"text\":\"t\"", "\"text\":5"),
            sample.replace("\"text\":\"t\"", "\"text\":\"  \""),
            sample.replace("\"text\":\"t\"", "\"text\":\"a\\nb\""),
            sample.replace(",\"done\":false", ""),
            sample.replace("\"id\":\"i\"", "\"id\":\"\""),
            sample.replace("{\"id\":\"i\",\"text\":\"t\",\"done\":false}", "{\"id\":\"i\",\"text\":\"t\",\"done\":false},{\"id\":\"i\",\"text\":\"u\",\"done\":false}"),
            """{"format":"pegrow-backup","formatVersion":1,"savedAt":"2026-12-25T00:00:00Z","lists":[]}""",
        ).forEach { rejects<BookFormatException.Invalid>(it) }
    }
}
