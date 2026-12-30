package com.manbansanhe.app

import androidx.compose.ui.graphics.Color
import com.manbansanhe.app.contract.ChapterInfo
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.data.network.pruneImageOriginalsCacheByLru
import com.manbansanhe.app.data.prefs.ConcreteSplashStyles
import com.manbansanhe.app.data.prefs.MotionPrefs
import com.manbansanhe.app.data.prefs.ReaderPageTurnEffect
import com.manbansanhe.app.data.prefs.RefreshMotionStyle
import com.manbansanhe.app.data.prefs.SearchMotionStyle
import com.manbansanhe.app.data.prefs.SplashMotionStyle
import com.manbansanhe.app.data.prefs.parseSplashMotionStyle
import com.manbansanhe.app.data.prefs.resolveConcreteSplashStyle
import com.manbansanhe.app.data.source.pica.RealPicaSource
import com.manbansanhe.app.presentation.DetailDirectoryMode
import com.manbansanhe.app.presentation.resolveDetailDirectoryMode
import com.manbansanhe.app.ui.designsystem.motion.ConcreteReaderStyles
import com.manbansanhe.app.ui.designsystem.motion.computePullRefreshPocketDp
import com.manbansanhe.app.ui.designsystem.motion.PetaloMangaCollageSlots
import com.manbansanhe.app.ui.designsystem.motion.SPLASH_PANEL_COUNT
import com.manbansanhe.app.ui.designsystem.motion.labelZh
import com.manbansanhe.app.ui.designsystem.motion.normalizeReaderLoadStyle
import com.manbansanhe.app.ui.designsystem.motion.resolveLoaderTriColors
import com.manbansanhe.app.ui.screen.reader.computePageTurnTransform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase17FixesAndPageEffectsTest {

    @Test
    fun detailDirectoryMode_neverDisguisesMissingSeriesAsSingleGallery() {
        // 声明 24 话但尚未拉取完毕
        assertEquals(
            DetailDirectoryMode.LOADING_SERIES,
            resolveDetailDirectoryMode(loading = true, loadedChapterCount = 0, declaredChapterCount = 24),
        )
        // 加载结束仍为 0 话但作品声明多话：明确走缺失重试态，绝不伪装成单话全本
        assertEquals(
            DetailDirectoryMode.MISSING_SERIES_CHAPTERS,
            resolveDetailDirectoryMode(loading = false, loadedChapterCount = 0, declaredChapterCount = 24),
        )
        // 已拉到多话：正常走长篇多话目录
        assertEquals(
            DetailDirectoryMode.MULTI_CHAPTER_SERIES,
            resolveDetailDirectoryMode(loading = false, loadedChapterCount = 24, declaredChapterCount = 24),
        )
        // 单话/无分话画廊：正常走单话全本
        assertEquals(
            DetailDirectoryMode.SINGLE_GALLERY,
            resolveDetailDirectoryMode(loading = false, loadedChapterCount = 0, declaredChapterCount = 1),
        )
        assertEquals(
            DetailDirectoryMode.SINGLE_GALLERY,
            resolveDetailDirectoryMode(loading = false, loadedChapterCount = 1, declaredChapterCount = 1),
        )
    }

    @Test
    fun picaChapters_dedupAndNumericSort() {
        val raw = listOf(
            ChapterInfo("10", "第10话", null),
            ChapterInfo("2", "", null),
            ChapterInfo("2", "第2话（修正）", null),
            ChapterInfo("1", "第1话", null),
        )
        val normalized = RealPicaSource.normalizePicaChapters(raw)
        assertEquals(listOf("1", "2", "10"), normalized.map { it.id })
        assertEquals("第2话（修正）", normalized[1].title)
    }

    @Test
    fun picaFallbackChapterOrder_picksLowestRealOrderWhenDefaultFails() {
        val epsStartingAtTwo = listOf(
            ChapterInfo("5", "第5话", null),
            ChapterInfo("2", "第2话", null),
            ChapterInfo("3", "第3话", null),
        )
        assertEquals("2", RealPicaSource.resolvePicaFallbackChapterOrder("1", epsStartingAtTwo))
        assertNull(RealPicaSource.resolvePicaFallbackChapterOrder("2", epsStartingAtTwo))
        assertNull(RealPicaSource.resolvePicaFallbackChapterOrder("1", emptyList()))
    }

    @Test
    fun coverDepthEffect_placesTopSheetAboveDepthUnderlayInBothLtrAndRtl() {
        for (rtl in listOf(false, true)) {
            val top = computePageTurnTransform(ReaderPageTurnEffect.COVER_DEPTH, rawOffset = -0.4f, rtl = rtl)
            val under = computePageTurnTransform(ReaderPageTurnEffect.COVER_DEPTH, rawOffset = 0.6f, rtl = rtl)
            assertTrue("上层页 zIndex 应高于下层页", top.zIndex > under.zIndex)
            assertTrue("上层页滑动时应产生纸边阴影", top.edgeShadowAlpha > 0.1f)
            assertTrue("下层页应微缩并带景深暗幕", under.scale < 0.99f && under.dimScrimAlpha > 0.1f)
            assertEquals("上层阴影边缘应与翻页方向一致", !rtl, top.edgeShadowOnRight)
        }
    }

    @Test
    fun paperCurlEffect_rotatesAroundBookSpineWithOppositeSignForRtl() {
        val ltrOut = computePageTurnTransform(ReaderPageTurnEffect.PAPER_CURL, rawOffset = -0.5f, rtl = false)
        val rtlOut = computePageTurnTransform(ReaderPageTurnEffect.PAPER_CURL, rawOffset = -0.5f, rtl = true)
        assertEquals(0f, ltrOut.pivotX, 0.001f)
        assertEquals(1f, rtlOut.pivotX, 0.001f)
        assertTrue("LTR 向左翻起应为负 rotationY", ltrOut.rotationY < -30f)
        assertTrue("RTL 向右翻起应为正 rotationY", rtlOut.rotationY > 30f)
        assertTrue("翻折中点应出现折痕流光", ltrOut.creaseHighlightAlpha > 0.15f && rtlOut.creaseHighlightAlpha > 0.15f)
    }

    @Test
    fun softFadeAndSlideEffects_behaveDeterministically() {
        val fadeMid = computePageTurnTransform(ReaderPageTurnEffect.SOFT_FADE, rawOffset = 0.5f, rtl = false)
        assertEquals(-0.5f, fadeMid.translationXFraction, 0.001f)
        assertEquals(0.5f, fadeMid.alpha, 0.001f)
        assertTrue(fadeMid.scale < 1f)

        val fadeMidRtl = computePageTurnTransform(ReaderPageTurnEffect.SOFT_FADE, rawOffset = 0.5f, rtl = true)
        assertEquals(0.5f, fadeMidRtl.translationXFraction, 0.001f)

        val slide = computePageTurnTransform(ReaderPageTurnEffect.SLIDE, rawOffset = -0.5f, rtl = false)
        assertEquals(0f, slide.translationXFraction, 0.001f)
        assertEquals(1f, slide.scale, 0.001f)
        assertEquals(1f, slide.alpha, 0.001f)
        assertEquals(0f, slide.rotationY, 0.001f)
    }

    @Test
    fun motionMatrix_threeMangaSplashesWithRandomAndLegacyFallback() {
        val defaults = MotionPrefs()
        assertEquals(SplashMotionStyle.ASSEMBLE, defaults.splashStyle)
        assertEquals(RefreshMotionStyle.ROSE_MORPH, defaults.refreshStyle)
        assertEquals(SearchMotionStyle.AURA_RING, defaults.searchStyle)
        assertEquals(4, SplashMotionStyle.entries.size)
        assertEquals(3, ConcreteSplashStyles.size)
        // 老版本已保存的三瓣动效 ID 平滑回退到新版默认「分镜拼装」，random 保持随机
        assertEquals(SplashMotionStyle.ASSEMBLE, parseSplashMotionStyle("fan_spin"))
        assertEquals(SplashMotionStyle.ASSEMBLE, parseSplashMotionStyle("ink_fan"))
        assertEquals(SplashMotionStyle.ASSEMBLE, parseSplashMotionStyle(null))
        assertEquals(SplashMotionStyle.RANDOM, parseSplashMotionStyle("random"))
        assertEquals(SplashMotionStyle.SWEEP, parseSplashMotionStyle("manga_sweep"))
        assertEquals(SplashMotionStyle.BLOOM, parseSplashMotionStyle("manga_bloom"))
        // 随机开屏种子必须严格映射到 3 款具体编排之一，绝不递归返回 RANDOM
        val picked = (0L until 9L).map { resolveConcreteSplashStyle(SplashMotionStyle.RANDOM, it) }.toSet()
        assertEquals(ConcreteSplashStyles.toSet(), picked)
        assertEquals(SplashMotionStyle.BLOOM, resolveConcreteSplashStyle(SplashMotionStyle.BLOOM, 99L))

        // 校验 25 张漫画分镜全覆盖，且主展示图 1..5（索引 0..4）均处于最高层核心主展位
        val coveredTiles = PetaloMangaCollageSlots.map { it.tileIndex }.toSet()
        assertEquals((0 until SPLASH_PANEL_COUNT).toSet(), coveredTiles)
        val heroSlots = PetaloMangaCollageSlots.filter { it.tileIndex in 0..4 }
        assertEquals(5, heroSlots.size)
        assertTrue(heroSlots.all { it.z >= 8 && it.depth >= 1.0f })

        assertEquals(2, RefreshMotionStyle.entries.size)
        assertEquals(2, SearchMotionStyle.entries.size)
        assertEquals(listOf(ReaderLoadStyle.PANELS, ReaderLoadStyle.BOOK), ConcreteReaderStyles)
        assertEquals("极简胶囊心跳", ReaderLoadStyle.PANELS.labelZh())
        assertEquals("莫比乌斯流光", ReaderLoadStyle.BOOK.labelZh())
        assertEquals("随机切换", ReaderLoadStyle.RANDOM.labelZh())
        assertEquals(ReaderLoadStyle.PANELS, normalizeReaderLoadStyle(ReaderLoadStyle.LEVEL_BARS))
        assertEquals(ReaderLoadStyle.PANELS, normalizeReaderLoadStyle(ReaderLoadStyle.DROPS))
        assertEquals(ReaderLoadStyle.BOOK, normalizeReaderLoadStyle(ReaderLoadStyle.BOOK))
    }

    @Test
    fun loaderTriColors_followsPaletteAndProtectsDarkMonochromeCanvas() {
        val jm = Color(0xFFE07A47)
        val pica = Color(0xFFE15A6B)
        val eh = Color(0xFF2E9E76)

        // 三源流光模式返回三源釉彩
        val tri = resolveLoaderTriColors(Color(0xFF18181B), true, jm, pica, eh, onDarkCanvas = true)
        assertEquals(listOf(jm, pica, eh), tri)

        // 极简墨白在深色画布自动转银白三阶（绝不黑底画黑线）
        val monoDark = resolveLoaderTriColors(Color(0xFF18181B), false, jm, pica, eh, onDarkCanvas = true)
        assertTrue("深色画布极简墨白首色应为高亮度银白", monoDark[0].red > 0.9f && monoDark[0].blue > 0.9f)

        // 极简墨白在浅色画布使用墨灰三阶
        val monoLight = resolveLoaderTriColors(Color(0xFF18181B), false, jm, pica, eh, onDarkCanvas = false)
        assertTrue("浅色画布极简墨白首色应为深墨色", monoLight[0].red < 0.2f && monoLight[0].blue < 0.2f)

        // 单色强调主题派生亮/主/深三阶
        val pine = Color(0xFF0F829E)
        val single = resolveLoaderTriColors(pine, false, jm, pica, eh, onDarkCanvas = true)
        assertEquals(pine, single[1])
        assertTrue("单色派生亮阶应高于主色", single[0].green > single[1].green)
        assertTrue("单色派生深阶应暗于主色", single[2].green < single[1].green)
    }

    @Test
    fun pullRefreshPocket_dampsOverpullAndHoldsDuringRefresh() {
        assertEquals(0f, computePullRefreshPocketDp(0f, isRefreshing = false), 0.001f)
        assertEquals(28f, computePullRefreshPocketDp(0.5f, isRefreshing = false), 0.001f)
        assertEquals(56f, computePullRefreshPocketDp(1.0f, isRefreshing = false), 0.001f)
        val overpull = computePullRefreshPocketDp(2.0f, isRefreshing = false)
        assertTrue("过拉阻尼应介于 56dp 与 74dp 之间，实际=$overpull", overpull > 56f && overpull < 74f)
        assertEquals(56f, computePullRefreshPocketDp(0f, isRefreshing = true), 0.001f)
    }

    @Test
    fun imageOriginalsLruPruner_evictsOldestOnlyAndProtectsNonOriginals() {
        val root = java.nio.file.Files.createTempDirectory("petalo_lru_test").toFile()
        try {
            val origDir = java.io.File(root, "JM/STANDARD/originals").apply { mkdirs() }
            val otherDir = java.io.File(root, "JM/STANDARD/coil").apply { mkdirs() }
            val fOld = java.io.File(origDir, "a.jpg").apply { writeBytes(ByteArray(400)); setLastModified(1_000L) }
            val fMid = java.io.File(origDir, "b.jpg").apply { writeBytes(ByteArray(400)); setLastModified(2_000L) }
            val fNew = java.io.File(origDir, "c.jpg").apply { writeBytes(ByteArray(400)); setLastModified(3_000L) }
            val fOther = java.io.File(otherDir, "keep.bin").apply { writeBytes(ByteArray(500)); setLastModified(500L) }

            // 总计 originals 1200 bytes > maxBytes 1000 -> 目标水位 850 bytes -> 仅淘汰最老的 a.jpg
            val removed = pruneImageOriginalsCacheByLru(root, maxBytes = 1000L)
            assertEquals(1, removed)
            assertTrue("最老缓存应被淘汰", !fOld.exists())
            assertTrue("较新缓存应保留", fMid.exists() && fNew.exists())
            assertTrue("非 originals 目录文件绝不被误删", fOther.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
