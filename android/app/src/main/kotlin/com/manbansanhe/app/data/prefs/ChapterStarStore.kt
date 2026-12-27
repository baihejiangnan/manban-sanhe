package com.manbansanhe.app.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

const val MAX_CHAPTER_NOTE_LEN = 40

/** 将连续空白/换行折叠为单个空格并 trim；空串返回 null，超出上限截断。 */
fun sanitizeChapterNote(raw: String): String? {
    val cleaned = raw.replace(Regex("\\s+"), " ").trim()
    if (cleaned.isEmpty()) return null
    return if (cleaned.length > MAX_CHAPTER_NOTE_LEN) {
        cleaned.substring(0, MAX_CHAPTER_NOTE_LEN)
    } else {
        cleaned
    }
}

/** 清洗后更新章节备注 map：空结果移除该章节，否则写入/覆盖。 */
fun updateChapterNoteMap(
    current: Map<String, String>,
    chapterId: String,
    rawNote: String,
): Map<String, String> {
    val cleaned = sanitizeChapterNote(rawNote)
    return if (cleaned == null) {
        current - chapterId
    } else {
        current + (chapterId to cleaned)
    }
}

/** 纯函数章节星标集合切换器（添加/移除，返回新集合），支持独立 JVM 单测。 */
fun toggleChapterStarSet(current: Set<String>, chapterId: String): Set<String> =
    if (chapterId in current) current - chapterId else current + chapterId

/** 轻量章节星标持久化存储：SharedPreferences 落盘 + 进程内 StateFlow 响应式缓存。 */
object ChapterStarStore {
    private const val PREFS_NAME = "petalo_chapter_stars_v1"
    private const val KEY_PREFIX = "stars_"

    private const val NOTES_PREFS_NAME = "petalo_chapter_notes_v1"
    private const val NOTES_KEY_PREFIX = "notes_"

    private val cache = MutableStateFlow<Map<Long, Set<String>>>(emptyMap())
    private val loaded = ConcurrentHashMap.newKeySet<Long>()

    private val notesCache = MutableStateFlow<Map<Long, Map<String, String>>>(emptyMap())
    private val notesLoaded = ConcurrentHashMap.newKeySet<Long>()

    private fun prefKey(editionId: Long): String = "$KEY_PREFIX$editionId"

    private fun notesPrefKey(editionId: Long): String = "$NOTES_KEY_PREFIX$editionId"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun notesPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(NOTES_PREFS_NAME, Context.MODE_PRIVATE)

    private fun ensureLoaded(context: Context, editionId: Long) {
        if (editionId in loaded) return
        synchronized(this) {
            if (editionId in loaded) return
            val stored = prefs(context)
                .getStringSet(prefKey(editionId), emptySet())
                .orEmpty()
                .toSet()
            cache.value = cache.value + (editionId to stored)
            loaded.add(editionId)
        }
    }

    private fun ensureNotesLoaded(context: Context, editionId: Long) {
        if (editionId in notesLoaded) return
        synchronized(this) {
            if (editionId in notesLoaded) return
            val raw = notesPrefs(context).getString(notesPrefKey(editionId), null)
            val parsed = decodeNotes(raw)
            notesCache.value = notesCache.value + (editionId to parsed)
            notesLoaded.add(editionId)
        }
    }

    private fun decodeNotes(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.opt(key)
                if (value is String) result[key] = value
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeNotes(notes: Map<String, String>): String {
        val obj = JSONObject()
        notes.forEach { (key, value) -> obj.put(key, value) }
        return obj.toString()
    }

    private fun persistNotes(context: Context, editionId: Long, notes: Map<String, String>) {
        val editor = notesPrefs(context).edit()
        val key = notesPrefKey(editionId)
        if (notes.isEmpty()) editor.remove(key) else editor.putString(key, encodeNotes(notes))
        editor.apply()
    }

    fun observeStars(context: Context, editionId: Long): Flow<Set<String>> {
        ensureLoaded(context, editionId)
        return cache.map { it[editionId].orEmpty() }.distinctUntilChanged()
    }

    fun toggleStar(context: Context, editionId: Long, chapterId: String): Boolean {
        ensureLoaded(context, editionId)
        return synchronized(this) {
            val current = cache.value[editionId].orEmpty()
            val next = toggleChapterStarSet(current, chapterId)
            prefs(context)
                .edit()
                .putStringSet(prefKey(editionId), HashSet(next))
                .apply()
            cache.value = cache.value + (editionId to next)
            chapterId in next
        }
    }

    fun observeNotes(context: Context, editionId: Long): Flow<Map<String, String>> {
        ensureNotesLoaded(context, editionId)
        return notesCache.map { it[editionId].orEmpty() }.distinctUntilChanged()
    }

    fun setNote(context: Context, editionId: Long, chapterId: String, rawNote: String): String? {
        ensureNotesLoaded(context, editionId)
        return synchronized(this) {
            val current = notesCache.value[editionId].orEmpty()
            val next = updateChapterNoteMap(current, chapterId, rawNote)
            persistNotes(context, editionId, next)
            notesCache.value = notesCache.value + (editionId to next)
            sanitizeChapterNote(rawNote)
        }
    }

    fun clearNote(context: Context, editionId: Long, chapterId: String) {
        setNote(context, editionId, chapterId, "")
    }
}

/** 轻量 UI 首次提示持久化仓库。 */
object UiHintStore {
    private const val PREFS_NAME = "petalo_ui_hints_v1"
    private const val KEY_BOOKSHELF_MANAGE_DRAG_HINT = "bookshelf_manage_drag_hint_consumed"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun consumeBookshelfManageDragHint(context: Context): Boolean {
        val p = prefs(context)
        return synchronized(this) {
            if (p.getBoolean(KEY_BOOKSHELF_MANAGE_DRAG_HINT, false)) {
                false
            } else {
                p.edit().putBoolean(KEY_BOOKSHELF_MANAGE_DRAG_HINT, true).apply()
                true
            }
        }
    }
}
