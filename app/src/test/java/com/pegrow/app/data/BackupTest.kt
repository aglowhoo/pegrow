package com.pegrow.app.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class BackupTest {
    private val book = Book(
        listOf(
            ItemList("L", "買うもの", ListColor.AI, listOf(Item("a", "牛乳", true), Item("b", "", false))),
            ItemList("M", "観たい", ListColor.AZUKI),
        ),
    )

    @Test
    fun fileName() {
        assertEquals("PegrowBackup_20260105.json", backupFileName(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun exportedBytesReadBackWithoutBlankRows() {
        val at = Instant.parse("2026-12-25T12:10:00Z")
        val decoded = BookJson.decode(backupBytes(book, at, "0.1.0"))
        assertEquals(book.withoutBlankItems(), decoded.book)
        assertEquals(at, decoded.savedAt)
        assertEquals(1, book.itemCount)
    }

    @Test
    fun readStopsOverTheLimit() {
        val data = ByteArray(200_000) { it.toByte() }
        assertArrayEquals(data, ByteArrayInputStream(data).readAtMost(data.size))
        assertNull(ByteArrayInputStream(data).readAtMost(data.size - 1))
        assertArrayEquals(ByteArray(0), ByteArrayInputStream(ByteArray(0)).readAtMost(10))
    }

    @Test
    fun dateLabelAddsTheYearOnlyForOtherYears() {
        val zone = ZoneId.of("Asia/Tokyo")
        val at = Instant.parse("2026-12-25T12:10:00Z")
        assertEquals("12/25(金) 21:10", backupDateLabel(at, zone, LocalDate.of(2026, 12, 31)))
        assertEquals("2026/12/25(金) 21:10", backupDateLabel(at, zone, LocalDate.of(2027, 1, 1)))
    }
}
