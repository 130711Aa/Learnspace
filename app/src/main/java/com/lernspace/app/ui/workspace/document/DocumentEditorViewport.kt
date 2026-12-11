package com.lernspace.app.ui.workspace.document

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.lernspace.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream


// ── ENUMS ────────────────────────────────────────────────────────────────────
enum class DocParagraphStyle(val label: String, val htmlTag: String) {
    NORMAL("Teks Normal", "p"),
    TITLE("Judul", "h1"),
    HEADING_1("Heading 1", "h2"),
    HEADING_2("Heading 2", "h3"),
    HEADING_3("Heading 3", "h4"),
    HEADING_4("Heading 4", "h5")
}

enum class DocFontFamily(val label: String, val css: String) {
    INTER("Inter (Default)", "'Inter', 'Roboto', sans-serif"),
    POPPINS("Poppins", "'Poppins', 'sans-serif-medium', sans-serif"),
    MONTSERRAT("Montserrat", "'Montserrat', 'sans-serif-condensed', sans-serif"),
    ROBOTO_LIGHT("Roboto Light", "'sans-serif-light', sans-serif"),
    MERRIWEATHER("Merriweather", "'Merriweather', Georgia, serif"),
    LORA("Lora (Jurnal)", "'Lora', 'Times New Roman', serif"),
    PLAYFAIR("Playfair Display", "'Playfair Display', Georgia, serif"),
    ROBOTO_MONO("Roboto Mono", "'Roboto Mono', 'Courier New', monospace"),
    CASUAL("Casual", "casual, 'Comic Sans MS', sans-serif"),
    CAVEAT("Caveat (Handwriting)", "'Caveat', cursive")
}

// ── THREAD-SAFE SYNC HOLDER (NOT COMPOSE STATE — PREVENTS RECOMPOSITION LOOP) ─
private class DocumentSyncState {
    var lastEmittedPacked: String? = null
    var lastAppliedDark: Boolean? = null
    var lastAppliedReadOnly: Boolean? = null
    var isReady: Boolean = false
}

// ── JS BRIDGE (ALWAYS DISPATCHES TO MAIN LOOPER) ──────────────────────────────
class DocumentJsBridge(
    private val mainHandler: Handler,
    private val onContentChanged: (String) -> Unit,
    private val onFormatStateChanged: (
        bold: Boolean,
        italic: Boolean,
        underline: Boolean,
        strike: Boolean,
        alignIdx: Int,
        fontSizePx: Int,
        fontFamilyName: String,
        blockTag: String,
        textColorHex: String,
        lineSpacingStr: String,
        indentPx: Int,
        indentMode: String,
        spaceBeforePt: Int,
        spaceAfterPt: Int
    ) -> Unit,
    private val onRequestReplaceImage: () -> Unit,
    private val onRequestEditMath: (String) -> Unit = {}
) {
    @JavascriptInterface
    fun onContentChange(html: String) {
        mainHandler.post { onContentChanged(html) }
    }

    @JavascriptInterface
    fun onFormatState(
        bold: Boolean,
        italic: Boolean,
        underline: Boolean,
        strike: Boolean,
        alignIdx: Int,
        fontSizePx: Int,
        fontFamilyName: String,
        blockTag: String,
        textColorHex: String,
        lineSpacingStr: String,
        indentPx: Int,
        indentMode: String,
        spaceBeforePt: Int,
        spaceAfterPt: Int
    ) {
        mainHandler.post {
            onFormatStateChanged(
                bold, italic, underline, strike, alignIdx,
                fontSizePx, fontFamilyName, blockTag, textColorHex,
                lineSpacingStr, indentPx, indentMode, spaceBeforePt, spaceAfterPt
            )
        }
    }

    @JavascriptInterface
    fun requestReplaceImage() {
        mainHandler.post { onRequestReplaceImage() }
    }

    @JavascriptInterface
    fun onEditMath(latex: String) {
        mainHandler.post { onRequestEditMath(latex) }
    }
}

// ── IMAGE COMPRESSION TO BASE64 DATA URI ──────────────────────────────────────
private fun encodeUriToDataUri(context: Context, uri: Uri): String? {
    val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

    val maxDim = 1280
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

    val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
        val ratio = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height)
        val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
        val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(decoded, w, h, true).also {
            if (it !== decoded) decoded.recycle()
        }
    } else {
        decoded
    }

    val out = ByteArrayOutputStream()
    val isPng = mimeType.contains("png", ignoreCase = true) || mimeType.contains("webp", ignoreCase = true) || scaled.hasAlpha()
    if (isPng) {
        scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
    } else {
        scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
    }
    scaled.recycle()

    val outMime = if (isPng) "image/png" else "image/jpeg"
    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    return "data:$outMime;base64,$b64"
}

// ── NORMALIZE PLAIN/MARKDOWN CONTENT INTO HTML IF NEEDED ──────────────────────
internal fun normalizeInitialBody(raw: String): String {
    if (raw.isBlank()) return "<p><br></p>"
    val trimmed = raw.trim()
    val looksHtml = trimmed.contains("<p") || trimmed.contains("<div") ||
        trimmed.contains("<h1") || trimmed.contains("<h2") || trimmed.contains("<h3") ||
        trimmed.contains("<h4") || trimmed.contains("<h5") ||
        trimmed.contains("<ul") || trimmed.contains("<ol") || trimmed.contains("<table") ||
        trimmed.contains("<img") || trimmed.contains("<br")
    if (looksHtml) return raw
    val html = DocxDocumentCodec.markdownToHtml(raw)
    return if (raw.endsWith("\n") && !html.endsWith("<p><br></p>")) {
        "$html<p><br></p>"
    } else {
        html
    }
}

