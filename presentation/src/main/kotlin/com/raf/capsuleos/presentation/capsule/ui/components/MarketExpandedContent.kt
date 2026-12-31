package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.presentation.R

private val MARKET_GAIN_COLOR = Color(0xFF34D399)
private val MARKET_LOSS_COLOR = Color(0xFFFB7185)

/**
 * State 3 expanded Live Market Ticker card featuring:
 * - Edge-to-edge scrollable top symbol chip bar (up to 10 selected pairs, initialized with the rotating pill symbol).
 * - Header price readout switching dynamically between Live, 1-finger scrub, and 2-finger ruler delta.
 * - Smoothly animated [MarketInteractiveChart] with gesture protection and haptic feedback.
 */
@Composable
fun MarketExpandedContent(
    modifier: Modifier = Modifier,
    market: CapsuleContent.MarketTicker,
    onSelectSymbol: (String) -> Unit,
    onUserInteraction: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var inspection by remember(market.activeSymbol) {
        mutableStateOf<MarketChartInspection>(MarketChartInspection.None)
    }

    val displayedSymbols = remember(market.symbols) {
        market.symbols.take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS)
    }
    val chipListState = rememberLazyListState()
    LaunchedEffect(market.activeSymbol, displayedSymbols) {
        val activeIndex = displayedSymbols.indexOf(market.activeSymbol)
        if (activeIndex >= 0) {
            chipListState.animateScrollToItem(activeIndex)
        }
    }

    val activeSnapshot = market.snapshots[market.activeSymbol]
    val livePoints = remember(market.activeKlines, activeSnapshot?.lastPrice) {
        val base = market.activeKlines
        val lastPrice = activeSnapshot?.lastPrice
        if (base.isNotEmpty() && lastPrice != null && lastPrice > 0.0) {
            base.dropLast(1) + base.last().copy(close = lastPrice)
        } else {
            base
        }
    }
    val (baseAsset, quoteAsset) = BinancePopularSymbols.splitSymbol(market.activeSymbol)
    val activeShortLabel = BinancePopularSymbols.displayShortLabel(market.activeSymbol)
    val headerLabel = if (quoteAsset.isNotBlank()) "$activeShortLabel / $quoteAsset" else activeShortLabel
    val isUp = (activeSnapshot?.changePercent24h ?: 0.0) >= 0.0
    val trendColor = if (isUp) MARKET_GAIN_COLOR else MARKET_LOSS_COLOR

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 12.dp),
    ) {
        // Edge-to-edge scrollable symbol chip list (up to 10 selected symbols)
        LazyRow(
            state = chipListState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(displayedSymbols, key = { it }) { sym ->
                val snap = market.snapshots[sym]
                val chipLabel = BinancePopularSymbols.displayShortLabel(sym)
                val selected = sym == market.activeSymbol
                val chipUp = (snap?.changePercent24h ?: 0.0) >= 0.0
                val chipAccent = if (chipUp) MARKET_GAIN_COLOR else MARKET_LOSS_COLOR
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) {
                        chipAccent.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.08f)
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUserInteraction()
                            onSelectSymbol(sym)
                        },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = chipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                        if (snap != null) {
                            Text(
                                text = MarketPriceFormatter.formatCompactPrice(snap.lastPrice),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                            )
                            Text(
                                text = MarketPriceFormatter.formatPercent(snap.changePercent24h),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = chipAccent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Dynamic Header: Live / 1-Finger Scrub / 2-Finger Ruler
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (market.isStreamConnected) MARKET_GAIN_COLOR else Color(0xFFFBBF24)),
                    )
                    Text(
                        text = if (baseAsset != activeShortLabel) "$headerLabel · ${market.activeSymbol}" else headerLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                when (val current = inspection) {
                    MarketChartInspection.None -> {
                        Text(
                            text = activeSnapshot?.let {
                                MarketPriceFormatter.formatFullPrice(it.lastPrice, quoteAsset)
                            } ?: "—",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                    }
                    is MarketChartInspection.SinglePoint -> {
                        Text(
                            text = MarketPriceFormatter.formatFullPrice(current.point.close, quoteAsset),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = trendColor,
                            maxLines = 1,
                        )
                    }
                    is MarketChartInspection.RulerRange -> {
                        val delta = current.end.close - current.start.close
                        val pct = if (current.start.close > 0.0) (delta / current.start.close) * 100.0 else 0.0
                        val rColor = if (delta >= 0.0) MARKET_GAIN_COLOR else MARKET_LOSS_COLOR
                        Text(
                            text = "${MarketPriceFormatter.formatDeltaPrice(delta, quoteAsset)} (${MarketPriceFormatter.formatPercent(pct)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = rColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee(),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                when (val current = inspection) {
                    MarketChartInspection.None -> {
                        activeSnapshot?.let { snap ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = trendColor.copy(alpha = 0.20f),
                            ) {
                                Text(
                                    text = MarketPriceFormatter.formatPercent(snap.changePercent24h),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = trendColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "H ${MarketPriceFormatter.formatCompactPrice(snap.highPrice24h)} · L ${MarketPriceFormatter.formatCompactPrice(snap.lowPrice24h)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White.copy(alpha = 0.60f),
                                maxLines = 1,
                            )
                        }
                    }
                    is MarketChartInspection.SinglePoint -> {
                        Text(
                            text = MarketPriceFormatter.formatTime(current.point.openTimeMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Text(
                            text = stringResource(R.string.label_market_scrub_hint),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.55f),
                        )
                    }
                    is MarketChartInspection.RulerRange -> {
                        val spanLabel = MarketPriceFormatter.formatDurationMinutes(
                            current.end.openTimeMs - current.start.openTimeMs,
                        )
                        Text(
                            text = "Δ $spanLabel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.90f),
                        )
                        Text(
                            text = "${MarketPriceFormatter.formatTime(current.start.openTimeMs)} → ${MarketPriceFormatter.formatTime(current.end.openTimeMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.62f),
                        )
                    }
                }
            }
        }

        // Interactive Multi-Touch Chart
        MarketInteractiveChart(
            symbolKey = market.activeSymbol,
            points = livePoints,
            lineColor = trendColor,
            gainColor = MARKET_GAIN_COLOR,
            lossColor = MARKET_LOSS_COLOR,
            isLoading = market.isKlinesLoading,
            onInspectionChanged = { inspection = it },
            onUserInteraction = onUserInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
        )

        // Subtle gesture hint footer
        Text(
            text = stringResource(R.string.msg_market_ruler_hint),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Color.White.copy(alpha = 0.48f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp),
        )
    }
}
