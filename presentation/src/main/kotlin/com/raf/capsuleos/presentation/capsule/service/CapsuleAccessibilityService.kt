package com.raf.capsuleos.presentation.capsule.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.res.Configuration
import android.graphics.Rect
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Accessibility overlay host declared with `android:isAccessibilityTool="true"` so
 * `TYPE_ACCESSIBILITY_OVERLAY` renders directly over the camera cutout and status bar
 * at the very top of the screen while keeping Advanced Protection active.
 */
@AndroidEntryPoint
class CapsuleAccessibilityService : AccessibilityService() {

    @Inject lateinit var overlayController: CapsuleOverlayController
    private var lastEventShadeOpen = false
    private var hasEverObservedStatusBarWindow = false
    private var hasEverObservedNavBarWindow = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        runCatching {
            overlayController.attachAccessibilityHost(
                serviceContext = this,
                onLockScreen = { performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) },
                onOpenNotificationShade = { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) },
            )
            val km = getSystemService(KeyguardManager::class.java)
            val qsOpen = detectQuickSettingsOpen(event = null)
            overlayController.setKeyguardLocked(km?.isKeyguardLocked == true)
            overlayController.setQuickSettingsOpen(qsOpen)
            overlayController.setFullscreenMode(detectImmersiveFullscreen(qsOpen))
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        runCatching {
            overlayController.onConfigurationChanged(this, newConfig)
            val qsOpen = detectQuickSettingsOpen(event = null)
            overlayController.setQuickSettingsOpen(qsOpen)
            overlayController.setFullscreenMode(detectImmersiveFullscreen(qsOpen))
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        runCatching {
            val type = event?.eventType
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                val pkg = event.packageName?.toString().orEmpty()
                val cls = event.className?.toString()?.lowercase(Locale.US).orEmpty()
                val textBlob = buildString {
                    event.text.forEach { append(it).append(' ') }
                    event.contentDescription?.let { append(it) }
                }.lowercase(Locale.US)

                if (pkg == SYSTEM_UI_PACKAGE) {
                    val isShadeEvent = textBlob.contains("notification") ||
                        textBlob.contains("quick settings") ||
                        textBlob.contains("control center") ||
                        textBlob.contains("controlcenter") ||
                        textBlob.contains("shade") ||
                        textBlob.contains("setelan cepat") ||
                        textBlob.contains("notifikasi") ||
                        textBlob.contains("クイック設定") ||
                        textBlob.contains("通知") ||
                        textBlob.contains("控制中心") ||
                        textBlob.contains("通知栏") ||
                        textBlob.contains("通知中心") ||
                        textBlob.contains("快捷开关") ||
                        cls.contains("shade") ||
                        cls.contains("quicksettings") ||
                        cls.contains("qspanel") ||
                        cls.contains("controlcenter") ||
                        cls.contains("statusbarwindow")
                    if (isShadeEvent) {
                        lastEventShadeOpen = true
                    }
                } else if (pkg.isNotEmpty() && pkg != packageName) {
                    lastEventShadeOpen = false
                }
            }
            if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
                type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                event == null
            ) {
                val km = getSystemService(KeyguardManager::class.java)
                val qsOpen = detectQuickSettingsOpen(event)
                overlayController.setKeyguardLocked(km?.isKeyguardLocked == true)
                overlayController.setQuickSettingsOpen(qsOpen)
                overlayController.setFullscreenMode(detectImmersiveFullscreen(qsOpen))
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        lastEventShadeOpen = false
        hasEverObservedStatusBarWindow = false
        hasEverObservedNavBarWindow = false
        overlayController.setQuickSettingsOpen(false)
        overlayController.setFullscreenMode(false)
        overlayController.detachAccessibilityHost()
        super.onDestroy()
    }

    private fun detectQuickSettingsOpen(event: AccessibilityEvent?): Boolean {
        val km = getSystemService(KeyguardManager::class.java) ?: return false
        val dm = resources.displayMetrics
        val minWidePx = (dm.widthPixels * 0.85f).roundToInt()
        val minTallPx = (dm.heightPixels * 0.40f).roundToInt()
        val bounds = Rect()
        val winList = runCatching { windows.orEmpty() }.getOrDefault(emptyList())
        if (winList.isNotEmpty()) {
            val shadeVisibleInWindows = winList.any { win ->
                if (win.type != AccessibilityWindowInfo.TYPE_SYSTEM) return@any false
                val title = win.title?.toString()?.trim()?.lowercase(Locale.US).orEmpty()
                val excludedTitle = title == "statusbar" ||
                    title == "status bar" ||
                    title.contains("状态栏") ||
                    title.contains("导航栏") ||
                    title.contains("手势") ||
                    title.contains("gesturestub") ||
                    title.contains("miui") ||
                    title.contains("freeform") ||
                    title.contains("float") ||
                    title.contains("sidebar") ||
                    title.contains("game") ||
                    title.contains("wallpaper") ||
                    title.contains("inputmethod") ||
                    title.contains("ime") ||
                    title.contains("pip") ||
                    title.contains("assist") ||
                    title.contains("dock") ||
                    title.contains("overlay") ||
                    title.contains("navigation") ||
                    title.contains("screendecor") ||
                    title.contains("volume")
                if (excludedTitle) return@any false
                win.getBoundsInScreen(bounds)
                val isNamedShade = title.contains("notificationshade") ||
                    title.contains("notification shade") ||
                    title.contains("quick settings") ||
                    title.contains("notification panel") ||
                    title.contains("control center") ||
                    title.contains("controlcenter") ||
                    title.contains("控制中心") ||
                    title.contains("通知栏") ||
                    title.contains("通知中心") ||
                    title.contains("快捷开关") ||
                    title.contains("setelan cepat") ||
                    title.contains("クイック設定") ||
                    title.contains("通知シェード")
                val ownerPkg = runCatching { win.root?.packageName?.toString() }.getOrNull()
                val isLargeSystemShade = ownerPkg == SYSTEM_UI_PACKAGE &&
                    bounds.width() >= minWidePx &&
                    bounds.height() >= minTallPx &&
                    bounds.top <= 32
                (isNamedShade && bounds.height() >= dm.heightPixels * 0.22f) ||
                    (!km.isKeyguardLocked && isLargeSystemShade)
            }
            if (!shadeVisibleInWindows) {
                lastEventShadeOpen = false
            }
            if (!km.isKeyguardLocked) {
                return shadeVisibleInWindows || lastEventShadeOpen
            }
        }
        if (!km.isKeyguardLocked && lastEventShadeOpen) {
            return true
        }
        val cls = event?.className?.toString()?.lowercase(Locale.US).orEmpty()
        return event?.packageName == SYSTEM_UI_PACKAGE &&
            (cls.contains("quicksettings") || cls.contains("qspanel") || cls.contains("controlcenter"))
    }

    /**
     * Detects true immersive fullscreen apps across Portrait and Landscape orientations.
     *
     * Tracks whether StatusBar/NavigationBar windows have ever been exposed by the ROM so Chinese
     * skins (HyperOS, ColorOS, OriginOS, HarmonyOS) that omit system bar windows from
     * [getWindows] never permanently lock the capsule in fullscreen-hidden mode.
     */
    private fun detectImmersiveFullscreen(isQsOpen: Boolean): Boolean {
        if (isQsOpen) return false
        val km = getSystemService(KeyguardManager::class.java) ?: return false
        if (km.isKeyguardLocked) return false

        val winList = runCatching { windows.orEmpty() }.getOrDefault(emptyList())
        if (winList.isEmpty()) return false

        val metrics = getSystemService(WindowManager::class.java)?.currentWindowMetrics
        val wmBounds = metrics?.bounds
        val dm = resources.displayMetrics
        val density = dm.density.coerceAtLeast(1f)
        val screenW = wmBounds?.width()?.takeIf { it > 0 } ?: dm.widthPixels
        val screenH = wmBounds?.height()?.takeIf { it > 0 } ?: dm.heightPixels
        val insets = metrics?.windowInsets
        val statusBarInsetTop = insets
            ?.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())
            ?.top
            ?: 0
        val cutoutInsetTop = insets
            ?.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout())
            ?.top
            ?: 0
        val navBarInsets = insets?.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
        val navBarInsetThickness = maxOf(
            navBarInsets?.bottom ?: 0,
            navBarInsets?.left ?: 0,
            navBarInsets?.right ?: 0,
        )
        val maxStatusBarHeightPx = maxOf(
            statusBarInsetTop,
            cutoutInsetTop,
            (84f * density).roundToInt(),
        ) + (32f * density).roundToInt()
        val maxNavBarThicknessPx = maxOf(
            navBarInsetThickness,
            (64f * density).roundToInt(),
        ) + (24f * density).roundToInt()
        val bounds = Rect()

        var hasStatusBarWindow = false
        var hasNavBarWindow = false
        var hasFullscreenAppWindow = false

        winList.forEach { win ->
            win.getBoundsInScreen(bounds)
            when (win.type) {
                AccessibilityWindowInfo.TYPE_SYSTEM -> {
                    val title = win.title?.toString()?.trim()?.lowercase(Locale.US).orEmpty()
                    val isOverlayChrome = title.contains("volume") ||
                        title.contains("screendecor") ||
                        title.contains("shade") ||
                        title.contains("notification") ||
                        title.contains("control") ||
                        title.contains("quick") ||
                        title.contains("edge")
                    if (!isOverlayChrome) {
                        val isNamedStatusBar = title == "statusbar" ||
                            title == "status bar" ||
                            title.contains("status bar") ||
                            title.contains("status_bar") ||
                            title.contains("状态栏")
                        val isTopBarGeometry = !title.contains("navigation") &&
                            !title.contains("导航栏") &&
                            bounds.top <= 8 &&
                            bounds.height() in 1..maxStatusBarHeightPx &&
                            bounds.width() >= (screenW * 0.75f).roundToInt()
                        if (isNamedStatusBar || isTopBarGeometry) {
                            hasStatusBarWindow = true
                            hasEverObservedStatusBarWindow = true
                        }

                        val isBottomNavGeometry = bounds.bottom >= screenH - 8 &&
                            bounds.height() in 1..maxNavBarThicknessPx &&
                            bounds.width() >= (screenW * 0.5f).roundToInt()
                        val isSideNavGeometry = (bounds.left <= 8 || bounds.right >= screenW - 8) &&
                            bounds.width() in 1..maxNavBarThicknessPx &&
                            bounds.height() >= (screenH * 0.5f).roundToInt()
                        val isNamedNavBar = title == "navigation bar" ||
                            title == "navigationbar" ||
                            title == "taskbar" ||
                            title.contains("导航栏") ||
                            title.contains("手势") ||
                            title.contains("gesturestub")
                        if (isNamedNavBar || isBottomNavGeometry || isSideNavGeometry) {
                            hasNavBarWindow = true
                            hasEverObservedNavBarWindow = true
                        }
                    }
                }
                AccessibilityWindowInfo.TYPE_APPLICATION -> {
                    val coversDisplay = bounds.top <= 8 &&
                        bounds.left <= 8 &&
                        bounds.right >= screenW - 8 &&
                        bounds.bottom >= screenH - 8
                    if (coversDisplay) {
                        val pkg = runCatching { win.root?.packageName?.toString().orEmpty() }.getOrDefault("")
                        val isExcludedPkg = pkg == packageName ||
                            pkg == SYSTEM_UI_PACKAGE ||
                            pkg.contains("launcher", ignoreCase = true) ||
                            pkg in OEM_LAUNCHER_PACKAGES
                        if (!isExcludedPkg) {
                            hasFullscreenAppWindow = true
                        }
                    }
                }
            }
        }

        return hasFullscreenAppWindow &&
            hasEverObservedStatusBarWindow &&
            !hasStatusBarWindow &&
            (!hasEverObservedNavBarWindow || !hasNavBarWindow)
    }

    private companion object {
        const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        val OEM_LAUNCHER_PACKAGES = setOf(
            "com.miui.home",
            "com.mi.android.globallauncher",
            "com.oppo.launcher",
            "com.android.launcher",
            "com.oneplus.launcher",
            "com.bbk.launcher2",
            "com.vivo.launcher",
            "com.huawei.android.launcher",
            "com.hihonor.android.launcher",
            "com.meizu.flyme.launcher",
            "com.transsion.hilauncher",
            "com.sec.android.app.launcher",
        )
    }
}