private fun sanitizeFileName(raw: String): String {
    val clean = raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
    return clean.ifBlank { "Dokumen_LearnSpace" }
}

// ── NATIVE WEBVIEW PRINT / EXPORT PDF (MATCHES EXACT PAPER SIZE & MARGINS) ────
private fun printWebViewDocumentToPdf(
    context: Context,
    webView: WebView?,
    title: String,
    pageSetup: DocPageSetup
) {
    if (webView == null) {
        Toast.makeText(context, "Editor belum siap untuk dicetak", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        // Hide any active overlays before printing
        webView.evaluateJavascript("prepareForPrint();", null)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "Layanan cetak tidak tersedia di perangkat ini", Toast.LENGTH_SHORT).show()
            return
        }
        val jobName = sanitizeFileName(title)
        val adapter = webView.createPrintDocumentAdapter(jobName)
        val mediaSize = pageSetup.paperSize.toPrintMediaSize(
            isLandscape = pageSetup.orientation == DocPageOrientation.LANDSCAPE
        )
        val attrs = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
        printManager.print(jobName, adapter, attrs)
    } catch (e: Exception) {
        Log.e("DocEditor", "Print PDF failed", e)
        Toast.makeText(context, "Gagal membuka cetak PDF: ${e.message}", Toast.LENGTH_LONG).show()
    }
}


