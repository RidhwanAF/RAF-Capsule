package com.raf.capsuleos.presentation.profeatures

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.domain.model.NotificationRuleMode
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleLoadingContent
import com.raf.capsuleos.presentation.common.CapsuleTactileIconButton
import com.raf.capsuleos.presentation.common.HelpGuideItem
import com.raf.capsuleos.presentation.common.InstalledAppInfo
import com.raf.capsuleos.presentation.common.MenuHelpActionButton
import com.raf.capsuleos.presentation.common.ScrollShadowViewport
import com.raf.capsuleos.presentation.common.loadInstalledLauncherApps
import com.raf.capsuleos.presentation.common.rememberIsScrolled
import com.raf.capsuleos.presentation.setup.SetupViewModel

private enum class RuleFilter { ALL, VIP, COMPACT, MUTED }

/**
 * Dedicated screen to configure per-app notification rules (`DEFAULT`, `VIP_AUTO_EXPAND`,
 * `COMPACT_ONLY`, `MUTED`) with loading UI, landscape 2-column split, and smooth top scroll
 * edge shadow gradients.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationRulesScreen(
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current

    val sharedContainerModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "nav_pro_notification_rules"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
            )
        }
    } else {
        Modifier
    }

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(RuleFilter.ALL) }
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        try {
            apps = loadInstalledLauncherApps(context, includeIconBytes = false, iconSizePx = 96)
        } finally {
            isLoadingApps = false
        }
    }

    val vipCount = remember(prefs.notificationAppRules) {
        prefs.notificationAppRules.values.count { it == NotificationRuleMode.VIP_AUTO_EXPAND }
    }
    val compactCount = remember(prefs.notificationAppRules) {
        prefs.notificationAppRules.values.count { it == NotificationRuleMode.COMPACT_ONLY }
    }
    val mutedCount = remember(prefs.notificationAppRules, prefs.mutedNotificationPackages) {
        (prefs.notificationAppRules.filterValues { it == NotificationRuleMode.MUTED }.keys +
            prefs.mutedNotificationPackages).size
    }

    val filtered = remember(apps, query, filter, prefs.notificationAppRules, prefs.mutedNotificationPackages) {
        val q = query.trim().lowercase()
        apps.filter { app ->
            val rule = prefs.effectiveNotificationRule(app.packageName)
            val matchesFilter = when (filter) {
                RuleFilter.ALL -> true
                RuleFilter.VIP -> rule == NotificationRuleMode.VIP_AUTO_EXPAND
                RuleFilter.COMPACT -> rule == NotificationRuleMode.COMPACT_ONLY
                RuleFilter.MUTED -> rule == NotificationRuleMode.MUTED
            }
            val matchesQuery = q.isEmpty() ||
                app.label.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesFilter && matchesQuery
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

    val filterChipsRow: @Composable (Boolean) -> Unit = { wrapInFlow ->
        val filterItems = listOf(
            RuleFilter.ALL to R.string.filter_all,
            RuleFilter.VIP to R.string.rule_vip,
            RuleFilter.COMPACT to R.string.rule_compact,
            RuleFilter.MUTED to R.string.rule_muted,
        )
        val content: @Composable () -> Unit = {
            filterItems.forEach { (item, res) ->
                FilterChip(
                    selected = filter == item,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        filter = item
                    },
                    label = { Text(stringResource(res)) },
                )
            }
        }
        if (wrapInFlow) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) { content() }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) { content() }
        }
    }

    val appRulesList: @Composable (PaddingValues) -> Unit = { listBottomPad ->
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = listBottomPad,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val currentRule = prefs.effectiveNotificationRule(app.packageName)
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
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
                                            fontWeight = FontWeight.SemiBold,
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
                                }
                                val modes = listOf(
                                    NotificationRuleMode.DEFAULT to R.string.rule_default,
                                    NotificationRuleMode.VIP_AUTO_EXPAND to R.string.rule_vip,
                                    NotificationRuleMode.COMPACT_ONLY to R.string.rule_compact,
                                    NotificationRuleMode.MUTED to R.string.rule_muted,
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    modes.forEachIndexed { idx, (mode, labelRes) ->
                                        SegmentedButton(
                                            selected = currentRule == mode,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                viewModel.updatePreferences { current ->
                                                    val nextRules = if (mode == NotificationRuleMode.DEFAULT) {
                                                        current.notificationAppRules - app.packageName
                                                    } else {
                                                        current.notificationAppRules + (app.packageName to mode)
                                                    }
                                                    val nextMuted = if (mode == NotificationRuleMode.MUTED) {
                                                        current.mutedNotificationPackages + app.packageName
                                                    } else {
                                                        current.mutedNotificationPackages - app.packageName
                                                    }
                                                    current.copy(
                                                        notificationAppRules = nextRules,
                                                        mutedNotificationPackages = nextMuted,
                                                    )
                                                }
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                                        ) {
                                            Text(
                                                text = stringResource(labelRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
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
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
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
                            text = stringResource(R.string.title_notification_rules),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.msg_notification_rules_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    MenuHelpActionButton(
                        title = stringResource(R.string.title_notification_rules),
                        summary = stringResource(R.string.help_notif_rules_summary),
                        items = listOf(
                            HelpGuideItem(
                                title = stringResource(R.string.rule_vip),
                                description = stringResource(R.string.help_notif_rules_vip_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.rule_compact),
                                description = stringResource(R.string.help_notif_rules_compact_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.rule_muted),
                                description = stringResource(R.string.help_notif_rules_muted_desc),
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
                            searchField()
                            filterChipsRow(true)
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(14.dp),
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.rule_vip)}: $vipCount",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "${stringResource(R.string.rule_compact)}: $compactCount",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = "${stringResource(R.string.rule_muted)}: $mutedCount",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.62f)
                            .fillMaxHeight(),
                    ) {
                        appRulesList(PaddingValues(bottom = bottomPad))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = startPad, end = endPad, top = topPad),
                ) {
                    searchField()
                    filterChipsRow(false)
                    appRulesList(PaddingValues(bottom = bottomPad))
                }
            }
        }
    }
}
