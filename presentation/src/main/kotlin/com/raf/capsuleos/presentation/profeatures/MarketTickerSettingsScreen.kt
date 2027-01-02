package com.raf.capsuleos.presentation.profeatures

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.MarketCategory
import com.raf.capsuleos.domain.model.MarketHorizontalDisplayMode
import com.raf.capsuleos.domain.model.MarketSymbolValidationResult
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleHapticSwitch
import com.raf.capsuleos.presentation.common.CapsuleTactileIconButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTonalButton
import com.raf.capsuleos.presentation.common.HelpGuideItem
import com.raf.capsuleos.presentation.common.MenuHelpActionButton
import com.raf.capsuleos.presentation.common.ScrollShadowViewport
import com.raf.capsuleos.presentation.common.rememberIsScrolled
import com.raf.capsuleos.presentation.setup.SetupViewModel
import kotlinx.coroutines.launch
import java.util.Locale

private enum class MarketFilterTab { ALL, METALS, CRYPTO, US_STOCKS, INDICES_FX }

/**
 * Dedicated screen for configuring the Live Market Ticker across Metals (`GC=F`, `SI=F`),
 * Crypto (Binance spot WS), US Stocks, and Indices & FX (Yahoo Finance public feed), including
 * battery-saving Horizontal Expand rolling schedules (`Always`, `10s`, `15s`, `30s`, `1m`).
 * Master switch defaults to OFF and guarantees zero network traffic while disabled or idle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketTickerSettingsScreen(
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val selected = prefs.selectedMarketSymbols
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val maxReachedMessage = stringResource(R.string.msg_market_max_limit, BinancePopularSymbols.MAX_SELECTED_SYMBOLS)
    val unavailableTemplate = stringResource(R.string.msg_market_symbol_unavailable)

    val sharedContainerModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "nav_pro_market_ticker"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
            )
        }
    } else {
        Modifier
    }

    var query by rememberSaveable { mutableStateOf("") }
    var activeTab by rememberSaveable { mutableStateOf(MarketFilterTab.ALL) }
    var isValidating by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val normalizedQuery = query.trim().uppercase()
    val aliasResolved = BinancePopularSymbols.resolveAlias(normalizedQuery)
    val filteredEntries = remember(query, activeTab) {
        val q = query.trim().lowercase()
        BinancePopularSymbols.entries.filter { entry ->
            val matchesCategory = when (activeTab) {
                MarketFilterTab.ALL -> true
                MarketFilterTab.METALS -> entry.category == MarketCategory.METALS
                MarketFilterTab.CRYPTO -> entry.category == MarketCategory.CRYPTO
                MarketFilterTab.US_STOCKS -> entry.category == MarketCategory.US_STOCKS
                MarketFilterTab.INDICES_FX -> entry.category == MarketCategory.INDICES_FX
            }
            val matchesQuery = q.isEmpty() ||
                entry.symbol.lowercase().contains(q) ||
                entry.baseAsset.lowercase().contains(q) ||
                entry.shortLabel.lowercase().contains(q) ||
                entry.displayName.lowercase().contains(q)
            matchesCategory && matchesQuery
        }
    }

    val showAddCustomAction = normalizedQuery.isNotEmpty() && aliasResolved !in selected

    fun toggleSymbol(symbol: String) {
        val norm = BinancePopularSymbols.resolveAlias(symbol)
        if (norm in selected) {
            haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
            viewModel.updatePreferences { it.copy(selectedMarketSymbols = it.selectedMarketSymbols - norm) }
        } else if (selected.size >= BinancePopularSymbols.MAX_SELECTED_SYMBOLS) {
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
            scope.launch { snackbarHostState.showSnackbar(maxReachedMessage) }
        } else {
            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
            viewModel.updatePreferences {
                it.copy(
                    selectedMarketSymbols = (it.selectedMarketSymbols + norm)
                        .distinct()
                        .take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS),
                )
            }
        }
    }

    fun verifyAndAddCustomSymbol() {
        val raw = query.trim()
        if (raw.isEmpty() || isValidating) return
        if (selected.size >= BinancePopularSymbols.MAX_SELECTED_SYMBOLS) {
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
            scope.launch { snackbarHostState.showSnackbar(maxReachedMessage) }
            return
        }
        isValidating = true
        validationError = null
        scope.launch {
            val result = viewModel.validateMarketSymbol(raw)
            isValidating = false
            when (result) {
                is MarketSymbolValidationResult.Valid -> {
                    val canonical = result.entry.symbol
                    if (canonical in selected) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        query = ""
                    } else if (selected.size >= BinancePopularSymbols.MAX_SELECTED_SYMBOLS) {
                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                        snackbarHostState.showSnackbar(maxReachedMessage)
                    } else {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        viewModel.updatePreferences {
                            it.copy(
                                selectedMarketSymbols = (it.selectedMarketSymbols + canonical)
                                    .distinct()
                                    .take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS),
                            )
                        }
                        query = ""
                        validationError = null
                    }
                }
                is MarketSymbolValidationResult.Unavailable -> {
                    val message = String.format(
                        Locale.US,
                        unavailableTemplate,
                        result.rawQuery.ifBlank { raw.uppercase(Locale.US) },
                    )
                    validationError = message
                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                    snackbarHostState.showSnackbar(message)
                }
            }
        }
    }

    val enableCardContent: @Composable () -> Unit = {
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
                    imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_enable_market_ticker),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.msg_market_ws_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CapsuleHapticSwitch(
                    checked = prefs.enableLiveMarketTicker,
                    onCheckedChange = { enabled ->
                        viewModel.updatePreferences { it.copy(enableLiveMarketTicker = enabled) }
                    },
                )
            }
        }
    }

    val scheduleCardContent: @Composable () -> Unit = {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.label_market_schedule_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = stringResource(R.string.msg_market_schedule_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val modes = listOf(
                    MarketHorizontalDisplayMode.ALWAYS to R.string.label_market_schedule_always,
                    MarketHorizontalDisplayMode.EVERY_10_SECONDS to R.string.label_market_schedule_10s,
                    MarketHorizontalDisplayMode.EVERY_15_SECONDS to R.string.label_market_schedule_15s,
                    MarketHorizontalDisplayMode.EVERY_30_SECONDS to R.string.label_market_schedule_30s,
                    MarketHorizontalDisplayMode.EVERY_1_MINUTE to R.string.label_market_schedule_1m,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    modes.forEach { (mode, labelRes) ->
                        FilterChip(
                            selected = prefs.marketHorizontalDisplayMode == mode,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                viewModel.updatePreferences { it.copy(marketHorizontalDisplayMode = mode) }
                            },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
            }
        }
    }

    val searchAndFilterControls: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    validationError = null
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text(stringResource(R.string.hint_search_symbols)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        CapsuleTactileIconButton(
                            onClick = {
                                query = ""
                                validationError = null
                            },
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.desc_clear_search))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                val tabs = listOf(
                    MarketFilterTab.ALL to R.string.filter_all,
                    MarketFilterTab.METALS to R.string.market_cat_metals,
                    MarketFilterTab.CRYPTO to R.string.market_cat_crypto,
                    MarketFilterTab.US_STOCKS to R.string.market_cat_us_stocks,
                    MarketFilterTab.INDICES_FX to R.string.market_cat_indices_fx,
                )
                tabs.forEach { (tab, labelRes) ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            activeTab = tab
                        },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }

            if (showAddCustomAction) {
                CapsuleTactileTonalButton(
                    enabled = !isValidating,
                    onClick = { verifyAndAddCustomSymbol() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isValidating) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.msg_market_validating, normalizedQuery))
                    } else {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_market_add_verify, normalizedQuery),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            validationError?.let { errorText ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }

    val catalogListContent: @Composable (PaddingValues) -> Unit = { bottomPadding ->
        val listState = rememberLazyListState()
        ScrollShadowViewport(
            isScrolled = rememberIsScrolled(listState),
            clipShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = bottomPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filteredEntries, key = { it.symbol }) { entry ->
                    val isSelected = entry.symbol in selected
                    val categoryLabelRes = when (entry.category) {
                        MarketCategory.METALS -> R.string.market_cat_metals
                        MarketCategory.CRYPTO -> R.string.market_cat_crypto
                        MarketCategory.US_STOCKS -> R.string.market_cat_us_stocks
                        MarketCategory.INDICES_FX -> R.string.market_cat_indices_fx
                    }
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
                            .clickable { toggleSymbol(entry.symbol) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = entry.shortLabel,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (entry.shortLabel != entry.symbol) {
                                        Text(
                                            text = entry.symbol,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            text = stringResource(categoryLabelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = entry.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            text = stringResource(R.string.title_market_ticker),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                R.string.label_market_selected_count,
                                selected.size,
                                BinancePopularSymbols.MAX_SELECTED_SYMBOLS,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    MenuHelpActionButton(
                        title = stringResource(R.string.title_market_ticker),
                        summary = stringResource(R.string.help_market_summary),
                        items = listOf(
                            HelpGuideItem(
                                title = stringResource(R.string.help_market_item_privacy_title),
                                description = stringResource(R.string.help_market_item_privacy_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_market_item_verify_title),
                                description = stringResource(R.string.help_market_item_verify_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_market_item_chart_title),
                                description = stringResource(R.string.help_market_item_chart_desc),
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
                            .weight(0.45f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(leftScroll)
                                .padding(top = 8.dp, bottom = bottomPad),
                        ) {
                            enableCardContent()
                            scheduleCardContent()
                            if (selected.isNotEmpty()) {
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(14.dp),
                                    ) {
                                        selected.forEach { sym ->
                                            InputChip(
                                                selected = true,
                                                onClick = { toggleSymbol(sym) },
                                                label = { Text(BinancePopularSymbols.displayShortLabel(sym)) },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = stringResource(R.string.action_remove),
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                    ) {
                        searchAndFilterControls()
                        catalogListContent(PaddingValues(bottom = bottomPad))
                    }
                }
            } else {
                val portraitTopScroll = rememberScrollState()
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = startPad, end = endPad, top = topPad),
                ) {
                    ScrollShadowViewport(
                        isScrolled = rememberIsScrolled(portraitTopScroll),
                        clipShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(portraitTopScroll),
                        ) {
                            enableCardContent()
                            scheduleCardContent()
                            if (selected.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    selected.forEach { sym ->
                                        InputChip(
                                            selected = true,
                                            onClick = { toggleSymbol(sym) },
                                            label = { Text(BinancePopularSymbols.displayShortLabel(sym)) },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.action_remove),
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    searchAndFilterControls()
                    catalogListContent(PaddingValues(bottom = bottomPad))
                }
            }
        }
    }
}
