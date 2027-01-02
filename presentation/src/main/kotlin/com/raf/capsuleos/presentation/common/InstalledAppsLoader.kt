package com.raf.capsuleos.presentation.common

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import com.raf.capsuleos.domain.model.AppShortcutCategoryConfig
import com.raf.capsuleos.domain.model.AppShortcutItem
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_APPS_PER_CATEGORY
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_CATEGORIES
import com.raf.capsuleos.domain.model.ResolvedAppShortcutCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Resolved launcher application metadata used across App Shortcuts, Notification Rules,
 * and Gesture app-picker screens.
 */
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val iconBitmap: Bitmap? = null,
    val iconBytes: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InstalledAppInfo) return false
        return packageName == other.packageName &&
            label == other.label &&
            iconBytes.contentEquals(other.iconBytes)
    }

    override fun hashCode(): Int {
        var result = packageName.hashCode()
        result = 31 * result + label.hashCode()
        result = 31 * result + (iconBytes?.contentHashCode() ?: 0)
        return result
    }
}

/** Loads all launchable installed applications on [Dispatchers.IO]. */
suspend fun loadInstalledLauncherApps(
    context: Context,
    includeIconBytes: Boolean = false,
    iconSizePx: Int = 96,
): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = pm.queryIntentActivities(launcherIntent, 0)
    resolved
        .mapNotNull { info ->
            val pkg = info.activityInfo?.packageName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val label = runCatching { info.loadLabel(pm).toString() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() } ?: pkg
            val drawable = runCatching { info.loadIcon(pm) }.getOrNull()
            val bmp = drawable?.toScaledBitmap(iconSizePx)
            val bytes = if (includeIconBytes && bmp != null) bmp.compressPngBytes() else null
            InstalledAppInfo(
                packageName = pkg,
                label = label,
                iconBitmap = bmp,
                iconBytes = bytes,
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}

/** Resolves ordered [AppShortcutItem] entries with PNG icons for [packages] on [Dispatchers.IO]. */
suspend fun resolveAppShortcuts(
    context: Context,
    packages: List<String>,
): List<AppShortcutItem> = withContext(Dispatchers.IO) {
    if (packages.isEmpty()) return@withContext emptyList()
    val pm = context.packageManager
    packages.distinct().take(10).mapNotNull { pkg ->
        val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: return@mapNotNull null
        val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() } ?: pkg
        val iconBytes = runCatching {
            pm.getApplicationIcon(appInfo).toScaledBitmap(96).compressPngBytes()
        }.getOrNull()
        AppShortcutItem(
            packageName = pkg,
            label = label,
            iconBytes = iconBytes,
        )
    }
}

/**
 * Resolves multiple ordered [AppShortcutCategoryConfig] entries on [Dispatchers.IO] using a
 * shared per-call icon cache so apps appearing in multiple categories are only decoded once.
 */
suspend fun resolveAppShortcutCategories(
    context: Context,
    categories: List<AppShortcutCategoryConfig>,
): List<ResolvedAppShortcutCategory> = withContext(Dispatchers.IO) {
    if (categories.isEmpty()) return@withContext emptyList()
    val pm = context.packageManager
    val cache = HashMap<String, AppShortcutItem?>()
    categories.take(MAX_SHORTCUT_CATEGORIES).map { category ->
        val resolvedApps = category.appPackages
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .take(MAX_SHORTCUT_APPS_PER_CATEGORY)
            .mapNotNull { pkg ->
                cache.getOrPut(pkg) {
                    val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: return@getOrPut null
                    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: pkg
                    val iconBytes = runCatching {
                        pm.getApplicationIcon(appInfo).toScaledBitmap(96).compressPngBytes()
                    }.getOrNull()
                    AppShortcutItem(
                        packageName = pkg,
                        label = label,
                        iconBytes = iconBytes,
                    )
                }
            }
        ResolvedAppShortcutCategory(
            id = category.id,
            name = category.name,
            apps = resolvedApps,
        )
    }
}

private fun Drawable.toScaledBitmap(sizePx: Int): Bitmap {
    val safeSize = sizePx.coerceIn(32, 160)
    val bitmap = createBitmap(safeSize, safeSize)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, safeSize, safeSize)
    draw(canvas)
    return bitmap
}

private fun Bitmap.compressPngBytes(): ByteArray {
    val out = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.PNG, 90, out)
    return out.toByteArray()
}
