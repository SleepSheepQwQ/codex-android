package dev.codex.ui.ui.webui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleBottom

private const val BrowserBack = """<path d="m15 18-6-6 6-6"/>"""
private const val BrowserForward = """<path d="m9 18 6-6-6-6"/>"""
private const val BrowserGlobe = """<circle cx="12" cy="12" r="10"/><path d="M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"/><path d="M2 12h20"/>"""
private const val BrowserExternal = """<rect width="20" height="14" x="2" y="3" rx="2"/><line x1="8" x2="16" y1="21" y2="21"/><line x1="12" x2="12" y1="17" y2="21"/>"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebuiBrowserPane(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var address by remember { mutableStateOf("") }
    val strings = LocalWebuiStrings.current
    var status by remember { mutableStateOf(strings.enterUrlToBrowse) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf<String?>(null) }
    var pageFailed by remember { mutableStateOf(false) }

    fun normalizedUrl(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return null
        val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val uri = Uri.parse(candidate)
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
        if (uri.host.isNullOrBlank() || uri.host.orEmpty().any { it.isWhitespace() }) return null
        return candidate
    }

    fun openExternally(url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            status = "${strings.openExternallyFailed}：${it.message}"
        }
    }

    val webView = remember(context) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    pageFailed = false
                    status = strings.loading
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                    if (!url.isNullOrBlank()) {
                        address = url
                        currentUrl = url
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!pageFailed) status = strings.loaded
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                    if (!url.isNullOrBlank()) {
                        address = url
                        currentUrl = url
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        pageFailed = true
                        status = "${strings.pageLoadFailed}：${error?.description}"
                    }
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    return when (request.url.scheme?.lowercase()) {
                        "http", "https" -> false
                        "mailto", "tel", "intent" -> {
                            openExternally(url)
                            true
                        }
                        else -> {
                            status = "${strings.unsupportedLink}：${request.url.scheme}"
                            true
                        }
                    }
                }
            }
        }
    }

    fun navigate(value: String) {
        val resolved = normalizedUrl(value)
        if (resolved == null) {
            status = strings.invalidUrl
            return
        }
        address = resolved
        webView.loadUrl(resolved)
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    Column(modifier.fillMaxSize().background(Tokens.Panel)) {
        Row(
            Modifier.fillMaxWidth().height(42.dp).ruleBottom(Tokens.Border).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BrowserIconButton(BrowserBack, strings.back, enabled = canGoBack) {
                if (webView.canGoBack()) webView.goBack()
            }
            BrowserIconButton(BrowserForward, strings.forward, enabled = canGoForward) {
                if (webView.canGoForward()) webView.goForward()
            }
            BasicTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Tokens.Surface)
                    .padding(horizontal = 9.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(
                    onGo = {
                        navigate(address)
                    }
                ),
                textStyle = TextStyle(
                    color = Tokens.Text,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                ),
                cursorBrush = SolidColor(Tokens.Text),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (address.isBlank()) {
                            Text(strings.enterUrl, color = Tokens.Faint, fontSize = 11.sp)
                        }
                        inner()
                    }
                },
            )
            BrowserIconButton(BrowserGlobe, strings.open, enabled = address.isNotBlank()) {
                navigate(address)
            }
            BrowserIconButton(BrowserGlobe, strings.refresh, enabled = currentUrl != null) {
                webView.reload()
            }
            BrowserIconButton(BrowserExternal, strings.externalOpen, enabled = currentUrl != null) {
                currentUrl?.let(::openExternally)
            }
        }
        Text(
            status,
            color = if (pageFailed) Tokens.Danger else Tokens.Faint,
            fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
        )
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun BrowserIconButton(
    svg: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        WebuiIcon(svg, if (enabled) Tokens.TextApp else Tokens.Faint.copy(alpha = 0.35f), 14.dp)
    }
}
