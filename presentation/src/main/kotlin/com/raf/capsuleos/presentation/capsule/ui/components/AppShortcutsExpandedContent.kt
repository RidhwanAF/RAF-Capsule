package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.spring
import com.raf.capsuleos.domain.model.AppShortcutItem
import com.raf.capsuleos.domain.model.ResolvedAppShortcutCategory
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleTactileTonalButton
import com.raf.capsuleos.presentation.common.rememberCachedImageBitmap
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

private const val MAX_SHORTCUTS_PER_ROW = 5
private const val MAX_SHORTCUT_ROWS = 2

/**
 * State 3 expanded App Shortcuts card rendering user-selected apps in at most 2 rows × 5 columns.
 * When more than 1 category exists, displays a YouTube-style transparent tab strip above a
 * [HorizontalPager] with a single frosted liquid-glass pill that wraps text width and tracks
 * the user's finger 1:1 during pager drags.
 */
@Composable
fun AppShortcutsExpandedContent(
    modifier: Modifier = Modifier,
    categories: List<ResolvedAppShortcutCategory> = emptyList(),
    shortcuts: List<AppShortcutItem> = emptyList(),
    onLaunchApp: (String) -> Unit,
    onOpenAppShortcutsSettings: () -> Unit = {},
    onUserInteraction: () -> Unit = {},
) {
    val effectiveCategories = remember(categories, shortcuts) {
        categories.ifEmpty {
            listOf(ResolvedAppShortcutCategory(id = "cat_1", name = "Apps", apps = shortcuts))
        }
    }
    val hasAnyApp = effectiveCategories.any { it.apps.isNotEmpty() }

    if (!hasAnyApp) {
        EmptyAppShortcutsState(
            onOpenAppShortcutsSettings = onOpenAppShortcutsSettings,
            modifier = modifier,
        )
        return
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { effectiveCategories.size },
    )
    LaunchedEffect(pagerState.settledPage) {
        onUserInteraction()
    }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        if (effectiveCategories.size > 1) {
            YouTubeLiquidCategoryTabStrip(
                categories = effectiveCategories,
                pagerState = pagerState,
                onUserInteraction = onUserInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
            )
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            val category = effectiveCategories[page]
            if (category.apps.isEmpty()) {
                EmptyAppShortcutsState(
                    onOpenAppShortcutsSettings = onOpenAppShortcutsSettings,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                AppShortcutCategoryGrid(
                    apps = category.apps,
                    onLaunchApp = onLaunchApp,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun YouTubeLiquidCategoryTabStrip(
    modifier: Modifier = Modifier,
    categories: List<ResolvedAppShortcutCategory>,
    pagerState: PagerState,
    onUserInteraction: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tabBounds = remember(categories.size) { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val stretchPx = with(density) { 8.dp.toPx() }
    val pillInsetYPx = with(density) { 2.dp.toPx() }
    val strokePx = with(density) { 1.dp.toPx() }

    LaunchedEffect(pagerState.currentPage, tabBounds.size) {
        val bounds = tabBounds[pagerState.currentPage] ?: return@LaunchedEffect
        val targetScroll = (bounds.first - with(density) { 64.dp.toPx() }).toInt()
            .coerceIn(0, scrollState.maxValue)
        scrollState.animateScrollTo(targetScroll)
    }

    Box(
        modifier = modifier.horizontalScroll(scrollState),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 2.dp)
                .drawBehind {
                    if (tabBounds.isEmpty() || categories.isEmpty()) return@drawBehind
                    val position = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                        .coerceIn(0f, (categories.size - 1).toFloat())
                    val leftIdx = floor(position).toInt().coerceIn(0, categories.lastIndex)
                    val rightIdx = ceil(position).toInt().coerceIn(0, categories.lastIndex)
                    val frac = (position - leftIdx).coerceIn(0f, 1f)
                    val leftBound = tabBounds[leftIdx] ?: return@drawBehind
                    val rightBound = tabBounds[rightIdx] ?: leftBound

                    val extraStretch = sin(frac * PI).toFloat() * stretchPx
                    val interpLeft = leftBound.first + (rightBound.first - leftBound.first) * frac - extraStretch * 0.5f
                    val interpWidth = (leftBound.second + (rightBound.second - leftBound.second) * frac) + extraStretch
                    val pillTop = pillInsetYPx
                    val pillHeight = (size.height - pillInsetYPx * 2f).coerceAtLeast(1f)
                    val corner = CornerRadius(pillHeight * 0.5f, pillHeight * 0.5f)

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.24f),
                            0.55f to Color.White.copy(alpha = 0.14f),
                            1.0f to primaryColor.copy(alpha = 0.14f),
                            startY = pillTop,
                            endY = pillTop + pillHeight,
                        ),
                        topLeft = Offset(interpLeft, pillTop),
                        size = Size(interpWidth.coerceAtLeast(1f), pillHeight),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.44f),
                            1.0f to Color.White.copy(alpha = 0.12f),
                            startY = pillTop,
                            endY = pillTop + pillHeight,
                        ),
                        topLeft = Offset(interpLeft + strokePx * 0.5f, pillTop + strokePx * 0.5f),
                        size = Size(
                            (interpWidth - strokePx).coerceAtLeast(1f),
                            (pillHeight - strokePx).coerceAtLeast(1f),
                        ),
                        cornerRadius = corner,
                        style = Stroke(width = strokePx),
                    )
                },
        ) {
            categories.forEachIndexed { index, category ->
                val isSelected = pagerState.currentPage == index
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            tabBounds[index] = coords.positionInParent().x to coords.size.width.toFloat()
                        }
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUserInteraction()
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = index,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                )
                            }
                        }
                        .height(30.dp)
                        .padding(horizontal = 14.dp),
                ) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.70f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppShortcutCategoryGrid(
    modifier: Modifier = Modifier,
    apps: List<AppShortcutItem>,
    onLaunchApp: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val rows = apps.take(MAX_SHORTCUTS_PER_ROW * MAX_SHORTCUT_ROWS).chunked(MAX_SHORTCUTS_PER_ROW)
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        rows.forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                rowItems.forEach { item ->
                    AppShortcutTile(
                        item = item,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onLaunchApp(item.packageName)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(MAX_SHORTCUTS_PER_ROW - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EmptyAppShortcutsState(
    modifier: Modifier = Modifier,
    onOpenAppShortcutsSettings: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = stringResource(R.string.msg_shortcuts_empty),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
        )
        CapsuleTactileTonalButton(onClick = onOpenAppShortcutsSettings) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.action_add_app_shortcuts),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AppShortcutTile(
    modifier: Modifier = Modifier,
    item: AppShortcutItem,
    onClick: () -> Unit,
) {
    val bitmap = rememberCachedImageBitmap(bytes = item.iconBytes)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = item.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = item.label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(),
        )
    }
}
