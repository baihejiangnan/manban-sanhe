package com.manbansanhe.app.data.repository

import androidx.room.withTransaction
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.db.entity.*
import com.manbansanhe.app.data.source.SwitchableMangaSource
import com.manbansanhe.app.data.source.eh.RealEhSource
import com.manbansanhe.app.data.source.jm.RealJmSource
import com.manbansanhe.app.data.source.mock.MockSource
import com.manbansanhe.app.domain.catalog.CatalogPager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * 纯函数动态标签排除匹配器与标题弱聚合归一化器（支持独立 JVM 单元测试）：
 */
object CatalogFilters {
    private val bracketRegex = Regex("""\[[^\]]*\]|\([^)]*\)|【[^】]*】|（[^）]*）""")
    private val bracketContentRegex = Regex("""(?:\[([^\]]+)\]|\(([^)]+)\)|【([^】]+)】|（([^）]+)）)""")
    private val nonWordRegex = Regex("""[\s\-_·・:：,，.。!！?？~～/\\]+""")
    private val tagSeparatorRegex = Regex("""[\s_\-]+""")
    private val inputSplitRegex = Regex("""[,，、;；\r\n]+""")

    private val knownNamespaces: Map<String, String> = mapOf(
        "female" to "female",
        "male" to "male",
        "mixed" to "mixed",
        "artist" to "artist",
        "group" to "group",
        "parody" to "parody",
        "character" to "character",
        "language" to "language",
        "other" to "other",
        "cosplayer" to "cosplayer",
        "reclass" to "reclass",
        "temp" to "temp",
        "女性" to "female",
        "男性" to "male",
        "混合" to "mixed",
        "作者" to "artist",
        "画师" to "artist",
        "畫師" to "artist",
        "社团" to "group",
        "社團" to "group",
        "团体" to "group",
        "團體" to "group",
        "原作" to "parody",
        "同人原作" to "parody",
        "角色" to "character",
        "语言" to "language",
        "語言" to "language",
        "其他" to "other",
        "重分类" to "reclass",
        "重分類" to "reclass",
    )

