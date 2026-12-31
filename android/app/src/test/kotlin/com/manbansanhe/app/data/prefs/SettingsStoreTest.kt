package com.manbansanhe.app.data.prefs

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.manbansanhe.app.contract.Disguise
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.GridPrefs
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.PortablePrefs
import com.manbansanhe.app.contract.Privacy
import com.manbansanhe.app.contract.ProxyPolicy
import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.ReaderPrefs
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourcePrefs
import com.manbansanhe.app.contract.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreTest {
    private fun sourcePrefs(
        included: Boolean = true,
        apiRoute: String = "AUTO",
        imageRoute: String = "AUTO",
        quality: Quality = Quality.HIGH,
        original: Boolean = false,
        parallel: Int = 4,
        proxy: ProxyPolicy = ProxyPolicy.FollowSystem,
    ) = SourcePrefs(
        included = included,
        apiRoute = apiRoute,
        imageRoute = imageRoute,
        quality = quality,
        original = original,
        parallel = parallel,
        proxy = proxy,
    )

    private fun customSettings(
        style: ReaderLoadStyle = ReaderLoadStyle.BOOK,
        sources: Map<Source, SourcePrefs> = mapOf(
            Source.JM to sourcePrefs(),
            Source.PICA to sourcePrefs(
                apiRoute = "API_V2",
                imageRoute = "IMG-1",
                quality = Quality.ORIGINAL,
                original = true,
                parallel = 1,
                proxy = ProxyPolicy.Http("127.0.0.1", 65535),
            ),
            Source.EH to sourcePrefs(
                included = false,
                apiRoute = "EX",
                imageRoute = "TABLE_1",
                quality = Quality.LOW,
                parallel = 1,
                proxy = ProxyPolicy.Http("proxy.example.com", 1),
            ),
        ),
    ) = Settings(
        portable = PortablePrefs(
            theme = Theme.SYSTEM,
            palette = Palette.WISTERIA,
            icons = Icons.BASALT,
            splash = true,
            style = style,
            grids = mapOf(
                Grid.EXPLORE to GridPrefs(0, 12),
                Grid.FAVORITES to GridPrefs(6, 24),
                Grid.DOWNLOADED to GridPrefs(1, 36),
                Grid.HISTORY to GridPrefs(2, 40),
                Grid.SEARCH to GridPrefs(3, 40),
            ),
        ),
        reader = ReaderPrefs(
            mode = ReadingMode.MANGA_RTL,
            style = style,
            dim = 1f,
            oled = true,
            keepOn = true,
            volumeKeys = true,
        ),
        lightFrost = true,
        clipboard = true,
        grouped = true,
        sources = sources,
        realm = Realm.EX,
        privacy = Privacy(preventScreenshots = false, hideRecents = false),
        disguise = Disguise.WOODFISH,
    )

    @Test
    fun defaultsComeFromEmptyPreferences() {
        val settings = decodeSettings(emptyPreferences())

        assertEquals(Theme.LIGHT, settings.portable.theme)
        assertEquals(Palette.INK, settings.portable.palette)
        assertEquals(Icons.FROST, settings.portable.icons)
        assertTrue(settings.portable.splash)
        assertEquals(ReaderLoadStyle.LEVEL_BARS, settings.portable.style)
        assertEquals(ReadingMode.WEBTOON, settings.reader.mode)
        assertEquals(ReaderLoadStyle.LEVEL_BARS, settings.reader.style)
        assertEquals(0f, settings.reader.dim)
        assertFalse(settings.reader.oled)
        assertFalse(settings.reader.keepOn)
        assertTrue(settings.reader.volumeKeys)
        assertFalse(settings.lightFrost)
        assertFalse(settings.clipboard)
        assertFalse(settings.grouped)
        assertEquals(Realm.STANDARD, settings.realm)
        assertEquals(Privacy(preventScreenshots = false, hideRecents = true), settings.privacy)
        assertEquals(Disguise.DEFAULT, settings.disguise)

        assertEquals(
            mapOf(
                Grid.EXPLORE to GridPrefs(0, 40),
                Grid.FAVORITES to GridPrefs(0, 24),
                Grid.DOWNLOADED to GridPrefs(0, 24),
                Grid.HISTORY to GridPrefs(0, 24),
                Grid.SEARCH to GridPrefs(0, 40),
            ),
            settings.portable.grids,
        )

        assertEquals(Source.entries.toSet(), settings.sources.keys)
        Source.entries.forEach { source ->
            val prefs = settings.sources.getValue(source)
            assertEquals(source == Source.JM, prefs.included)
            assertEquals("AUTO", prefs.apiRoute)
            assertEquals("AUTO", prefs.imageRoute)
            assertEquals(Quality.HIGH, prefs.quality)
            assertFalse(prefs.original)
            assertEquals(if (source == Source.EH) 2 else 4, prefs.parallel)
            assertEquals(ProxyPolicy.FollowSystem, prefs.proxy)
        }
    }

    @Test
    fun roundTripPreservesEveryValueAndRemovesStaleKeys() {
        val original = customSettings()
        val prefs = mutablePreferencesOf(stringPreferencesKey("legacy.key") to "stale")

        writeSettings(prefs, original)

        assertEquals(original, decodeSettings(prefs))
        assertFalse(prefs.contains(stringPreferencesKey("legacy.key")))
    }

    @Test
    fun switchingAwayFromHttpDeletesHostAndPortOnlyForThatSource() {
        val original = customSettings()
        val updated = original.copy(
            sources = original.sources + (Source.PICA to sourcePrefs(proxy = ProxyPolicy.Direct)),
        )
        val prefs = mutablePreferencesOf()

        writeSettings(prefs, original)
        writeSettings(prefs, updated)

        val picaKeys = SettingsKeys.sources.getValue(Source.PICA)
        assertNull(prefs.asMap()[picaKeys.proxyHost])
        assertNull(prefs.asMap()[picaKeys.proxyPort])
        assertEquals("DIRECT", prefs[picaKeys.proxyMode])
        assertEquals(ProxyPolicy.Direct, decodeSettings(prefs).sources.getValue(Source.PICA).proxy)

        val ehKeys = SettingsKeys.sources.getValue(Source.EH)
        assertEquals("proxy.example.com", prefs[ehKeys.proxyHost])
        assertEquals(1, prefs[ehKeys.proxyPort])
    }

    @Test
    fun sharedStyleCanBeUpdatedFromPortableOrReaderSide() {
        val current = decodeSettings(emptyPreferences())

        val portableOnly = resolveUpdate(
            current,
            current.copy(portable = current.portable.copy(style = ReaderLoadStyle.BOOK)),
        )
        assertEquals(ReaderLoadStyle.BOOK, portableOnly.portable.style)
        assertEquals(ReaderLoadStyle.BOOK, portableOnly.reader.style)

        val readerOnly = resolveUpdate(
            portableOnly,
            portableOnly.copy(reader = portableOnly.reader.copy(style = ReaderLoadStyle.ORBIT)),
        )
        assertEquals(ReaderLoadStyle.ORBIT, readerOnly.portable.style)
        assertEquals(ReaderLoadStyle.ORBIT, readerOnly.reader.style)

        assertThrows(IllegalArgumentException::class.java) {
            resolveUpdate(
                readerOnly,
                readerOnly.copy(
                    portable = readerOnly.portable.copy(style = ReaderLoadStyle.PANELS),
                    reader = readerOnly.reader.copy(style = ReaderLoadStyle.DROPS),
                ),
            )
        }
    }

    @Test
    fun ordinaryUpdateCannotChangeDisguise() {
        val current = decodeSettings(emptyPreferences())
        assertThrows(IllegalArgumentException::class.java) {
            resolveUpdate(current, current.copy(disguise = Disguise.WOODFISH))
        }
    }

    @Test
    fun validationRejectsOutOfRangeSettingsAndKeepsDisguiseFailClosed() {
        val valid = decodeSettings(emptyPreferences())

        assertThrows(IllegalArgumentException::class.java) {
            validateSettings(valid.copy(reader = valid.reader.copy(dim = -0.01f)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateSettings(valid.copy(reader = valid.reader.copy(dim = Float.NaN)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateSettings(
                valid.copy(
                    portable = valid.portable.copy(
                        grids = valid.portable.grids + (Grid.EXPLORE to GridPrefs(7, 40)),
                    ),
                ),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateSettings(
                valid.copy(
                    portable = valid.portable.copy(
                        grids = valid.portable.grids + (Grid.SEARCH to GridPrefs(0, 20)),
                    ),
                ),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateSettings(
                valid.copy(
                    sources = valid.sources.mapValues { (_, prefs) -> prefs.copy(included = false) },
                ),
            )
        }
    }

    @Test
    fun sourceValidationRejectsUnsafeRoutesAndProxyValues() {
        validateSourcePrefs(
            Source.JM,
            sourcePrefs(parallel = 4, proxy = ProxyPolicy.Http("localhost", 8080)),
        )
        validateSourcePrefs(
            Source.PICA,
            sourcePrefs(parallel = 1, proxy = ProxyPolicy.Http("192.168.1.10", 1)),
        )
        validateSourcePrefs(Source.EH, sourcePrefs(parallel = 1))
        validateSourcePrefs(Source.EH, sourcePrefs(parallel = 2))

        assertThrows(IllegalArgumentException::class.java) {
            validateSourcePrefs(Source.EH, sourcePrefs(parallel = 3))
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateSourcePrefs(Source.JM, sourcePrefs(parallel = 5))
        }
        listOf("http://host", "host/path", "user@host", "a.b", "", "API 1").forEach { route ->
            assertThrows(IllegalArgumentException::class.java) {
                validateSourcePrefs(Source.JM, sourcePrefs(apiRoute = route))
            }
        }
        listOf(
            ProxyPolicy.Http("", 8080),
            ProxyPolicy.Http("http://host", 8080),
            ProxyPolicy.Http("user:pass@host", 8080),
            ProxyPolicy.Http("host/path", 8080),
            ProxyPolicy.Http("host:8080", 8080),
            ProxyPolicy.Http("host name", 8080),
            ProxyPolicy.Http("999.1.1.1", 8080),
            ProxyPolicy.Http("localhost", 0),
            ProxyPolicy.Http("localhost", 65536),
        ).forEach { proxy ->
            assertThrows(IllegalArgumentException::class.java) {
                validateSourcePrefs(Source.JM, sourcePrefs(proxy = proxy))
            }
        }
    }

    @Test
    fun corruptPersistedValuesReportErrorInsteadOfFallingBack() {
        assertThrows(SettingsCorruptionException::class.java) {
            decodeSettings(preferencesOf(stringPreferencesKey("ui.theme") to "NOT_A_THEME"))
        }
        assertThrows(SettingsCorruptionException::class.java) {
            decodeSettings(preferencesOf(stringPreferencesKey("reader.dim") to "0.5"))
        }
        assertThrows(SettingsCorruptionException::class.java) {
            decodeSettings(preferencesOf(floatPreferencesKey("reader.dim") to Float.NaN))
        }
        assertThrows(SettingsCorruptionException::class.java) {
            decodeSettings(preferencesOf(stringPreferencesKey("source.jm.api_route") to "http://evil"))
        }
        assertThrows(SettingsCorruptionException::class.java) {
            decodeSettings(preferencesOf(stringPreferencesKey("source.jm.proxy.mode") to "HTTP"))
        }
        assertThrows(SettingsCorruptionException::class.java) {
            decodeSettings(
                preferencesOf(
                    stringPreferencesKey("source.eh.proxy.mode") to "HTTP",
                    stringPreferencesKey("source.eh.proxy.host") to "localhost",
                    stringPreferencesKey("source.eh.proxy.port") to "8080",
                ),
            )
        }
    }
}
