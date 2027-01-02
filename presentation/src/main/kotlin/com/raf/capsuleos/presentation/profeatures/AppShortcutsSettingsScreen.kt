package com.raf.capsuleos.presentation.profeatures

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.domain.model.AppShortcutCategoryConfig
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_APPS_PER_CATEGORY
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_CATEGORIES
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleLoadingContent
import com.raf.capsuleos.presentation.common.CapsuleTactileButton
import com.raf.capsuleos.presentation.common.CapsuleTactileIconButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTextButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTonalButton
import com.raf.capsuleos.presentation.common.HelpGuideItem
import com.raf.capsuleos.presentation.common.InstalledAppInfo
import com.raf.capsuleos.presentation.common.MenuHelpActionButton
import com.raf.capsuleos.presentation.common.ScrollShadowViewport
import com.raf.capsuleos.presentation.common.loadInstalledLauncherApps
import com.raf.capsuleos.presentation.common.rememberIsScrolled
import com.raf.capsuleos.presentation.setup.SetupViewModel
import kotlinx.coroutines.launch

private const val GRID_COLUMNS = 5
private const val MAX_CATEGORY_NAME_LENGTH = 24

/**
 * Dedicated multi-category App Shortcuts customization screen supporting up to
 * [MAX_SHORTCUT_CATEGORIES] editable categories, up to [MAX_SHORTCUT_APPS_PER_CATEGORY] apps per
 * category, long-press drag-and-drop reordering in the 2x5 preview grid, landscape 2-column layout,
 * loading indicator, and smooth top scroll-edge shadow gradients.
 */