    /**
     * 解析用户在「标签排除」输入框输入的一条或多条标签：
     * - 支持逗号（, / ，）、顿号（、）、分号（; / ；）与换行批量拆分；
     * - 自动剥离前导 # / - 并映射常见中文命名空间（如「女性:眼镜」→ female + 眼镜）；
     * - 无法识别的冒号前缀保留为普通标签，避免把普通词误拆成无效 namespace。
     */
    fun parseExcludeInputs(rawInput: String): List<Pair<String?, String>> {
        if (rawInput.isBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        val result = ArrayList<Pair<String?, String>>()
        for (part in inputSplitRegex.split(rawInput)) {
            val cleaned = part.trim()
                .replace('：', ':')
                .trimStart('#', '-', '－')
                .trim()
            if (cleaned.isEmpty()) continue
            val colonIdx = cleaned.indexOf(':')
            var ns: String? = null
            var name = cleaned
            if (colonIdx > 0 && colonIdx < cleaned.lastIndex) {
                val prefixRaw = cleaned.substring(0, colonIdx).trim().lowercase(Locale.ROOT)
                val mappedNs = knownNamespaces[prefixRaw]
                if (mappedNs != null) {
                    ns = mappedNs
                    name = cleaned.substring(colonIdx + 1).trim().trimStart('#', '-', '－').trim()
                }
            }
            if (name.isEmpty()) continue
            val dedupeKey = "${ns.orEmpty()}|${normalizeTagToken(name)}"
            if (seen.add(dedupeKey)) {
                result.add(ns to name)
            }
        }
        return result
    }

    // 常见繁简异体单字归一化映射，避免用户用简体排除「纯爱/伪娘/单行本」时漏掉繁体站点标签「純愛/僞娘/單行本」
    private val tradToSimp: Map<Char, Char> = mapOf(
        '純' to '纯', '愛' to '爱', '單' to '单', '長' to '长', '僞' to '伪', '偽' to '伪',
        '觸' to '触', '調' to '调', '強' to '强', '姦' to '奸', '亂' to '乱', '倫' to '伦',
        '獸' to '兽', '後' to '后', '宮' to '宫', '韓' to '韩', '國' to '国', '漢' to '汉',
        '無' to '无', '獵' to '猎', '蘿' to '萝', '禦' to '御', '監' to '监', '輪' to '轮',
        '學' to '学', '園' to '园', '師' to '师', '惡' to '恶', '靈' to '灵', '異' to '异',
        '轉' to '转', '畫' to '画', '雜' to '杂', '誌' to '志', '結' to '结', '連' to '连',
        '載' to '载', '體' to '体', '實' to '实', '總' to '总', '劇' to '剧', '場' to '场',
        '雙' to '双', '馬' to '马', '絲' to '丝', '襪' to '袜', '內' to '内', '裝' to '装',
        '騎' to '骑', '發' to '发', '藥' to '药', '種' to '种', '島' to '岛', '戰' to '战',
        '鬥' to '斗', '艦' to '舰', '貓' to '猫', '龍' to '龙', '聖' to '圣', '墮' to '堕',
        '壞' to '坏', '產' to '产', '貧' to '贫', '銀' to '银', '紅' to '红', '藍' to '蓝',
        '綠' to '绿', '髮' to '发', '鏡' to '镜', '濕' to '湿', '潤' to '润', '處' to '处',
        '貞' to '贞', '開' to '开', '縛' to '缚', '緊' to '紧', '責' to '责', '屍' to '尸',
        '蟲' to '虫', '腦' to '脑', '時' to '时', '變' to '变', '換' to '换', '憑' to '凭',
        '親' to '亲', '姊' to '姐', '醫' to '医', '護' to '护', '僕' to '仆', '執' to '执',
        '鄰' to '邻', '級' to '级', '馴' to '驯', '約' to '约', '軌' to '轨', '寢' to '寝',
        '窺' to '窥', '癡' to '痴', '電' to '电', '車' to '车', '廁' to '厕', '溫' to '温',
        '灘' to '滩', '圖' to '图', '書' to '书', '館' to '馆', '倉' to '仓', '庫' to '库',
        '團' to '团', '碼' to '码', '機' to '机', '個' to '个', '組' to '组', '掃' to '扫',
        '選' to '选', '編' to '编', '話' to '话', '冊' to '册', '係' to '系', '繫' to '系',
        '與' to '与', '為' to '为', '專' to '专', '業' to '业', '東' to '东', '樂' to '乐',
        '習' to '习', '買' to '买', '賣' to '卖', '雲' to '云', '亞' to '亚', '產' to '产',
        '來' to '来', '們' to '们', '價' to '价', '優' to '优', '會' to '会', '傳' to '传',
        '傷' to '伤', '備' to '备', '兒' to '儿', '兩' to '两', '凍' to '冻', '別' to '别',
        '動' to '动', '務' to '务', '勝' to '胜', '勞' to '劳', '勢' to '势', '華' to '华',
        '協' to '协', '賣' to '卖', '厭' to '厌', '參' to '参', '號' to '号', '問' to '问',
        '啟' to '启', '喚' to '唤', '喬' to '乔', '嚴' to '严', '圍' to '围', '壓' to '压',
        '聲' to '声', '夢' to '梦', '頭' to '头', '奪' to '夺', '獎' to '奖', '婦' to '妇',
        '媽' to '妈', '嬌' to '娇', '孫' to '孙', '寧' to '宁', '審' to '审', '寫' to '写',
        '寶' to '宝', '對' to '对', '導' to '导', '層' to '层', '屬' to '属', '歲' to '岁',
        '帶' to '带', '師' to '师', '幫' to '帮', '幹' to '干', '廣' to '广', '應' to '应',
        '張' to '张', '彈' to '弹', '歸' to '归', '當' to '当', '錄' to '录', '影' to '影',
        '徹' to '彻', '態' to '态', '總' to '总', '戀' to '恋', '愛' to '爱', '懷' to '怀',
        '戲' to '戏', '戶' to '户', '報' to '报', '擁' to '拥', '擇' to '择', '擊' to '击',
        '操' to '操', '數' to '数', '斷' to '断', '舊' to '旧', '書' to '书', '會' to '会',
        '條' to '条', '來' to '来', '極' to '极', '構' to '构', '標' to '标', '樣' to '样',
        '權' to '权', '歡' to '欢', '歲' to '岁', '殘' to '残', '殺' to '杀', '氣' to '气',
        '沒' to '没', '潔' to '洁', '滿' to '满', '濃' to '浓', '無' to '无', '熱' to '热',
        '營' to '营', '獨' to '独', '獄' to '狱', '獻' to '献', '現' to '现', '環' to '环',
        '畫' to '画', '異' to '异', '療' to '疗', '發' to '发', '盡' to '尽', '盤' to '盘',
        '衆' to '众', '眾' to '众', '眼' to '眼', '著' to '着', '睜' to '睁', '禮' to '礼',
        '種' to '种', '稱' to '称', '窮' to '穷', '競' to '竞', '筆' to '笔', '簡' to '简',
        '節' to '节', '範' to '范', '類' to '类', '紅' to '红', '約' to '约', '純' to '纯',
        '紙' to '纸', '級' to '级', '細' to '细', '終' to '终', '組' to '组', '經' to '经',
        '結' to '结', '絕' to '绝', '給' to '给', '絡' to '络', '統' to '统', '絲' to '丝',
        '綁' to '绑', '經' to '经', '綜' to '综', '緊' to '紧', '線' to '线', '編' to '编',
        '緩' to '缓', '緬' to '缅', '締' to '缔', '練' to '练', '緣' to '缘', '縫' to '缝',
        '縮' to '缩', '總' to '总', '績' to '绩', '繁' to '繁', '織' to '织', '繪' to '绘',
        '繼' to '继', '續' to '续', '網' to '网', '羅' to '罗', '罰' to '罚', '義' to '义',
        '習' to '习', '聯' to '联', '聲' to '声', '聽' to '听', '職' to '职', '肉' to '肉',
        '腳' to '脚', '脫' to '脱', '臉' to '脸', '臨' to '临', '臺' to '台', '與' to '与',
        '興' to '兴', '舉' to '举', '舊' to '旧', '館' to '馆', '色' to '色', '節' to '节',
        '萬' to '万', '葉' to '叶', '著' to '着', '蒼' to '苍', '蓋' to '盖', '蓮' to '莲',
        '薩' to '萨', '藍' to '蓝', '藏' to '藏', '藝' to '艺', '藥' to '药', '蘇' to '苏',
        '蘋' to '苹', '蘭' to '兰', '蘿' to '萝', '處' to '处', '虛' to '虚', '號' to '号',
        '蟲' to '虫', '蠻' to '蛮', '術' to '术', '衛' to '卫', '衝' to '冲', '補' to '补',
        '裝' to '装', '裡' to '里', '裏' to '里', '製' to '制', '複' to '复', '褲' to '裤',
        '襪' to '袜', '襲' to '袭', '見' to '见', '規' to '规', '視' to '视', '親' to '亲',
        '覺' to '觉', '覽' to '览', '觀' to '观', '解' to '解', '觸' to '触', '計' to '计',
        '訂' to '订', '訊' to '讯', '討' to '讨', '訓' to '训', '記' to '记', '設' to '设',
        '許' to '许', '訴' to '诉', '診' to '诊', '評' to '评', '詞' to '词', '試' to '试',
        '詩' to '诗', '話' to '话', '該' to '该', '詳' to '详', '語' to '语', '誤' to '误',
        '說' to '说', '誰' to '谁', '課' to '课', '調' to '调', '談' to '谈', '請' to '请',
        '論' to '论', '諸' to '诸', '諾' to '诺', '謀' to '谋', '講' to '讲', '謝' to '谢',
        '證' to '证', '識' to '识', '譯' to '译', '議' to '议', '護' to '护', '譽' to '誉',
        '讀' to '读', '變' to '变', '讓' to '让', '讚' to '赞', '負' to '负', '財' to '财',
        '貧' to '贫', '貨' to '货', '販' to '贩', '貪' to '贪', '貫' to '贯', '責' to '责',
        '貴' to '贵', '買' to '买', '貸' to '贷', '費' to '费', '貼' to '贴', '賀' to '贺',
        '資' to '资', '賞' to '赏', '賢' to '贤', '賣' to '卖', '賦' to '赋', '質' to '质',
        '賭' to '赌', '賴' to '赖', '賺' to '赚', '購' to '购', '賽' to '赛', '贊' to '赞',
        '贈' to '赠', '贏' to '赢', '趕' to '赶', '趙' to '赵', '趨' to '趋', '跡' to '迹',
        '踐' to '践', '躍' to '跃', '軍' to '军', '軒' to '轩', '軟' to '软', '較' to '较',
        '載' to '载', '輔' to '辅', '輕' to '轻', '輛' to '辆', '輝' to '辉', '輩' to '辈',
        '輪' to '轮', '輯' to '辑', '輸' to '输', '轉' to '转', '轟' to '轰', '辦' to '办',
        '辭' to '辞', '農' to '农', '這' to '这', '連' to '连', '進' to '进', '遊' to '游',
        '運' to '运', '過' to '过', '達' to '达', '違' to '违', '遙' to '遥', '遠' to '远',
        '適' to '适', '遭' to '遭', '遮' to '遮', '遲' to '迟', '遷' to '迁', '選' to '选',
        '遺' to '遗', '避' to '避', '還' to '还', '邁' to '迈', '邊' to '边', '邏' to '逻',
        '郵' to '邮', '鄰' to '邻', '鄉' to '乡', '鄭' to '郑', '醫' to '医', '醬' to '酱',
        '釋' to '释', '裡' to '里', '重' to '重', '針' to '针', '釣' to '钓', '鈴' to '铃',
        '鐵' to '铁', '銀' to '银', '銅' to '铜', '銘' to '铭', '銳' to '锐', '銷' to '销',
        '鋁' to '铝', '鋒' to '锋', '鋪' to '铺', '錄' to '录', '錢' to '钱', '錦' to '锦',
        '錯' to '错', '鍋' to '锅', '鍵' to '键', '鍾' to '钟', '鎮' to '镇', '鏈' to '链',
        '鏡' to '镜', '鐵' to '铁', '鑑' to '鉴', '長' to '长', '門' to '门', '閃' to '闪',
        '閉' to '闭', '問' to '问', '閒' to '闲', '間' to '间', '悶' to '闷', '開' to '开',
        '閏' to '闰', '閘' to '闸', '閣' to '阁', '閱' to '阅', '閨' to '闺', '聞' to '闻',
        '閥' to '阀', '關' to '关', '闡' to '阐', '隊' to '队', '階' to '阶', '陽' to '阳',
        '陰' to '阴', '陣' to '阵', '際' to '际', '陸' to '陆', '陳' to '陈', '險' to '险',
        '隨' to '随', '隱' to '隐', '隸' to '隶', '隻' to '只', '雙' to '双', '雜' to '杂',
        '雞' to '鸡', '離' to '离', '難' to '难', '電' to '电', '雲' to '云', '霧' to '雾',
        '靈' to '灵', '靜' to '静', '響' to '响', '頁' to '页', '頂' to '顶', '項' to '项',
        '順' to '顺', '須' to '须', '預' to '预', '頑' to '顽', '頓' to '顿', '頒' to '颁',
        '頌' to '颂', '領' to '领', '頗' to '颇', '頻' to '频', '顆' to '颗', '題' to '题',
        '額' to '额', '顏' to '颜', '願' to '愿', '顛' to '颠', '類' to '类', '顧' to '顾',
        '顯' to '显', '風' to '风', '飄' to '飘', '飛' to '飞', '飯' to '饭', '飲' to '饮',
        '飾' to '饰', '飽' to '饱', '養' to '养', '餐' to '餐', '餘' to '余', '館' to '馆',
        '馬' to '马', '馳' to '驰', '驅' to '驱', '駐' to '驻', '駕' to '驾', '駿' to '骏',
        '騎' to '骑', '騙' to '骗', '騷' to '骚', '驗' to '验', '驚' to '惊', '體' to '体',
        '髮' to '发', '鬧' to '闹', '鬱' to '郁', '鬼' to '鬼', '魂' to '魂', '魅' to '魅',
        '魔' to '魔', '魚' to '鱼', '魯' to '鲁', '鮮' to '鲜', '鳥' to '鸟', '鳴' to '鸣',
        '鳳' to '凤', '鴨' to '鸭', '麗' to '丽', '麥' to '麦', '黃' to '黄', '點' to '点',
        '黨' to '党', '齊' to '齐', '齒' to '齿', '齡' to '龄', '龍' to '龙', '龜' to '龟',
    )

    fun normalizeTagToken(raw: String): String {
        val cleaned = raw.trim()
            .trimStart('#', '-', '－')
            .lowercase(Locale.ROOT)
        if (cleaned.isEmpty()) return ""
        val sb = StringBuilder(cleaned.length)
        for (ch in cleaned) {
            sb.append(tradToSimp[ch] ?: ch)
        }
        return tagSeparatorRegex.replace(sb.toString(), " ").trim()
    }

    private fun isAsciiWord(s: String): Boolean = s.isNotEmpty() && s.all { it.code < 128 }

    private fun matchesText(haystackRaw: String, ruleNorm: String): Boolean {
        if (haystackRaw.isBlank() || ruleNorm.isEmpty()) return false
        val hayNorm = normalizeTagToken(haystackRaw)
        if (hayNorm.isEmpty()) return false
        if (isAsciiWord(ruleNorm)) {
            if (ruleNorm.length < 2) return false
            val escaped = Regex.escape(ruleNorm)
            return Regex("""(?<![a-z0-9])$escaped(?![a-z0-9])""").containsMatchIn(hayNorm)
        }
        if (ruleNorm.length < 2) {
            // 单字中文规则仅匹配标题方括号/圆括号内的独立标签，防止误杀正常标题
            return bracketContentRegex.findAll(haystackRaw).any { m ->
                val inner = m.groupValues.drop(1).firstOrNull { it.isNotBlank() }.orEmpty()
                inner.split(',', '，', '/', '|', '·', '・', ' ')
                    .any { normalizeTagToken(it) == ruleNorm }
            }
        }
        return hayNorm.contains(ruleNorm)
    }

    private fun matchesTagOrCategory(candidateRaw: String, ruleNorm: String): Boolean {
        if (candidateRaw.isBlank() || ruleNorm.isEmpty()) return false
        val candNorm = normalizeTagToken(candidateRaw)
        if (candNorm.isEmpty()) return false
        if (candNorm == ruleNorm) return true
        return matchesText(candidateRaw, ruleNorm)
    }

    /**
     * 返回命中作品的全部已启用排除规则展示名（去重保序），供列表过滤与番号直达拦截共享单一真相。
     */
    fun matchedExcludeRules(
        item: SourceItem,
        rules: List<ExcludeRule>,
        cachedTags: List<TagRef> = emptyList(),
        tagTranslator: ((String?, String) -> String?)? = null,
    ): List<String> {
        val active = rules.filter { it.enabled }
        if (active.isEmpty()) return emptyList()
        val allTags = if (cachedTags.isEmpty()) item.tags else (item.tags + cachedTags)
        val matched = LinkedHashSet<String>()
        for (rule in active) {
            if (rule.source != null && rule.source != item.key.source) continue
            val ruleNorm = normalizeTagToken(rule.rawName)
            if (ruleNorm.isEmpty()) continue

            // 1. 匹配作品自身标签 + Room 历史缓存标签（支持繁简归一化、词边界/复合标签匹配与 E 站中文词库翻译比对）
            val matchedTag = allTags.any { tag ->
                val nsMatch = rule.namespace == null || rule.namespace.equals(tag.namespace, ignoreCase = true)
                if (!nsMatch) return@any false
                val dispRaw = tag.displayName.substringAfter(':')
                if (matchesTagOrCategory(tag.rawName, ruleNorm) || matchesTagOrCategory(dispRaw, ruleNorm)) {
                    return@any true
                }
                val translated = tagTranslator?.invoke(tag.namespace, tag.rawName)
                !translated.isNullOrBlank() && matchesTagOrCategory(translated, ruleNorm)
            }
            if (matchedTag) {
                matched.add(formatRuleLabel(rule))
                continue
            }

            // 带命名空间（如 female:glasses）的规则仅匹配明确标签，不误伤无命名空间的分类/标题
            if (rule.namespace != null) continue

            // 2. 匹配分类字段（哔咔 / JM 大量题材如「纯爱」「NTR」「重口」「全彩」「单行本」放在 categories）
            val matchedCategory = item.categories.any { cat ->
                matchesTagOrCategory(cat.name, ruleNorm) || matchesTagOrCategory(cat.id, ruleNorm)
            }
            if (matchedCategory) {
                matched.add(formatRuleLabel(rule))
                continue
            }

            // 3. 匹配标题（含方括号标签如 [NTR]/(纯爱)/【重口】）与简介（兜底列表接口缺 tags 的情况）
            if (matchesText(item.title, ruleNorm) || (!item.synopsis.isNullOrBlank() && matchesText(item.synopsis, ruleNorm))) {
                matched.add(formatRuleLabel(rule))
            }
        }
        return matched.toList()
    }

    private fun formatRuleLabel(rule: ExcludeRule): String =
        rule.namespace?.takeIf { it.isNotBlank() }?.let { "$it:${rule.rawName}" } ?: rule.rawName

    fun isExcluded(
        item: SourceItem,
        rules: List<ExcludeRule>,
        cachedTags: List<TagRef> = emptyList(),
        tagTranslator: ((String?, String) -> String?)? = null,
    ): Boolean = matchedExcludeRules(item, rules, cachedTags, tagTranslator).isNotEmpty()

    /**
     * 为 E 站远端 f_search 生成服务端排除参数（如 -female:"glasses$" / -"ntr$"），
     * 避免 E 站缩略图视图或首屏未返回全量标签时被漏网。
     */
    fun buildEhExcludeTerms(
        rules: List<ExcludeRule>,
        reverseLookup: ((String) -> List<Pair<String, String>>)? = null,
        maxTerms: Int = 12,
    ): List<String> {
        val out = LinkedHashSet<String>()
        for (rule in rules) {
            if (!rule.enabled) continue
            if (rule.source != null && rule.source != Source.EH) continue
            val raw = rule.rawName.trim().trimStart('#', '-')
            if (raw.isEmpty()) continue
            val ns = rule.namespace?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
            if (ns != null || isAsciiWord(raw)) {
                val token = if (ns != null) "-$ns:\"$raw\$\"" else "-\"$raw\$\""
                out.add(token)
            } else if (reverseLookup != null) {
                val matches = reverseLookup(raw)
                for ((mNs, mRaw) in matches.take(3)) {
                    val token = if (mNs.isNotBlank()) "-$mNs:\"$mRaw\$\"" else "-\"$mRaw\$\""
                    out.add(token)
                    if (out.size >= maxTerms) break
                }
            }
            if (out.size >= maxTerms) break
        }
        return out.toList()
    }

    fun normalizeTitle(raw: String): String {
        val stripped = bracketRegex.replace(raw, " ")
        return nonWordRegex.replace(stripped, "").lowercase(Locale.ROOT).trim()
    }
}

/**
 * 主作品详情与异源 peers / 章节页表预拉彻底解耦（纯 JVM 可测）：
 * 主作品拉取并落库后立刻返回；manifest 预热在独立超时与 runCatching 内执行，绝不拖垮主详情。
 */
internal suspend fun <T> loadPrimaryDetailIsolated(
    fetchAndCachePrimary: suspend () -> T,
    warmManifest: suspend (T) -> Unit,
    warmupTimeoutMs: Long = 16_000L,
): T {
    val primary = fetchAndCachePrimary()
    runCatching {
        withTimeout(warmupTimeoutMs) { warmManifest(primary) }
    }.onFailure {
        currentCoroutineContext().ensureActive()
    }
    return primary
}

data class EhLoadMoreResult(val pages: List<PageRef>, val addedCount: Int, val hasMore: Boolean)

data class EhThumbBatchRange(val startPage: Int, val endPageExclusive: Int)

/** E 站缩略图分页区间推算与页表合并的纯函数逻辑（支持独立 JVM 单测）。 */
internal object EhThumbPaging {
    fun nextBatchRange(
        existingCount: Int,
        pagesPerThumbPage: Int,
        totalThumbPages: Int,
        batchThumbPages: Int,
        nextThumbPageHint: Int? = null,
    ): EhThumbBatchRange {
        val total = totalThumbPages.coerceAtLeast(0)
        val per = pagesPerThumbPage.coerceAtLeast(1)
        val estimatedNext = if (existingCount <= 0) 0 else (existingCount + per - 1) / per
        val rawStart = nextThumbPageHint ?: estimatedNext
        val start = rawStart.coerceIn(0, total)
        val end = minOf(start + batchThumbPages.coerceAtLeast(1), total)
        return EhThumbBatchRange(start, end)
    }

