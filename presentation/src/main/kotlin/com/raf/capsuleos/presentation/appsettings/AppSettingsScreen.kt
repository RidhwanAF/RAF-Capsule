package com.raf.capsuleos.presentation.appsettings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.setup.SetupViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Stateful Navigation 3 App Settings destination managing Theme Polarity, Dynamic Color /
 * M3 Expressive Monochrome toggle, Per-App Language synced directly with Android System Settings,
 * SAF JSON Backup/Restore, and GitHub Releases In-App Updates.
 */
@Composable
fun AppSettingsScreen(
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    var activeLocaleTag by remember { mutableStateOf(resolveCurrentLocaleTag()) }
    var canInstallPackages by remember { mutableStateOf(viewModel.canRequestPackageInstalls()) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val exportedMsg = stringResource(R.string.msg_backup_exported)
    val importedMsg = stringResource(R.string.msg_backup_imported)
    val backupFailedMsg = stringResource(R.string.msg_backup_failed)
    val installPermissionMsg = stringResource(R.string.msg_install_permission_needed)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            val json = viewModel.exportPreferencesJson()
            scope.launch {
                val ok = writeBackupToUri(context, uri, json)
                snackbarHostState.showSnackbar(if (ok) exportedMsg else backupFailedMsg)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val raw = readBackupFromUri(context, uri)
                val ok = raw != null && viewModel.importPreferencesJson(raw).isSuccess
                snackbarHostState.showSnackbar(if (ok) importedMsg else backupFailedMsg)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                activeLocaleTag = resolveCurrentLocaleTag()
                canInstallPackages = viewModel.canRequestPackageInstalls()
                viewModel.notifyAppLocaleChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AppSettingsContent(
        appThemeMode = uiState.preferences.appThemeMode,
        useDynamicColor = uiState.preferences.useDynamicColor,
        useThemedAppIcons = uiState.preferences.useThemedAppIcons,
        activeLocaleTag = activeLocaleTag,
        currentVersionName = viewModel.currentVersionName(),
        autoCheckAppUpdates = uiState.preferences.autoCheckAppUpdates,
        canInstallPackages = canInstallPackages,
        updateState = updateState,
        snackbarHostState = snackbarHostState,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        onBack = onBack,
        onSelectThemeMode = { mode ->
            viewModel.updatePreferences { it.copy(appThemeMode = mode) }
        },
        onToggleDynamicColor = { enabled ->
            viewModel.updatePreferences { it.copy(useDynamicColor = enabled) }
        },
        onToggleThemedAppIcons = { enabled ->
            viewModel.updatePreferences { it.copy(useThemedAppIcons = enabled) }
        },
        onSelectLanguageTag = { tag ->
            val localeList = if (tag.isEmpty()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(tag)
            }
            AppCompatDelegate.setApplicationLocales(localeList)
            viewModel.notifyAppLocaleChanged()
            activeLocaleTag = resolveCurrentLocaleTag()
        },
        onExportBackup = {
            exportLauncher.launch("raf-capsule-settings.json")
        },
        onImportBackup = {
            importLauncher.launch(arrayOf("application/json", "text/*"))
        },
        onToggleAutoCheckUpdates = { enabled ->
            viewModel.updatePreferences { it.copy(autoCheckAppUpdates = enabled) }
        },
        onCheckForUpdates = {
            viewModel.checkForUpdates(force = true)
        },
        onDownloadUpdate = { info ->
            viewModel.startUpdateDownload(info)
        },
        onCancelUpdateDownload = {
            viewModel.cancelUpdateDownload()
        },
        onDismissUpdate = {
            viewModel.dismissUpdatePrompt()
        },
        onInstallUpdate = { apkFilePath ->
            if (viewModel.canRequestPackageInstalls()) {
                viewModel.installUpdate(apkFilePath)
            } else {
                viewModel.openUnknownSourcesSettings()
                scope.launch {
                    snackbarHostState.showSnackbar(installPermissionMsg)
                }
            }
        },
        modifier = modifier,
    )
}

private suspend fun writeBackupToUri(
    context: Context,
    uri: Uri,
    json: String,
): Boolean = withContext(Dispatchers.IO) {
    try {
        val stream = context.contentResolver.openOutputStream(uri) ?: return@withContext false
        stream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(json)
        }
        true
    } catch (_: Exception) {
        false
    }
}

private suspend fun readBackupFromUri(
    context: Context,
    uri: Uri,
): String? = withContext(Dispatchers.IO) {
    try {
        val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null
        stream.bufferedReader(Charsets.UTF_8).use { reader ->
            reader.readText()
        }
    } catch (_: Exception) {
        null
    }
}

private fun resolveCurrentLocaleTag(): String {
    val locales = AppCompatDelegate.getApplicationLocales()
    if (locales.isEmpty) return ""
    val rawLang = locales.get(0)?.language.orEmpty().lowercase()
    return when (rawLang) {
        "ar" -> "ar"
        "de" -> "de"
        "en" -> "en"
        "es" -> "es"
        "fr" -> "fr"
        "hi" -> "hi"
        "in", "id" -> "id"
        "ja" -> "ja"
        "ko" -> "ko"
        "pt" -> "pt"
        "ru" -> "ru"
        "th" -> "th"
        "vi" -> "vi"
        "zh" -> "zh-CN"
        else -> ""
    }
}
