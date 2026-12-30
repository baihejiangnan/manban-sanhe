package com.manbansanhe.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateBackendTest {

    @Test
    fun feijipanResolver_convertsShareLinksAndExtractsPassword() {
        assertEquals(
            "https://fjp-direct-zpgtk.pages.dev/s/Ab12_cd34",
            FeijipanLinkResolver.resolve("https://share.feijipan.com/s/Ab12_cd34"),
        )
        assertEquals(
            "https://fjp-direct-zpgtk.pages.dev/s/Xy98-zw76?pwd=a1B2",
            FeijipanLinkResolver.resolve("我用小飞机网盘分享了安装包 https://www.feijix.com/s/Xy98-zw76 提取码：a1B2 欢迎下载"),
        )
        assertEquals(
            "https://fjp-direct-zpgtk.pages.dev/s/Xy98-zw76?pwd=override9&idx=2",
            FeijipanLinkResolver.resolve(
                text = "https://fjp-direct-zpgtk.pages.dev/s/Xy98-zw76?code=oldpwd&idx=2&url=https://evil.test",
                pwdOverride = "override9",
            ),
        )
    }

    @Test
    fun feijipanResolver_rejectsInvalidShareIdAndStripsNonWhitelistedParams() {
        assertNull(FeijipanLinkResolver.resolve("https://share.feijipan.com/s/ab"))
        assertNull(FeijipanLinkResolver.resolve("https://example.com/s/Ab123456"))

        val resolved = FeijipanLinkResolver.resolve(
            "https://fjp-direct-zpgtk.pages.dev/s/Valid1234?url=https://evil.com&foo=bar&idx=3",
        )
        assertEquals("https://fjp-direct-zpgtk.pages.dev/s/Valid1234?idx=3", resolved)
    }

    @Test
    fun feijipanResolver_redactsSensitiveParameters() {
        val redacted = FeijipanLinkResolver.redactUrlForDisplay(
            "https://fjp-direct-zpgtk.pages.dev/s/Valid1234?pwd=secret123&idx=1&sign=abc&t=12345&us=xyz",
        )
        assertFalse(redacted.contains("secret123"))
        assertFalse(redacted.contains("sign="))
        assertFalse(redacted.contains("us="))
        assertTrue(redacted.contains("idx=1"))
    }

    @Test
    fun feijipanResolver_classifiesHttpErrorCodes() {
        val needPwd = FeijipanLinkResolver.classifyDirectLinkError(403, "请附加 ?pwd=提取码 后重试")
        assertTrue(needPwd.needPassword)

        val wrongPwd = FeijipanLinkResolver.classifyDirectLinkError(403, "提取码错误")
        assertTrue(wrongPwd.needPassword)
        assertTrue(wrongPwd.message.contains("提取码不正确"))

        val noGuest = FeijipanLinkResolver.classifyDirectLinkError(403, "暂不支持免登录直链")
        assertFalse(noGuest.needPassword)

        val rateLimited = FeijipanLinkResolver.classifyDirectLinkError(429, "Too Many Requests", retryAfter = "30")
        assertTrue(rateLimited.message.contains("30"))
    }

    @Test
    fun versionComparator_handlesVersionCodeAndSemverTags() {
        assertTrue(AppVersionComparator.isNewer(4L, "0.2.2", 3L, "0.2.1-merged"))
        assertFalse(AppVersionComparator.isNewer(3L, "0.2.2", 3L, "0.2.1-merged"))
        assertFalse(AppVersionComparator.isNewer(2L, "0.3.0", 3L, "0.2.1-merged"))

        assertTrue(AppVersionComparator.isNewer(0L, "v0.2.2", 3L, "0.2.1-merged"))
        assertFalse(AppVersionComparator.isNewer(0L, "v0.2.1", 3L, "0.2.1-merged"))
        assertFalse(AppVersionComparator.isNewer(0L, "v0.2.0", 3L, "0.2.1-merged"))
        assertTrue(AppVersionComparator.isNewer(0L, "v0.2.2", 3L, "0.2.2-beta.1"))
    }

    @Test
    fun githubReleaseParser_selectsReleaseApkAndExtractsFeijipanRouteFromBody() {
        val payload = """
            {
              "tag_name": "v0.2.2",
              "name": "Petalo v0.2.2",
              "published_at": "2026-12-30T08:00:00Z",
              "html_url": "https://github.com/baihejiangnan/manban-sanhe/releases/tag/v0.2.2",
              "body": "本次新增应用内更新。\n国内高速小飞机网盘：https://share.feijipan.com/s/Petalo022 提取码: 8899",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.2/checksums.txt"
                },
                {
                  "name": "petalo-v0.2.2-release.apk",
                  "size": 9250927,
                  "browser_download_url": "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.2/petalo-v0.2.2-release.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateManager.parseGithubReleaseJson(payload)
        assertNotNull(parsed)
        assertEquals("v0.2.2", parsed!!.tagName)
        assertEquals("petalo-v0.2.2-release.apk", parsed.apkFileName)
        assertEquals(9250927L, parsed.apkSizeBytes)

        val merged = AppUpdateManager.mergeUpdateSources(
            currentVersionCode = 3L,
            currentVersionName = "0.2.1-merged",
            manifest = null,
            githubRelease = parsed,
        )
        assertTrue(merged.hasUpdate)
        assertEquals("0.2.2", merged.latestVersionName)
        assertEquals(
            "https://fjp-direct-zpgtk.pages.dev/s/Petalo022?pwd=8899",
            merged.primaryFeijipan?.downloadUrl,
        )
        assertEquals(
            "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.2/petalo-v0.2.2-release.apk",
            merged.backupGithub?.downloadUrl,
        )
    }

    @Test
    fun mergeUpdateSources_mergesManifestPrimaryAndGithubBackup() {
        val manifest = RemoteUpdateManifest(
            versionCode = 4L,
            versionName = "0.2.2",
            releaseNotes = "双路线更新上线",
            feijipanUrl = "https://share.feijipan.com/s/FjpNew04",
            feijipanPwd = "pk42",
            apkFileName = "petalo-0.2.2.apk",
            sha256 = "abcdef1234",
        )
        val gh = GithubReleaseInfo(
            tagName = "v0.2.2",
            name = "v0.2.2",
            body = "",
            htmlUrl = "https://github.com/baihejiangnan/manban-sanhe/releases/tag/v0.2.2",
            publishedAt = "2026-12-30",
            apkDownloadUrl = "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.2/app-release.apk",
            apkFileName = "app-release.apk",
            apkSizeBytes = 9000000L,
        )

        val merged = AppUpdateManager.mergeUpdateSources(
            currentVersionCode = 3L,
            currentVersionName = "0.2.1-merged",
            manifest = manifest,
            githubRelease = gh,
        )
        assertTrue(merged.hasUpdate)
        assertEquals(4L, merged.latestVersionCode)
        assertEquals(
            "https://fjp-direct-zpgtk.pages.dev/s/FjpNew04?pwd=pk42",
            merged.primaryFeijipan?.downloadUrl,
        )
        assertEquals(
            "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.2/app-release.apk",
            merged.backupGithub?.downloadUrl,
        )
        assertFalse(AppUpdateManager.isVersionIgnored(merged, AppUpdatePrefs()))
        assertTrue(AppUpdateManager.isVersionIgnored(merged, AppUpdatePrefs(ignoredVersionCode = 4L)))
    }

    @Test
    fun apkInstaller_validatesZipMagicAndSha256() {
        val temp = File.createTempFile("petalo-test", ".apk")
        try {
            temp.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x01, 0x02))
            assertTrue(ApkInstaller.hasZipMagic(temp))
            val hash = ApkInstaller.computeSha256Hex(temp)
            assertEquals(64, hash.length)

            temp.writeText("<html>not an apk</html>")
            assertFalse(ApkInstaller.hasZipMagic(temp))
        } finally {
            temp.delete()
        }
    }

    @Test
    fun friendlyNetworkError_translatesRawEnglishExceptionsToChinese() {
        val connectErr = AppUpdateManager.friendlyNetworkError(
            java.net.ConnectException("Failed to connect to raw.githubusercontent.com/185.199.109.133:443"),
        )
        assertFalse(connectErr.contains("185.199.109.133"))
        assertFalse(connectErr.contains("Failed to connect"))
        assertTrue(connectErr.contains("网络不太稳定"))

        val offlineErr = AppUpdateManager.friendlyNetworkError(
            java.io.IOException("sendto failed: ENETUNREACH (Network is unreachable)"),
        )
        assertTrue(offlineErr.contains("无网络连接"))

        val timeoutErr = AppUpdateManager.friendlyNetworkError(
            java.net.SocketTimeoutException("connect timed out"),
        )
        assertTrue(timeoutErr.contains("超时"))
    }

    @Test
    fun giteeApiManifestParser_decodesBase64Content() {
        val rawManifest = """{"versionCode":9,"versionName":"0.2.7","feijipanUrl":"https://fjp-direct-zpgtk.pages.dev/s/Test027"}"""
        val encoded = java.util.Base64.getEncoder().encodeToString(rawManifest.toByteArray(Charsets.UTF_8))
        val apiPayload = """{"name":"update.json","encoding":"base64","content":"$encoded"}"""

        val parsed = AppUpdateManager.parseGiteeContentsManifest(apiPayload)
        assertNotNull(parsed)
        assertEquals(9L, parsed!!.versionCode)
        assertEquals("0.2.7", parsed.versionName)
        assertEquals("https://fjp-direct-zpgtk.pages.dev/s/Test027", parsed.feijipanUrl)
    }

    @Test
    fun mergeUpdateSources_doesNotReuseStaleManifestFeijipanOrShaWhenGithubIsNewer() {
        val staleManifest = RemoteUpdateManifest(
            versionCode = 7L,
            versionName = "0.2.5",
            feijipanUrl = "https://fjp-direct-zpgtk.pages.dev/s/Old025",
            sha256 = "stale_sha_025",
            githubApkUrl = "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.5/petalo-v0.2.5-release.apk",
        )
        val newerGithub = GithubReleaseInfo(
            tagName = "v0.2.6",
            name = "v0.2.6",
            body = "线路 1 国内直链：https://fjp-direct-zpgtk.pages.dev/s/New026",
            htmlUrl = "https://github.com/baihejiangnan/manban-sanhe/releases/tag/v0.2.6",
            publishedAt = "2026-12-30",
            apkDownloadUrl = "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.6/petalo-v0.2.6-release.apk",
            apkFileName = "petalo-v0.2.6-release.apk",
            apkSizeBytes = 9842046L,
        )

        val merged = AppUpdateManager.mergeUpdateSources(
            currentVersionCode = 7L,
            currentVersionName = "0.2.5",
            manifest = staleManifest,
            githubRelease = newerGithub,
        )
        assertTrue(merged.hasUpdate)
        assertEquals("0.2.6", merged.latestVersionName)
        assertEquals("https://fjp-direct-zpgtk.pages.dev/s/New026", merged.primaryFeijipan?.downloadUrl)
        assertNull(merged.backupGitee)
        assertEquals("", merged.sha256)
    }

    @Test
    fun mergeUpdateSources_parsesAllThreeRoutesFromManifest() {
        val manifest = RemoteUpdateManifest(
            versionCode = 9L,
            versionName = "0.2.7",
            feijipanUrl = "https://fjp-direct-zpgtk.pages.dev/s/Test027",
            giteeApkUrl = "https://gitee.com/vinicunca/petalo-update/releases/download/v0.2.7/petalo-v0.2.7-release.apk",
            githubApkUrl = "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.7/petalo-v0.2.7-release.apk",
            apkFileName = "petalo-v0.2.7-release.apk",
            apkSizeBytes = 9800000L,
            sha256 = "abc027",
        )
        val merged = AppUpdateManager.mergeUpdateSources(
            currentVersionCode = 8L,
            currentVersionName = "0.2.6",
            manifest = manifest,
            githubRelease = null,
            manifestSourceLabel = "Gitee 国内直连",
        )
        assertTrue(merged.hasUpdate)
        assertEquals("https://fjp-direct-zpgtk.pages.dev/s/Test027", merged.primaryFeijipan?.downloadUrl)
        assertEquals(
            "https://gitee.com/vinicunca/petalo-update/releases/download/v0.2.7/petalo-v0.2.7-release.apk",
            merged.backupGitee?.downloadUrl,
        )
        assertEquals(
            "https://github.com/baihejiangnan/manban-sanhe/releases/download/v0.2.7/petalo-v0.2.7-release.apk",
            merged.backupGithub?.downloadUrl,
        )
    }
}
