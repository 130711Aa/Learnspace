package com.lernspace.app.ui.workspace.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.DragDropImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudyBrowserPanel(
    isVisible: Boolean = true,
    isExpanded: Boolean = false,
    onToggleExpand: () -> Unit = {},
    isDockedLeft: Boolean = false,
    onToggleDockSide: (() -> Unit)? = null,
    onClose: () -> Unit,
    onSwitchToMimo: () -> Unit = {},
    onAskMimoAboutPage: (title: String, url: String, pageText: String) -> Unit = { _, _, _ -> },
    onClipToNote: (title: String, url: String, snippet: String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    var urlBarText by remember {
        mutableStateOf(
            if (StudyBrowserState.isHomeUrl(StudyBrowserState.currentUrl)) "" else StudyBrowserState.currentUrl
        )
    }

    LaunchedEffect(StudyBrowserState.currentUrl) {
        urlBarText = if (StudyBrowserState.isHomeUrl(StudyBrowserState.currentUrl)) "" else StudyBrowserState.currentUrl
    }

    val isDark = LocalIsDarkTheme.current
    val activePillBg = if (isDark) Color.White else Color.Black
    val activePillFg = if (isDark) Color.Black else Color.White

    Surface(
        color = LernspaceSurfaceCard,
        modifier = if (isVisible) modifier.fillMaxSize() else Modifier.size(0.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 1. HEADER: Unified Mimo <-> Browser Switcher + Actions + Expand + Close ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LernspaceSurfaceCard)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .height(30.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Unified Switcher Pill: Mimo | Browser (1:1 identical with AiAssistantSidePanel)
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
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = LernspaceTextSecondary, modifier = Modifier.size(13.dp))
                        Text("Mimo", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = LernspaceTextSecondary)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(activePillBg)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Language, null, tint = activePillFg, modifier = Modifier.size(13.dp))
                        Text("Browser", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = activePillFg)
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Ask Mimo about current page (icon-only)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier
                        .size(28.dp)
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
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Tanya Mimo",
                            tint = LernspaceTextPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Partial Screenshot / Snip (icon-only)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            com.lernspace.app.ui.components.PartialScreenshotState.startCapture(context)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Crop,
                            contentDescription = "Snip",
                            tint = LernspaceTextPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Embed link/video card to active note (icon-only)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier
                        .size(28.dp)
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
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AddLink,
                            contentDescription = "Embed ke Catatan",
                            tint = LernspaceTextPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (onToggleDockSide != null) {
                    IconButton(onClick = onToggleDockSide, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = if (isDockedLeft) "Pindah ke Kanan" else "Pindah ke Kiri",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                IconButton(onClick = onToggleExpand, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                        contentDescription = if (isExpanded) "Perkecil" else "Perbesar",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup Browser",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            HorizontalDivider(color = LernspaceBorder)

            // ── 1b. MULTI-TAB STRIP (Notes-style Document Tabs) ──
            Surface(
                color = Color(0xFFF3F4F6),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StudyBrowserState.tabs.forEach { tab ->
                        val isSelected = tab.id == StudyBrowserState.activeTabId
                        StudyBrowserTabItem(
                            title = tab.title,
                            isActive = isSelected,
                            onClick = { StudyBrowserState.selectTab(tab.id) },
                            onClose = { StudyBrowserState.closeTab(tab.id) },
                            modifier = Modifier.widthIn(min = 110.dp, max = 168.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(bottom = 5.dp, start = 2.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { StudyBrowserState.openUrl(StudyBrowserState.HOME_URL, openInNewTab = true) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Tab Baru",
                            tint = Color(0xFF334155),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // ── 2. NAVIGATION + ADDRESS BAR ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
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
                    onClick = { StudyBrowserState.openUrl(StudyBrowserState.HOME_URL) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Filled.Home,
                        contentDescription = "Beranda Learnspace",
                        tint = if (StudyBrowserState.isHomeUrl(StudyBrowserState.currentUrl)) AccentBlue else LernspaceDark,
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
                IconButton(
                    onClick = {
                        val url = StudyBrowserState.currentUrl
                        if (url.startsWith("http://", ignoreCase = true) ||
                            url.startsWith("https://", ignoreCase = true)
                        ) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Buka di Browser Eksternal",
                        tint = LernspaceTextSecondary,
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
                                    settings.setSupportMultipleWindows(true)
                                    settings.javaScriptCanOpenWindowsAutomatically = true
                                    settings.userAgentString = StudyBrowserState.currentUserAgent()
                                    val webView = this
                                    CookieManager.getInstance().apply {
                                        setAcceptCookie(true)
                                        setAcceptThirdPartyCookies(webView, true)
                                    }

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val rawUrl = request?.url?.toString().orEmpty()
                                            val scheme = request?.url?.scheme?.lowercase()
                                            val isAllowedAsset = rawUrl.startsWith("file:///android_asset/", ignoreCase = true)
                                            return scheme != "http" && scheme != "https" && !isAllowedAsset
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
                                            if (!url.isNullOrBlank() &&
                                                (url.startsWith("http") || url.startsWith("file:///android_asset/", ignoreCase = true))
                                            ) {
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
                                            CookieManager.getInstance().flush()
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

                                        override fun onCreateWindow(
                                            view: WebView?,
                                            isDialog: Boolean,
                                            isUserGesture: Boolean,
                                            resultMsg: Message?
                                        ): Boolean {
                                            val hitUrl = view?.hitTestResult?.extra
                                            if (!hitUrl.isNullOrBlank() &&
                                                (hitUrl.startsWith("http://", ignoreCase = true) ||
                                                    hitUrl.startsWith("https://", ignoreCase = true))
                                            ) {
                                                StudyBrowserState.openUrl(hitUrl, openInNewTab = true)
                                                return false
                                            }
                                            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                            val hostView = view ?: return false
                                            val tempWebView = WebView(hostView.context)
                                            tempWebView.settings.javaScriptEnabled = true
                                            tempWebView.settings.userAgentString = StudyBrowserState.currentUserAgent()
                                            tempWebView.webViewClient = object : WebViewClient() {
                                                private var handled = false
                                                private fun openAndDispose(targetUrl: String?) {
                                                    if (!handled && !targetUrl.isNullOrBlank() &&
                                                        (targetUrl.startsWith("http://", ignoreCase = true) ||
                                                            targetUrl.startsWith("https://", ignoreCase = true))
                                                    ) {
                                                        handled = true
                                                        StudyBrowserState.openUrl(targetUrl, openInNewTab = true)
                                                        tempWebView.post { tempWebView.destroy() }
                                                    }
                                                }

                                                override fun shouldOverrideUrlLoading(
                                                    v: WebView?,
                                                    request: WebResourceRequest?
                                                ): Boolean {
                                                    openAndDispose(request?.url?.toString())
                                                    return true
                                                }

                                                override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                                                    openAndDispose(url)
                                                }
                                            }
                                            transport.webView = tempWebView
                                            resultMsg.sendToTarget()
                                            return true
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
                                    var touchSessionId = 0L
                                    var pendingImageUrl: String? = null
                                    var pendingImageRect: FloatArray? = null
                                    var pendingPreviewBitmap: Bitmap? = null
                                    var activeDragUrl: String? = null

                                    fun prefetchUrlPreview(url: String, sessionId: Long, wv: WebView) {
                                        val pageReferer = try { wv.url } catch (_: Exception) { null }
                                        DragDropImageHelper.getCachedPreview(url)?.let { cached ->
                                            if (touchSessionId == sessionId) {
                                                pendingPreviewBitmap = cached
                                            }
                                            return
                                        }
                                        coroutineScope.launch(Dispatchers.IO) {
                                            val fetched = DragDropImageHelper.fetchPreviewBitmap(
                                                url = url,
                                                referer = pageReferer
                                            )
                                            if (fetched != null) {
                                                withContext(Dispatchers.Main) {
                                                    if (touchSessionId == sessionId) {
                                                        pendingPreviewBitmap = fetched
                                                        if (activeDragUrl != null) {
                                                            val d = wv.resources.displayMetrics.density
                                                            try {
                                                                wv.updateDragShadow(
                                                                    DragDropImageHelper.createBitmapDragShadow(fetched, d)
                                                                )
                                                            } catch (_: Exception) {
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    setOnTouchListener { v, ev ->
                                        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                                            val sessionId = ++touchSessionId
                                            pendingImageUrl = null
                                            pendingImageRect = null
                                            pendingPreviewBitmap = null
                                            activeDragUrl = null
                                            val wv = v as? WebView
                                            if (wv != null && wv.width > 0 && wv.height > 0) {
                                                val immediateHit = wv.hitTestResult
                                                val hitIsImg = immediateHit.type == WebView.HitTestResult.IMAGE_TYPE ||
                                                    immediateHit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                                                val hitUrl = immediateHit.extra?.takeIf { it.isNotBlank() }
                                                if (immediateHit.type == WebView.HitTestResult.IMAGE_TYPE && hitUrl != null) {
                                                    pendingImageUrl = hitUrl
                                                    prefetchUrlPreview(hitUrl, sessionId, wv)
                                                } else if (hitIsImg && hitUrl != null) {
                                                    prefetchUrlPreview(hitUrl, sessionId, wv)
                                                }

                                                val js = """
                                                    (function(){
                                                      try {
                                                        var vw=${wv.width}, vh=${wv.height};
                                                        var iw=window.innerWidth||1, ih=window.innerHeight||1;
                                                        var cx=${ev.x}*(iw/vw), cy=${ev.y}*(ih/vh);
                                                        var img=null;
                                                        var stack=document.elementsFromPoint?document.elementsFromPoint(cx,cy):[];
                                                        for(var i=0;i<stack.length;i++){
                                                          var s=stack[i];
                                                          if(s&&s.tagName==='IMG'&&(s.currentSrc||s.src)){img=s;break;}
                                                        }
                                                        if(!img){
                                                          var el=document.elementFromPoint(cx,cy);
                                                          if(el){
                                                            img=el.tagName==='IMG'?el:(el.querySelector?el.querySelector('img'):null);
                                                            if(!img&&el.closest){var a=el.closest('a');if(a)img=a.querySelector('img');}
                                                          }
                                                        }
                                                        if(!img) return '';
                                                        var src=img.currentSrc||img.src||'';
                                                        if(!src) return '';
                                                        var r=img.getBoundingClientRect();
                                                        var rectStr=(r.left/iw).toFixed(4)+','+(r.top/ih).toFixed(4)+','+(r.right/iw).toFixed(4)+','+(r.bottom/ih).toFixed(4);
                                                        try {
                                                          var nw=img.naturalWidth||img.width||0, nh=img.naturalHeight||img.height||0;
                                                          if(nw>0&&nh>0){
                                                            var scale=Math.min(1,320/Math.max(nw,nh));
                                                            var cw=Math.max(1,Math.round(nw*scale)), ch=Math.max(1,Math.round(nh*scale));
                                                            var c=document.createElement('canvas');
                                                            c.width=cw; c.height=ch;
                                                            c.getContext('2d').drawImage(img,0,0,cw,ch);
                                                            return 'DATA:'+c.toDataURL('image/png')+'|RECT:'+rectStr+'|SRC:'+src;
                                                          }
                                                        } catch(ce){}
                                                        return 'RECT:'+rectStr+'|SRC:'+src;
                                                      } catch(e){ return ''; }
                                                    })()
                                                """.trimIndent()
                                                wv.evaluateJavascript(js) { raw ->
                                                    if (touchSessionId != sessionId) return@evaluateJavascript
                                                    val clean = raw?.trim()?.trim('"')
                                                        ?.replace("\\u003C", "<")
                                                        ?.replace("\\/", "/")
                                                        .orEmpty()
                                                    if (clean.isEmpty()) return@evaluateJavascript

                                                    fun parseRect(rectToken: String?): FloatArray? {
                                                        val parts = rectToken?.split(",") ?: return null
                                                        if (parts.size != 4) return null
                                                        val vals = parts.mapNotNull { it.toFloatOrNull() }
                                                        return if (vals.size == 4) vals.toFloatArray() else null
                                                    }

                                                    if (clean.startsWith("DATA:")) {
                                                        val rectIdx = clean.indexOf("|RECT:")
                                                        val srcIdx = clean.indexOf("|SRC:")
                                                        val dataEnd = when {
                                                            rectIdx != -1 -> rectIdx
                                                            srcIdx != -1 -> srcIdx
                                                            else -> clean.length
                                                        }
                                                        val dataUri = clean.substring(5, dataEnd)
                                                        if (rectIdx != -1 && srcIdx > rectIdx) {
                                                            pendingImageRect = parseRect(clean.substring(rectIdx + 6, srcIdx))
                                                        }
                                                        val srcUrl = if (srcIdx != -1) clean.substring(srcIdx + 5).trim() else ""
                                                        if (srcUrl.isNotBlank()) {
                                                            pendingImageUrl = srcUrl
                                                        }
                                                        coroutineScope.launch(Dispatchers.IO) {
                                                            val decoded = DragDropImageHelper.decodePreviewFromDataUri(dataUri)
                                                            if (decoded != null) {
                                                                withContext(Dispatchers.Main) {
                                                                    if (touchSessionId == sessionId) {
                                                                        pendingPreviewBitmap = decoded
                                                                        if (activeDragUrl != null) {
                                                                            val d = wv.resources.displayMetrics.density
                                                                            try {
                                                                                wv.updateDragShadow(
                                                                                    DragDropImageHelper.createBitmapDragShadow(decoded, d)
                                                                                )
                                                                            } catch (_: Exception) {
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    } else if (clean.startsWith("RECT:")) {
                                                        val srcIdx = clean.indexOf("|SRC:")
                                                        val rectStr = if (srcIdx != -1) clean.substring(5, srcIdx) else clean.substring(5)
                                                        val srcUrl = if (srcIdx != -1) clean.substring(srcIdx + 5).trim() else ""
                                                        val parsedRect = parseRect(rectStr)
                                                        if (parsedRect != null) {
                                                            pendingImageRect = parsedRect
                                                        }
                                                        if (srcUrl.isNotBlank()) {
                                                            pendingImageUrl = srcUrl
                                                        }
                                                        // Instant CORS-proof preview captured directly from the live rendered WebView!
                                                        if (pendingPreviewBitmap == null && parsedRect != null) {
                                                            val liveCrop = DragDropImageHelper.captureWebViewRectPreview(
                                                                webView = wv,
                                                                leftFrac = parsedRect[0],
                                                                topFrac = parsedRect[1],
                                                                rightFrac = parsedRect[2],
                                                                bottomFrac = parsedRect[3]
                                                            )
                                                            if (liveCrop != null) {
                                                                pendingPreviewBitmap = liveCrop
                                                            }
                                                        }
                                                        if (srcUrl.isNotBlank() && pendingPreviewBitmap == null) {
                                                            prefetchUrlPreview(srcUrl, sessionId, wv)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        false
                                    }
                                    setOnLongClickListener { v ->
                                        val wv = v as? WebView ?: return@setOnLongClickListener false
                                        val hit = wv.hitTestResult
                                        val isImageHit = hit.type == WebView.HitTestResult.IMAGE_TYPE ||
                                            hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE ||
                                            pendingImageUrl != null
                                        // Prefer JS img.currentSrc (pendingImageUrl) over SRC_IMAGE_ANCHOR_TYPE hit.extra
                                        // because hit.extra can be the parent <a> link instead of the actual image URL.
                                        val imageUrl = when {
                                            !pendingImageUrl.isNullOrBlank() -> pendingImageUrl
                                            else -> hit.extra?.takeIf { it.isNotBlank() }
                                        }
                                        if (isImageHit && imageUrl != null) {
                                            val density = wv.resources.displayMetrics.density
                                            val rectNow = pendingImageRect
                                            val previewBmp = pendingPreviewBitmap
                                                ?: DragDropImageHelper.getCachedPreview(imageUrl)
                                                ?: if (imageUrl.startsWith("data:image/", ignoreCase = true)) {
                                                    DragDropImageHelper.decodePreviewFromDataUri(imageUrl)
                                                } else if (rectNow != null) {
                                                    DragDropImageHelper.captureWebViewRectPreview(
                                                        webView = wv,
                                                        leftFrac = rectNow[0],
                                                        topFrac = rectNow[1],
                                                        rightFrac = rectNow[2],
                                                        bottomFrac = rectNow[3]
                                                    )
                                                } else {
                                                    null
                                                }
                                            activeDragUrl = imageUrl
                                            val clipData = ClipData.newPlainText("image_url", imageUrl)
                                            val shadow = if (previewBmp != null) {
                                                DragDropImageHelper.createBitmapDragShadow(previewBmp, density)
                                            } else {
                                                DragDropImageHelper.createCompactImageDragShadow(
                                                    density = density,
                                                    label = "Gambar"
                                                )
                                            }
                                            wv.startDragAndDrop(clipData, shadow, null, View.DRAG_FLAG_GLOBAL)
                                            if (previewBmp == null) {
                                                prefetchUrlPreview(imageUrl, touchSessionId, wv)
                                            }
                                            true
                                        } else {
                                            false
                                        }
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

@Composable
private fun StudyBrowserTabItem(
    title: String,
    isActive: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
    val outlineColor = Color(0xFFE2E8F0)
    val activeText = Color(0xFF0F172A)
    val mutedColor = Color(0xFF64748B)
    val activeIcon = Color(0xFF334155)

    Surface(
        color = if (isActive) Color.White else Color.Transparent,
        shape = tabShape,
        shadowElevation = 0.dp,
        modifier = modifier
            .height(34.dp)
            .clip(tabShape)
            .then(
                if (isActive) {
                    Modifier.drawBehind {
                        val strokePx = 1.dp.toPx()
                        val half = strokePx / 2f
                        val r = 8.dp.toPx()
                        val borderPath = Path().apply {
                            moveTo(half, size.height)
                            lineTo(half, r)
                            arcTo(
                                rect = Rect(half, half, r * 2f - half, r * 2f - half),
                                startAngleDegrees = 180f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false
                            )
                            lineTo(size.width - r, half)
                            arcTo(
                                rect = Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half),
                                startAngleDegrees = 270f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false
                            )
                            lineTo(size.width - half, size.height)
                        }
                        drawPath(
                            path = borderPath,
                            color = outlineColor,
                            style = Stroke(width = strokePx)
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = if (isActive) activeText else mutedColor,
                fontSize = 12.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Tutup Tab",
                    tint = if (isActive) activeIcon else mutedColor,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}
