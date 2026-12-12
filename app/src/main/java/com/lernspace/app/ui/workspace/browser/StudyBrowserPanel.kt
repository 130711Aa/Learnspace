package com.lernspace.app.ui.workspace.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lernspace.app.ui.theme.*
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudyBrowserPanel(
    isVisible: Boolean = true,
    isExpanded: Boolean = false,
    onToggleExpand: () -> Unit = {},
    onClose: () -> Unit,
    onSwitchToMimo: () -> Unit = {},
    onAskMimoAboutPage: (title: String, url: String, pageText: String) -> Unit = { _, _, _ -> },
    onClipToNote: (title: String, url: String, snippet: String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var urlBarText by remember { mutableStateOf(StudyBrowserState.currentUrl) }

    LaunchedEffect(StudyBrowserState.currentUrl) {
        urlBarText = StudyBrowserState.currentUrl
    }

    Surface(
        color = Color.White,
        modifier = if (isVisible) modifier.fillMaxSize() else Modifier.size(0.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 1. HEADER: Mimo <-> Browser Switcher + Expand + Close ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LernspaceSurfaceCard)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Switcher Pill: Mimo | Browser
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LernspaceSurfaceLow)
                        .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSwitchToMimo)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = LernspaceTextSecondary, modifier = Modifier.size(13.dp))
                        Text("Mimo", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = LernspaceTextSecondary)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Language, null, tint = AccentBlue, modifier = Modifier.size(13.dp))
                        Text("Browser", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Ask Mimo about current page
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AccentBlue.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            coroutineScope.launch {
                                val text = StudyBrowserState.extractCurrentPageText()
                                onAskMimoAboutPage(
                                    StudyBrowserState.pageTitle,
                                    StudyBrowserState.currentUrl,
                                    text
                                )
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = AccentBlue, modifier = Modifier.size(13.dp))
                        Text("Tanya Mimo", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                    }
                }

                // Embed link/video card to active note
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            coroutineScope.launch {
                                val text = StudyBrowserState.extractCurrentPageText()
                                val snippet = text.lineSequence()
                                    .map { it.trim() }
                                    .filter { it.length > 20 }
                                    .take(3)
                                    .joinToString(" ")
                                    .take(220)
                                val title = StudyBrowserState.pageTitle.ifBlank { "Referensi Web" }
                                val url = StudyBrowserState.currentUrl
                                onClipToNote(title, url, snippet)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.AddLink, null, tint = LernspaceDark, modifier = Modifier.size(13.dp))
                        Text("Embed", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                    }
                }

                IconButton(onClick = onToggleExpand, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                        contentDescription = if (isExpanded) "Perkecil" else "Perbesar",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup Browser",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(color = LernspaceBorder)

            // ── 1b. MULTI-TAB STRIP ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF1F5F9))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                StudyBrowserState.tabs.forEach { tab ->
                    val isSelected = tab.id == StudyBrowserState.activeTabId
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (isSelected) Color.White else Color.Transparent,
                        border = if (isSelected) BorderStroke(1.dp, LernspaceBorder) else null,
                        modifier = Modifier
                            .widthIn(max = 150.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { StudyBrowserState.selectTab(tab.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = tab.title,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) LernspaceDark else LernspaceTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Tutup Tab",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier
                                    .size(12.dp)
                                    .clickable { StudyBrowserState.closeTab(tab.id) }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { StudyBrowserState.openUrl("https://www.google.com", openInNewTab = true) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tab Baru", tint = LernspaceTextSecondary, modifier = Modifier.size(15.dp))
                }
            }

            // ── 2. NAVIGATION + ADDRESS BAR ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { StudyBrowserState.goBack() },
                    enabled = StudyBrowserState.canGoBack,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = if (StudyBrowserState.canGoBack) LernspaceDark else LernspaceTextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = { StudyBrowserState.goForward() },
                    enabled = StudyBrowserState.canGoForward,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Forward",
                        tint = if (StudyBrowserState.canGoForward) LernspaceDark else LernspaceTextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = { StudyBrowserState.reload() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Reload",
                        tint = LernspaceDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = { StudyBrowserState.toggleDesktopMode() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (StudyBrowserState.isDesktopMode) Icons.Filled.DesktopWindows else Icons.Filled.Smartphone,
                        contentDescription = if (StudyBrowserState.isDesktopMode) "Desktop Mode" else "Mobile Mode",
                        tint = if (StudyBrowserState.isDesktopMode) AccentBlue else LernspaceTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .border(1.dp, LernspaceBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (urlBarText.isEmpty()) {
                        Text(
                            text = "Cari atau masukkan URL...",
                            fontSize = 12.sp,
                            color = LernspaceTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = urlBarText,
                        onValueChange = { urlBarText = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 12.sp, color = LernspaceDark),
                        cursorBrush = SolidColor(AccentBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                focusManager.clearFocus()
                                StudyBrowserState.openUrl(urlBarText)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ── 3. QUICK STUDY SHORTCUTS ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC))
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val shortcuts = listOf(
                    "Google" to "https://www.google.com",
                    "YouTube" to if (StudyBrowserState.isDesktopMode) "https://www.youtube.com" else "https://m.youtube.com",
                    "Wikipedia" to "https://id.wikipedia.org",
                    "Khan Academy" to "https://www.khanacademy.org",
                    "Desmos" to "https://www.desmos.com/calculator"
                )
                shortcuts.forEach { (label, targetUrl) ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { StudyBrowserState.openUrl(targetUrl) }
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = LernspaceDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (StudyBrowserState.isLoading) {
                LinearProgressIndicator(
                    progress = { (StudyBrowserState.loadProgress / 100f).coerceIn(0.05f, 1f) },
                    color = AccentBlue,
                    trackColor = LernspaceSurfaceLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            } else {
                HorizontalDivider(color = LernspaceBorder)
            }

            // ── 4. LIVE WEBVIEW (Per-Tab WebView so all tabs stay loaded!) ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                StudyBrowserState.tabs.forEach { tab ->
                    key(tab.id) {
                        val isTabActive = tab.id == StudyBrowserState.activeTabId
                        AndroidView(
                            factory = { ctx ->
                                StudyBrowserState.webViewsByTabId[tab.id] ?: WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    if (StudyBrowserState.isDesktopMode) {
                                        settings.userAgentString = StudyBrowserState.DESKTOP_USER_AGENT
                                    }

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val scheme = request?.url?.scheme?.lowercase()
                                            return scheme != "http" && scheme != "https"
                                        }

                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            val isCur = tab.id == StudyBrowserState.activeTabId
                                            if (isCur) {
                                                StudyBrowserState.isLoading = true
                                                if (!url.isNullOrBlank()) StudyBrowserState.currentUrl = url
                                                StudyBrowserState.canGoBack = view?.canGoBack() == true
                                                StudyBrowserState.canGoForward = view?.canGoForward() == true
                                            }
                                            if (!url.isNullOrBlank()) {
                                                val idx = StudyBrowserState.tabs.indexOfFirst { it.id == tab.id }
                                                if (idx != -1) {
                                                    StudyBrowserState.tabs[idx] = StudyBrowserState.tabs[idx].copy(url = url)
                                                }
                                            }
                                        }

                                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                            super.doUpdateVisitedHistory(view, url, isReload)
                                            if (!url.isNullOrBlank() && url.startsWith("http")) {
                                                val idx = StudyBrowserState.tabs.indexOfFirst { it.id == tab.id }
                                                val liveTitle = view?.title?.takeIf { it.isNotBlank() }
                                                if (idx != -1) {
                                                    StudyBrowserState.tabs[idx] = StudyBrowserState.tabs[idx].copy(
                                                        url = url,
                                                        title = liveTitle ?: StudyBrowserState.tabs[idx].title
                                                    )
                                                }
                                                if (tab.id == StudyBrowserState.activeTabId) {
                                                    StudyBrowserState.currentUrl = url
                                                    if (liveTitle != null) StudyBrowserState.pageTitle = liveTitle
                                                    StudyBrowserState.canGoBack = view?.canGoBack() == true
                                                    StudyBrowserState.canGoForward = view?.canGoForward() == true
                                                }
                                            }
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            val resolvedTitle = view?.title?.takeIf { it.isNotBlank() } ?: "Study Browser"
                                            val idx = StudyBrowserState.tabs.indexOfFirst { it.id == tab.id }
                                            if (idx != -1) {
                                                StudyBrowserState.tabs[idx] = StudyBrowserState.tabs[idx].copy(
                                                    url = url?.takeIf { it.isNotBlank() } ?: StudyBrowserState.tabs[idx].url,
                                                    title = resolvedTitle
                                                )
                                            }
                                            if (tab.id == StudyBrowserState.activeTabId) {
                                                StudyBrowserState.isLoading = false
                                                if (!url.isNullOrBlank()) StudyBrowserState.currentUrl = url
                                                StudyBrowserState.pageTitle = resolvedTitle
                                                StudyBrowserState.canGoBack = view?.canGoBack() == true
                                                StudyBrowserState.canGoForward = view?.canGoForward() == true
                                                view?.evaluateJavascript(
                                                    "(function(){ try { return (document.body && document.body.innerText) ? document.body.innerText.slice(0, 8000) : ''; } catch(e) { return ''; } })()"
                                                ) { raw ->
                                                    try {
                                                        val txt = if (raw == null || raw == "null") ""
                                                        else (org.json.JSONTokener(raw).nextValue() as? String) ?: raw
                                                        StudyBrowserState.extractedText = txt.trim()
                                                    } catch (_: Exception) {}
                                                }
                                            }
                                        }
                                    }

                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            if (tab.id == StudyBrowserState.activeTabId) {
                                                StudyBrowserState.loadProgress = newProgress
                                            }
                                        }

                                        override fun onReceivedTitle(view: WebView?, title: String?) {
                                            if (!title.isNullOrBlank()) {
                                                val idx = StudyBrowserState.tabs.indexOfFirst { it.id == tab.id }
                                                if (idx != -1) {
                                                    StudyBrowserState.tabs[idx] = StudyBrowserState.tabs[idx].copy(title = title)
                                                }
                                                if (tab.id == StudyBrowserState.activeTabId) {
                                                    StudyBrowserState.pageTitle = title
                                                }
                                            }
                                        }
                                    }

                                    StudyBrowserState.webViewsByTabId[tab.id] = this
                                    if (tab.id == StudyBrowserState.activeTabId) {
                                        StudyBrowserState.activeWebViewRef = WeakReference(this)
                                    }
                                    loadUrl(tab.url)
                                }
                            },
                            update = { wv ->
                                StudyBrowserState.webViewsByTabId[tab.id] = wv
                                if (isTabActive) {
                                    StudyBrowserState.activeWebViewRef = WeakReference(wv)
                                }
                                wv.visibility = if (isVisible && isTabActive) android.view.View.VISIBLE else android.view.View.GONE
                            },
                            modifier = if (isVisible && isTabActive) Modifier.fillMaxSize() else Modifier.size(0.dp)
                        )
                    }
                }
            }
        }
    }
}