// ── MAIN COMPOSABLE ───────────────────────────────────────────────────────────
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DocumentEditorViewport(
    title: String,
    onTitleChange: (String) -> Unit,
    subject: String,
    content: String,
    onContentChange: (String) -> Unit,
    isDarkTheme: Boolean = false,
    isReadOnlyMode: Boolean = false,
    isActive: Boolean = true,
    onRegisterToolbar: (((@Composable () -> Unit)?) -> Unit)? = null,
    onTriggerCheatSheet: () -> Unit = {},
    onTriggerSummary: () -> Unit = {},
    onExportPdf: () -> Unit = {},
    onOpenGraph: () -> Unit = {},
    onRegisterInsertImage: ((((Bitmap) -> Unit)?) -> Unit)? = null,
    onRegisterExportPdf: (((() -> Unit)?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val syncState = remember { DocumentSyncState() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Extract initial Page Setup + body cleanly
    val initialParsed = remember { DocPageSetup.extractFromContent(content) }
    var pageSetup by remember { mutableStateOf(initialParsed.first) }

    val latestOnContentChange by rememberUpdatedState(onContentChange)
    val latestOnTitleChange by rememberUpdatedState(onTitleChange)
    val latestContent by rememberUpdatedState(content)
    val latestTitle by rememberUpdatedState(title)
    val latestPageSetup by rememberUpdatedState(pageSetup)

    // Toolbar UI state (synced per-character from active caret / selection, Google Docs style)
    var selectedStyle by remember { mutableStateOf(DocParagraphStyle.NORMAL) }
    var selectedFont by remember { mutableStateOf<DocFontFamily?>(DocFontFamily.INTER) }
    var fontSizePx by remember { mutableIntStateOf(11) }
    var activeTextColor by remember { mutableStateOf(Color(0xFF2563EB)) }
    var alignIndex by remember { mutableIntStateOf(0) }
    var lineSpacing by remember { mutableStateOf("1.15") }
    var spaceBeforePt by remember { mutableIntStateOf(0) }
    var spaceAfterPt by remember { mutableIntStateOf(0) }
    var activeIndentPx by remember { mutableIntStateOf(0) }
    var activeIndentMode by remember { mutableStateOf("none") }
    var isBoldActive by remember { mutableStateOf(false) }
    var isItalicActive by remember { mutableStateOf(false) }
    var isUnderlineActive by remember { mutableStateOf(false) }
    var isStrikeActive by remember { mutableStateOf(false) }
    var showWordCount by remember { mutableStateOf(false) }

    var showStyleDropdown by remember { mutableStateOf(false) }
    var showFontDropdown by remember { mutableStateOf(false) }
    var showFontSizeDropdown by remember { mutableStateOf(false) }
    var showColorDropdown by remember { mutableStateOf(false) }
    var showHighlightDropdown by remember { mutableStateOf(false) }
    var showSpacingDropdown by remember { mutableStateOf(false) }
    var showParagraphSpacingDialog by remember { mutableStateOf(false) }
    var showInsertDropdown by remember { mutableStateOf(false) }
    var showToolsDropdown by remember { mutableStateOf(false) }
    var showPageSetupDialog by remember { mutableStateOf(false) }
    var showTableDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showMathDialog by remember { mutableStateOf(false) }
    var editingMathLatex by remember { mutableStateOf("") }
    var isReplacingImage by remember { mutableStateOf(false) }

    val alignModes = listOf("left", "center", "right", "justify")
    val alignIcons = listOf(
        Icons.AutoMirrored.Filled.FormatAlignLeft,
        Icons.Filled.FormatAlignCenter,
        Icons.AutoMirrored.Filled.FormatAlignRight,
        Icons.Filled.FormatAlignJustify
    )
    val alignLabels = listOf("Rata Kiri", "Rata Tengah", "Rata Kanan", "Rata Penuh")

    fun js(script: String) {
        webViewRef?.evaluateJavascript(script, null)
    }

    DisposableEffect(Unit) {
        val handler: (Bitmap) -> Unit = { bitmap ->
            scope.launch {
                val dataUri = withContext(Dispatchers.IO) {
                    val stream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    val base64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                    "data:image/png;base64,$base64"
                }
                val quoted = JSONObject.quote(dataUri)
                js("insertImage($quoted);")
                Toast.makeText(context, "Grafik kartesius disisipkan ke dokumen", Toast.LENGTH_SHORT).show()
            }
        }
        onRegisterInsertImage?.invoke(handler)
        onRegisterExportPdf?.invoke {
            printWebViewDocumentToPdf(context, webViewRef, latestTitle, latestPageSetup)
        }
        onDispose {
            onRegisterInsertImage?.invoke(null)
            onRegisterExportPdf?.invoke(null)
        }
    }

    fun applyAndPersistPageSetup(newSetup: DocPageSetup) {
        pageSetup = newSetup
        js("applyPageSetup(${newSetup.toJsConfigJson()});")
        val (_, cleanBody) = DocPageSetup.extractFromContent(latestContent)
        val packed = DocPageSetup.packWithContent(newSetup, cleanBody)
        syncState.lastEmittedPacked = packed
        latestOnContentChange(packed)
    }

    // ── IMAGE PICKER ──
    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val replaceMode = isReplacingImage
        isReplacingImage = false
        if (uri != null) {
            scope.launch {
                val dataUri = withContext(Dispatchers.IO) {
                    try { encodeUriToDataUri(context, uri) } catch (e: Exception) {
                        Log.e("DocEditor", "Image encode error", e); null
                    }
                }
                if (dataUri != null) {
                    val quoted = JSONObject.quote(dataUri)
                    if (replaceMode) {
                        js("replaceSelectedImage($quoted);")
                        Toast.makeText(context, "Gambar diganti", Toast.LENGTH_SHORT).show()
                    } else {
                        js("insertImage($quoted);")
                        Toast.makeText(context, "Gambar disisipkan — tarik sudut untuk ubah ukuran", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Gagal memuat gambar", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ── IMPORT EXTERNAL FILE (.docx / .html / .md / .txt / .rtf) ──
    val importDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    DocxDocumentCodec.importFromUri(context, uri)
                }
                result.onSuccess { imported ->
                    val (importedSetup, importedBody) = DocPageSetup.extractFromContent(imported.html)
                    pageSetup = importedSetup
                    val packed = DocPageSetup.packWithContent(importedSetup, importedBody)
                    syncState.lastEmittedPacked = packed
                    js("applyPageSetup(${importedSetup.toJsConfigJson()}); setContentExternal(${JSONObject.quote(importedBody)});")
                    latestOnContentChange(packed)
                    if (latestTitle.isBlank() || latestTitle.startsWith("Dokumen Teks Baru")) {
                        latestOnTitleChange(imported.title)
                    }
                    Toast.makeText(context, "Berhasil membuka ${imported.title} (${imported.formatLabel})", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Gagal membuka file: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ── EXPORT TO .DOCX ──
    val exportDocxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocxDocumentCodec.MIME_DOCX)
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            DocxDocumentCodec.exportToDocx(latestContent, out)
                        } ?: error("Tidak dapat menulis file")
                    }
                }
                res.onSuccess { Toast.makeText(context, "Berhasil diekspor ke .docx ✓", Toast.LENGTH_SHORT).show() }
                    .onFailure { err -> Toast.makeText(context, "Gagal ekspor .docx: ${err.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    // ── EXPORT TO .HTML ──
    val exportHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocxDocumentCodec.MIME_HTML)
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val fullHtml = DocxDocumentCodec.exportToHtmlFile(latestTitle, latestContent)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(fullHtml.toByteArray(Charsets.UTF_8))
                        } ?: error("Tidak dapat menulis file")
                    }
                }
                res.onSuccess { Toast.makeText(context, "Berhasil diekspor ke .html ✓", Toast.LENGTH_SHORT).show() }
                    .onFailure { err -> Toast.makeText(context, "Gagal ekspor .html: ${err.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    // ── EXPORT TO .TXT ──
    val exportTxtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocxDocumentCodec.MIME_TXT)
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val plain = DocxDocumentCodec.exportToPlainText(latestContent)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(plain.toByteArray(Charsets.UTF_8))
                        } ?: error("Tidak dapat menulis file")
                    }
                }
                res.onSuccess { Toast.makeText(context, "Berhasil diekspor ke .txt ✓", Toast.LENGTH_SHORT).show() }
                    .onFailure { err -> Toast.makeText(context, "Gagal ekspor .txt: ${err.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    // ── SHARE AS .DOCX ──
    fun shareAsDocx() {
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
                    val file = File(dir, "${sanitizeFileName(latestTitle)}.docx")
                    FileOutputStream(file).use { out -> DocxDocumentCodec.exportToDocx(latestContent, out) }
                    file
                }
            }
            res.onSuccess { file ->
                try {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = DocxDocumentCodec.MIME_DOCX
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, latestTitle)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Bagikan Dokumen (.docx)"))
                } catch (e: Exception) {
                    Toast.makeText(context, "Gagal membagikan file: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }.onFailure { err ->
                Toast.makeText(context, "Gagal membuat .docx: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val pageBadgeText = remember(pageSetup) {
        if (pageSetup.isPageless) "Pageless"
        else {
            val sz = pageSetup.paperSize.label.substringBefore(" /")
            if (pageSetup.orientation == DocPageOrientation.LANDSCAPE) "$sz · L" else sz
        }
    }

    val toolbarRowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
                // Undo / Redo
                DocToolbarIcon(Icons.AutoMirrored.Filled.Undo, "Undo") { js("undo();") }
                DocToolbarIcon(Icons.AutoMirrored.Filled.Redo, "Redo") { js("redo();") }
                DocToolbarDiv()

                // Paragraph Style
                Box {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .height(32.dp)
                            .clickable { showStyleDropdown = true }
                            .padding(horizontal = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(selectedStyle.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LernspaceTextPrimary)
                            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(15.dp), tint = LernspaceTextSecondary)
                        }
                    }
                    DropdownMenu(expanded = showStyleDropdown, onDismissRequest = { showStyleDropdown = false }) {
                        DocParagraphStyle.entries.forEach { style ->
                            DropdownMenuItem(
                                text = { Text(style.label, fontWeight = if (style.isBold()) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp) },
                                onClick = {
                                    selectedStyle = style
                                    showStyleDropdown = false
                                    js("formatBlock(${JSONObject.quote(style.htmlTag)});")
                                }
                            )
                        }
                    }
                }
                DocToolbarDiv()

                // Font Family (10 distinct fonts)
                Box {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .height(32.dp)
                            .clickable { showFontDropdown = true }
                            .padding(horizontal = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(selectedFont?.label?.substringBefore(" (") ?: "Campuran", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LernspaceTextPrimary)
                            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(15.dp), tint = LernspaceTextSecondary)
                        }
                    }
                    DropdownMenu(expanded = showFontDropdown, onDismissRequest = { showFontDropdown = false }) {
                        DocFontFamily.entries.forEach { font ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        font.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (font == selectedFont) FontWeight.Bold else FontWeight.Normal,
                                        color = if (font == selectedFont) AccentBlue else LernspaceTextPrimary
                                    )
                                },
                                onClick = {
                                    selectedFont = font
                                    showFontDropdown = false
                                    js("setFontFamily(${JSONObject.quote(font.css)});")
                                }
                            )
                        }
                    }
                }
                DocToolbarDiv()

                // Font Size Stepper + Quick Preset Picker (Google Docs pt scale, per-character)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    DocToolbarIcon(Icons.Filled.Remove, "Kecilkan") {
                        val nextSize = if (fontSizePx <= 0) 10 else (fontSizePx - 1).coerceAtLeast(6)
                        fontSizePx = nextSize
                        js("setFontSize($nextSize);")
                    }
                    Box {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (isDarkTheme) Color(0xFF2A2D3A) else Color.White,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier
                                .size(width = 34.dp, height = 26.dp)
                                .clickable { showFontSizeDropdown = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    if (fontSizePx > 0) "$fontSizePx" else "–",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceTextPrimary
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showFontSizeDropdown,
                            onDismissRequest = { showFontSizeDropdown = false }
                        ) {
                            listOf(8, 9, 10, 11, 12, 14, 16, 18, 20, 24, 28, 32, 36, 48, 72).forEach { sz ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "$sz",
                                            fontSize = 13.sp,
                                            fontWeight = if (sz == fontSizePx) FontWeight.Bold else FontWeight.Normal,
                                            color = if (sz == fontSizePx) AccentBlue else LernspaceTextPrimary
                                        )
                                    },
                                    onClick = {
                                        fontSizePx = sz
                                        showFontSizeDropdown = false
                                        js("setFontSize($sz);")
                                    }
                                )
                            }
                        }
                    }
                    DocToolbarIcon(Icons.Filled.Add, "Besarkan") {
                        val nextSize = if (fontSizePx <= 0) 12 else (fontSizePx + 1).coerceAtMost(72)
                        fontSizePx = nextSize
                        js("setFontSize($nextSize);")
                    }
                }
                DocToolbarDiv()

                // Inline Formatting
                DocToolbarTextBtn("B", FontWeight.Bold, isActive = isBoldActive, tooltip = "Tebal") { js("toggleBold();") }
                DocToolbarTextBtn("I", fontStyle = FontStyle.Italic, isActive = isItalicActive, tooltip = "Miring") { js("toggleItalic();") }
                DocToolbarTextBtn("U", isActive = isUnderlineActive, tooltip = "Garis Bawah") { js("toggleUnderline();") }
                DocToolbarTextBtn("S", isActive = isStrikeActive, tooltip = "Coret") { js("toggleStrikethrough();") }

                // Text Color
                Box {
                    IconButton(onClick = { showColorDropdown = true }, modifier = Modifier.size(30.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text("A", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LernspaceTextPrimary)
                            Box(Modifier.size(width = 14.dp, height = 3.dp).background(activeTextColor))
                        }
                    }
                    DropdownMenu(expanded = showColorDropdown, onDismissRequest = { showColorDropdown = false }) {
                        listOf(
                            "Hitam" to "#1E293B", "Abu-abu" to "#64748B", "Biru" to "#2563EB",
                            "Merah" to "#DC2626", "Hijau" to "#059669", "Ungu" to "#7C3AED",
                            "Oranye" to "#EA580C", "Merah Muda" to "#EC4899"
                        ).forEach { (name, hex) ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(hex))))
                                        Text(name, fontSize = 12.sp)
                                    }
                                },
                                onClick = { js("setTextColor(${JSONObject.quote(hex)});"); showColorDropdown = false }
                            )
                        }
                    }
                }

                // Highlight Color
                Box {
                    DocToolbarIcon(Icons.Filled.BorderColor, "Sorotan") { showHighlightDropdown = true }
                    DropdownMenu(expanded = showHighlightDropdown, onDismissRequest = { showHighlightDropdown = false }) {
                        listOf(
                            "Kuning" to "#FEF08A", "Hijau" to "#BBF7D0", "Biru" to "#BFDBFE",
                            "Pink" to "#FBCFE8", "Oranye" to "#FED7AA", "Hapus Sorotan" to ""
                        ).forEach { (name, hex) ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (hex.isNotEmpty()) {
                                            Box(Modifier.size(14.dp).clip(RoundedCornerShape(2.dp)).background(Color(android.graphics.Color.parseColor(hex))))
                                        }
                                        Text(name, fontSize = 12.sp)
                                    }
                                },
                                onClick = {
                                    if (hex.isNotEmpty()) js("setHighlight(${JSONObject.quote(hex)});")
                                    else js("setHighlight('');")
                                    showHighlightDropdown = false
                                }
                            )
                        }
                    }
                }
                DocToolbarIcon(Icons.Filled.FormatClear, "Hapus Format") { js("clearFormatting();") }
                DocToolbarDiv()

                // Alignment Cycling + Line Spacing + Indent
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color.Transparent,
                    modifier = Modifier.size(30.dp).clickable {
                        alignIndex = (alignIndex + 1) % 4
                        js("alignText(${JSONObject.quote(alignModes[alignIndex])});")
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(alignIcons[alignIndex], alignLabels[alignIndex], Modifier.size(17.dp), tint = LernspaceTextPrimary)
                    }
                }

                // Line Spacing & Per-Paragraph Indentation Dropdown
                Box {
                    DocToolbarIcon(Icons.Filled.FormatLineSpacing, "Spasi & Indentasi Paragraf") { showSpacingDropdown = true }
                    DropdownMenu(expanded = showSpacingDropdown, onDismissRequest = { showSpacingDropdown = false }) {
                        listOf(
                            "1.0" to "Single (1.0)",
                            "1.15" to "1.15 · Standar GDocs",
                            "1.5" to "1.5 · Makalah",
                            "2.0" to "Double (2.0 · Skripsi)"
                        ).forEach { (mult, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (lineSpacing == mult) FontWeight.Bold else FontWeight.Normal,
                                        color = if (lineSpacing == mult) AccentBlue else LernspaceTextPrimary
                                    )
                                },
                                onClick = {
                                    lineSpacing = mult
                                    js("setLineSpacing($mult);")
                                    showSpacingDropdown = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (spaceBeforePt > 0) "Hapus spasi sebelum paragraf (${spaceBeforePt}pt)"
                                    else "Tambah spasi sebelum paragraf",
                                    fontSize = 12.5.sp,
                                    fontWeight = if (spaceBeforePt > 0) FontWeight.Bold else FontWeight.Normal,
                                    color = if (spaceBeforePt > 0) AccentBlue else LernspaceTextPrimary
                                )
                            },
                            onClick = {
                                js("toggleSpaceBeforeParagraph();")
                                showSpacingDropdown = false
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (spaceAfterPt > 0) "Hapus spasi setelah paragraf (${spaceAfterPt}pt)"
                                    else "Tambah spasi setelah paragraf",
                                    fontSize = 12.5.sp,
                                    fontWeight = if (spaceAfterPt > 0) FontWeight.Bold else FontWeight.Normal,
                                    color = if (spaceAfterPt > 0) AccentBlue else LernspaceTextPrimary
                                )
                            },
                            onClick = {
                                js("toggleSpaceAfterParagraph();")
                                showSpacingDropdown = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Spasi paragraf kustom...", fontSize = 12.5.sp, color = LernspaceTextPrimary) },
                            onClick = {
                                showSpacingDropdown = false
                                showParagraphSpacingDialog = true
                            }
                        )
                        HorizontalDivider()
                        listOf(
                            "none" to "Indentasi Normal (Tanpa Khusus)",
                            "first" to "Indentasi Baris Pertama (1.27 cm)",
                            "hanging" to "Indentasi Gantung (Daftar Pustaka)"
                        ).forEach { (mode, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (activeIndentMode == mode) FontWeight.Bold else FontWeight.Normal,
                                        color = if (activeIndentMode == mode) AccentBlue else LernspaceTextPrimary
                                    )
                                },
                                onClick = {
                                    activeIndentMode = mode
                                    js("setIndentMode(${JSONObject.quote(mode)});")
                                    showSpacingDropdown = false
                                }
                            )
                        }
                        if (activeIndentPx > 0 || activeIndentMode != "none") {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Reset Indentasi Paragraf", fontSize = 12.5.sp, color = Color(0xFFDC2626)) },
                                onClick = {
                                    js("resetIndent();")
                                    showSpacingDropdown = false
                                }
                            )
                        }
                    }
                }

                DocToolbarIcon(
                    Icons.AutoMirrored.Filled.FormatIndentDecrease,
                    "Kurangi Indent",
                    enabled = activeIndentPx > 0 || activeIndentMode != "none"
                ) {
                    if (activeIndentPx <= 0 && activeIndentMode != "none") {
                        js("setIndentMode('none');")
                    } else {
                        js("adjustIndent(-36);")
                    }
                }
                DocToolbarIcon(Icons.AutoMirrored.Filled.FormatIndentIncrease, "Tambah Indent") { js("adjustIndent(36);") }
                DocToolbarDiv()

                // Lists
                DocToolbarIcon(Icons.AutoMirrored.Filled.FormatListBulleted, "Bullet List") { js("insertBulletList();") }
                DocToolbarIcon(Icons.Filled.FormatListNumbered, "Numbered List") { js("insertNumberedList();") }
                DocToolbarIcon(Icons.Filled.Checklist, "Checklist") { js("insertChecklist();") }
                DocToolbarIcon(Icons.Filled.FormatQuote, "Kutipan") { js("insertBlockquote();") }
                DocToolbarDiv()

                // Consolidated Insert Dropdown (+ Sisipkan ▾)
                Box {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (showInsertDropdown) AccentBlue.copy(alpha = 0.12f) else Color.Transparent,
                        modifier = Modifier
                            .height(30.dp)
                            .clickable { showInsertDropdown = true }
                            .padding(horizontal = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.Add, "Sisipkan", Modifier.size(16.dp), tint = if (showInsertDropdown) AccentBlue else LernspaceTextPrimary)
                            Text("Sisipkan", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (showInsertDropdown) AccentBlue else LernspaceTextPrimary)
                            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(15.dp), tint = LernspaceTextSecondary)
                        }
                    }
                    DropdownMenu(expanded = showInsertDropdown, onDismissRequest = { showInsertDropdown = false }) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.Image, null, Modifier.size(18.dp), tint = AccentBlue) },
                            text = { Text("Gambar", fontSize = 13.sp) },
                            onClick = {
                                showInsertDropdown = false
                                isReplacingImage = false
                                imagePickerLauncher.launch("image/*")
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.TableChart, null, Modifier.size(18.dp), tint = Color(0xFF059669)) },
                            text = { Text("Tabel", fontSize = 13.sp) },
                            onClick = { showInsertDropdown = false; showTableDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.Link, null, Modifier.size(18.dp), tint = Color(0xFF2563EB)) },
                            text = { Text("Tautan (Link)", fontSize = 13.sp) },
                            onClick = { showInsertDropdown = false; showLinkDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.Functions, null, Modifier.size(18.dp), tint = Color(0xFF7C3AED)) },
                            text = { Text("Rumus Matematika", fontSize = 13.sp) },
                            onClick = { showInsertDropdown = false; editingMathLatex = ""; showMathDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.ShowChart, null, Modifier.size(18.dp), tint = Color(0xFF0284C7)) },
                            text = { Text("Grafik Kartesius", fontSize = 13.sp) },
                            onClick = { showInsertDropdown = false; onOpenGraph() }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.HorizontalRule, null, Modifier.size(18.dp), tint = LernspaceTextSecondary) },
                            text = { Text("Garis Pemisah", fontSize = 13.sp) },
                            onClick = { showInsertDropdown = false; js("insertHR();") }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.InsertPageBreak, null, Modifier.size(18.dp), tint = LernspaceTextSecondary) },
                            text = { Text("Pemisah Halaman", fontSize = 13.sp) },
                            onClick = { showInsertDropdown = false; js("insertPageBreak();") }
                        )
                    }
                }
                DocToolbarDiv()

                // Quick Paper Format Chip (1-Tap Page Setup!)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) Color(0xFF2A2D3A) else Color.White,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier
                        .height(28.dp)
                        .clickable { showPageSetupDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Description, null, Modifier.size(13.dp), tint = AccentBlue)
                        Text(pageBadgeText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LernspaceTextPrimary)
                    }
                }

                // Tools & File Compatibility Menu
                Box {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (showWordCount) AccentBlue.copy(alpha = 0.10f) else Color.Transparent,
                        modifier = Modifier
                            .height(30.dp)
                            .clickable { showToolsDropdown = true }
                            .padding(horizontal = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.Tune, "Alat & File", Modifier.size(15.dp), tint = if (showWordCount) AccentBlue else LernspaceTextPrimary)
                            Text("Alat", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (showWordCount) AccentBlue else LernspaceTextPrimary)
                            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(15.dp), tint = LernspaceTextSecondary)
                        }
                    }
                    DropdownMenu(expanded = showToolsDropdown, onDismissRequest = { showToolsDropdown = false }) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.Description, null, Modifier.size(18.dp), tint = AccentBlue) },
                            text = { Text("Penyiapan Halaman (A4, F4, Margin)", fontSize = 13.sp) },
                            onClick = { showToolsDropdown = false; showPageSetupDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    if (showWordCount) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                    null,
                                    tint = if (showWordCount) AccentBlue else LernspaceTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = { Text("Tampilkan Jumlah Kata", fontSize = 13.sp) },
                            onClick = {
                                showWordCount = !showWordCount
                                js("setWordCountVisible($showWordCount);")
                                showToolsDropdown = false
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.FolderOpen, null, Modifier.size(18.dp), tint = AccentBlue) },
                            text = { Text("Buka / Impor (.docx, .md, .txt, .html)", fontSize = 13.sp) },
                            onClick = { showToolsDropdown = false; importDocLauncher.launch(DocxDocumentCodec.SUPPORTED_IMPORT_MIMES) }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.SaveAs, null, Modifier.size(18.dp), tint = Color(0xFF2563EB)) },
                            text = { Text("Simpan sebagai Word / GDocs (.docx)", fontSize = 13.sp) },
                            onClick = { showToolsDropdown = false; exportDocxLauncher.launch("${sanitizeFileName(latestTitle)}.docx") }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.Share, null, Modifier.size(18.dp), tint = Color(0xFF059669)) },
                            text = { Text("Bagikan sebagai .docx", fontSize = 13.sp) },
                            onClick = { showToolsDropdown = false; shareAsDocx() }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.Code, null, Modifier.size(18.dp), tint = LernspaceTextSecondary) },
                            text = { Text("Ekspor ke HTML (.html)", fontSize = 13.sp) },
                            onClick = { showToolsDropdown = false; exportHtmlLauncher.launch("${sanitizeFileName(latestTitle)}.html") }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, null, Modifier.size(18.dp), tint = LernspaceTextSecondary) },
                            text = { Text("Ekspor ke Teks (.txt)", fontSize = 13.sp) },
                            onClick = { showToolsDropdown = false; exportTxtLauncher.launch("${sanitizeFileName(latestTitle)}.txt") }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Filled.Print, null, Modifier.size(18.dp), tint = Color(0xFFDC2626)) },
                            text = { Text("Cetak / Simpan PDF", fontSize = 13.sp) },
                            onClick = {
                                showToolsDropdown = false
                                printWebViewDocumentToPdf(context, webViewRef, latestTitle, latestPageSetup)
                            }
                        )
                    }
                }
            }
    }

    DisposableEffect(isActive, onRegisterToolbar) {
        if (isActive && onRegisterToolbar != null) {
            onRegisterToolbar(toolbarRowContent)
        }
        onDispose {
            if (isActive && onRegisterToolbar != null) {
                onRegisterToolbar(null)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDarkTheme) Color(0xFF13141C) else Color(0xFFEEF2F6))
            .imePadding()
    ) {
        if (onRegisterToolbar == null) {
            AnimatedVisibility(
                visible = !isReadOnlyMode,
                enter = expandVertically(expandFrom = Alignment.Top, animationSpec = tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(200)) + fadeOut(tween(150))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDarkTheme) Color(0xFF1E202B) else Color.White,
                        border = BorderStroke(1.dp, LernspaceBorder.copy(alpha = 0.85f)),
                        shadowElevation = 2.dp
                    ) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(16.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                            toolbarRowContent()
                        }
                    }
                }
            }
        }

        // ── WEBVIEW EDITOR (CLEAN HEADERLESS PAPER + PAGE SETUP) ───────────
        AndroidView(
            factory = { ctx ->
                val bridge = DocumentJsBridge(
                    mainHandler = mainHandler,
                    onContentChanged = { bodyHtml ->
                        val packed = DocPageSetup.packWithContent(latestPageSetup, bodyHtml)
                        syncState.lastEmittedPacked = packed
                        latestOnContentChange(packed)
                    },
                    onFormatStateChanged = { b, i, u, s, align, fsPx, fontName, blkTag, colorHex, lsStr, indPx, indMode, beforePt, afterPt ->
                        isBoldActive = b
                        isItalicActive = i
                        isUnderlineActive = u
                        isStrikeActive = s
                        alignIndex = align.coerceIn(0, 3)
                        fontSizePx = fsPx
                        selectedFont = if (fontName.isBlank()) null else {
                            DocFontFamily.entries.firstOrNull { it.name == fontName } ?: DocFontFamily.INTER
                        }
                        selectedStyle = DocParagraphStyle.entries.firstOrNull { it.htmlTag == blkTag } ?: DocParagraphStyle.NORMAL
                        runCatching { Color(android.graphics.Color.parseColor(colorHex)) }
                            .onSuccess { activeTextColor = it }
                        lineSpacing = lsStr
                        activeIndentPx = indPx
                        activeIndentMode = indMode
                        spaceBeforePt = beforePt
                        spaceAfterPt = afterPt
                    },
                    onRequestReplaceImage = {
                        isReplacingImage = true
                        imagePickerLauncher.launch("image/*")
                    },
                    onRequestEditMath = { latex ->
                        editingMathLatex = latex
                        showMathDialog = true
                    }
                )

                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = true
                        allowContentAccess = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        textZoom = 100
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                    }
                    addJavascriptInterface(bridge, "LernspaceDoc")
                    webChromeClient = WebChromeClient()
                    setBackgroundColor(0x00000000)
                    isHorizontalScrollBarEnabled = false
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            syncState.isReady = true
                            syncState.lastAppliedReadOnly = isReadOnlyMode
                            view?.evaluateJavascript("setWordCountVisible($showWordCount); setReadOnlyMode($isReadOnlyMode);", null)
                        }
                    }

                    syncState.lastEmittedPacked = content
                    syncState.lastAppliedDark = isDarkTheme
                    syncState.lastAppliedReadOnly = isReadOnlyMode

                    val (initSetup, initBody) = DocPageSetup.extractFromContent(content)
                    val html = generateEditorHtml(ctx, isDarkTheme, initBody, initSetup)
                    loadDataWithBaseURL("https://learnspace.local/", html, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            },
            update = { wv ->
                if (!syncState.isReady) return@AndroidView

                if (content != syncState.lastEmittedPacked) {
                    syncState.lastEmittedPacked = content
                    val (extSetup, extBody) = DocPageSetup.extractFromContent(content)
                    if (extSetup != pageSetup) {
                        pageSetup = extSetup
                        wv.evaluateJavascript("applyPageSetup(${extSetup.toJsConfigJson()});", null)
                    }
                    val normalized = normalizeInitialBody(extBody)
                    wv.evaluateJavascript("setContentExternal(${JSONObject.quote(normalized)});", null)
                }

                if (isDarkTheme != syncState.lastAppliedDark) {
                    syncState.lastAppliedDark = isDarkTheme
                    wv.evaluateJavascript("applyDarkTheme($isDarkTheme);", null)
                }

                if (isReadOnlyMode != syncState.lastAppliedReadOnly) {
                    syncState.lastAppliedReadOnly = isReadOnlyMode
                    wv.evaluateJavascript("setReadOnlyMode($isReadOnlyMode);", null)
                    if (isReadOnlyMode) {
                        wv.clearFocus()
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                        imm?.hideSoftInputFromWindow(wv.windowToken, 0)
                    }
                }
            },
            onRelease = { wv ->
                wv.destroy()
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }

    // ── PAGE SETUP DIALOG ─────────────────────────────────────────────────
    if (showPageSetupDialog) {
        PageSetupDialog(
            initialSetup = pageSetup,
            onDismiss = { showPageSetupDialog = false },
            onApply = { updated ->
                applyAndPersistPageSetup(updated)
                showPageSetupDialog = false
            }
        )
    }

    // ── PARAGRAPH SPACING DIALOG ──────────────────────────────────────────
    if (showParagraphSpacingDialog) {
        ParagraphSpacingDialog(
            initialBeforePt = spaceBeforePt,
            initialAfterPt = spaceAfterPt,
            onDismiss = { showParagraphSpacingDialog = false },
            onApply = { beforePt, afterPt ->
                spaceBeforePt = beforePt
                spaceAfterPt = afterPt
                js("setParagraphSpacing($beforePt, $afterPt);")
                showParagraphSpacingDialog = false
            }
        )
    }

    // ── TABLE DIALOG ──────────────────────────────────────────────────────
    if (showTableDialog) {
        TableInsertDialog(onDismiss = { showTableDialog = false }) { rows, cols ->
            js("insertTable($rows, $cols);")
            showTableDialog = false
        }
    }

    // ── LINK DIALOG ───────────────────────────────────────────────────────
    if (showLinkDialog) {
        InsertLinkDialog(initialText = "", onDismiss = { showLinkDialog = false }) { text, url ->
            js("insertLink(${JSONObject.quote(text)}, ${JSONObject.quote(url)});")
            showLinkDialog = false
        }
    }

    // ── MATH DIALOG ───────────────────────────────────────────────────────
    if (showMathDialog) {
        VisualMathEquationDialog(
            initialEquation = editingMathLatex,
            onDismiss = {
                showMathDialog = false
                editingMathLatex = ""
            }
        ) { latex ->
            val mathMl = LatexMathCodec.toMathML(latex)
            js("insertMath(${JSONObject.quote(latex)}, ${JSONObject.quote(mathMl)});")
            showMathDialog = false
            editingMathLatex = ""
        }
    }
}

