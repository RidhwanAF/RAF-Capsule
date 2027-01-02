package com.raf.capsuleos.presentation.common

import android.app.ActivityOptions
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.raf.capsuleos.presentation.capsule.service.CapsuleAccessibilityService

/** Major Android OEM families with distinct background-restriction or overlay behavior. */
enum class OemFamily {
    XIAOMI_HYPEROS,
    OPPO_COLOROS,
    VIVO_ORIGINOS,
    HUAWEI_HONOR,
    MEIZU_FLYME,
    OTHER_CHINESE,
    STANDARD,
}

/** Result state for OEM-specific permission checks queried via AppOps / system APIs. */
enum class OemCheckState {
    ALLOWED,
    DENIED,
    UNKNOWN,
}

/**
 * Live runtime diagnostics validating whether Android settings, binders, overlay windows,
 * and OEM background permissions are genuinely healthy on the current device.
 */
data class OemValidationReport(
    val oemFamily: OemFamily = OemFamily.STANDARD,
    val oemDisplayName: String = "Android",
    val isAccessibilityEnabledInSettings: Boolean = false,
    val isAccessibilityServiceBound: Boolean = false,
    val isOverlayWindowAttached: Boolean = false,
    val overlayHostModeLabel: String = "DETACHED",
    val overlayLastError: String? = null,
    val isNotificationListenerEnabledInSettings: Boolean = false,
    val isNotificationListenerConnected: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = true,
    val miuiBackgroundPopupState: OemCheckState = OemCheckState.UNKNOWN,
    val miuiLockScreenShowState: OemCheckState = OemCheckState.UNKNOWN,
    val miuiAutoStartState: OemCheckState = OemCheckState.UNKNOWN,
) {
    /** True when Accessibility is toggled ON in Settings yet killed/unbound by the OS. */
    val isAccessibilityZombie: Boolean
        get() = isAccessibilityEnabledInSettings && !isAccessibilityServiceBound

    /** True when Notification Listener is toggled ON in Settings yet killed/disconnected by the OS. */
    val isNotificationListenerZombie: Boolean
        get() = isNotificationListenerEnabledInSettings && !isNotificationListenerConnected
}

/**
 * OEM-specific compatibility utilities and live runtime validation strictly scoped so stock
 * Android / Pixel devices keep native behavior while Xiaomi HyperOS/MIUI, ColorOS/OnePlus/Realme,
 * OriginOS/vivo/iQOO, Huawei/Honor, and Flyme receive rock-solid overlay hosting and diagnostics.
 */
object OemCompatibilityHelper {

    private const val OP_MIUI_AUTO_START = 10008
    private const val OP_MIUI_SHOW_WHEN_LOCKED = 10020
    private const val OP_MIUI_BACKGROUND_START_ACTIVITY = 10021

    private fun readSystemProperty(key: String): String = runCatching {
        val sysProps = Class.forName("android.os.SystemProperties")
        val getter = sysProps.getMethod("get", String::class.java, String::class.java)
        getter.invoke(null, key, "") as? String
    }.getOrNull().orEmpty().trim()

    private val manufacturerLower: String by lazy { Build.MANUFACTURER.orEmpty().lowercase() }
    private val brandLower: String by lazy { Build.BRAND.orEmpty().lowercase() }
    private val hyperOsVersion: String by lazy { readSystemProperty("ro.mi.os.version.name") }
    private val miuiVersion: String by lazy { readSystemProperty("ro.miui.ui.version.name") }

    /** Detected OEM family for targeted compatibility guards and settings shortcuts. */
    val oemFamily: OemFamily by lazy {
        when {
            manufacturerLower == "xiaomi" || brandLower == "xiaomi" || brandLower == "redmi" ||
                brandLower == "poco" || hyperOsVersion.isNotEmpty() || miuiVersion.isNotEmpty() ->
                OemFamily.XIAOMI_HYPEROS
            manufacturerLower == "oppo" || manufacturerLower == "oneplus" || manufacturerLower == "realme" ||
                brandLower == "oppo" || brandLower == "oneplus" || brandLower == "realme" ->
                OemFamily.OPPO_COLOROS
            manufacturerLower == "vivo" || manufacturerLower == "iqoo" ||
                brandLower == "vivo" || brandLower == "iqoo" ->
                OemFamily.VIVO_ORIGINOS
            manufacturerLower == "huawei" || manufacturerLower == "honor" ||
                brandLower == "huawei" || brandLower == "honor" ->
                OemFamily.HUAWEI_HONOR
            manufacturerLower == "meizu" || brandLower == "meizu" ->
                OemFamily.MEIZU_FLYME
            manufacturerLower in setOf("zte", "nubia", "tecno", "infinix", "itel", "transsion", "blackshark", "rog") ||
                brandLower in setOf("zte", "nubia", "redmagic", "tecno", "infinix", "itel") ->
                OemFamily.OTHER_CHINESE
            else -> OemFamily.STANDARD
        }
    }

