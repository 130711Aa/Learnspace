package com.lernspace.app.ui.workspace.browser

import android.net.Uri
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONTokener
import java.lang.ref.WeakReference
import java.util.UUID
import kotlin.coroutines.resume

data class StudyBrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String = "Tab Baru"
)

/**
 * Shared reactive state for Learnspace's in-app Study Browser so both
 * StudyBrowserPanel and MimoAgentTools can inspect and navigate pages seamlessly.
 */
object StudyBrowserState {
    const val HOME_URL = "file:///android_asset/browser/index.html"
    const val HOME_TITLE = "Learnspace"

    val tabs = mutableStateListOf(
        StudyBrowserTab(url = HOME_URL, title = HOME_TITLE)
    )
    var activeTabId by mutableStateOf(tabs.first().id)

    var currentUrl by mutableStateOf(HOME_URL)
    var pageTitle by mutableStateOf(HOME_TITLE)
    var extractedText by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var loadProgress by mutableIntStateOf(0)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var isDesktopMode by mutableStateOf(true)

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    fun currentUserAgent(): String = if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT

    var pendingNavigateUrl by mutableStateOf<String?>(null)
    var pendingNavigateNonce by mutableIntStateOf(0)

    internal var activeWebViewRef: WeakReference<WebView>? = null
    internal val webViewsByTabId = HashMap<String, WebView>()

    fun isHomeUrl(url: String?): Boolean =
        url?.startsWith(HOME_URL, ignoreCase = true) == true

