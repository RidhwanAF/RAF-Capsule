package com.raf.capsuleos.presentation.profeatures

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.domain.model.NotificationHistoryAppGroup
import com.raf.capsuleos.domain.model.NotificationHistoryEntry
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleHapticSwitch
import com.raf.capsuleos.presentation.common.CapsuleLoadingContent
import com.raf.capsuleos.presentation.common.CapsuleTactileButton
import com.raf.capsuleos.presentation.common.CapsuleTactileIconButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTextButton
import com.raf.capsuleos.presentation.common.HelpGuideItem
import com.raf.capsuleos.presentation.common.MenuHelpActionButton
import com.raf.capsuleos.presentation.common.ScrollShadowViewport
import com.raf.capsuleos.presentation.common.rememberIsScrolled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Dedicated 24-hour local Notification History screen featuring a toggle switch, searchable
 * feed, app-grouped expandable cards with timestamps, Open App / Copy / Delete actions,
 * landscape 2-column split, loading UI, and smooth top scroll-edge shadow gradients.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationHistoryScreen(
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    viewModel: NotificationHistoryViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.msg_copied_to_clipboard)
    val locale = LocalLocale.current.platformLocale
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val timeFormat = remember(locale, is24Hour) {
        SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm a", locale)
    }

    val sharedContainerModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "nav_pro_notification_history"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
            )
        }
    } else {
        Modifier
    }

    var showClearAllDialog by rememberSaveable { mutableStateOf(false) }
    var expandedPackages by rememberSaveable { mutableStateOf(listOf<String>()) }
    val iconCache = remember { mutableStateMapOf<String, ImageBitmap?>() }

    val uniquePackages = remember(uiState.appChips) { uiState.appChips.map { it.packageName } }
    LaunchedEffect(uniquePackages) {
        val missing = uniquePackages.filter { it !in iconCache }
        if (missing.isEmpty()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            missing.associateWith { pkg ->
                runCatching {
                    pm.getApplicationIcon(pkg)
                        .toBitmap(width = 72, height = 72, config = Bitmap.Config.ARGB_8888)
                        .asImageBitmap()
                }.getOrNull()
            }
        }
        iconCache.putAll(loaded)
    }

    LaunchedEffect(uiState.groupedHistory) {
        if (expandedPackages.isEmpty() && uiState.groupedHistory.isNotEmpty()) {
            expandedPackages = listOf(uiState.groupedHistory.first().packageName)
        }
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text(stringResource(R.string.title_history_clear_all)) },
            text = { Text(stringResource(R.string.msg_history_clear_all_confirm)) },
            confirmButton = {
                CapsuleTactileButton(
                    onClick = {
                        viewModel.clearAll()
                        expandedPackages = emptyList()
                        showClearAllDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_clear_all))
                }
            },
            dismissButton = {
                CapsuleTactileTextButton(onClick = { showClearAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    val toggleCard: @Composable () -> Unit = {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_history_enable),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.msg_history_privacy_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CapsuleHapticSwitch(
                    checked = uiState.isEnabled,
                    onCheckedChange = viewModel::setEnabled,
                )
            }
        }
    }

    val searchBar: @Composable () -> Unit = {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::updateSearchQuery,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text(stringResource(R.string.hint_history_search)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    CapsuleTactileIconButton(onClick = { viewModel.updateSearchQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.desc_clear_search))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    val appFilterChips: @Composable (Boolean) -> Unit = { wrapInFlow ->
        if (uiState.appChips.isNotEmpty()) {
            val chipItems: @Composable () -> Unit = {
                FilterChip(
                    selected = uiState.selectedPackage == null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        viewModel.selectPackage(null)
                    },
                    label = { Text("${stringResource(R.string.filter_all)} (${uiState.totalCount})") },
                )
                uiState.appChips.forEach { chip ->
                    val iconBmp = iconCache[chip.packageName]
                    FilterChip(
                        selected = uiState.selectedPackage == chip.packageName,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            viewModel.selectPackage(chip.packageName)
                        },
                        leadingIcon = if (iconBmp != null) {
                            {
                                Image(
                                    bitmap = iconBmp,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(5.dp)),
                                )
                            }
                        } else {
                            null
                        },
                        label = {
                            Text(
                                text = "${chip.appName} (${chip.count})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
            if (wrapInFlow) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    chipItems()
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    chipItems()
                }
            }
        }
    }

    val historyListContent: @Composable (PaddingValues) -> Unit = { listBottomPad ->
        val listState = rememberLazyListState()
        ScrollShadowViewport(
            isScrolled = rememberIsScrolled(listState),
            clipShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                uiState.isLoading -> CapsuleLoadingContent(
                    message = stringResource(R.string.msg_loading_history),
                    modifier = Modifier.fillMaxSize(),
                )
                uiState.groupedHistory.isEmpty() -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                ) {
                    Icon(
                        imageVector = if (uiState.isEnabled) Icons.Rounded.History else Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.size(12.dp))
                    Text(
                        text = stringResource(
                            when {
                                !uiState.isEnabled -> R.string.msg_history_disabled
                                uiState.searchQuery.isNotBlank() || uiState.selectedPackage != null ->
                                    R.string.msg_history_no_matches
                                else -> R.string.msg_history_empty
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                else -> {
                    val autoExpand = uiState.searchQuery.isNotBlank() || uiState.selectedPackage != null
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = listBottomPad,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(uiState.groupedHistory, key = { it.packageName }) { group ->
                            val isExpanded = autoExpand || group.packageName in expandedPackages
                            HistoryAppGroupCard(
                                group = group,
                                iconBitmap = iconCache[group.packageName],
                                isExpanded = isExpanded,
                                timeFormat = timeFormat,
                                onToggleExpand = {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    expandedPackages = if (group.packageName in expandedPackages) {
                                        expandedPackages - group.packageName
                                    } else {
                                        expandedPackages + group.packageName
                                    }
                                },
                                onClearApp = { viewModel.clearApp(group.packageName) },
                                onOpenApp = { pkg ->
                                    val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                                    if (launch != null) runCatching { context.startActivity(launch) }
                                },
                                onCopyEntry = { entry ->
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val payload = listOf(entry.title, entry.text)
                                        .filter { it.isNotBlank() }
                                        .joinToString("\n")
                                    clipboard?.setPrimaryClip(ClipData.newPlainText(entry.appName, payload))
                                    scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                                },
                                onDeleteEntry = viewModel::deleteEntry,
                            )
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
                            text = stringResource(R.string.title_notification_history),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.label_history_badge_24h, uiState.totalCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (uiState.totalCount > 0) {
                        CapsuleTactileIconButton(onClick = { showClearAllDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.action_clear_all),
                            )
                        }
                    }
                    MenuHelpActionButton(
                        title = stringResource(R.string.title_notification_history),
                        summary = stringResource(R.string.help_history_summary),
                        items = listOf(
                            HelpGuideItem(
                                title = stringResource(R.string.help_history_item_retention_title),
                                description = stringResource(R.string.help_history_item_retention_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_history_item_privacy_title),
                                description = stringResource(R.string.help_history_item_privacy_desc),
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
                            .weight(0.38f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(leftScroll)
                                .padding(top = 8.dp, bottom = bottomPad),
                        ) {
                            toggleCard()
                            searchBar()
                            appFilterChips(true)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.62f)
                            .fillMaxHeight(),
                    ) {
                        historyListContent(PaddingValues(bottom = bottomPad))
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = startPad, end = endPad, top = topPad),
                ) {
                    toggleCard()
                    searchBar()
                    appFilterChips(false)
                    historyListContent(PaddingValues(bottom = bottomPad))
                }
            }
        }
    }
}

@Composable
private fun HistoryAppGroupCard(
    modifier: Modifier = Modifier,
    group: NotificationHistoryAppGroup,
    iconBitmap: ImageBitmap?,
    isExpanded: Boolean,
    timeFormat: SimpleDateFormat,
    onToggleExpand: () -> Unit,
    onClearApp: () -> Unit,
    onOpenApp: (String) -> Unit,
    onCopyEntry: (NotificationHistoryEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "historyChevron",
    )
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = group.appName,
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.appName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = timeFormat.format(Date(group.latestTimestampMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "${group.entries.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                CapsuleTactileIconButton(onClick = onClearApp) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                ) {
                    group.entries.forEachIndexed { idx, entry ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = entry.title.ifBlank { group.appName },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = timeFormat.format(Date(entry.timestampMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (entry.text.isNotBlank()) {
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                CapsuleTactileIconButton(onClick = { onOpenApp(entry.packageName) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = stringResource(R.string.action_open),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                CapsuleTactileIconButton(onClick = { onCopyEntry(entry) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.action_copy),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                CapsuleTactileIconButton(onClick = { onDeleteEntry(entry.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_remove),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