    fun mergePageInfos(existing: List<PageInfo>, incoming: List<PageInfo>): List<PageInfo> {
        val seen = HashSet<String>(existing.size + incoming.size)
        val merged = ArrayList<PageInfo>(existing.size + incoming.size)
        for (p in existing) {
            if (seen.add(p.locator)) merged.add(p)
        }
        for (p in incoming) {
            if (seen.add(p.locator)) merged.add(p)
        }
        return merged
    }

    fun hasMoreThumbPages(endThumbPageExclusive: Int, totalThumbPages: Int): Boolean =
        endThumbPageExclusive < totalThumbPages.coerceAtLeast(0)
}

/** 多话作品全章节页表按章节顺序拼接：已缓存章节不重复请求，缺失章节逐话补齐（纯函数式编排，可 JVM 单测）。 */
internal suspend fun <T> collectAllChapterPages(
    chapterIds: List<String>,
    loadCached: suspend (String) -> List<T>,
    fetchMissing: suspend (String) -> List<T>,
): List<T> {
    val all = ArrayList<T>()
    for (chapterId in chapterIds) {
        currentCoroutineContext().ensureActive()
        val cached = loadCached(chapterId)
        all.addAll(if (cached.isNotEmpty()) cached else fetchMissing(chapterId))
    }
    return all
}

/** 搜索历史写入规则：URL（含 http/https 及带 ? 链接）与可直达解析的番号/画廊串绝不进入关键词历史（§5.2）。 */
internal fun shouldSaveSearchQueryHistory(query: String, directMatches: List<EditionKey>): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return false
    val lower = trimmed.lowercase(Locale.ROOT)
    if (lower.startsWith("http://") || lower.startsWith("https://")) return false
    if (trimmed.contains("://") || trimmed.contains('?')) return false
    return directMatches.isEmpty()
}

