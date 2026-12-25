package com.manbansanhe.app.contract

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ContractTest {
    @Test
    fun anchorUsesZeroBasedPagesAndHalfOpenOffsets() {
        val first = ReadingAnchor(1L, null, 0, 0.0)
        assertNull(first.chapterId)
        val last = first.copy(chapterId = "001", normalizedOffset = Math.nextDown(1.0))
        assertEquals("001", last.chapterId)

        assertThrows(IllegalArgumentException::class.java) { first.copy(chapterId = "") }
        assertThrows(IllegalArgumentException::class.java) { first.copy(pageIndex = -1) }
        for (offset in listOf(-0.1, 1.0, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { first.copy(normalizedOffset = offset) }
        }
    }

    @Test
    fun indexedPagesStartAtOneAndReserveZeroTotalForEmptyResults() {
        val request = PageRequest.Indexed(page = 1, size = 24)
        val empty = PageResult.Indexed<String>(emptyList(), request.page, totalPages = 0)
        assertThrows(IllegalArgumentException::class.java) { request.copy(page = 0) }
        assertThrows(IllegalArgumentException::class.java) { request.copy(size = 0) }
        assertThrows(IllegalArgumentException::class.java) { empty.copy(page = 2) }
        assertThrows(IllegalArgumentException::class.java) { empty.copy(items = listOf("a")) }

        val last = PageResult.Indexed(listOf("b"), page = 2, totalPages = 2)
        assertThrows(IllegalArgumentException::class.java) { last.copy(page = 3) }
    }

    @Test
    fun cursorTokensCanBeReusedInBothDirections() {
        val start = PageRequest.Cursor(null, size = 1)
        assertThrows(IllegalArgumentException::class.java) { start.copy(size = -1) }
        val first = PageResult.Cursor(listOf("a"), next = "after:001", prev = null)
        val last = PageResult.Cursor(listOf("b"), next = null, prev = "before:002")
        assertNull(first.prev)
        assertEquals("after:001", start.copy(token = first.next).token)
        assertEquals("before:002", start.copy(token = last.prev).token)
        assertNull(last.next)
    }

    @Test
    fun backupV5RoundTripsOnlyPortableFieldsWithStableWireNames() {
        val json = Json {
            encodeDefaults = true
            explicitNulls = true
        }
        val backup = BackupV5(
            exportedAt = 100L,
            favorites = listOf(FavoriteV5(EditionKey(Source.JM, "001"), "漫瓣", 10L)),
            readingHistory = listOf(
                HistoryV5(EditionKey(Source.PICA, "002"), null, 0, 0.25, ReadingMode.WEBTOON, 20L, false)
            ),
            readChapters = listOf(MarkV5(EditionKey(Source.EH, "003"), "01", true, 30L)),
            preferences = PortablePrefs(
                Theme.SYSTEM, Palette.INK, Icons.TRI_COLOR, false, ReaderLoadStyle.LEVEL_BARS,
                mapOf(Grid.EXPLORE to GridPrefs(0, 40))
            )
        )
        val expected = json.parseToJsonElement(
            """
            {
              "schemaVersion": 5, "exportedAt": 100,
              "favorites": [{
                "key": {"source": "jm", "remoteId": "001"}, "title": "漫瓣", "addedAt": 10
              }],
              "readingHistory": [{
                "key": {"source": "pica", "remoteId": "002"}, "chapterId": null,
                "pageIndex": 0, "normalizedOffset": 0.25, "mode": "WEBTOON",
                "updatedAt": 20, "finished": false
              }],
              "readChapters": [{
                "key": {"source": "eh", "remoteId": "003"}, "chapterId": "01",
                "read": true, "updatedAt": 30
              }],
              "preferences": {
                "theme": "SYSTEM", "palette": "INK", "icons": "TRI_COLOR",
                "splash": false, "style": "LEVEL_BARS",
                "grids": {"EXPLORE": {"columns": 0, "limit": 40}}
              }
            }
            """
        )
        val encoded = json.encodeToString(backup)
        assertEquals(expected, json.parseToJsonElement(encoded))
        assertEquals(backup, json.decodeFromString<BackupV5>(encoded))
    }
}
