package com.manbansanhe.app.data.source.eh

import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.PageResult
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.extras.RemoteComment
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

data class EhDetailParsed(
    val item: SourceItem,
    val pageLinks: List<String>,
    val thumbPageCount: Int,
    val comments: List<RemoteComment> = emptyList(),
)

data class EhImagePageParsed(
    val imageUrl: String,
    val originalUrl: String?,
    val reloadNl: String?,
)

/**
 * 纯 JVM E-Hentai / ExHentai HTML 解析器（无 Android 框架依赖，支持 100% 离线单测）：
 * - 优先解析 Extended 视图（dm_e），并向后兜底 Compact / Thumbnail 视图；
 * - 精准解析游标分页 next/prev token、分组 namespace:tag、画廊页链与 nl 重载参数。
 */
object EhHtmlParser {
    private val galleryUrlRegex = Regex("""(?:^|/)g/(\d+)/([0-9a-fA-F]+)""")
    private val bgUrlRegex = Regex("""url\(["']?([^"')]+)["']?\)""")
    private val pagesCountRegex = Regex("""(\d+)\s*pages""", RegexOption.IGNORE_CASE)
    private val nlRegex = Regex("""nl\(\s*['"]([^'"]+)['"]\s*\)""")
    private val nextParamRegex = Regex("""[?&]next=([^&]+)""")
    private val prevParamRegex = Regex("""[?&]prev=([^&]+)""")
    private val pageParamRegex = Regex("""[?&]p=(\d+)""")

    val standardCategories: List<Pair<String, Int>> = listOf(
        "Doujinshi" to 2,
        "Manga" to 4,
        "Artist CG" to 8,
        "Game CG" to 16,
        "Western" to 512,
        "Non-H" to 256,
        "Image Set" to 32,
        "Cosplay" to 64,
        "Asian Porn" to 128,
        "Misc" to 1,
    )

