package com.manbansanhe.app.data.source

import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.ChapterInfo
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.MangaSource
import com.manbansanhe.app.contract.PageInfo
import com.manbansanhe.app.contract.PageRequest
import com.manbansanhe.app.contract.PageResult
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceCapabilities
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.config.SourceConfigStore

/**
 * 真实源 / 离线演示源按源实时可切换委托器（保持 MangaSource 冻结契约零破坏）：
 * - 当 configStore.isRealMode(source) == true 时走真实网络适配器；
 * - 当关闭真实模式（或无代理临时调试 UI）时无缝切回 MockSource。
 */
class SwitchableMangaSource(
    private val real: MangaSource,
    private val mock: MangaSource,
    private val configStore: SourceConfigStore,
) : MangaSource {
    init {
        require(real.source == mock.source)
    }

    override val source: Source = real.source

    private fun delegate(): MangaSource = if (configStore.isRealMode(source)) real else mock

    /** 暴露底层真实源（供解包 RealEhSource 使用 pagesAll / 缩略图区间接口，不破坏 MangaSource 契约）。 */
    fun realDelegate(): MangaSource = real

    fun isRealModeActive(): Boolean = configStore.isRealMode(source)

    override val capabilities: SourceCapabilities
        get() = delegate().capabilities

    override fun parse(input: String): EditionKey? =
        if (configStore.isRealMode(source)) {
            real.parse(input) ?: mock.parse(input)
        } else {
            mock.parse(input) ?: real.parse(input)
        }

    override suspend fun categories(): List<CategoryRef> = delegate().categories()

    override suspend fun tags(prefix: String): List<TagRef> = delegate().tags(prefix)

    override suspend fun browse(query: Query, request: PageRequest): PageResult<SourceItem> =
        delegate().browse(query, request)

    override suspend fun detail(remoteId: String): SourceItem = delegate().detail(remoteId)

    override suspend fun chapters(remoteId: String): List<ChapterInfo> = delegate().chapters(remoteId)

    override suspend fun pages(remoteId: String, chapterId: String?): List<PageInfo> =
        delegate().pages(remoteId, chapterId)
}