    fun openUrl(rawUrl: String, openInNewTab: Boolean = false) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return
        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("file:///android_asset/", ignoreCase = true)
        ) {
            trimmed
        } else if (trimmed.contains('.') && !trimmed.contains(' ')) {
            "https://$trimmed"
        } else {
            "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
        val initialTitle = if (isHomeUrl(normalized)) HOME_TITLE else (Uri.parse(normalized).host ?: "Tab")
        if (openInNewTab) {
            val existing = if (isHomeUrl(normalized)) null else tabs.firstOrNull { it.url == normalized }
            if (existing != null) {
                activeTabId = existing.id
            } else {
                val newTab = StudyBrowserTab(url = normalized, title = initialTitle)
                if (tabs.size >= 6) {
                    tabs.removeAt(0)
                }
                tabs.add(newTab)
                activeTabId = newTab.id
            }
        } else {
            val idx = tabs.indexOfFirst { it.id == activeTabId }
            if (idx != -1) {
                tabs[idx] = tabs[idx].copy(url = normalized, title = initialTitle)
            } else {
                val newTab = StudyBrowserTab(url = normalized, title = initialTitle)
                tabs.add(newTab)
                activeTabId = newTab.id
            }
        }
        currentUrl = normalized
        pendingNavigateUrl = normalized
        pendingNavigateNonce++
        webViewsByTabId[activeTabId]?.let { wv ->
            if (wv.url != normalized) wv.loadUrl(normalized)
        }
    }

    fun selectTab(tabId: String) {
        val tab = tabs.firstOrNull { it.id == tabId } ?: return
        activeTabId = tab.id
        currentUrl = tab.url
        pageTitle = tab.title
        pendingNavigateUrl = tab.url
        pendingNavigateNonce++
        val wv = webViewsByTabId[tab.id]
        if (wv != null) {
            activeWebViewRef = WeakReference(wv)
            canGoBack = wv.canGoBack()
            canGoForward = wv.canGoForward()
        }
    }

    fun closeTab(tabId: String) {
        if (tabs.size <= 1) {
            openUrl(HOME_URL, openInNewTab = false)
            return
        }
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx == -1) return
        val wasActive = tabs[idx].id == activeTabId
        tabs.removeAt(idx)
        webViewsByTabId.remove(tabId)?.destroy()
        if (wasActive) {
            val next = tabs.getOrNull(idx.coerceAtMost(tabs.lastIndex)) ?: tabs.first()
            selectTab(next.id)
        }
    }

    fun updateActiveTabMeta(url: String? = null, title: String? = null) {
        val idx = tabs.indexOfFirst { it.id == activeTabId }
        if (idx == -1) return
        val cur = tabs[idx]
        tabs[idx] = cur.copy(
            url = url?.takeIf { it.isNotBlank() } ?: cur.url,
            title = title?.takeIf { it.isNotBlank() } ?: cur.title
        )
    }

    fun buildStudyUrl(
        url: String? = null,
        searchQuery: String? = null,
        source: String? = null
    ): String {
        val cleanUrl = url?.trim().orEmpty()
        if (cleanUrl.isNotBlank()) {
            return if (cleanUrl.startsWith("http://", ignoreCase = true) ||
                cleanUrl.startsWith("https://", ignoreCase = true)
            ) {
                cleanUrl
            } else {
                "https://$cleanUrl"
            }
        }
        val query = searchQuery?.trim().orEmpty()
        if (query.isBlank()) return HOME_URL
        val encoded = Uri.encode(query)
        return when (source?.trim()?.lowercase()) {
            "youtube", "yt" -> if (isDesktopMode) {
                "https://www.youtube.com/results?search_query=$encoded"
            } else {
                "https://m.youtube.com/results?search_query=$encoded"
            }
            "wikipedia", "wiki" -> "https://id.wikipedia.org/w/index.php?search=$encoded"
            "khan", "khanacademy", "khan_academy" -> "https://www.khanacademy.org/search?page_search_query=$encoded"
            "scholar", "google_scholar" -> "https://scholar.google.com/scholar?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
    }

    fun goBack() {
        val wv = activeWebViewRef?.get() ?: return
        if (wv.canGoBack()) wv.goBack()
    }

    fun goForward() {
        val wv = activeWebViewRef?.get() ?: return
        if (wv.canGoForward()) wv.goForward()
    }

    fun reload() {
        activeWebViewRef?.get()?.reload()
    }

    fun toggleDesktopMode() {
        isDesktopMode = !isDesktopMode
        val ua = currentUserAgent()
        webViewsByTabId.values.forEach { it.settings.userAgentString = ua }
        val wv = activeWebViewRef?.get() ?: return
        wv.settings.userAgentString = ua
        val cur = wv.url
        if (isDesktopMode && cur != null && cur.contains("://m.youtube.com")) {
            wv.loadUrl(cur.replace("://m.youtube.com", "://www.youtube.com"))
        } else {
            wv.reload()
        }
    }

    suspend fun extractCurrentPageText(): String {
        val wv = activeWebViewRef?.get() ?: return extractedText
        val jsResult = withTimeoutOrNull(2500L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<String?> { cont ->
                    try {
                        wv.evaluateJavascript(
                            "(function(){ try { return JSON.stringify({ url: window.location.href || '', title: document.title || '', text: (document.body && document.body.innerText) ? document.body.innerText.slice(0, 8000) : '' }); } catch(e) { return ''; } })()"
                        ) { raw ->
                            val decoded = try {
                                if (raw == null || raw == "null") ""
                                else (JSONTokener(raw).nextValue() as? String) ?: raw
                            } catch (_: Exception) {
                                raw.orEmpty()
                            }
                            if (cont.isActive) cont.resume(decoded.trim())
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }
        if (!jsResult.isNullOrBlank()) {
            try {
                val obj = org.json.JSONObject(jsResult)
                val liveUrl = obj.optString("url", "").trim()
                val liveTitle = obj.optString("title", "").trim()
                val liveText = obj.optString("text", "").trim()
                if (liveUrl.startsWith("http")) {
                    currentUrl = liveUrl
                    updateActiveTabMeta(url = liveUrl)
                }
                if (liveTitle.isNotBlank()) {
                    pageTitle = liveTitle
                    updateActiveTabMeta(title = liveTitle)
                }
                if (liveText.isNotBlank()) {
                    extractedText = liveText
                }
            } catch (_: Exception) {
                extractedText = jsResult
            }
        }
        return extractedText
    }
}
