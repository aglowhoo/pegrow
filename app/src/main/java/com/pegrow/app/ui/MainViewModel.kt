package com.pegrow.app.ui

import android.app.Application
import android.app.UiModeManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pegrow.app.R
import com.pegrow.app.data.BACKUP_MAX_BYTES
import com.pegrow.app.data.Book
import com.pegrow.app.data.BookFormatException
import com.pegrow.app.data.BookJson
import com.pegrow.app.data.BookStore
import com.pegrow.app.data.ItemList
import com.pegrow.app.data.ListColor
import com.pegrow.app.data.Loaded
import com.pegrow.app.data.Removal
import com.pegrow.app.data.Removed
import com.pegrow.app.data.RemovedList
import com.pegrow.app.data.backupBytes
import com.pegrow.app.data.itemCount
import com.pegrow.app.data.newId
import com.pegrow.app.data.readAtMost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "Pegrow"
private const val PREF_LIST = "list"
private const val PREF_THEME = "theme"
private const val PREF_COLOR_STYLE = "color_style"

/** 直している行 */
data class Editing(val itemId: String, val value: TextFieldValue)

/** 読み込んで、置き換えるか確かめているバックアップ */
data class PendingImport(val fileName: String, val book: Book, val savedAt: Instant)

/** 下に出す知らせ。同じ言葉を続けて出せるように、1回ごとに別のものにする */
class Notice(val text: String)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val appVersion = application.packageManager.getPackageInfo(application.packageName, 0).versionName.orEmpty()
    private val store = BookStore(application.filesDir, appVersion)

    /** まだ書いていない中身。新しいものだけを残す */
    private val pending = AtomicReference<Book?>(null)
    private val saveRequests = Channel<Unit>(Channel.CONFLATED)
    private val writeLock = Any()

    private var fresh = false

    var book by mutableStateOf(open())
        private set

    private var currentId by mutableStateOf(
        prefs.getString(PREF_LIST, null)?.takeIf { book.list(it) != null } ?: book.lists.first().id,
    )

    val current: ItemList get() = book.list(currentId) ?: book.lists.first()

    /** 末尾の「+」の行に打ちかけている文字 */
    var draft by mutableStateOf(TextFieldValue())
        private set

    var editing by mutableStateOf<Editing?>(null)
        private set

    /** 直前に消した項目かリスト。下の帯から戻せる */
    var removed by mutableStateOf<Removal?>(null)
        private set

    /** 増えたら、「+」の行にカーソルを置いてキーボードを出す */
    var addFocusRequest by mutableIntStateOf(0)
        private set

    /** 応じた分の [addFocusRequest]。画面の作り直しで二重に出さないようにする */
    var addFocusHandled = 0

    /** 増えたら、「+」の行が見える位置まで送る */
    var revealAdd by mutableIntStateOf(0)
        private set

    var showSettings by mutableStateOf(false)
        private set

    var theme by mutableStateOf(ThemeMode.of(prefs.getString(PREF_THEME, null)))
        private set

    var colorStyle by mutableStateOf(ColorStyle.of(prefs.getString(PREF_COLOR_STYLE, null)))
        private set

    var pendingImport by mutableStateOf<PendingImport?>(null)
        private set

    var notice by mutableStateOf<Notice?>(null)
        private set

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for (request in saveRequests) {
                // 続けて直している間は、まとめて書く
                delay(300)
                write()
            }
        }
        if (fresh) persist()
    }

    private fun open(): Book = when (val loaded = store.load()) {
        is Loaded.Ok -> loaded.book
        is Loaded.Recovered -> {
            Log.w(TAG, "控えから戻した")
            loaded.book
        }
        Loaded.Fresh, Loaded.Broken -> {
            if (loaded == Loaded.Broken) Log.e(TAG, "保存が読めない。ファイルは名前を変えて残した")
            fresh = true
            Book.initial(getApplication<Application>().getString(R.string.first_list_name))
        }
    }

    private fun persist() {
        pending.set(book)
        saveRequests.trySend(Unit)
    }

    private fun write() {
        synchronized(writeLock) {
            val next = pending.getAndSet(null) ?: return
            try {
                store.save(next)
            } catch (e: IOException) {
                Log.e(TAG, "保存できない", e)
                pending.compareAndSet(null, next)
            }
        }
    }

    private fun update(next: Book) {
        if (next == book) return
        book = next
        persist()
    }

    fun requestAddFocus() {
        addFocusRequest++
    }

    /**
     * 次に画面が前に出たら、末尾の行ですぐ書けるようにする。起動した直後と、一度離れたあと。
     * 裏で終了させられて作り直されたときも、ここは true から始まる
     */
    private var focusOnReturn = true

    fun enterForeground() {
        if (!focusOnReturn) return
        focusOnReturn = false
        // 設定を開いたまま戻ったとき（ファイルを選んだあとなど）は、出さない
        if (!showSettings) requestAddFocus()
    }

    /** アプリを離れるとき。打ちかけの行は項目にして、すぐ書く */
    fun leave() {
        commitDraft()
        write()
        focusOnReturn = true
    }

    override fun onCleared() {
        write()
    }

    fun select(listId: String) {
        if (listId == current.id || book.list(listId) == null) return
        finishTyping()
        forgetRemovedItems()
        show(listId)
    }

    /** 打ちかけの行と直している行を、今のリストに入れる。リストを切り替える前に呼ぶ */
    private fun finishTyping() {
        commitDraft()
        endEdit()
    }

    /** 項目の「元に戻す」は、そのリストを見ている間だけ。リストの分は残す */
    private fun forgetRemovedItems() {
        if (removed is Removed) removed = null
    }

    private fun show(listId: String) {
        currentId = listId
        prefs.edit().putString(PREF_LIST, listId).apply()
    }

    // ---- リスト

    /** 足したリストに切り替えて、そのまま書き始められるようにする */
    fun addList(name: String, color: ListColor) {
        val title = name.trim()
        if (title.isEmpty()) return
        finishTyping()
        forgetRemovedItems()
        val id = newId()
        update(book.addList(title, color, id))
        show(id)
        requestAddFocus()
    }

    fun updateList(listId: String, name: String, color: ListColor) {
        val title = name.trim()
        if (title.isNotEmpty()) update(book.updateList(listId, title, color))
    }

    /** 中の項目ごと消して、隣のリストに切り替える */
    fun deleteList(listId: String) {
        finishTyping()
        val (next, gone) = book.removeList(listId) ?: return
        val wasCurrent = current.id == listId
        update(next)
        removed = gone
        if (wasCurrent) show(next.lists[gone.index.coerceAtMost(next.lists.lastIndex)].id)
    }

    // ---- 末尾の「+」の行

    fun changeDraft(value: TextFieldValue) {
        if ('\n' !in value.text) {
            draft = value
            return
        }
        // 改行を1つ打っただけなら、行の途中でも1つの項目にする。複数行の貼り付けは1行ずつ
        val enter = value.text.length == draft.text.length + 1 && value.text.count { it == '\n' } == 1
        add(if (enter) value.text.replace("\n", "") else value.text)
    }

    fun commitDraft() {
        if (draft.text.isNotEmpty()) add(draft.text)
    }

    private fun add(text: String) {
        update(book.append(current.id, text))
        draft = TextFieldValue()
        revealAdd++
    }

    // ---- 項目

    fun startEdit(itemId: String, cursor: Int) {
        endEdit()
        val item = current.items.firstOrNull { it.id == itemId } ?: return
        editing = Editing(itemId, TextFieldValue(item.text, TextRange(cursor.coerceIn(0, item.text.length))))
    }

    fun changeEdit(itemId: String, value: TextFieldValue) {
        val now = editing?.takeIf { it.itemId == itemId } ?: return
        // 項目に改行の文字が残ると、保存したファイルが読めなくなる。'\r' だけの貼り付けも分ける
        if ('\n' in value.text || '\r' in value.text) {
            split(itemId, value.text, value.selection.end)
            return
        }
        editing = now.copy(value = value)
        update(book.setText(current.id, itemId, value.text))
    }

    /** キーボードの「次へ」。カーソルの位置で改行したのと同じにする */
    fun enterInEdit(itemId: String) {
        val value = editing?.takeIf { it.itemId == itemId }?.value ?: return
        val text = value.text.substring(0, value.selection.min) + "\n" + value.text.substring(value.selection.max)
        split(itemId, text, value.selection.min + 1)
    }

    private fun split(itemId: String, text: String, cursor: Int) {
        val result = book.splitItem(current.id, itemId, text, cursor) ?: return
        update(result.book)
        val focused = current.items.firstOrNull { it.id == result.focusId } ?: return
        editing = Editing(focused.id, TextFieldValue(focused.text, TextRange(result.cursor.coerceIn(0, focused.text.length))))
    }

    /** 直し終わる。[itemId] を渡したときは、その行を直している場合だけ。空になった項目は消す */
    fun endEdit(itemId: String? = null) {
        val now = editing ?: return
        if (itemId != null && now.itemId != itemId) return
        editing = null
        val item = current.items.firstOrNull { it.id == now.itemId } ?: return
        if (item.text.isBlank()) update(book.remove(current.id, setOf(item.id)).first)
    }

    fun toggle(itemId: String) {
        update(book.toggle(current.id, itemId))
    }

    fun move(from: Int, to: Int) {
        update(book.move(current.id, from, to))
    }

    // ---- 削除と、元に戻す

    fun delete(itemId: String) {
        if (editing?.itemId == itemId) editing = null
        remove(book.remove(current.id, setOf(itemId)))
    }

    fun removeDone() {
        if (current.items.any { it.id == editing?.itemId && it.done }) editing = null
        remove(book.removeDone(current.id))
    }

    private fun remove(result: Pair<Book, Removed>) {
        val (next, gone) = result
        if (gone.items.isEmpty()) return
        update(next)
        removed = gone
    }

    fun undoRemove() {
        val gone = removed ?: return
        removed = null
        if (gone is RemovedList) finishTyping()
        update(book.restore(gone))
        // 戻したリストを見せる
        if (gone is RemovedList) show(gone.list.id)
    }

    /** 帯を閉じる。[shown] を出したあとに別のものを消していたら、そのまま残す */
    fun dismissRemoved(shown: Removal) {
        if (removed === shown) removed = null
    }

    // ---- 設定

    fun openSettings() {
        finishTyping()
        notice = null
        showSettings = true
    }

    fun closeSettings() {
        showSettings = false
        notice = null
    }

    fun changeTheme(mode: ThemeMode) {
        theme = mode
        prefs.edit().putString(PREF_THEME, mode.name).apply()
        getApplication<Application>().getSystemService(UiModeManager::class.java).setApplicationNightMode(mode.night)
    }

    fun changeColorStyle(style: ColorStyle) {
        colorStyle = style
        prefs.edit().putString(PREF_COLOR_STYLE, style.name).apply()
    }

    fun dismissNotice(shown: Notice) {
        if (notice === shown) notice = null
    }

    private fun tell(id: Int, vararg args: Any) {
        // ファイルを選ぶ間にアプリが作り直されても、知らせは設定の画面に出す
        showSettings = true
        notice = Notice(getApplication<Application>().getString(id, *args))
    }

    // ---- バックアップ

    fun exportBackup(uri: Uri) {
        finishTyping()
        val snapshot = book
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = backupBytes(snapshot, Instant.now(), appVersion)
                    val resolver = getApplication<Application>().contentResolver
                    checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }.onFailure { Log.e(TAG, "書き出せない", it) }.isSuccess
            }
            tell(if (ok) R.string.backup_written else R.string.backup_write_failed)
        }
    }

    /** 全部読んで確かめるまで、今の中身には触れない */
    fun readBackup(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val bytes = checkNotNull(resolver.openInputStream(uri)).use { it.readAtMost(BACKUP_MAX_BYTES) }
                    val decoded = BookJson.decode(checkNotNull(bytes) { "大きすぎる" })
                    PendingImport(fileName(uri), decoded.book, decoded.savedAt)
                }
            }
            result.onSuccess {
                showSettings = true
                pendingImport = it
            }.onFailure {
                Log.w(TAG, "読み込めない: ${it.javaClass.simpleName}")
                tell(
                    when (it) {
                        is BookFormatException.NotBook -> R.string.not_backup
                        is BookFormatException.NewerVersion -> R.string.newer_backup
                        else -> R.string.read_failed
                    },
                )
            }
        }
    }

    fun cancelImport() {
        pendingImport = null
    }

    /** ファイルに書けてから、画面の中身を差し替える */
    fun confirmImport() {
        val request = pendingImport ?: return
        pendingImport = null
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                synchronized(writeLock) {
                    runCatching { store.save(request.book) }
                        .onSuccess { pending.set(null) }
                        .onFailure { Log.e(TAG, "置き換えられない", it) }
                        .isSuccess
                }
            }
            if (!ok) {
                tell(R.string.read_failed)
                return@launch
            }
            book = request.book
            // 書いている間に画面側で直したものがあっても、読み込んだ中身が残るようにする
            persist()
            editing = null
            draft = TextFieldValue()
            removed = null
            show(current.id)
            tell(R.string.restored, book.lists.size, book.itemCount)
        }
    }

    private fun fileName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        return name ?: getApplication<Application>().getString(R.string.chosen_file)
    }
}