@Composable
fun AppShortcutsSettingsScreen(
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val defaultFirstCategoryName = stringResource(R.string.label_shortcut_category_default, 1)
    val persistedCategories = uiState.preferences.effectiveShortcutCategories(defaultFirstCategoryName)
    var localCategories by remember { mutableStateOf<List<AppShortcutCategoryConfig>?>(null) }
    val categories = localCategories ?: persistedCategories
    LaunchedEffect(persistedCategories) {
        if (localCategories == persistedCategories) {
            localCategories = null
        }
    }
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val maxAppsMessage = stringResource(R.string.msg_shortcuts_max_limit, MAX_SHORTCUT_APPS_PER_CATEGORY)
    val maxCatsMessage = stringResource(R.string.msg_shortcuts_max_categories, MAX_SHORTCUT_CATEGORIES)

    val sharedContainerModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "nav_pro_app_shortcuts"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
            )
        }
    } else {
        Modifier
    }

    var activeCategoryId by rememberSaveable { mutableStateOf(categories.first().id) }
    LaunchedEffect(categories, localCategories) {
        if (localCategories == null && categories.none { it.id == activeCategoryId }) {
            activeCategoryId = categories.first().id
        }
    }
    val activeCategory = categories.firstOrNull { it.id == activeCategoryId } ?: categories.first()
    val selected = activeCategory.appPackages

    var query by rememberSaveable { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var pendingDeleteCategory by remember { mutableStateOf<AppShortcutCategoryConfig?>(null) }

    LaunchedEffect(Unit) {
        try {
            apps = loadInstalledLauncherApps(context, includeIconBytes = false, iconSizePx = 96)
        } finally {
            isLoadingApps = false
        }
    }

    val appMap = remember(apps) { apps.associateBy { it.packageName } }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    fun mutateCategories(transform: (List<AppShortcutCategoryConfig>) -> List<AppShortcutCategoryConfig>) {
        val optimistic = transform(categories).take(MAX_SHORTCUT_CATEGORIES)
        localCategories = optimistic
        viewModel.updatePreferences { prefs ->
            val currentCats = prefs.effectiveShortcutCategories(defaultFirstCategoryName)
            val nextCats = transform(currentCats).take(MAX_SHORTCUT_CATEGORIES)
            prefs.copy(
                shortcutCategories = nextCats,
                shortcutAppPackages = nextCats.firstOrNull()?.appPackages.orEmpty(),
            )
        }
    }

    fun updateActivePackages(newPackages: List<String>) {
        val targetId = activeCategory.id
        val normalized = newPackages.distinct().take(MAX_SHORTCUT_APPS_PER_CATEGORY)
        mutateCategories { list ->
            val resolvedId = if (list.any { it.id == targetId }) targetId else list.first().id
            list.map { cat ->
                if (cat.id == resolvedId) cat.copy(appPackages = normalized) else cat
            }
        }
    }

    fun togglePackage(pkg: String) {
        val targetId = activeCategory.id
        if (pkg in selected) {
            haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
            mutateCategories { list ->
                val resolvedId = if (list.any { it.id == targetId }) targetId else list.first().id
                list.map { cat ->
                    if (cat.id == resolvedId) cat.copy(appPackages = cat.appPackages - pkg) else cat
                }
            }
        } else if (selected.size >= MAX_SHORTCUT_APPS_PER_CATEGORY) {
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
            scope.launch { snackbarHostState.showSnackbar(maxAppsMessage) }
        } else {
            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
            mutateCategories { list ->
                val resolvedId = if (list.any { it.id == targetId }) targetId else list.first().id
                list.map { cat ->
                    if (cat.id == resolvedId) {
                        cat.copy(appPackages = (cat.appPackages + pkg).distinct().take(MAX_SHORTCUT_APPS_PER_CATEGORY))
                    } else {
                        cat
                    }
                }
            }
        }
    }

    fun addCategory() {
        if (categories.size >= MAX_SHORTCUT_CATEGORIES) {
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
            scope.launch { snackbarHostState.showSnackbar(maxCatsMessage) }
            return
        }
        val usedIndices = categories.mapNotNull { cat ->
            Regex("""(\d+)$""").find(cat.name.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.toSet()
        var nextNum = 1
        while (nextNum in usedIndices) nextNum++
        val newName = resources.getString(R.string.label_shortcut_category_default, nextNum)
        val newId = "cat_${System.currentTimeMillis()}_$nextNum"
        val newCat = AppShortcutCategoryConfig(id = newId, name = newName, appPackages = emptyList())
        mutateCategories { list ->
            if (list.size >= MAX_SHORTCUT_CATEGORIES) list else list + newCat
        }
        activeCategoryId = newId
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    fun deleteCategory(target: AppShortcutCategoryConfig) {
        if (categories.size <= 1) return
        val remaining = categories.filterNot { it.id == target.id }
        mutateCategories { list ->
            if (list.size <= 1) list else list.filterNot { it.id == target.id }.ifEmpty { list }
        }
        if (activeCategoryId == target.id && remaining.isNotEmpty()) {
            activeCategoryId = remaining.first().id
        }
        pendingDeleteCategory = null
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(stringResource(R.string.title_shortcut_rename_category)) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(MAX_CATEGORY_NAME_LENGTH) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.label_shortcut_category_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                CapsuleTactileButton(
                    enabled = renameDraft.trim().isNotEmpty(),
                    onClick = {
                        val trimmed = renameDraft.trim().take(MAX_CATEGORY_NAME_LENGTH)
                        if (trimmed.isNotEmpty()) {
                            val targetId = activeCategory.id
                            mutateCategories { list ->
                                val resolvedId = if (list.any { it.id == targetId }) targetId else list.first().id
                                list.map { cat ->
                                    if (cat.id == resolvedId) cat.copy(name = trimmed) else cat
                                }
                            }
                        }
                        showRenameDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                CapsuleTactileTextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    pendingDeleteCategory?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCategory = null },
            title = { Text(stringResource(R.string.title_shortcut_delete_category)) },
            text = { Text(stringResource(R.string.msg_shortcut_delete_category_confirm, target.name)) },
            confirmButton = {
                CapsuleTactileButton(onClick = { deleteCategory(target) }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                CapsuleTactileTextButton(onClick = { pendingDeleteCategory = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    val categoryAndGridContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                categories.forEach { cat ->
                    val isSelected = cat.id == activeCategory.id
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (!isSelected) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                activeCategoryId = cat.id
                            }
                        },
                        label = {
                            Text(
                                text = "${cat.name} · ${cat.appPackages.size}/$MAX_SHORTCUT_APPS_PER_CATEGORY",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
                if (categories.size < MAX_SHORTCUT_CATEGORIES) {
                    CapsuleTactileTonalButton(
                        onClick = ::addCategory,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_shortcut_add_category),
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = activeCategory.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                CapsuleTactileTonalButton(
                    onClick = {
                        renameDraft = activeCategory.name
                        showRenameDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_rename),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (categories.size > 1) {
                    CapsuleTactileIconButton(
                        onClick = { pendingDeleteCategory = activeCategory },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            ReorderableShortcutsPreviewCard(
                categoryId = activeCategory.id,
                selectedPackages = selected,
                appMap = appMap,
                onReorder = ::updateActivePackages,
                onRemovePackage = { pkg ->
                    haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
                    updateActivePackages(selected - pkg)
                },
            )
        }
    }

    val searchField: @Composable () -> Unit = {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text(stringResource(R.string.hint_search_apps)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    CapsuleTactileIconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.desc_clear_search))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    val appListArea: @Composable (PaddingValues) -> Unit = { listBottomPad ->
        if (isLoadingApps) {
            CapsuleLoadingContent(
                message = stringResource(R.string.msg_loading_apps),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val listState = rememberLazyListState()
            ScrollShadowViewport(
                isScrolled = rememberIsScrolled(listState),
                clipShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = listBottomPad,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val isSelected = app.packageName in selected
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { togglePackage(app.packageName) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                ) {
                                    val bmp = app.iconBitmap
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = app.label,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Apps, contentDescription = null)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = if (isSelected) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    CapsuleTactileIconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.desc_navigate_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.title_app_shortcuts_settings),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                R.string.label_shortcuts_categories_count,
                                categories.size,
                                selected.size,
                                MAX_SHORTCUT_APPS_PER_CATEGORY,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    MenuHelpActionButton(
                        title = stringResource(R.string.title_app_shortcuts_settings),
                        summary = stringResource(R.string.help_shortcuts_summary),
                        items = listOf(
                            HelpGuideItem(
                                title = stringResource(R.string.help_shortcuts_item_access_title),
                                description = stringResource(R.string.help_shortcuts_item_access_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_shortcuts_item_layout_title),
                                description = stringResource(R.string.help_shortcuts_item_layout_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_shortcuts_item_categories_title),
                                description = stringResource(R.string.help_shortcuts_item_categories_desc),
                            ),
                        ),
                    )
                },
            )
        },
        modifier = modifier
            .fillMaxSize()
            .then(sharedContainerModifier),
    ) { innerPadding ->
        val startPad = innerPadding.calculateStartPadding(layoutDirection) + 16.dp
        val endPad = innerPadding.calculateEndPadding(layoutDirection) + 16.dp
        val topPad = innerPadding.calculateTopPadding() + 8.dp
        val bottomPad = innerPadding.calculateBottomPadding() + 20.dp

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscapeSplit = maxWidth >= 640.dp
            if (isLandscapeSplit) {
                val leftScroll = rememberScrollState()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = startPad, end = endPad, top = topPad),
                ) {
                    ScrollShadowViewport(
                        isScrolled = rememberIsScrolled(leftScroll),
                        clipShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(leftScroll)
                                .padding(top = 8.dp, bottom = bottomPad),
                        ) {
                            categoryAndGridContent()
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(),
                    ) {
                        searchField()
                        appListArea(PaddingValues(bottom = bottomPad))
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = startPad, end = endPad, top = topPad),
                ) {
                    categoryAndGridContent()
                    searchField()
                    appListArea(PaddingValues(bottom = bottomPad))
                }
            }
        }
    }
}

@Composable
private fun ReorderableShortcutsPreviewCard(
    modifier: Modifier = Modifier,
    categoryId: String,
    selectedPackages: List<String>,
    appMap: Map<String, InstalledAppInfo>,
    onReorder: (List<String>) -> Unit,
    onRemovePackage: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val latestPackages by rememberUpdatedState(selectedPackages)
    val latestOnReorder by rememberUpdatedState(onReorder)
    val dragCardShape = remember { RoundedCornerShape(12.dp) }

    var gridSize by remember { mutableStateOf(IntSize.Zero) }
    var dragWorkingOrder by remember(categoryId) { mutableStateOf<List<String>?>(null) }
    var draggingIndex by remember(categoryId) { mutableStateOf<Int?>(null) }
    var dragOffset by remember(categoryId) { mutableStateOf(Offset.Zero) }
    val displayedPackages = dragWorkingOrder ?: selectedPackages

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.msg_shortcuts_grid_preview),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (displayedPackages.size > 1) {
                    Text(
                        text = stringResource(R.string.msg_shortcuts_drag_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (displayedPackages.isEmpty()) {
                Text(
                    text = stringResource(R.string.msg_shortcuts_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val rows = displayedPackages.take(MAX_SHORTCUT_APPS_PER_CATEGORY).chunked(GRID_COLUMNS)
                val rowCount = rows.size.coerceAtLeast(1)
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { gridSize = it }
                        .pointerInput(categoryId) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    val list = latestPackages
                                    if (list.isEmpty() || gridSize.width <= 0 || gridSize.height <= 0) return@detectDragGesturesAfterLongPress
                                    val totalRows = ((list.size - 1) / GRID_COLUMNS) + 1
                                    val cellW = gridSize.width / GRID_COLUMNS.toFloat()
                                    val cellH = gridSize.height / totalRows.toFloat()
                                    val col = (startOffset.x / cellW).toInt().coerceIn(0, GRID_COLUMNS - 1)
                                    val row = (startOffset.y / cellH).toInt().coerceIn(0, totalRows - 1)
                                    val idx = row * GRID_COLUMNS + col
                                    if (idx in list.indices) {
                                        dragWorkingOrder = list
                                        draggingIndex = idx
                                        dragOffset = Offset.Zero
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    val currentIdx = draggingIndex ?: return@detectDragGesturesAfterLongPress
                                    val list = dragWorkingOrder ?: latestPackages
                                    if (list.isEmpty() || gridSize.width <= 0 || gridSize.height <= 0) return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    val nextOffset = dragOffset + dragAmount
                                    val totalRows = ((list.size - 1) / GRID_COLUMNS) + 1
                                    val cellW = gridSize.width / GRID_COLUMNS.toFloat()
                                    val cellH = gridSize.height / totalRows.toFloat()
                                    val oldRow = currentIdx / GRID_COLUMNS
                                    val oldCol = currentIdx % GRID_COLUMNS
                                    val centerX = (oldCol + 0.5f) * cellW + nextOffset.x
                                    val centerY = (oldRow + 0.5f) * cellH + nextOffset.y
                                    val targetCol = (centerX / cellW).toInt().coerceIn(0, GRID_COLUMNS - 1)
                                    val targetRow = (centerY / cellH).toInt().coerceIn(0, totalRows - 1)
                                    val targetIdx = (targetRow * GRID_COLUMNS + targetCol).coerceIn(0, list.lastIndex)

                                    if (targetIdx != currentIdx) {
                                        val mutable = list.toMutableList()
                                        val moved = mutable.removeAt(currentIdx)
                                        mutable.add(targetIdx, moved)
                                        val newRow = targetIdx / GRID_COLUMNS
                                        val newCol = targetIdx % GRID_COLUMNS
                                        dragOffset = Offset(
                                            x = nextOffset.x + (oldCol - newCol) * cellW,
                                            y = nextOffset.y + (oldRow - newRow) * cellH,
                                        )
                                        draggingIndex = targetIdx
                                        dragWorkingOrder = mutable
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    } else {
                                        dragOffset = nextOffset
                                    }
                                },
                                onDragEnd = {
                                    val finalOrder = dragWorkingOrder
                                    if (draggingIndex != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                    }
                                    if (finalOrder != null && finalOrder != latestPackages) {
                                        latestOnReorder(finalOrder)
                                    }
                                    dragWorkingOrder = null
                                    draggingIndex = null
                                    dragOffset = Offset.Zero
                                },
                                onDragCancel = {
                                    dragWorkingOrder = null
                                    draggingIndex = null
                                    dragOffset = Offset.Zero
                                },
                            )
                        },
                ) {
                    rows.forEachIndexed { rowIndex, rowPkgs ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            rowPkgs.forEachIndexed { colIndex, pkg ->
                                val itemIndex = rowIndex * GRID_COLUMNS + colIndex
                                val isDragging = draggingIndex == itemIndex
                                val info = appMap[pkg]
                                Box(
                                    contentAlignment = Alignment.TopCenter,
                                    modifier = Modifier
                                        .weight(1f)
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .graphicsLayer {
                                            if (isDragging) {
                                                translationX = dragOffset.x
                                                translationY = dragOffset.y
                                                scaleX = 1.08f
                                                scaleY = 1.08f
                                                shape = dragCardShape
                                                clip = false
                                                shadowElevation = 10f
                                            }
                                        },
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(dragCardShape)
                                            .background(
                                                if (isDragging) {
                                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerLow
                                                },
                                            )
                                            .padding(vertical = 4.dp),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        ) {
                                            val bmp = info?.iconBitmap
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = info.label,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Apps,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = info?.label ?: pkg.substringAfterLast('.'),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                            .clickable { onRemovePackage(pkg) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.action_remove),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                            repeat(GRID_COLUMNS - rowPkgs.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (rowCount > 0 && draggingIndex != null) {
                    Spacer(modifier = Modifier.size(0.dp))
                }
            }
        }
    }
}
