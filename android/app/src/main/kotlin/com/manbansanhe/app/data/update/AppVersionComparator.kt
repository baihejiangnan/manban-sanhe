package com.manbansanhe.app.data.update

/**
 * 应用版本号比较器：
 * 1. 当远端显式提供 `remoteVersionCode > 0` 时，以 `versionCode` 为准（避免同版本后缀差异误判）。
 * 2. 当远端未提供 `versionCode`（如仅解析 GitHub Release `tag_name`）时，比较语义化主版本数字段与预发布标签。
 */
object AppVersionComparator {
    private val preReleaseKeywords = listOf("alpha", "beta", "rc", "pre", "dev", "snapshot")

    private data class ParsedVersion(
        val core: List<Long>,
        val preReleaseRank: Int, // 0 = alpha/dev/snapshot, 1 = beta/pre, 2 = rc, 3 = stable/non-prerelease
        val preReleaseNum: Long,
    )

    fun isNewer(
        remoteVersionCode: Long,
        remoteVersionName: String,
        currentVersionCode: Long,
        currentVersionName: String,
    ): Boolean {
        if (remoteVersionCode > 0L) {
            return remoteVersionCode > currentVersionCode
        }
        if (remoteVersionName.isBlank()) return false
        return compareNames(remoteVersionName, currentVersionName) > 0
    }

    fun compareNames(remote: String, current: String): Int {
        val a = parseVersionName(remote)
        val b = parseVersionName(current)
        val maxLen = maxOf(a.core.size, b.core.size)
        for (i in 0 until maxLen) {
            val av = a.core.getOrElse(i) { 0L }
            val bv = b.core.getOrElse(i) { 0L }
            val cmp = av.compareTo(bv)
            if (cmp != 0) return cmp
        }
        val rankCmp = a.preReleaseRank.compareTo(b.preReleaseRank)
        if (rankCmp != 0) return rankCmp
        return a.preReleaseNum.compareTo(b.preReleaseNum)
    }

    private fun parseVersionName(raw: String): ParsedVersion {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('+')
        if (cleaned.isEmpty()) return ParsedVersion(listOf(0L), 3, 0L)

        val hyphenIdx = cleaned.indexOf('-')
        val coreStr = if (hyphenIdx >= 0) cleaned.substring(0, hyphenIdx) else cleaned
        val suffixStr = if (hyphenIdx >= 0) cleaned.substring(hyphenIdx + 1).lowercase() else ""

        val core = coreStr.split('.')
            .map { seg -> seg.takeWhile { it.isDigit() }.toLongOrNull() ?: 0L }
            .ifEmpty { listOf(0L) }

        val isPreRelease = suffixStr.isNotEmpty() && preReleaseKeywords.any { suffixStr.contains(it) }
        if (!isPreRelease) {
            // 如 `0.2.1-merged` 属于正式变体后缀而非预发布，视为与 `0.2.1` 同级，防止误报更新
            return ParsedVersion(core = core, preReleaseRank = 3, preReleaseNum = 0L)
        }
        val rank = when {
            suffixStr.contains("rc") -> 2
            suffixStr.contains("beta") || suffixStr.contains("pre") -> 1
            else -> 0
        }
        val num = Regex("""(\d+)""").find(suffixStr)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        return ParsedVersion(core = core, preReleaseRank = rank, preReleaseNum = num)
    }
}
