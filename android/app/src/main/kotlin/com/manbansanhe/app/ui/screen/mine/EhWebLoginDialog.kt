package com.manbansanhe.app.ui.screen.mine

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors

private const val EH_FORUM_LOGIN_URL = "https://forums.e-hentai.org/index.php?act=Login"
private const val EH_HOME_URL = "https://e-hentai.org/"
private const val EX_HOME_URL = "https://exhentai.org/"

/**
 * E站 / ExHentai 内嵌安全网页登录器：
 * - 登录完成后自动检测 ipb_member_id 与 ipb_pass_hash，并自动访问一次 exhentai.org 尝试抓取 igneous；
 * - 提取完成后立即擦除系统 WebView CookieManager 与缓存，严守隐私隔离红线。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EhWebLoginDialog(
    onCookiesCaptured: (rawCookies: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("若验证卡住可点右侧浏览器登录") }
    var capturedDone by remember { mutableStateOf(false) }
    var probedExOnce by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun purgeWebViewPrivacy(wv: WebView?) {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        runCatching {
            wv?.clearCache(true)
            wv?.clearHistory()
            wv?.clearFormData()
        }
    }

    fun collectMergedCookies(): Map<String, String> {
        val cm = CookieManager.getInstance()
        val allRaw = listOf(
            cm.getCookie(EH_FORUM_LOGIN_URL).orEmpty(),
            cm.getCookie(EH_HOME_URL).orEmpty(),
            cm.getCookie(EX_HOME_URL).orEmpty(),
        ).joinToString("; ")
        val map = LinkedHashMap<String, String>()
        allRaw.split(';').forEach { seg ->
            val idx = seg.indexOf('=')
            if (idx > 0) {
                val k = seg.substring(0, idx).trim()
                val v = seg.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty() && v != "mystery" && v != "deleted") {
                    map[k] = v
                }
            }
        }
        return map
    }

    fun tryFinalize(wv: WebView?, forceComplete: Boolean = false) {
        if (capturedDone) return
        val map = collectMergedCookies()
        val hasCore = !map["ipb_member_id"].isNullOrBlank() && !map["ipb_pass_hash"].isNullOrBlank()
        if (!hasCore) {
            if (forceComplete) {
                statusText = "尚未检测到登录凭据，请先完成表单登录"
            }
            return
        }
        val hasIgneous = !map["igneous"].isNullOrBlank()
        if (!hasIgneous && !probedExOnce && !forceComplete && wv != null) {
            probedExOnce = true
            statusText = "已获取表站凭据，正在尝试获取里站 igneous…"
            wv.loadUrl(EX_HOME_URL)
            return
        }
        capturedDone = true
        val cookieStr = map.entries.joinToString("; ") { "${it.key}=${it.value}" }
        purgeWebViewPrivacy(wv)
        onCookiesCaptured(cookieStr)
    }

    DisposableEffect(Unit) {
        onDispose {
            purgeWebViewPrivacy(webViewRef)
            runCatching { webViewRef?.destroy() }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = {
            purgeWebViewPrivacy(webViewRef)
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.screenBg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // 顶部安全登录栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, CircleShape)
                            .clickable {
                                purgeWebViewPrivacy(webViewRef)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanGlyph(ManbanIconKey.BACK, colors.textPrimary, size = 18.dp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "E站安全网页登录",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, CircleShape)
                        .clickable {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(EH_FORUM_LOGIN_URL)))
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text("浏览器", color = colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(BrandColors.Eh)
                        .clickable { tryFinalize(webViewRef, forceComplete = true) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                ) {
                    Text("读取凭据", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    color = BrandColors.Eh,
                    trackColor = colors.divider,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                )
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        // 保留本机真实 Chromium UA（仅去掉 ; wv），避免与 Sec-CH-UA 冲突触发 Turnstile 卡死
                        val nativeUa = WebSettings.getDefaultUserAgent(ctx)
                        settings.userAgentString = nativeUa.replace("; wv)", ")").replace("; wv ", " ")
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                val currentUrl = url.orEmpty()
                                val map = collectMergedCookies()
                                val hasCore = !map["ipb_member_id"].isNullOrBlank() && !map["ipb_pass_hash"].isNullOrBlank()
                                if (hasCore) {
                                    if (currentUrl.contains("exhentai.org", ignoreCase = true) || probedExOnce) {
                                        tryFinalize(view, forceComplete = true)
                                    } else {
                                        tryFinalize(view, forceComplete = false)
                                    }
                                }
                            }
                        }
                        loadUrl(EH_FORUM_LOGIN_URL)
                    }
                },
            )
        }
    }
}
