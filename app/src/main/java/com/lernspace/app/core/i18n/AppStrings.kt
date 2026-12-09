package com.lernspace.app.core.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.lernspace.app.data.local.AppLanguage

/**
 * Active UI language provided across the entire Compose hierarchy by LernspaceTheme.
 */
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }

/**
 * Returns the localized string matching the active AppLanguage.
 */
@Composable
fun l10n(en: String, id: String): String {
    return if (LocalAppLanguage.current == AppLanguage.INDONESIAN) id else en
}

/**
 * Non-Composable helper for utility/formatting callers.
 */
fun l10nText(language: AppLanguage, en: String, id: String): String {
    return if (language == AppLanguage.INDONESIAN) id else en
}
