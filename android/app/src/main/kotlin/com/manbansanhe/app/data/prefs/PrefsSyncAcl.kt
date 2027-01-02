package com.manbansanhe.app.data.prefs

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Typed representation of Android SharedPreferences entries for lossless JSON serialization.
 */
@Serializable
sealed interface PrefValue {
    @Serializable
    data class Str(val v: String) : PrefValue

    @Serializable
    data class Bool(val v: Boolean) : PrefValue

    @Serializable
    data class IntVal(val v: Int) : PrefValue

    @Serializable
    data class LongVal(val v: Long) : PrefValue

    @Serializable
    data class FloatVal(val v: Float) : PrefValue

    @Serializable
    data class StrSet(val v: Set<String>) : PrefValue
}

@Serializable
data class PrefsSyncSnapshot(
    val schemaVersion: Int = 1,
    val exportedAt: Long,
    val stores: Map<String, Map<String, PrefValue>>,
)

/**
 * Pure-JVM storage abstraction so PrefsSyncAcl can be characterization-tested without Android runtime.
 */
interface PrefsStorageAdapter {
    fun readAll(prefName: String): Map<String, PrefValue>
    fun writeAll(prefName: String, entries: Map<String, PrefValue>)
}

class AndroidPrefsStorageAdapter(context: Context) : PrefsStorageAdapter {
    private val app = context.applicationContext

    override fun readAll(prefName: String): Map<String, PrefValue> {
        val sp = app.getSharedPreferences(prefName, Context.MODE_PRIVATE)
        val out = LinkedHashMap<String, PrefValue>()
        for ((k, raw) in sp.all) {
            val typed = when (raw) {
                is String -> PrefValue.Str(raw)
                is Boolean -> PrefValue.Bool(raw)
                is Int -> PrefValue.IntVal(raw)
                is Long -> PrefValue.LongVal(raw)
                is Float -> PrefValue.FloatVal(raw)
                is Set<*> -> PrefValue.StrSet(raw.filterIsInstance<String>().toSet())
                else -> null
            }
            if (typed != null) out[k] = typed
        }
        return out
    }

    override fun writeAll(prefName: String, entries: Map<String, PrefValue>) {
        val editor = app.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit()
        for ((k, value) in entries) {
            when (value) {
                is PrefValue.Str -> editor.putString(k, value.v)
                is PrefValue.Bool -> editor.putBoolean(k, value.v)
                is PrefValue.IntVal -> editor.putInt(k, value.v)
                is PrefValue.LongVal -> editor.putLong(k, value.v)
                is PrefValue.FloatVal -> editor.putFloat(k, value.v)
                is PrefValue.StrSet -> editor.putStringSet(k, value.v)
            }
        }
        editor.apply()
    }
}

/**
 * Anti-Corruption Layer (ACL) unifying Petalo's portable SharedPreferences stores into a single
 * versioned SSOT for Backup v6 / WebDAV cloud sync, while keeping every legacy PREF_NAME and KEY_*
 * untouched (guaranteeing zero preference reset across app upgrades).
 *
 * Explicitly excludes:
 * - Security & auth vaults (AndroidLockVault, SourceAuthVault, WebDavConfigVault)
 * - Ephemeral/device-local caches (toast silences, update tracker cache, one-time UI drag hints)
 */
class PrefsSyncAcl(
    private val storage: PrefsStorageAdapter,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun exportSnapshot(): PrefsSyncSnapshot {
        val stores = LinkedHashMap<String, Map<String, PrefValue>>()
        for (prefName in PORTABLE_PREF_STORES) {
            val entries = storage.readAll(prefName)
            if (entries.isNotEmpty()) {
                stores[prefName] = entries
            }
        }
        return PrefsSyncSnapshot(
            schemaVersion = 1,
            exportedAt = now(),
            stores = stores,
        )
    }

    fun exportJson(): String = json.encodeToString(exportSnapshot())

    fun importJson(rawJson: String): Int {
        val snapshot = json.decodeFromString<PrefsSyncSnapshot>(rawJson)
        require(snapshot.schemaVersion == 1) { "不支持的偏好快照版本：v${snapshot.schemaVersion}" }
        var restoredEntries = 0
        for ((prefName, entries) in snapshot.stores) {
            if (prefName !in PORTABLE_PREF_STORE_SET) continue
            if (entries.isNotEmpty()) {
                storage.writeAll(prefName, entries)
                restoredEntries += entries.size
            }
        }
        return restoredEntries
    }

    companion object {
        /** Whitelisted portable preference files (never includes lock, auth, or WebDAV credentials). */
        val PORTABLE_PREF_STORES: List<String> = listOf(
            "manban_brand_palette_v1",
            "petalo_bookshelf_sort_v1",
            "petalo_shelf_collections_v1",
            "petalo_download_policy_v1",
            "petalo_explore_partitions_v1",
            "petalo_motion_prefs_v1",
            "petalo_reader_enhance_v1",
            "petalo_reading_stats_v1",
        )

        private val PORTABLE_PREF_STORE_SET: Set<String> = PORTABLE_PREF_STORES.toSet()

        /** Explicitly excluded device-local / ephemeral stores. */
        val EXCLUDED_EPHEMERAL_STORES: Set<String> = setOf(
            "petalo_source_toast_silence_v1",
            "petalo_update_tracker_v1",
            "petalo_ui_hints_v1",
            "petalo_chapter_stars_v1",
            "petalo_chapter_notes_v1",
        )
    }
}
