package com.manbansanhe.app

import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.SearchFilter
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.presentation.resolveSearchActiveSources
import com.manbansanhe.app.presentation.shouldExecuteSearchOnFilterApply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase18：源隔离（未启用源绝不被搜索）与筛选应用时机（切源不触发空词全量搜索）。
 */
class Phase18SourceIsolationAndSearchTest {

    private fun filter(
        sources: Set<Source>,
        categories: Set<CategoryRef> = emptySet(),
        tags: Set<TagRef> = emptySet(),
        sort: String? = null,
    ) = SearchFilter(sources, categories, tags, sort)

    @Test
    fun onlyJmEnabled_fullRequestIsConstrainedToJm() {
        assertEquals(
            setOf(Source.JM),
            resolveSearchActiveSources(Source.entries.toSet(), setOf(Source.JM)),
        )
    }

    @Test
    fun jmAndPicaEnabled_fullRequestConstrained_singleJmPreserved() {
        val enabled = setOf(Source.JM, Source.PICA)
        assertEquals(
            setOf(Source.JM, Source.PICA),
            resolveSearchActiveSources(Source.entries.toSet(), enabled),
        )
        assertEquals(
            setOf(Source.JM),
            resolveSearchActiveSources(setOf(Source.JM), enabled),
        )
    }

    @Test
    fun emptyRequestFallsBackToEnabled_orAllWhenEnabledEmpty() {
        assertEquals(
            setOf(Source.JM, Source.PICA),
            resolveSearchActiveSources(emptySet(), setOf(Source.JM, Source.PICA)),
        )
        assertEquals(
            Source.entries.toSet(),
            resolveSearchActiveSources(emptySet(), emptySet()),
        )
    }

    @Test
    fun emptyDraftWithoutFiltersAndNoActiveResult_doesNotExecuteSearch() {
        assertFalse(
            shouldExecuteSearchOnFilterApply(
                draft = "",
                filter = filter(setOf(Source.JM)),
                hasActiveResult = false,
            ),
        )
        assertFalse(
            shouldExecuteSearchOnFilterApply(
                draft = "   ",
                filter = filter(Source.entries.toSet()),
                hasActiveResult = false,
            ),
        )
    }

    @Test
    fun keywordOrCategoryOrTagOrActiveResult_executesSearch() {
        val category = CategoryRef(Source.JM, "0", "全部", "category")
        val tag = TagRef(Source.JM, null, "纯爱", "纯爱")
        assertTrue(
            shouldExecuteSearchOnFilterApply(
                draft = "关键词",
                filter = filter(setOf(Source.JM)),
                hasActiveResult = false,
            ),
        )
        assertTrue(
            shouldExecuteSearchOnFilterApply(
                draft = "",
                filter = filter(setOf(Source.JM), categories = setOf(category)),
                hasActiveResult = false,
            ),
        )
        assertTrue(
            shouldExecuteSearchOnFilterApply(
                draft = "",
                filter = filter(setOf(Source.JM), tags = setOf(tag)),
                hasActiveResult = false,
            ),
        )
        assertTrue(
            shouldExecuteSearchOnFilterApply(
                draft = "",
                filter = filter(setOf(Source.JM)),
                hasActiveResult = true,
            ),
        )
    }
}