// ── TOOLBAR HELPERS ───────────────────────────────────────────────────────────
private fun DocParagraphStyle.isBold() = this == DocParagraphStyle.TITLE || this == DocParagraphStyle.HEADING_1

@Composable
private fun DocToolbarIcon(icon: ImageVector, tooltip: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(30.dp)) {
        Icon(
            icon,
            tooltip,
            Modifier.size(17.dp),
            tint = if (enabled) LernspaceTextPrimary else LernspaceTextSecondary.copy(alpha = 0.4f)
        )
    }
}

@Composable
private fun DocToolbarTextBtn(
    label: String,
    fontWeight: FontWeight = FontWeight.Normal,
    fontStyle: FontStyle = FontStyle.Normal,
    isActive: Boolean = false,
    tooltip: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = if (isActive) AccentBlue.copy(alpha = 0.14f) else Color.Transparent,
        border = if (isActive) BorderStroke(1.dp, AccentBlue.copy(alpha = 0.35f)) else null,
        modifier = Modifier.size(30.dp).clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = fontWeight,
                fontStyle = fontStyle,
                color = if (isActive) AccentBlue else LernspaceTextPrimary
            )
        }
    }
}

@Composable
private fun DocToolbarDiv() {
    Box(
        Modifier
            .padding(horizontal = 3.dp)
            .height(18.dp)
            .width(1.dp)
            .background(LernspaceBorder.copy(alpha = 0.65f))
    )
}