    /** True only on Xiaomi, Redmi, or POCO hardware running MIUI / HyperOS. */
    val isXiaomiDevice: Boolean
        get() = oemFamily == OemFamily.XIAOMI_HYPEROS

    /** True on Chinese OEM ROMs known for aggressive background kills, blur bugs, and Dialog issues. */
    val isChineseOem: Boolean
        get() = oemFamily != OemFamily.STANDARD

    /** Human-readable ROM / device family name for diagnostics UI. */
    val oemDisplayName: String by lazy {
        when (oemFamily) {
            OemFamily.XIAOMI_HYPEROS -> when {
                hyperOsVersion.isNotEmpty() -> "Xiaomi HyperOS ($hyperOsVersion)"
                miuiVersion.isNotEmpty() -> "Xiaomi MIUI ($miuiVersion)"
                else -> "Xiaomi HyperOS / MIUI"
            }
            OemFamily.OPPO_COLOROS -> "ColorOS / OxygenOS / Realme UI"
            OemFamily.VIVO_ORIGINOS -> "vivo OriginOS / FuntouchOS"
            OemFamily.HUAWEI_HONOR -> "Huawei / Honor"
            OemFamily.MEIZU_FLYME -> "Meizu Flyme"
            OemFamily.OTHER_CHINESE -> "${Build.MANUFACTURER.orEmpty()} ROM".trim()
            OemFamily.STANDARD -> "Android"
        }
    }

    /**
     * Safely resolves Material You [dynamicDarkColorScheme], falling back to [darkColorScheme]
     * if an OEM theme engine throws on dynamic resource lookup.
     */
    fun safeDynamicDarkColorScheme(context: Context): ColorScheme =
        runCatching { dynamicDarkColorScheme(context) }.getOrElse { darkColorScheme() }

