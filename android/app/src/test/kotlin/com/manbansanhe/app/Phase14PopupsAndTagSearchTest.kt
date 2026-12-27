package com.manbansanhe.app

import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.PendingSearchHandoff
import com.manbansanhe.app.presentation.PendingSearchRequest
import com.manbansanhe.app.presentation.formatFriendlyError
import com.manbansanhe.app.presentation.formatTagSearchQuery
import com.manbansanhe.app.presentation.summarizeFeedFailures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class Phase14PopupsAndTagSearchTest {

    @Before
    fun setUp() {
        GlobalFeedbackBus.resetForTest()
        PendingSearchHandoff.consumeRequest()
    }

    private val screenshotFailure = "failed to connect to picaapi.picacomic.com/173.244.209.150 " +
        "(port 443) from /10.98.59.198 (port 39426) after 7000ms; " +
        "failed to connect to e-hentai.org/67.15.129.210 (port 443) " +
        "from /10.98.59.198 (port 33266) after 7000ms"

    @Test
    fun screenshotFailure_aggregatesPicaAndEhAsNetworkIssue() {
        val result = summarizeFeedFailures(
            listOf(Problem(screenshotFailure, retryable = true)),
        )
        assertTrue(result.isNetworkIssue)
        assertEquals("网络连接受限", result.title)
        assertEquals("网络受限 · 哔咔、E站连接超时（请检查代理）", result.toastMessage)
        assertTrue(result.dialogMessage.startsWith("哔咔、E站连接超时"))
        assertTrue(result.dialogMessage.contains("我的 → 线路与代理"))
        assertFalse(result.toastMessage.contains("173.244"))
        assertFalse(result.toastMessage.contains("port 443"))
        assertFalse(result.dialogMessage.contains("173.244"))
        assertFalse(result.dialogMessage.contains("failed to connect"))
    }

    @Test
    fun singleSource_dnsFailureIsFriendly() {
        val result = formatFriendlyError(
            "java.net.UnknownHostException: Unable to resolve host \"picaapi.picacomic.com\"",
            Source.PICA,
        )
        assertTrue(result.isNetworkIssue)
        assertEquals("域名解析失败", result.title)
        assertEquals("网络异常 · 哔咔域名解析失败", result.toastMessage)
        assertFalse(result.dialogMessage.contains("UnknownHostException"))
    }

    @Test
    fun singleSource_sslFailureIsFriendly() {
        val result = formatFriendlyError(
            "javax.net.ssl.SSLHandshakeException: handshake failed",
            Source.EH,
        )
        assertTrue(result.isNetworkIssue)
        assertEquals("安全连接失败", result.title)
        assertEquals("网络异常 · E站安全握手失败", result.toastMessage)
    }

    @Test
    fun singleSource_authFailureIsNotNetworkIssue() {
        val result = formatFriendlyError("HTTP 401 Unauthorized: token expired", Source.JM)
        assertFalse(result.isNetworkIssue)
        assertEquals("账号状态异常", result.title)
        assertEquals("JM账号状态异常，请重新登录", result.toastMessage)
        assertTrue(result.dialogMessage.contains("我的"))
    }

    @Test
    fun cleanChinese_passthroughPreservesMessage() {
        val raw = "该作品已下架，暂时无法查看"
        val result = formatFriendlyError(raw, Source.JM)
        assertEquals(raw, result.toastMessage)
        assertEquals(raw, result.dialogMessage)
        assertFalse(result.isNetworkIssue)
    }

    @Test
    fun rawUnknownException_fallsBackToCleanMessage() {
        val result = formatFriendlyError("java.lang.IllegalStateException: unexpected protocol frame")
        assertEquals("加载失败，请检查网络后重试", result.toastMessage)
        assertEquals("加载失败，请检查网络后重试", result.dialogMessage)
    }

    @Test
    fun tagSearchQuery_ehWithNamespaceQuotesRawName() {
        val tag = TagRef(Source.EH, "female", "big breasts", "big breasts")
        assertEquals("female:\"big breasts$\"", formatTagSearchQuery(tag))
    }

    @Test
    fun tagSearchQuery_ehWithoutNamespaceQuotesRawName() {
        val tag = TagRef(Source.EH, null, "big breasts", "big breasts")
        assertEquals("\"big breasts$\"", formatTagSearchQuery(tag))
    }

    @Test
    fun tagSearchQuery_jmUsesRawName() {
        val tag = TagRef(Source.JM, null, "C108", "C108")
        assertEquals("C108", formatTagSearchQuery(tag))
    }

    @Test
    fun tagSearchQuery_picaFallsBackToDisplayNameWhenRawBlank() {
        val tag = TagRef(Source.PICA, null, "  ", "中文")
        assertEquals("中文", formatTagSearchQuery(tag))
    }

    @Test
    fun pendingSearchHandoff_postRequestIsOneShot() {
        PendingSearchHandoff.postRequest("作者: 测试", source = Source.EH, label = "测试作者")
        val first = PendingSearchHandoff.consumeRequest()
        assertEquals(PendingSearchRequest("作者: 测试", Source.EH, "测试作者"), first)
        assertNull(PendingSearchHandoff.consumeRequest())
    }

    @Test
    fun pendingSearchHandoff_blankRequestIsIgnored() {
        PendingSearchHandoff.postRequest("   ", source = Source.JM, label = "x")
        assertNull(PendingSearchHandoff.consumeRequest())
    }

    @Test
    fun pendingSearchHandoff_legacyPostConsumeStillWorks() {
        PendingSearchHandoff.post("  旧搜索词  ")
        assertEquals("旧搜索词", PendingSearchHandoff.consume())
        assertNull(PendingSearchHandoff.consume())
    }

    @Test
    fun globalFeedbackBus_toastActionTriggersAndDismisses() {
        var invoked = 0
        GlobalFeedbackBus.toast(
            message = "网络连接受限",
            tone = FeedbackTone.WARNING,
            actionLabel = "去设置",
            onAction = { invoked++ },
        )
        val toast = GlobalFeedbackBus.state.value.toast
        assertNotNull(toast)
        assertEquals("去设置", toast!!.actionLabel)

        GlobalFeedbackBus.triggerToastAction(toast.id)
        assertEquals(1, invoked)
        assertNull(GlobalFeedbackBus.state.value.toast)

        GlobalFeedbackBus.triggerToastAction()
        assertEquals(1, invoked)
    }

    @Test
    fun globalFeedbackBus_alertActionTriggersWithoutOnDismiss() {
        var actionInvoked = 0
        var dismissInvoked = 0
        GlobalFeedbackBus.alert(
            title = "网络连接受限",
            message = "请检查代理",
            onDismiss = { dismissInvoked++ },
            actionLabel = "去设置",
            onAction = { actionInvoked++ },
        )
        val alert = GlobalFeedbackBus.state.value.alert
        assertNotNull(alert)
        assertEquals("去设置", alert!!.actionLabel)

        GlobalFeedbackBus.triggerAlertAction(alert.id)
        assertEquals(1, actionInvoked)
        assertEquals(0, dismissInvoked)
        assertNull(GlobalFeedbackBus.state.value.alert)

        GlobalFeedbackBus.triggerAlertAction()
        assertEquals(1, actionInvoked)
        assertEquals(0, dismissInvoked)
    }
}
