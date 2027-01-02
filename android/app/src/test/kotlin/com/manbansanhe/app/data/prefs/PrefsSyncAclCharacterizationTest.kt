package com.manbansanhe.app.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Characterization tests locking Petalo's v0.3.2 legacy SharedPreferences schema & PrefsSyncAcl
 * lossless roundtrip guarantee (zero preference reset across upgrades / cloud sync).
 */
class PrefsSyncAclCharacterizationTest {

    private class InMemoryPrefsStorage : PrefsStorageAdapter {
        val backing = LinkedHashMap<String, LinkedHashMap<String, PrefValue>>()

        override fun readAll(prefName: String): Map<String, PrefValue> =
            backing[prefName]?.toMap() ?: emptyMap()

        override fun writeAll(prefName: String, entries: Map<String, PrefValue>) {
            val map = backing.getOrPut(prefName) { LinkedHashMap() }
            map.putAll(entries)
        }
    }

    @Test
    fun `lossless roundtrip preserves all v032 legacy keys and types across portable stores`() {
        val source = InMemoryPrefsStorage()
        source.writeAll(
            "manban_brand_palette_v1",
            mapOf(
                "brand_palette_id" to PrefValue.Str("apple"),
                "auto_night_palette" to PrefValue.Bool(true),
                "follow_platform_accent_v2" to PrefValue.Bool(true),
                "monochrome_default_active_v3" to PrefValue.Bool(false),
                "last_single_palette_v1" to PrefValue.Str("WISTERIA"),
                "glass_tier" to PrefValue.Str("liquid_blur"),
                "bookshelf_view_mode_v2" to PrefValue.Str("carousel_3d"),
                "search_entry_placement_v2" to PrefValue.Str("top_bar"),
                "icon_visual_style_v1" to PrefValue.Str("bare_duotone"),
                "onboarding_done_v1" to PrefValue.Bool(true),
            ),
        )
        source.writeAll(
            "petalo_bookshelf_sort_v1",
            mapOf(
                "field" to PrefValue.Str("ADDED_AT"),
                "ascending" to PrefValue.Bool(false),
                "layout_grouping" to PrefValue.Str("BY_SOURCE"),
            ),
        )
        source.writeAll(
            "petalo_download_policy_v1",
            mapOf(
                "wifi_only" to PrefValue.Bool(true),
                "max_concurrent_tasks" to PrefValue.IntVal(3),
            ),
        )
        source.writeAll(
            "petalo_motion_prefs_v1",
            mapOf(
                "splash_style" to PrefValue.Str("tri_petal"),
                "refresh_style" to PrefValue.Str("m1"),
                "search_style" to PrefValue.Str("n1"),
            ),
        )
        source.writeAll(
            "petalo_reader_enhance_v1",
            mapOf(
                "keep_screen_on" to PrefValue.Bool(true),
                "mini_status_bar" to PrefValue.Bool(true),
                "color_filter" to PrefValue.Str("warm_paper"),
                "page_turn_effect" to PrefValue.Str("cover_depth"),
                "auto_scroll_speed" to PrefValue.IntVal(3),
                "crop_borders" to PrefValue.Bool(true),
                "double_page_landscape" to PrefValue.Bool(true),
                "double_page_cover_single" to PrefValue.Bool(true),
                "preload_ahead_pages" to PrefValue.IntVal(8),
            ),
        )
        source.writeAll(
            "petalo_reading_stats_v1",
            mapOf("reading_stats_json" to PrefValue.Str("""{"totalSeconds":12345}""")),
        )

        val aclExport = PrefsSyncAcl(source, now = { 1766826000000L })
        val rawJson = aclExport.exportJson()

        val target = InMemoryPrefsStorage()
        val aclImport = PrefsSyncAcl(target)
        val restoredCount = aclImport.importJson(rawJson)

        assertEquals(28, restoredCount)
        for (storeName in PrefsSyncAcl.PORTABLE_PREF_STORES) {
            assertEquals(
                "Store $storeName drifted after roundtrip",
                source.readAll(storeName),
                target.readAll(storeName),
            )
        }
    }

    @Test
    fun `ephemeral and non-whitelisted stores are strictly excluded from export and import`() {
        val storage = InMemoryPrefsStorage()
        storage.writeAll("petalo_source_toast_silence_v1", mapOf("silenced_keys" to PrefValue.StrSet(setOf("jm:auth"))))
        storage.writeAll("petalo_update_tracker_v1", mapOf("update_records_json" to PrefValue.Str("{}")))
        storage.writeAll("cloud_sync_credentials", mapOf("token" to PrefValue.Str("SECRET")))
        storage.writeAll("petalo_bookshelf_sort_v1", mapOf("field" to PrefValue.Str("TITLE")))

        val acl = PrefsSyncAcl(storage)
        val exported = acl.exportJson()

        assertFalse(exported.contains("SECRET"))
        assertFalse(exported.contains("petalo_source_toast_silence_v1"))
        assertFalse(exported.contains("petalo_update_tracker_v1"))
        assertTrue(exported.contains("petalo_bookshelf_sort_v1"))

        // Malicious/unknown store injected into JSON must be ignored on import
        val injectedJson = """{"schemaVersion":1,"exportedAt":1,"stores":{"cloud_sync_credentials":{"token":{"type":"com.manbansanhe.app.data.prefs.PrefValue.Str","v":"HACK"}}}}"""
        val target = InMemoryPrefsStorage()
        val count = PrefsSyncAcl(target).importJson(injectedJson)
        assertEquals(0, count)
        assertTrue(target.readAll("cloud_sync_credentials").isEmpty())
    }
}
