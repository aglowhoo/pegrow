package com.pegrow.app.data

import java.util.UUID

/** リストの色。値は画面側（Theme.kt）で持ち、データには [key] だけを残す */
enum class ListColor(val key: String) {
    AI("ai"),
    KOKE("koke"),
    AZUKI("azuki"),
    KARASHI("karashi"),
    FUJINEZU("fujinezu"),
    SUMI("sumi"),
    ;

    companion object {
        fun of(key: String): ListColor? = entries.firstOrNull { it.key == key }
    }
}

data class Item(val id: String, val text: String, val done: Boolean = false)

data class ItemList(val id: String, val name: String, val color: ListColor, val items: List<Item> = emptyList())

fun newId(): String = UUID.randomUUID().toString()

/** 直前に消したもの。元の位置と一緒に持ち、戻すときはそこへ入れ直す */
sealed interface Removal

/** 消した項目 */
data class Removed(val listId: String, val items: List<IndexedValue<Item>>) : Removal

/** 消したリスト。中の項目も一緒に持つ */
data class RemovedList(val index: Int, val list: ItemList) : Removal

/** 直していた行に改行が入ったあとの結果。[focusId] の行の [cursor] の位置で、続きを打つ */
data class Split(val book: Book, val focusId: String, val cursor: Int)

/**
 * 全部のリスト。並び順は配列の順そのもの。
 * 直すときは、新しい [Book] を返す
 */
data class Book(val lists: List<ItemList>) {
    init {
        require(lists.isNotEmpty()) { "リストは1つ以上" }
    }

    fun list(listId: String): ItemList? = lists.firstOrNull { it.id == listId }

    private fun edit(listId: String, change: (List<Item>) -> List<Item>): Book =
        copy(lists = lists.map { if (it.id == listId) it.copy(items = change(it.items)) else it })

    /** 末尾に足す。改行があれば1行を1項目にし、空の行は捨てる */
    fun append(listId: String, raw: String, id: () -> String = ::newId): Book {
        val added = lines(raw).map { Item(id(), it) }
        return if (added.isEmpty()) this else edit(listId) { it + added }
    }

    fun setText(listId: String, itemId: String, text: String): Book =
        edit(listId) { items -> items.map { if (it.id == itemId) it.copy(text = text) else it } }

    /**
     * 直していた行の文字に改行が入ったとき。1行目はその行に残し、続きは下に新しい項目として足す。
     * [cursor] は [text] の中の位置。空の行は捨てるが、カーソルのある行は残す
     */
    fun splitItem(listId: String, itemId: String, text: String, cursor: Int, id: () -> String = ::newId): Split? {
        val items = list(listId)?.items ?: return null
        val index = items.indexOfFirst { it.id == itemId }
        if (index < 0) return null
        val normalized = normalize(text)
        val parts = normalized.split('\n')
        val at = (cursor - (text.take(cursor).length - normalize(text.take(cursor)).length)).coerceIn(0, normalized.length)
        val cursorLine = normalized.take(at).count { it == '\n' }
        val column = at - (normalized.lastIndexOf('\n', at - 1) + 1)

        val kept = ArrayList<Item>()
        var focusId = itemId
        parts.forEachIndexed { i, part ->
            if (part.isBlank() && i != cursorLine) return@forEachIndexed
            val item = if (kept.isEmpty()) items[index].copy(text = part) else Item(id(), part)
            kept += item
            if (i == cursorLine) focusId = item.id
        }
        val next = items.toMutableList().apply {
            removeAt(index)
            addAll(index, kept)
        }
        return Split(edit(listId) { next }, focusId, column)
    }

    fun toggle(listId: String, itemId: String): Book =
        edit(listId) { items -> items.map { if (it.id == itemId) it.copy(done = !it.done) else it } }

    fun move(listId: String, from: Int, to: Int): Book = edit(listId) { items ->
        if (from !in items.indices || to !in items.indices || from == to) {
            items
        } else {
            items.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    fun remove(listId: String, ids: Set<String>): Pair<Book, Removed> {
        val items = list(listId)?.items.orEmpty()
        val removed = items.withIndex().filter { it.value.id in ids }
        return edit(listId) { all -> all.filterNot { it.id in ids } } to Removed(listId, removed)
    }

    fun removeDone(listId: String): Pair<Book, Removed> =
        remove(listId, list(listId)?.items.orEmpty().filter { it.done }.map { it.id }.toSet())

    /** 消したものを元の位置へ戻す。消したあとに足したものは、そのまま残る */
    fun restore(removal: Removal): Book = when (removal) {
        is Removed -> edit(removal.listId) { items ->
            val next = items.toMutableList()
            removal.items.sortedBy { it.index }.forEach { (index, item) ->
                if (next.none { it.id == item.id }) next.add(index.coerceAtMost(next.size), item)
            }
            next
        }
        is RemovedList -> if (list(removal.list.id) != null) {
            this
        } else {
            copy(lists = lists.toMutableList().apply { add(removal.index.coerceAtMost(size), removal.list) })
        }
    }

    fun addList(name: String, color: ListColor, id: String = newId()): Book =
        copy(lists = lists + ItemList(id, name, color))

    fun updateList(listId: String, name: String, color: ListColor): Book =
        copy(lists = lists.map { if (it.id == listId) it.copy(name = name, color = color) else it })

    /** 最後の1つは消せない。消せないときは null */
    fun removeList(listId: String): Pair<Book, RemovedList>? {
        val index = lists.indexOfFirst { it.id == listId }
        if (index < 0 || lists.size == 1) return null
        return copy(lists = lists.filterNot { it.id == listId }) to RemovedList(index, lists[index])
    }

    /** 新しいリストの色。使っていない色、全部使っていれば、いちばん少ない色（並びの早いもの） */
    fun nextColor(): ListColor = ListColor.entries.minBy { color -> lists.count { it.color == color } }

    /** 保存する形。打ちかけの空の行は入れない */
    fun withoutBlankItems(): Book =
        copy(lists = lists.map { list -> list.copy(items = list.items.filter { it.text.isNotBlank() }) })

    companion object {
        fun initial(name: String, color: ListColor = ListColor.AI, id: String = newId()): Book =
            Book(listOf(ItemList(id, name, color)))

        private fun normalize(raw: String): String = raw.replace("\r\n", "\n").replace('\r', '\n')

        /** 1行ずつに分けて、前後の空白を落とし、空の行を捨てる */
        fun lines(raw: String): List<String> =
            normalize(raw).split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }
}
