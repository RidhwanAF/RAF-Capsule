package com.raf.capsuleos.presentation.common

import android.app.LocaleManager
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/**
 * Ambient override carrying the user's selected in-app [Locale] into the overlay
 * accessibility window (whose `hostContext` may still carry the system locale).
 */
val LocalCapsuleAppLocale = staticCompositionLocalOf<Locale?> { null }

/**
 * Resolves the active per-app [Locale] configured via [AppCompatDelegate.setApplicationLocales]
 * or Android 13+ [LocaleManager.getApplicationLocales], falling back cleanly to [fallback].
 */
fun resolveSelectedAppLocale(
    context: Context,
    fallback: Locale = Locale.getDefault(),
): Locale {
    val compatLocales = AppCompatDelegate.getApplicationLocales()
    if (!compatLocales.isEmpty) {
        compatLocales[0]?.let { return it }
    }
    val platformLocales = runCatching {
        context.getSystemService(LocaleManager::class.java)?.applicationLocales
    }.getOrNull()
    if (platformLocales != null && !platformLocales.isEmpty) {
        platformLocales[0]?.let { return it }
    }
    return fallback
}