    /** Builds background-activity-launch options compatible with Android 14, 15, and 16+. */
    fun buildBackgroundLaunchOptions(): Bundle {
        val options = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            options.setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS,
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            options.setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
            )
        }
        return options.toBundle()
    }

    /** Returns true when the app is exempted from Doze / OEM battery optimizations. */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return true
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
    }

    /** Checks `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` for [CapsuleAccessibilityService]. */
    fun isAccessibilityEnabledInSettings(context: Context): Boolean = runCatching {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        if (flat.isBlank()) return@runCatching false
        val expected = ComponentName(context.packageName, CapsuleAccessibilityService::class.java.name)
        val expectedFull = expected.flattenToString()
        val expectedShort = expected.flattenToShortString()
        flat.split(':').any { token ->
            val trimmed = token.trim()
            trimmed.equals(expectedFull, ignoreCase = true) ||
                trimmed.equals(expectedShort, ignoreCase = true)
        }
    }.getOrDefault(false)

    /** Checks whether Notification Listener access is enabled in Android Settings for this app. */
    fun isNotificationListenerEnabledInSettings(context: Context): Boolean = runCatching {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }.getOrDefault(false)

    /** Runs live runtime validation across Settings, live binders, overlay window, and Xiaomi AppOps. */
    fun validate(
        context: Context,
        isAccessibilityServiceBound: Boolean,
        isOverlayWindowAttached: Boolean,
        overlayHostModeLabel: String,
        overlayLastError: String?,
        isNotificationListenerConnected: Boolean,
    ): OemValidationReport = OemValidationReport(
        oemFamily = oemFamily,
        oemDisplayName = oemDisplayName,
        isAccessibilityEnabledInSettings = isAccessibilityEnabledInSettings(context),
        isAccessibilityServiceBound = isAccessibilityServiceBound,
        isOverlayWindowAttached = isOverlayWindowAttached,
        overlayHostModeLabel = overlayHostModeLabel,
        overlayLastError = overlayLastError,
        isNotificationListenerEnabledInSettings = isNotificationListenerEnabledInSettings(context),
        isNotificationListenerConnected = isNotificationListenerConnected,
        isBatteryOptimizationIgnored = isIgnoringBatteryOptimizations(context),
        miuiBackgroundPopupState = if (isXiaomiDevice) {
            checkMiuiAppOp(context, OP_MIUI_BACKGROUND_START_ACTIVITY)
        } else {
            OemCheckState.UNKNOWN
        },
        miuiLockScreenShowState = if (isXiaomiDevice) {
            checkMiuiAppOp(context, OP_MIUI_SHOW_WHEN_LOCKED)
        } else {
            OemCheckState.UNKNOWN
        },
        miuiAutoStartState = if (isXiaomiDevice) {
            checkMiuiAppOp(context, OP_MIUI_AUTO_START)
        } else {
            OemCheckState.UNKNOWN
        },
    )

    private fun checkMiuiAppOp(context: Context, opCode: Int): OemCheckState = runCatching {
        val manager = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return@runCatching OemCheckState.UNKNOWN
        val method = AppOpsManager::class.java.getMethod(
            "checkOpNoThrow",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            String::class.java,
        )
        val result = method.invoke(manager, opCode, Process.myUid(), context.packageName) as? Int
        when (result) {
            AppOpsManager.MODE_ALLOWED -> OemCheckState.ALLOWED
            AppOpsManager.MODE_IGNORED, AppOpsManager.MODE_ERRORED -> OemCheckState.DENIED
            else -> OemCheckState.UNKNOWN
        }
    }.getOrDefault(OemCheckState.UNKNOWN)

    /** Opens OEM-specific AutoStart / App Launch settings, falling back to App Info. */
    fun openOemAutoStart(context: Context) {
        val candidates = when (oemFamily) {
            OemFamily.XIAOMI_HYPEROS -> listOf(
                Intent().setComponent(
                    ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity",
                    ),
                ),
                Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
            )
            OemFamily.OPPO_COLOROS -> listOf(
                Intent().setComponent(
                    ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                    ),
                ),
                Intent().setComponent(
                    ComponentName(
                        "com.oplus.safecenter",
                        "com.oplus.safecenter.permission.startup.StartupAppListActivity",
                    ),
                ),
                Intent().setComponent(
                    ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.startupapp.StartupAppListActivity",
                    ),
                ),
            )
            OemFamily.VIVO_ORIGINOS -> listOf(
                Intent().setComponent(
                    ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                    ),
                ),
                Intent().setComponent(
                    ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                    ),
                ),
                Intent().setComponent(
                    ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
                    ),
                ),
            )
            OemFamily.HUAWEI_HONOR -> listOf(
                Intent().setComponent(
                    ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                    ),
                ),
                Intent().setComponent(
                    ComponentName(
                        "com.hihonor.systemmanager",
                        "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                    ),
                ),
                Intent().setComponent(
                    ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.optimize.process.ProtectActivity",
                    ),
                ),
            )
            OemFamily.MEIZU_FLYME -> listOf(
                Intent("com.meizu.safe.security.SHOW_APPSEC").apply {
                    putExtra("packageName", context.packageName)
                },
            )
            else -> emptyList()
        }
        launchFirstResolvableOrAppDetails(context, candidates)
    }

    /** Opens OEM-specific Background Pop-up / Other Permissions editor, falling back to App Info. */
    fun openOemBackgroundPermissions(context: Context) {
        val candidates = when (oemFamily) {
            OemFamily.XIAOMI_HYPEROS -> listOf(
                Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    setClassName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.permissions.PermissionsEditorActivity",
                    )
                    putExtra("extra_pkgname", context.packageName)
                },
                Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    putExtra("extra_pkgname", context.packageName)
                },
            )
            OemFamily.VIVO_ORIGINOS -> listOf(
                Intent().setComponent(
                    ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity",
                    ),
                ).putExtra("packagename", context.packageName),
            )
            OemFamily.OPPO_COLOROS -> listOf(
                Intent().setComponent(
                    ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.floatwindow.FloatWindowListActivity",
                    ),
                ),
                Intent().setComponent(
                    ComponentName(
                        "com.oplus.safecenter",
                        "com.oplus.safecenter.permission.floatwindow.FloatWindowListActivity",
                    ),
                ),
            )
            else -> emptyList()
        }
        launchFirstResolvableOrAppDetails(context, candidates)
    }

    /** Kept as convenient alias for Xiaomi HyperOS AutoStart shortcut. */
    fun openXiaomiAutoStart(context: Context) = openOemAutoStart(context)

    /** Kept as convenient alias for Xiaomi HyperOS Other Permissions shortcut. */
    fun openXiaomiOtherPermissions(context: Context) = openOemBackgroundPermissions(context)

    /** Opens battery optimization settings (OEM per-app page or standard Android list). */
    fun openBatteryOptimizationSettings(context: Context) {
        val candidates = buildList {
            if (isXiaomiDevice) {
                add(
                    Intent().apply {
                        setClassName(
                            "com.miui.powerkeeper",
                            "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
                        )
                        putExtra("package_name", context.packageName)
                        putExtra(
                            "package_label",
                            context.applicationInfo.loadLabel(context.packageManager).toString(),
                        )
                    },
                )
            }
            add(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = "package:${context.packageName}".toUri()
                },
            )
            add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        launchFirstResolvableOrAppDetails(context, candidates)
    }

    /** Opens standard Android App Details settings page for this package (and Android 13+ Restricted Settings). */
    fun openAppDetails(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun launchFirstResolvableOrAppDetails(context: Context, candidates: List<Intent>) {
        candidates.forEach { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }
        openAppDetails(context)
    }
}
