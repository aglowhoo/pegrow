package com.pegrow.app.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** これより大きいファイルは読まない */
const val BACKUP_MAX_BYTES = 16 * 1024 * 1024

fun backupFileName(date: LocalDate): String = "PegrowBackup_${date.format(DateTimeFormatter.BASIC_ISO_DATE)}.json"

/** 書き出す中身。読み直して同じになることを確かめてから返す */
fun backupBytes(book: Book, savedAt: Instant, appVersion: String): ByteArray {
    val bytes = BookJson.encode(book, savedAt, appVersion).toByteArray(Charsets.UTF_8)
    check(BookJson.decode(bytes).book == book.withoutBlankItems()) { "書き出す中身が、読み直すと変わる" }
    return bytes
}

/** 全部を読む。[limit] を超えたら、そこでやめて null */
fun InputStream.readAtMost(limit: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val length = read(buffer)
        if (length < 0) return out.toByteArray()
        if (out.size() + length > limit) return null
        out.write(buffer, 0, length)
    }
}

/** 復元の確かめに出す、書き出した日時。今年でなければ年も付ける */
fun backupDateLabel(savedAt: Instant, zone: ZoneId, today: LocalDate): String {
    val at = savedAt.atZone(zone)
    val pattern = if (at.year == today.year) "M/d(E) HH:mm" else "yyyy/M/d(E) HH:mm"
    return at.format(DateTimeFormatter.ofPattern(pattern, Locale.JAPAN))
}

val Book.itemCount: Int get() = withoutBlankItems().lists.sumOf { it.items.size }
