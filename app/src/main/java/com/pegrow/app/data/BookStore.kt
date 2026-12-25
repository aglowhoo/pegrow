package com.pegrow.app.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant

/** 起動して読んだ結果 */
sealed class Loaded {
    /** まだ何も保存していない */
    data object Fresh : Loaded()

    data class Ok(val book: Book) : Loaded()

    /** 本体が読めず、控えから戻した */
    data class Recovered(val book: Book) : Loaded()

    /** 本体も控えも読めない。ファイルは名前を変えて残してある */
    data object Broken : Loaded()
}

/** 端末の中の保存。1つの JSON ファイルを、一時ファイルから置き換える */
class BookStore(
    private val dir: File,
    private val appVersion: String,
    private val now: () -> Instant = Instant::now,
) {
    private val main = File(dir, "lists.json")
    private val temp = File(dir, "lists.json.tmp")
    private val backup = File(dir, "lists.json.bak")

    @Synchronized
    fun load(): Loaded {
        if (!main.exists() && !backup.exists()) return Loaded.Fresh
        if (main.exists()) {
            val book = read(main)
            if (book != null) {
                copyToBackup()
                return Loaded.Ok(book)
            }
            keepAside(main)
        }
        if (backup.exists()) {
            val book = read(backup)
            if (book != null) return Loaded.Recovered(book)
            keepAside(backup)
        }
        return Loaded.Broken
    }

    @Synchronized
    fun save(book: Book) {
        write(main, BookJson.encode(book, now(), appVersion).toByteArray(Charsets.UTF_8))
    }

    private fun read(file: File): Book? = try {
        BookJson.decode(file.readBytes()).book
    } catch (e: IOException) {
        null
    } catch (e: BookFormatException) {
        null
    }

    private fun write(target: File, bytes: ByteArray) {
        dir.mkdirs()
        FileOutputStream(temp).use {
            it.write(bytes)
            it.flush()
            it.channel.force(true)
        }
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun copyToBackup() {
        try {
            write(backup, main.readBytes())
        } catch (e: IOException) {
            // 控えが作れなくても、本体は読めているので続ける
        }
    }

    /** 読めなかったファイルは、消さずに名前を変えて残す */
    private fun keepAside(file: File) {
        file.renameTo(File(dir, "${file.name}.broken-${now().toEpochMilli()}"))
    }
}