class CatalogRepository(
    private val db: AppDatabase,
    private val library: LibraryRepository,
    adapters: Collection<MangaSource>,
    private val network: SourceNetworkRegistry,
    private val realm: () -> Realm,
    private val tagTranslator: ((String?, String) -> String?)? = null,
) : ExcludeRules {
    private val sources = adapters.associateBy { it.source }
    private val dao = db.catalog()
    private val manifestInFlight = ConcurrentHashMap<Long, CompletableDeferred<Unit>>()
    private val chapterPagesInFlight = ConcurrentHashMap<String, CompletableDeferred<List<PageRef>>>()
    private val ehLoadMoreInFlight = ConcurrentHashMap<Long, CompletableDeferred<EhLoadMoreResult>>()
    private val ehNextThumbPage = ConcurrentHashMap<Long, Int>()
    private val jmTagsCheckedIds = ConcurrentHashMap.newKeySet<String>()

    private fun resolveRealEhSource(): RealEhSource? {
        val adapter = sources[Source.EH] ?: return null
        return when (adapter) {
            is RealEhSource -> adapter
            is SwitchableMangaSource ->
                if (adapter.isRealModeActive()) adapter.realDelegate() as? RealEhSource else null
            else -> null
        }
    }

    private fun resolveRealJmSource(): RealJmSource? {
        val adapter = sources[Source.JM] ?: return null
        return when (adapter) {
            is RealJmSource -> adapter
            is SwitchableMangaSource ->
                if (adapter.isRealModeActive()) adapter.realDelegate() as? RealJmSource else null
            else -> null
        }
    }

    /**
     * 离线整本/全话下载专用页表拉齐：
     * - 多话作品：确保每一话页表均非空后按章节顺序拼接完整 PageRef 列表（绝不只下第 1 话）；
     * - EH 无章节：解包 RealEhSource 调用 pagesAll 拉齐整本缩略图页表（上限 60 个缩略图页）并落库；
     * - 其他无章节源：兜底 ensureChapterPages(editionId, null)。
     */
    suspend fun ensureAllPagesForDownload(edition: Edition): List<PageRef> {
        var chapters = library.chapters(edition.id)
        val rootPages = library.pages(edition.id, null)
        if (chapters.isEmpty() && rootPages.isEmpty()) {
            loadManifest(edition)
            chapters = library.chapters(edition.id)
        }

        if (chapters.isNotEmpty()) {
            return collectAllChapterPages(
                chapterIds = chapters.map { it.chapterId },
                loadCached = { cid -> library.pages(edition.id, cid) },
                fetchMissing = { cid -> ensureChapterPages(edition.id, cid) },
            )
        }

        if (edition.key.source == Source.EH) {
            val realEh = resolveRealEhSource()
            if (realEh != null) {
                val fetched = realEh.pagesAll(edition.key.remoteId)
                if (fetched.isNotEmpty()) {
                    library.saveChapterPages(edition.id, null, fetched)
                }
                realEh.cachedThumbMeta(edition.key.remoteId)?.let { meta ->
                    ehNextThumbPage[edition.id] = minOf(RealEhSource.MAX_DOWNLOAD_THUMB_PAGES, meta.thumbPageCount)
                }
                val stored = library.pages(edition.id, null)
                return if (stored.isNotEmpty()) stored else fetched.mapIndexed { index, p ->
                    PageRef(edition.id, null, index, p.locator, p.width, p.height, p.revision)
                }
            }
        }
        return ensureChapterPages(edition.id, null)
    }

    /**
     * E 站超长画集阅读器按需续拉下一批缩略图页：in-flight 防重入，按 locator 去重并保留原有顺序追加落库。
     * 非 EH 源直接返回当前本地页表且 hasMore=false。
     */
    suspend fun loadMoreEhPages(editionId: Long, batchThumbPages: Int = 3): EhLoadMoreResult {
        val edition = library.edition(editionId)
        if (edition.key.source != Source.EH) {
            return EhLoadMoreResult(library.pages(editionId, null), 0, false)
        }
        return runDeduplicated(ehLoadMoreInFlight, editionId) {
            val existing = library.pages(editionId, null)
            val realEh = resolveRealEhSource()
            if (realEh == null) {
                return@runDeduplicated EhLoadMoreResult(existing, 0, false)
            }
            val meta = runCatching { realEh.ensureThumbMeta(edition.key.remoteId) }.getOrElse { err ->
                if (err is CancellationException) throw err
                return@runDeduplicated EhLoadMoreResult(existing, 0, false)
            }
            val range = EhThumbPaging.nextBatchRange(
                existingCount = existing.size,
                pagesPerThumbPage = meta.pagesPerThumbPage,
                totalThumbPages = meta.thumbPageCount,
                batchThumbPages = batchThumbPages,
                nextThumbPageHint = ehNextThumbPage[editionId],
            )
            if (range.startPage >= range.endPageExclusive) {
                return@runDeduplicated EhLoadMoreResult(existing, 0, false)
            }
            val fetched = realEh.fetchThumbPagesRange(
                remoteId = edition.key.remoteId,
                startPage = range.startPage,
                endPageExclusive = range.endPageExclusive,
            )
            ehNextThumbPage[editionId] = fetched.loadedEndPageExclusive
            val merged = EhThumbPaging.mergePageInfos(
                existing = existing.map { PageInfo(it.locator, it.width, it.height, it.revision) },
                incoming = fetched.pages,
            )
            if (merged.isNotEmpty()) {
                library.saveChapterPages(editionId, null, merged)
            }
            val latest = library.pages(editionId, null).ifEmpty {
                merged.mapIndexed { index, p ->
                    PageRef(editionId, null, index, p.locator, p.width, p.height, p.revision)
                }
            }
            EhLoadMoreResult(
                pages = latest,
                addedCount = (latest.size - existing.size).coerceAtLeast(0),
                hasMore = EhThumbPaging.hasMoreThumbPages(fetched.loadedEndPageExclusive, fetched.totalThumbPages),
            )
        }
    }

    private suspend fun <T> MangaSource.read(block: suspend () -> T) =
        network.limited(ChannelKey(source, if (source == Source.EH) realm() else Realm.STANDARD), block)

    fun parse(input: String) = sources.values.mapNotNull { it.parse(input) }

    fun sorts(ids: Set<Source>) = sources.values.filter { ids.isEmpty() || it.source in ids }
        .map { it.capabilities.sorts.toSet() }.reduceOrNull { a, b -> a intersect b }.orEmpty().toList()

    fun pager() = CatalogPager(sources.values, perSourceTimeoutMs = 24_000L) { adapter, query, request ->
        val result = adapter.read { adapter.browse(query, request) }
        require(result.items.all { it.key.source == adapter.source })
        cache(result.items)
        // 按 Room 启用中的动态排除规则过滤探索/搜索流（严格不影响本地书架收藏与历史）：
        // 1. 先结合 Room 历史详情缓存标签、分类与标题瞬时过滤；
        // 2. 针对 JM 列表/搜索接口天然缺失 tags 的特性，存在适用 JM 的排除规则时并发极速补查 /album 真实标签并永久落库 Room；
        // 3. 按 request.size 截断，避免单源上游单页条数（如 JM 80 条/页）超过列对齐页容量触发 CatalogPager 断言失败。
        val rules = observe().first()
        val sourceRules = rules.filter { it.enabled && (it.source == null || it.source == adapter.source) }
        val filteredItems = if (sourceRules.isEmpty()) {
            result.items.take(request.size)
        } else {
            val realJm = if (adapter.source == Source.JM) resolveRealJmSource() else null
            val kept = ArrayList<SourceItem>(minOf(result.items.size, request.size))
            val preChecked = ArrayList<Pair<SourceItem, Long?>>(result.items.size)
            for (item in result.items) {
                val ed = db.library().find(item.key.source, item.key.remoteId)
                val cachedTags = ed?.let {
                    dao.editionTags(it.id).map { t ->
                        TagRef(t.source, t.nsKey.ifEmpty { null }, t.rawName, t.displayName)
                    }
                }.orEmpty()
                if (!CatalogFilters.isExcluded(item, sourceRules, cachedTags, tagTranslator)) {
                    if (realJm != null && item.tags.isEmpty() && cachedTags.isEmpty() && item.key.remoteId !in jmTagsCheckedIds) {
                        preChecked.add(item to ed?.id)
                    } else {
                        preChecked.add(item to null)
                    }
                }
            }

            if (realJm == null) {
                kept.addAll(preChecked.asSequence().map { it.first }.take(request.size))
            } else {
                // 分批并发补查缺失标签的 JM 候选作品（每批只补齐当页所需缺口，总预算 9s，查完永久落库 Room）
                var cursor = 0
                val deadlineMs = System.currentTimeMillis() + 9_000L
                val sem = Semaphore(6)
                while (cursor < preChecked.size && kept.size < request.size) {
                    val remainingNeed = request.size - kept.size
                    val batchEnd = minOf(preChecked.size, cursor + remainingNeed + 6)
                    val batch = preChecked.subList(cursor, batchEnd)
                    cursor = batchEnd

                    val budgetLeft = deadlineMs - System.currentTimeMillis()
                    val fetchedMap: Map<String, List<TagRef>> = if (budgetLeft > 400L) {
                        val toFetch = batch.filter { it.second != null }
                        if (toFetch.isEmpty()) {
                            emptyMap()
                        } else {
                            withTimeoutOrNull(budgetLeft) {
                                coroutineScope {
                                    toFetch.map { (item, edId) ->
                                        async {
                                            sem.withPermit {
                                                val tags = fetchAndCacheJmTags(edId, item.key.remoteId, realJm)
                                                item.key.remoteId to tags
                                            }
                                        }
                                    }.awaitAll().toMap()
                                }
                            }.orEmpty()
                        }
                    } else {
                        emptyMap()
                    }

                    for ((item, _) in batch) {
                        val resolvedTags = fetchedMap[item.key.remoteId].orEmpty()
                        if (!CatalogFilters.isExcluded(item, sourceRules, resolvedTags, tagTranslator)) {
                            kept.add(item)
                            if (kept.size >= request.size) break
                        }
                    }
                }
            }
            kept
        }
        when (result) {
            is PageResult.Indexed -> {
                if (result.items.isEmpty()) PageResult.Indexed(emptyList(), 1, 0)
                else PageResult.Indexed(filteredItems, result.page, result.totalPages)
            }
            is PageResult.Cursor -> PageResult.Cursor(filteredItems, result.next, result.prev)
        }
    }

    private suspend fun fetchAndCacheJmTags(editionId: Long?, remoteId: String, realJm: RealJmSource): List<TagRef> {
        val fetched = realJm.fetchAlbumTagsQuick(remoteId) ?: return emptyList()
        jmTagsCheckedIds.add(remoteId)
        if (fetched.isNotEmpty() && editionId != null) {
            runCatching {
                db.withTransaction {
                    if (dao.editionTags(editionId).isEmpty()) {
                        for (t in fetched) {
                            dao.attach(EditionTagEntity(editionId, tag(t)))
                        }
                    }
                }
            }
        }
        return fetched
    }

    /**
     * 对已展示在屏幕上的 JM 作品按需补查一次真实标签并写入 Room（供规则变更后实时过滤当前已加载卡片）。
     */
    suspend fun enrichJmTagsForEditions(editionIds: List<Long>) {
        val realJm = resolveRealJmSource() ?: return
        val targets = editionIds.distinct().mapNotNull { id ->
            val ed = runCatching { library.edition(id) }.getOrNull() ?: return@mapNotNull null
            if (ed.key.source != Source.JM) return@mapNotNull null
            if (ed.key.remoteId in jmTagsCheckedIds) return@mapNotNull null
            if (dao.editionTags(id).isNotEmpty()) return@mapNotNull null
            id to ed.key.remoteId
        }
        if (targets.isEmpty()) return
        val sem = Semaphore(6)
        withTimeoutOrNull(9_000L) {
            coroutineScope {
                targets.map { (edId, remoteId) ->
                    async {
                        sem.withPermit {
                            fetchAndCacheJmTags(edId, remoteId, realJm)
                        }
                    }
                }.awaitAll()
            }
        }
    }

    private suspend fun peers(key: EditionKey, titleHint: String? = null): List<EditionKey> {
        val mock = sources[key.source] as? MockSource
        if (mock != null) {
            val group = mock.read { mock.group(key.remoteId) } ?: return emptyList()
            return sources.values.filterIsInstance<MockSource>().flatMap { it.read { it.members(group) } }
                .filter { it != key }
        }
        // 真实源跨源弱聚合：基于标准化主标题匹配本地已缓存的异源同作品版本
        val norm = titleHint?.let(CatalogFilters::normalizeTitle).orEmpty()
        if (norm.length < 3) return emptyList()
        return dao.otherSourceEditions(key.source)
            .filter { CatalogFilters.normalizeTitle(it.title) == norm }
            .map { EditionKey(it.source, it.remoteId) }
            .distinct()
    }

    private suspend fun tag(t: TagRef): Long {
        require(t.namespace != "" && t.rawName.isNotEmpty())
        val ns = t.namespace.orEmpty()
        val id = dao.tagId(t.source, ns, t.rawName)
        val added = dao.save(TagEntity(id ?: 0, t.source, ns, t.rawName, t.displayName, System.currentTimeMillis()))
        return id ?: added
    }

    private suspend fun category(c: CategoryRef): Long {
        val id = dao.categoryId(c.source, c.kind, c.id)
        val added = dao.save(CategoryEntity(id ?: 0, c.source, c.kind, c.id, c.name, System.currentTimeMillis()))
        return id ?: added
    }

    suspend fun cache(items: List<SourceItem>): List<Edition> {
        val groups = items.associate { it.key to peers(it.key, it.title) }
        return db.withTransaction {
            items.map { item ->
                val edition = library.upsert(item, groups.getValue(item.key))
                // 仅当新拉取的条目确实带有 tags/categories 时才覆盖，严禁被列表接口空 tags 抹掉详情页已缓存的真实标签
                if (item.tags.isNotEmpty()) {
                    dao.clearTags(edition.id)
                    for (t in item.tags) {
                        require(t.source == item.key.source)
                        dao.attach(EditionTagEntity(edition.id, tag(t)))
                    }
                }
                if (item.categories.isNotEmpty()) {
                    dao.clearCategories(edition.id)
                    for (c in item.categories) {
                        require(c.source == item.key.source)
                        dao.attach(EditionCategoryEntity(edition.id, category(c)))
                    }
                }
                edition
            }
        }
    }

    /** 返回本地已缓存作品命中的全部排除规则展示名（空列表表示未命中；供搜索/探索实时重滤与番号直达拦截复用）。 */
    suspend fun matchedExcludeLabels(editionId: Long, rules: List<ExcludeRule>): List<String> {
        if (rules.none { it.enabled }) return emptyList()
        val ed = runCatching { library.edition(editionId) }.getOrNull() ?: return emptyList()
        val tags = dao.editionTags(editionId).map { t ->
            TagRef(t.source, t.nsKey.ifEmpty { null }, t.rawName, t.displayName)
        }
        val cats = dao.editionCategories(editionId).map { c ->
            CategoryRef(c.source, c.remoteId, c.name, c.kind)
        }
        val item = SourceItem(
            key = ed.key,
            title = ed.title,
            author = null,
            cover = ed.cover,
            synopsis = ed.synopsis,
            tags = tags,
            categories = cats,
            totalPages = null,
            chapterCount = 1,
        )
        return CatalogFilters.matchedExcludeRules(item, rules, tagTranslator = tagTranslator)
    }

    /** 实时判定本地已缓存作品是否命中当前排除规则（供搜索/探索流在规则变更后即时重滤）。 */
    suspend fun isEditionExcluded(editionId: Long, rules: List<ExcludeRule>): Boolean =
        matchedExcludeLabels(editionId, rules).isNotEmpty()

    /**
     * 将跨源搜到的同本候选落盘，并与 currentKey 显式关联进同一 Work，立即解锁详情页/阅读器换源。
     */
    suspend fun linkCrossSourceCandidate(currentKey: EditionKey, candidate: SourceItem): Edition {
        return db.withTransaction {
            val edition = library.upsert(candidate, listOf(currentKey))
            dao.clearTags(edition.id)
            dao.clearCategories(edition.id)
            for (t in candidate.tags) {
                require(t.source == candidate.key.source)
                dao.attach(EditionTagEntity(edition.id, tag(t)))
            }
            for (c in candidate.categories) {
                require(c.source == candidate.key.source)
                dao.attach(EditionCategoryEntity(edition.id, category(c)))
            }
            edition
        }
    }

    suspend fun detail(key: EditionKey): Edition =
        loadPrimaryDetailIsolated(
            fetchAndCachePrimary = {
                val primaryAdapter = sources.getValue(key.source)
                val primaryItem = primaryAdapter.read { primaryAdapter.detail(key.remoteId) }
                    .also { require(it.key == key) }
                // 仅落库主作品；本地 peers(key, title) 链接在 cache() 内完成，绝不串行请求异源 peer 远端详情
                cache(listOf(primaryItem)).first()
            },
            warmManifest = { primary ->
                runCatching { loadManifest(primary) }
            },
            warmupTimeoutMs = 28_000L,
        )

    suspend fun loadManifest(edition: Edition) {
        runDeduplicated(manifestInFlight, edition.id) {
            val adapter = sources.getValue(edition.key.source)
            val id = edition.key.remoteId
            val chaptersResult = runCatching { adapter.read { adapter.chapters(id) } }
            if (chaptersResult.isFailure) return@runDeduplicated Unit
            val chapters = chaptersResult.getOrDefault(emptyList())
            val existingChapters = library.chapters(edition.id)
            // 章节目录必须先独立落库；若远端偶发返回空列表且本地已有有效多话缓存，则绝不误清空已有目录
            if (chapters.isNotEmpty() || existingChapters.isEmpty()) {
                library.replaceChaptersOnly(edition.id, chapters)
            }
            val effectiveChapters = if (chapters.isNotEmpty()) chapters else existingChapters.map {
                ChapterInfo(it.chapterId, it.title, it.pageCount)
            }
            // 仅预拉首话（或无分话作品的唯一页表），其余话按需懒加载；独立短超时 + runCatching 保护
            val firstChapterId = effectiveChapters.firstOrNull()?.id
            val firstPages = runCatching {
                withTimeout(10_000L) { adapter.read { adapter.pages(id, firstChapterId) } }
            }.onFailure {
                currentCoroutineContext().ensureActive()
            }.getOrNull()
            if (!firstPages.isNullOrEmpty()) {
                library.saveChapterPages(edition.id, firstChapterId, firstPages)
            }
        }
    }

    suspend fun ensureChapterPages(editionId: Long, chapterId: String?): List<PageRef> {
        val cached = library.pages(editionId, chapterId)
        if (cached.isNotEmpty()) return cached
        return runDeduplicated(chapterPagesInFlight, "$editionId:${chapterId.orEmpty()}") {
            val recheck = library.pages(editionId, chapterId)
            if (recheck.isNotEmpty()) {
                recheck
            } else {
                val edition = library.edition(editionId)
                val adapter = sources.getValue(edition.key.source)
                val fetched = adapter.read { adapter.pages(edition.key.remoteId, chapterId) }
                if (fetched.isNotEmpty()) {
                    library.saveChapterPages(editionId, chapterId, fetched)
                }
                val stored = library.pages(editionId, chapterId)
                if (stored.isNotEmpty()) {
                    stored
                } else {
                    fetched.mapIndexed { index, p ->
                        PageRef(editionId, chapterId, index, p.locator, p.width, p.height, p.revision)
                    }
                }
            }
        }
    }

    private suspend fun <K, T> runDeduplicated(
        map: ConcurrentHashMap<K, CompletableDeferred<T>>,
        key: K,
        block: suspend () -> T,
    ): T {
        while (true) {
            val existing = map[key]
            if (existing != null) {
                try {
                    return existing.await()
                } catch (c: CancellationException) {
                    // 仅当调用方自身也被取消才向外抛，否则（发起方被取消）重试接管
                    currentCoroutineContext().ensureActive()
                    continue
                }
            }
            val created = CompletableDeferred<T>()
            if (map.putIfAbsent(key, created) == null) {
                try {
                    val result = block()
                    created.complete(result)
                    return result
                } catch (t: Throwable) {
                    created.completeExceptionally(t)
                    throw t
                } finally {
                    map.remove(key, created)
                }
            }
        }
    }

    suspend fun tags(source: Source, prefix: String): List<TagRef> {
        val a = sources.getValue(source)
        val response = runCatching { a.read { a.tags(prefix) } }.getOrDefault(emptyList())
        return db.withTransaction {
            response.forEach { require(it.source == source); tag(it) }
            dao.tags(source).filter { it.rawName.startsWith(prefix, true) || it.displayName.startsWith(prefix, true) }
                .map { TagRef(source, it.nsKey.ifEmpty { null }, it.rawName, it.displayName) }
        }
    }

    /** 读取本地 Room 动态缓存的全部真实标签（供「标签排除」管理页展示，严禁写死静态标签） */
    suspend fun cachedTags(source: Source? = null): List<TagRef> {
        val rows = if (source == null) dao.allTags() else dao.tags(source)
        return rows.map { TagRef(it.source, it.nsKey.ifEmpty { null }, it.rawName, it.displayName) }
    }

    suspend fun categories(source: Source): List<CategoryRef> {
        val a = sources.getValue(source)
        val response = runCatching { a.read { a.categories() } }.getOrDefault(emptyList())
        return db.withTransaction {
            response.forEach { require(it.source == source); category(it) }
            dao.categories(source).map { CategoryRef(source, it.remoteId, it.name, it.kind) }
        }
    }

    override fun observe() = dao.rules().map { rules ->
        rules.map { r ->
            ExcludeRule(
                r.id,
                r.sourceKey.takeIf { it.isNotEmpty() }?.let(Source::valueOf),
                r.nsKey.ifEmpty { null },
                r.rawName,
                r.enabled,
            )
        }
    }

    override suspend fun put(rule: ExcludeRule) = db.withTransaction {
        require(rule.namespace != "" && rule.rawName.isNotEmpty())
        val source = rule.source?.name.orEmpty()
        val ns = rule.namespace.orEmpty()
        val id = if (rule.id == 0L) dao.ruleId(source, ns, rule.rawName) ?: 0L else rule.id
        dao.save(ExcludeRuleEntity(id, source, ns, rule.rawName, rule.enabled))
    }

    override suspend fun remove(id: Long) = dao.remove(id)
    val recent = dao.recent()
    suspend fun clearRecent() = dao.clearRecent()

    suspend fun rememberSubmitted(text: String) {
        val query = text.trim()
        if (shouldSaveSearchQueryHistory(query, if (query.isEmpty()) emptyList() else parse(query))) {
            dao.save(SearchRecentEntity(query, System.currentTimeMillis()))
        }
    }
}