    fun parseGalleryKey(input: String): EditionKey? {
        val trimmed = input.trim()
        val m = galleryUrlRegex.find(trimmed)
        if (m != null) {
            return EditionKey(Source.EH, "${m.groupValues[1]}/${m.groupValues[2]}")
        }
        val direct = Regex("""^(?:eh#?)?(\d{4,10})/([0-9a-fA-F]{4,16})$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
        if (direct != null) {
            return EditionKey(Source.EH, "${direct.groupValues[1]}/${direct.groupValues[2]}")
        }
        return null
    }

    fun parseGalleryList(html: String): PageResult.Cursor<SourceItem> {
        val doc = Jsoup.parse(html)
        val items = mutableListOf<SourceItem>()

        // 1. Extended / Compact 表格行（tr 含 /g/{gid}/{token}）
        val rows = doc.select("table.itg tr")
        for (row in rows) {
            val link = row.selectFirst("a[href*=/g/]") ?: continue
            val key = parseGalleryKey(link.attr("href")) ?: continue
            val title = row.selectFirst(".glink")?.text()?.trim()?.ifBlank { null }
                ?: link.text().trim().ifBlank { continue }
            val cover = extractImgSrc(row.selectFirst(".glthumb img, .gl1e img, img"))
            val catName = row.selectFirst(".cn, .cs")?.text()?.trim().orEmpty()
            val catList = if (catName.isNotEmpty()) {
                listOf(CategoryRef(Source.EH, catName.lowercase(), catName, "eh_cat"))
            } else {
                emptyList()
            }
            val tags = row.select(".gt, .gtl").mapNotNull { el ->
                parseTagString(el.attr("title").ifBlank { el.text() })
            }.distinctBy { "${it.namespace}:${it.rawName}" }
            val author = tags.firstOrNull { it.namespace == "artist" || it.namespace == "group" }?.displayName
                ?: row.selectFirst(".gl4c a, .gl3e a[href*=/uploader/]")?.text()?.trim()
            val pageCount = pagesCountRegex.find(row.text())?.groupValues?.get(1)?.toIntOrNull()

            items.add(
                SourceItem(
                    key = key,
                    title = title,
                    author = author,
                    cover = cover,
                    synopsis = null,
                    tags = tags,
                    categories = catList,
                    totalPages = pageCount,
                    chapterCount = 1,
                ),
            )
        }

        // 2. Thumbnail 视图兜底（div.gl1t）
        if (items.isEmpty()) {
            val cards = doc.select("div.gl1t")
            for (card in cards) {
                val link = card.selectFirst("a[href*=/g/]") ?: continue
                val key = parseGalleryKey(link.attr("href")) ?: continue
                val title = card.selectFirst(".glink")?.text()?.trim()?.ifBlank { null } ?: continue
                val cover = extractImgSrc(card.selectFirst("img"))
                val catName = card.selectFirst(".cs")?.text()?.trim().orEmpty()
                val catList = if (catName.isNotEmpty()) {
                    listOf(CategoryRef(Source.EH, catName.lowercase(), catName, "eh_cat"))
                } else {
                    emptyList()
                }
                val pageCount = pagesCountRegex.find(card.text())?.groupValues?.get(1)?.toIntOrNull()
                items.add(
                    SourceItem(
                        key = key,
                        title = title,
                        author = null,
                        cover = cover,
                        synopsis = null,
                        tags = emptyList(),
                        categories = catList,
                        totalPages = pageCount,
                        chapterCount = 1,
                    ),
                )
            }
        }

        val nextHref = doc.selectFirst("a#dnext, a#unext")?.attr("href").orEmpty()
        val prevHref = doc.selectFirst("a#dprev, a#uprev")?.attr("href").orEmpty()
        var nextToken = nextParamRegex.find(nextHref)?.groupValues?.get(1)?.let { "next:$it" }
        var prevToken = prevParamRegex.find(prevHref)?.groupValues?.get(1)?.let { "prev:$it" }

        // 兼容 toplists.php 的页码分页条（table.ptt 中的 > / < 链接含 ?tl=xx&p=N）
        if (nextToken == null && prevToken == null) {
            val pttLinks = doc.select("table.ptt td a")
            for (a in pttLinks) {
                val txt = a.text().trim()
                val href = a.attr("href")
                val pNum = pageParamRegex.find(href)?.groupValues?.get(1) ?: continue
                if (txt == ">" || txt == "›") nextToken = "p:$pNum"
                if (txt == "<" || txt == "‹") prevToken = "p:$pNum"
            }
        }

        return PageResult.Cursor(
            items = items.distinctBy { it.key.remoteId },
            next = nextToken,
            prev = prevToken,
        )
    }

    fun parseGalleryDetail(html: String, remoteId: String): EhDetailParsed {
        val doc = Jsoup.parse(html)
        val gn = doc.selectFirst("#gn")?.text()?.trim().orEmpty()
        val gj = doc.selectFirst("#gj")?.text()?.trim().orEmpty()
        val title = gj.ifBlank { gn }.ifBlank { "EH#$remoteId" }

        val coverStyle = doc.selectFirst("#gd1 > div")?.attr("style").orEmpty()
        val cover = bgUrlRegex.find(coverStyle)?.groupValues?.get(1)
            ?: extractImgSrc(doc.selectFirst("#gd1 img"))

        val catName = doc.selectFirst("#gdc .cs, #gdc .cn")?.text()?.trim().orEmpty()
        val cats = if (catName.isNotEmpty()) {
            listOf(CategoryRef(Source.EH, catName.lowercase(), catName, "eh_cat"))
        } else {
            emptyList()
        }

        val tags = mutableListOf<TagRef>()
        for (tr in doc.select("#taglist tr")) {
            val nsRaw = tr.selectFirst("td.tc")?.text()?.trim()?.trimEnd(':')?.lowercase()?.ifBlank { null }
            for (a in tr.select("td a")) {
                val raw = a.text().trim()
                if (raw.isNotEmpty()) {
                    tags.add(TagRef(Source.EH, nsRaw, raw, raw))
                }
            }
        }

        val author = tags.firstOrNull { it.namespace == "artist" || it.namespace == "group" }?.displayName
            ?: doc.selectFirst("#gdn a")?.text()?.trim()

        val lengthText = doc.select("#gdd tr").firstOrNull { it.text().contains("Length", ignoreCase = true) }?.text().orEmpty()
        val totalPages = pagesCountRegex.find(lengthText)?.groupValues?.get(1)?.toIntOrNull()

        val pageLinks = parseThumbPageLinks(html)
        val thumbPageCount = doc.select("table.ptt td a")
            .mapNotNull { it.text().trim().toIntOrNull() }
            .maxOrNull() ?: 1

        val synopsis = buildString {
            if (gn.isNotBlank() && gn != title) append(gn)
            val uploader = doc.selectFirst("#gdn")?.text()?.trim()
            if (!uploader.isNullOrBlank()) {
                if (isNotEmpty()) append("\n")
                append("上传者：$uploader")
            }
        }.ifBlank { null }

        return EhDetailParsed(
            item = SourceItem(
                key = EditionKey(Source.EH, remoteId),
                title = title,
                author = author,
                cover = cover,
                synopsis = synopsis,
                tags = tags.distinctBy { "${it.namespace}:${it.rawName}" },
                categories = cats,
                totalPages = totalPages ?: pageLinks.size.takeIf { it > 0 },
                chapterCount = 1,
            ),
            pageLinks = pageLinks,
            thumbPageCount = thumbPageCount.coerceAtLeast(1),
            comments = parseGalleryComments(html),
        )
    }

    fun parseGalleryComments(html: String): List<RemoteComment> {
        val doc = Jsoup.parse(html)
        val out = mutableListOf<RemoteComment>()
        for ((idx, box) in doc.select("#cdiv .c1").withIndex()) {
            val header = box.selectFirst(".c3")?.text()?.trim().orEmpty()
            val author = box.selectFirst(".c3 a")?.text()?.trim()?.ifBlank { null } ?: "匿名画友"
            val timeText = header.substringBefore(" by ").removePrefix("Posted on ").trim()
            val body = box.selectFirst(".c6")?.text()?.trim().orEmpty()
            if (body.isBlank()) continue
            val isUploader = box.selectFirst(".c4")?.text()?.contains("Uploader", ignoreCase = true) == true
            val scoreText = box.selectFirst(".c5 span")?.text()?.trim().orEmpty()
            val likes = scoreText.replace("+", "").toIntOrNull() ?: 0
            out.add(
                RemoteComment(
                    id = box.selectFirst("a[name]")?.attr("name")?.ifBlank { "eh_$idx" } ?: "eh_$idx",
                    author = if (isUploader) "$author · 上传者" else author,
                    content = body,
                    timeText = timeText,
                    likes = likes,
                    isTop = isUploader,
                ),
            )
        }
        return out
    }

    fun parseThumbPageLinks(html: String): List<String> {
        val doc = Jsoup.parse(html)
        return doc.select("#gdt a[href*=/s/]")
            .mapNotNull { it.attr("href").trim().takeIf { u -> u.contains("/s/") } }
            .distinct()
    }

    fun parseImagePage(html: String): EhImagePageParsed {
        val doc = Jsoup.parse(html)
        val imgUrl = doc.selectFirst("img#img")?.attr("src")?.trim()
            ?: throw IllegalStateException("未能从 E 站图页解析图片地址")
        val origUrl = doc.selectFirst("#i7 a[href*=fullimg]")?.attr("href")?.trim()?.takeIf { it.isNotEmpty() }
        val reloadAttr = doc.selectFirst("a#loadfail")?.attr("onclick").orEmpty()
        val nl = nlRegex.find(reloadAttr)?.groupValues?.get(1)
        return EhImagePageParsed(
            imageUrl = imgUrl,
            originalUrl = origUrl,
            reloadNl = nl,
        )
    }

    fun parseTagString(raw: String): TagRef? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val idx = clean.indexOf(':')
        return if (idx > 0 && idx < clean.lastIndex) {
            val ns = clean.substring(0, idx).trim().lowercase()
            val name = clean.substring(idx + 1).trim()
            if (name.isEmpty()) null else TagRef(Source.EH, ns, name, name)
        } else {
            TagRef(Source.EH, null, clean, clean)
        }
    }

    private fun extractImgSrc(img: Element?): String? {
        if (img == null) return null
        val dataSrc = img.attr("data-src").trim()
        if (dataSrc.startsWith("http")) return dataSrc
        val src = img.attr("src").trim()
        return src.takeIf { it.startsWith("http") }
    }
}
