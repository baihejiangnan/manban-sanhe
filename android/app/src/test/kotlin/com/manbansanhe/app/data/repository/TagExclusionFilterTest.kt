package com.manbansanhe.app.data.repository

import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.ExcludeRule
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.TagRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagExclusionFilterTest {

    private fun sampleItem(
        source: Source,
        title: String,
        tags: List<TagRef> = emptyList(),
        categories: List<CategoryRef> = emptyList(),
        synopsis: String? = null,
    ) = SourceItem(
        key = EditionKey(source, "1001"),
        title = title,
        author = "Tester",
        cover = null,
        synopsis = synopsis,
        tags = tags,
        categories = categories,
        totalPages = 24,
        chapterCount = 1,
    )

    @Test
    fun excludesTraditionalAndSimplifiedVariantsAcrossTagsAndCategories() {
        val picaItem = sampleItem(
            source = Source.PICA,
            title = "日常故事",
            tags = emptyList(),
            categories = listOf(CategoryRef(Source.PICA, "純愛", "純愛", "pica_cat")),
        )
        val simpRule = ExcludeRule(1L, null, null, "纯爱", enabled = true)
        assertTrue(CatalogFilters.isExcluded(picaItem, listOf(simpRule)))

        val jmTaggedItem = sampleItem(
            source = Source.JM,
            title = "校园日常",
            tags = listOf(TagRef(Source.JM, null, "單行本", "單行本")),
        )
        val singleBookRule = ExcludeRule(2L, Source.JM, null, "单行本", enabled = true)
        assertTrue(CatalogFilters.isExcluded(jmTaggedItem, listOf(singleBookRule)))
    }

    @Test
    fun excludesJmListItemWithEmptyTagsUsingCachedTagsOrTitleTokens() {
        val jmEmptyListItem = sampleItem(
            source = Source.JM,
            title = "[漢化] 深夜学院 [NTR]",
            tags = emptyList(),
            categories = listOf(CategoryRef(Source.JM, "同人", "同人", "jm_cat")),
        )
        // 1) 标题中带词边界的 NTR 可直接命中，且不会误杀普通英文词 "control"
        val ntrRule = ExcludeRule(1L, null, null, "ntr", enabled = true)
        assertTrue(CatalogFilters.isExcluded(jmEmptyListItem, listOf(ntrRule)))

        val safeControlItem = sampleItem(
            source = Source.JM,
            title = "Mind Control Academy",
            tags = emptyList(),
        )
        assertFalse(CatalogFilters.isExcluded(safeControlItem, listOf(ntrRule)))

        // 2) 列表接口没回传 tags，但 Room 之前详情页缓存了该作品的标签，依然必须被排除
        val cachedTags = listOf(TagRef(Source.JM, null, "重口", "重口"))
        val cachedRule = ExcludeRule(2L, Source.JM, null, "重口", enabled = true)
        val plainItem = sampleItem(source = Source.JM, title = "普通标题", tags = emptyList())
        assertTrue(CatalogFilters.isExcluded(plainItem, listOf(cachedRule), cachedTags = cachedTags))
    }

    @Test
    fun excludesEhGalleryByTranslatedChineseTagAndBuildsUpstreamEhTerms() {
        val ehItem = sampleItem(
            source = Source.EH,
            title = "Test Gallery",
            tags = listOf(TagRef(Source.EH, "female", "glasses", "glasses")),
        )
        val zhRule = ExcludeRule(1L, null, null, "眼镜", enabled = true)
        val translator: (String?, String) -> String? = { ns, raw ->
            if (ns == "female" && raw == "glasses") "眼镜" else raw
        }
        assertTrue(CatalogFilters.isExcluded(ehItem, listOf(zhRule), tagTranslator = translator))

        // 服务端 f_search 排除词拼装
        val rules = listOf(
            ExcludeRule(1L, Source.EH, "female", "glasses", enabled = true),
            ExcludeRule(2L, null, null, "ntr", enabled = true),
            ExcludeRule(3L, null, null, "纯爱", enabled = true),
            ExcludeRule(4L, Source.JM, null, "hanman", enabled = true),
            ExcludeRule(5L, Source.EH, "male", "disabled_tag", enabled = false),
        )
        val terms = CatalogFilters.buildEhExcludeTerms(
            rules = rules,
            reverseLookup = { q ->
                if (q == "纯爱") listOf("other" to "vanilla") else emptyList()
            },
        )
        assertEquals(
            listOf("-female:\"glasses\$\"", "-\"ntr\$\"", "-other:\"vanilla\$\""),
            terms,
        )
    }

    @Test
    fun respectsNamespaceSourceAndEnabledFlags() {
        val ehItem = sampleItem(
            source = Source.EH,
            title = "Glasses Story",
            tags = listOf(TagRef(Source.EH, "male", "glasses", "glasses")),
        )
        // 指定 female:glasses 不应误杀仅含 male:glasses 且标题带 glasses 的作品
        val femaleOnly = ExcludeRule(1L, Source.EH, "female", "glasses", enabled = true)
        assertFalse(CatalogFilters.isExcluded(ehItem, listOf(femaleOnly)))

        val disabled = ExcludeRule(2L, null, null, "glasses", enabled = false)
        assertFalse(CatalogFilters.isExcluded(ehItem, listOf(disabled)))

        val otherSource = ExcludeRule(3L, Source.PICA, null, "glasses", enabled = true)
        assertFalse(CatalogFilters.isExcluded(ehItem, listOf(otherSource)))
    }

    @Test
    fun matchesCompoundTagsAndReturnsMatchedLabelsForDirectWarning() {
        val jmAlbum = sampleItem(
            source = Source.JM,
            title = "普通校园物语",
            tags = listOf(
                TagRef(Source.JM, null, "NTR/出軌", "NTR/出軌"),
                TagRef(Source.JM, null, "純愛後宮", "純愛後宮"),
                TagRef(Source.JM, null, "Control", "Control"),
            ),
        )
        val rules = listOf(
            ExcludeRule(1L, null, null, "ntr", enabled = true),
            ExcludeRule(2L, Source.JM, null, "纯爱", enabled = true),
            ExcludeRule(3L, null, null, "重口", enabled = true),
        )
        assertEquals(listOf("ntr", "纯爱"), CatalogFilters.matchedExcludeRules(jmAlbum, rules))

        // Control 绝不被 ntr 误杀
        val safeAlbum = sampleItem(
            source = Source.JM,
            title = "Country Entry Control",
            tags = listOf(TagRef(Source.JM, null, "mind control", "mind control")),
        )
        assertTrue(CatalogFilters.matchedExcludeRules(safeAlbum, listOf(rules.first())).isEmpty())
    }

    @Test
    fun parsesBatchExcludeInputsAndNormalizesChineseNamespaces() {
        val parsed = CatalogFilters.parseExcludeInputs("#ntr，重口、 女性：眼镜; NTR; 剧情:反转\n-触手")
        assertEquals(
            listOf(
                null to "ntr",
                null to "重口",
                "female" to "眼镜",
                null to "剧情:反转",
                null to "触手",
            ),
            parsed,
        )
    }
}
