package com.pegrow.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.Instant

class BookStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var tick = 0L
    private fun store(dir: File = folder.root) = BookStore(dir, "0.1.0") { Instant.ofEpochMilli(++tick) }

    private fun book(text: String) = Book(listOf(ItemList("L", "n", ListColor.AI, listOf(Item("i", text)))))

    private fun file(name: String) = File(folder.root, name)

    private fun broken() = folder.root.list()!!.filter { ".broken-" in it }

    @Test
    fun firstRunIsFresh() {
        assertEquals(Loaded.Fresh, store().load())
    }

    @Test
    fun savesAndLoads() {
        store().save(book("a"))
        assertEquals(Loaded.Ok(book("a")), store().load())
    }

    @Test
    fun leftoverTempFileIsIgnored() {
        store().save(book("a"))
        file("lists.json.tmp").writeText("{ 途中")
        assertEquals(Loaded.Ok(book("a")), store().load())
    }

    @Test
    fun brokenMainFallsBackToBackupAndIsKept() {
        store().save(book("a"))
        store().load() // 控えを作る
        file("lists.json").writeText("こわれた")
        assertEquals(Loaded.Recovered(book("a")), store().load())
        assertEquals(1, broken().size)
        assertEquals("こわれた", file(broken().single()).readText())
    }

    @Test
    fun bothBrokenKeepsBoth() {
        file("lists.json").writeText("x")
        file("lists.json.bak").writeText("y")
        assertEquals(Loaded.Broken, store().load())
        assertEquals(2, broken().size)
        // そのあと保存しても、残したファイルは消えない
        store().save(book("new"))
        store().load()
        assertEquals(2, broken().size)
    }

    @Test
    fun brokenWithoutBackupIsNotFresh() {
        file("lists.json").writeText("x")
        assertEquals(Loaded.Broken, store().load())
        assertTrue(broken().isNotEmpty())
    }

    @Test
    fun failedWriteKeepsTheOldFile() {
        store().save(book("a"))
        // 一時ファイルの場所をフォルダにして、書けなくする
        file("lists.json.tmp").mkdir()
        assertThrows(IOException::class.java) { store().save(book("b")) }
        assertEquals(Loaded.Ok(book("a")), store().load())
    }
}
