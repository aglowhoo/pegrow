package com.pegrow.app.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.time.Instant
import java.time.format.DateTimeParseException

/** 読めなかった理由 */
sealed class BookFormatException(message: String) : Exception(message) {
    /** このアプリのデータではない（壊れた JSON を含む） */
    class NotBook(message: String) : BookFormatException(message)

    /** 新しい版で書かれている */
    class NewerVersion(val version: Int) : BookFormatException("版 $version")

    /** 中身が不正 */
    class Invalid(message: String) : BookFormatException(message)
}

data class Decoded(val book: Book, val savedAt: Instant)

/** 保存とバックアップの JSON。どちらも同じ形にする */
object BookJson {
    const val FORMAT = "pegrow-backup"

    /** 名前を Pegrow にする前の目印。その頃の保存と書き出しも読めるようにする */
    private const val OLD_FORMAT = "dot-list-backup"
    const val VERSION = 1

    fun encode(book: Book, savedAt: Instant, appVersion: String): String = buildJsonObject {
        put("format", FORMAT)
        put("formatVersion", VERSION)
        put("savedAt", savedAt.toString())
        put("appVersion", appVersion)
        putJsonArray("lists") {
            book.withoutBlankItems().lists.forEach { list ->
                addJsonObject {
                    put("id", list.id)
                    put("name", list.name)
                    put("color", list.color.key)
                    putJsonArray("items") {
                        list.items.forEach { item ->
                            addJsonObject {
                                put("id", item.id)
                                put("text", item.text)
                                put("done", item.done)
                            }
                        }
                    }
                }
            }
        }
    }.toString()

    fun decode(bytes: ByteArray): Decoded {
        val text = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (e: CharacterCodingException) {
            throw BookFormatException.NotBook("UTF-8 ではない")
        }
        return decode(text)
    }

    fun decode(text: String): Decoded {
        val root = try {
            Json.parseToJsonElement(text.removePrefix("﻿"))
        } catch (e: SerializationException) {
            throw BookFormatException.NotBook("JSON ではない")
        }
        if (root !is JsonObject) throw BookFormatException.NotBook("形が違う")
        val format = root["format"] as? JsonPrimitive
        if (format == null || !format.isString || (format.content != FORMAT && format.content != OLD_FORMAT)) {
            throw BookFormatException.NotBook("このアプリのデータではない")
        }
        val version = (root["formatVersion"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
            ?: invalid("版がない")
        if (version > VERSION) throw BookFormatException.NewerVersion(version)
        if (version < 1) invalid("版が不正")

        val savedAt = try {
            Instant.parse(root.string("savedAt"))
        } catch (e: DateTimeParseException) {
            invalid("日時が不正")
        }

        val listIds = HashSet<String>()
        val itemIds = HashSet<String>()
        val lists = root.array("lists").map { element ->
            val list = element.obj()
            val id = list.string("id")
            if (id.isEmpty() || !listIds.add(id)) invalid("リストの id が空か重なっている")
            val color = ListColor.of(list.string("color")) ?: invalid("知らない色")
            val items = list.array("items").map { entry ->
                val item = entry.obj()
                val itemId = item.string("id")
                if (itemId.isEmpty() || !itemIds.add(itemId)) invalid("項目の id が空か重なっている")
                val itemText = item.string("text")
                if (itemText.isBlank() || '\n' in itemText || '\r' in itemText) invalid("項目の文字が不正")
                Item(itemId, itemText, item.boolean("done"))
            }
            ItemList(id, list.string("name"), color, items)
        }
        if (lists.isEmpty()) invalid("リストがない")
        return Decoded(Book(lists), savedAt)
    }

    private fun invalid(message: String): Nothing = throw BookFormatException.Invalid(message)

    private fun JsonElement.obj(): JsonObject = this as? JsonObject ?: invalid("形が違う")

    private fun JsonObject.array(key: String): JsonArray = this[key] as? JsonArray ?: invalid("$key がない")

    private fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid("$key がないか、文字ではない")

    private fun JsonObject.boolean(key: String): Boolean =
        (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: invalid("$key がないか、真偽ではない")
}
