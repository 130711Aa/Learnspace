package com.lernspace.app.ui.workspace.document

import android.content.Context

@Volatile
private var cachedEditorHtmlTemplate: String? = null

private fun loadEditorHtmlTemplate(context: Context): String {
    cachedEditorHtmlTemplate?.let { return it }
    val loaded = context.assets.open("editor/document_editor.html")
        .bufferedReader(Charsets.UTF_8)
        .use { it.readText() }
    cachedEditorHtmlTemplate = loaded
    return loaded
}

// ── GENERATE CLEAN HEADERLESS GOOGLE DOCS-STYLE EDITOR HTML WITH PAGE SETUP ───
fun generateEditorHtml(
    context: Context,
    isDark: Boolean,
    bodyContent: String,
    pageSetup: DocPageSetup
): String {
    val safeContent = normalizeInitialBody(bodyContent)
    val darkClass = if (isDark) "dark" else ""
    val initialConfigJson = pageSetup.toJsConfigJson()
    return loadEditorHtmlTemplate(context)
        .replace("__DARK_CLASS__", darkClass)
        .replace("__INITIAL_CONFIG_JSON__", initialConfigJson)
        .replace("__SAFE_CONTENT__", safeContent)
}
