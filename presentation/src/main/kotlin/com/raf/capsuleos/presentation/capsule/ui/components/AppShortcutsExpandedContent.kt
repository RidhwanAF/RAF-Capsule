package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raf.capsuleos.domain.model.AppShortcutItem
import com.raf.capsuleos.domain.model.ResolvedAppShortcutCategory
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleAppIconImage
import com.raf.capsuleos.presentation.common.CapsuleTactileTonalButton
import com.raf.capsuleos.presentation.common.LocalCapsuleSliderTouchCount
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_SHORTCUTS_PER_ROW = 5
private const val MAX_SHORTCUT_ROWS = 2

/**
 * State 3 expanded App Shortcuts card rendering user-selected apps in at most 2 rows × 5 columns.
 * When more than 1 category exists, displays a YouTube-style transparent tab strip above a
 * [HorizontalPager] with a single frosted liquid-glass pill that wraps text width, tracks
 * the user's finger 1:1 during both chip-strip and pager drags, and snaps to the closest chip.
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
    val activeSliderTouchCount = LocalCapsuleSliderTouchCount.current
    var isStripTouched by remember { mutableStateOf(false) }

    val tabBounds = remember(categories.size) { mutableStateMapOf<Int, Pair<Float, Float>>() }
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    var dragPosition by remember(categories.size) { mutableStateOf<Float?>(null) }
    var lastHapticChipIndex by remember(categories.size) { mutableIntStateOf(pagerState.currentPage) }
    val settleAnim = remember(categories.size) { Animatable(0f) }

    val stretchPx = with(density) { 8.dp.toPx() }
    val pillInsetYPx = with(density) { 2.dp.toPx() }
    val strokePx = with(density) { 1.dp.toPx() }
    val autoScrollEdgePx = with(density) { 36.dp.toPx() }
    val autoScrollStepPx = with(density) { 12.dp.toPx() }

    fun fractionForRowX(rowXPx: Float): Float {
        if (categories.size <= 1) return 0f
        val centers = (0 until categories.size).mapNotNull { idx ->
            tabBounds[idx]?.let { (x, w) -> idx to (x + w * 0.5f) }
        }.sortedBy { it.first }
        if (centers.isEmpty()) return pagerState.currentPage.toFloat()
        if (rowXPx <= centers.first().second) return centers.first().first.toFloat()
        if (rowXPx >= centers.last().second) return centers.last().first.toFloat()
        for (i in 0 until centers.lastIndex) {
            val (leftIdx, leftC) = centers[i]
            val (rightIdx, rightC) = centers[i + 1]
            if (rowXPx in leftC..rightC) {
                val span = (rightC - leftC).coerceAtLeast(1f)
                return leftIdx + ((rowXPx - leftC) / span) * (rightIdx - leftIdx)
            }
        }
        return pagerState.currentPage.toFloat()
    }

    LaunchedEffect(pagerState.currentPage, tabBounds.size, dragPosition) {
        if (dragPosition != null) return@LaunchedEffect
        val bounds = tabBounds[pagerState.currentPage] ?: return@LaunchedEffect
        val targetScroll = (bounds.first - with(density) { 64.dp.toPx() }).toInt()
            .coerceIn(0, scrollState.maxValue)
        scrollState.animateScrollTo(targetScroll)
    }

    DisposableEffect(activeSliderTouchCount) {
        onDispose {
            if (isStripTouched) {
                isStripTouched = false
                activeSliderTouchCount?.let { counter ->
                    counter.intValue = (counter.intValue - 1).coerceAtLeast(0)
                }
            }
        }
    }

    val activeHighlightIndex = dragPosition?.roundToInt()?.coerceIn(0, categories.lastIndex)
        ?: pagerState.currentPage

    Box(
        modifier = modifier
            .onSizeChanged { viewportWidthPx = it.width }
            .pointerInput(activeSliderTouchCount) {
                if (activeSliderTouchCount == null) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    isStripTouched = true
                    activeSliderTouchCount.intValue += 1
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                        } while (event.changes.any { it.pressed })
                    } finally {
                        if (isStripTouched) {
                            isStripTouched = false
                            activeSliderTouchCount.intValue = (activeSliderTouchCount.intValue - 1).coerceAtLeast(0)
                        }
                    }
                }
            }
            .horizontalScroll(scrollState),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 2.dp)
                .pointerInput(categories.size, tabBounds.size, viewportWidthPx) {
                    if (categories.size <= 1) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            onUserInteraction()
                            val startFrac = fractionForRowX(startOffset.x)
                            dragPosition = startFrac
                            val startIdx = startFrac.roundToInt().coerceIn(0, categories.lastIndex)
                            lastHapticChipIndex = startIdx
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            onUserInteraction()
                            val fingerRowX = change.position.x
                            val nextFrac = fractionForRowX(fingerRowX)
                                .coerceIn(0f, categories.lastIndex.toFloat())
                            dragPosition = nextFrac
                            val nearestIdx = nextFrac.roundToInt().coerceIn(0, categories.lastIndex)
                            if (nearestIdx != lastHapticChipIndex) {
                                lastHapticChipIndex = nearestIdx
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            }
                            if (viewportWidthPx > 0 && scrollState.maxValue > 0) {
                                val localViewportX = fingerRowX - scrollState.value
                                val delta = when {
                                    localViewportX < autoScrollEdgePx -> -autoScrollStepPx
                                    localViewportX > viewportWidthPx - autoScrollEdgePx -> autoScrollStepPx
                                    else -> 0f
                                }
                                if (delta != 0f) {
                                    scope.launch {
                                        scrollState.scrollTo(
                                            (scrollState.value + delta.toInt()).coerceIn(0, scrollState.maxValue),
                                        )
                                    }
                                }
                            }
                        },
                        onDragEnd = {
                            val endFrac = dragPosition ?: pagerState.currentPage.toFloat()
                            val targetIdx = endFrac.roundToInt().coerceIn(0, categories.lastIndex)
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            scope.launch {
                                val pagerJob = launch {
                                    pagerState.animateScrollToPage(
                                        page = targetIdx,
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                    )
                                }
                                settleAnim.snapTo(endFrac)
                                settleAnim.animateTo(
                                    targetValue = targetIdx.toFloat(),
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                                ) {
                                    dragPosition = value
                                }
                                pagerJob.join()
                                dragPosition = null
                            }
                        },
                        onDragCancel = {
                            val startFrac = dragPosition ?: pagerState.currentPage.toFloat()
                            val targetIdx = pagerState.currentPage.coerceIn(0, categories.lastIndex)
                            scope.launch {
                                settleAnim.snapTo(startFrac)
                                settleAnim.animateTo(
                                    targetValue = targetIdx.toFloat(),
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                                ) {
                                    dragPosition = value
                                }
                                dragPosition = null
                            }
                        },
                    )
                }
                .drawBehind {
                    if (tabBounds.isEmpty() || categories.isEmpty()) return@drawBehind
                    val position = (dragPosition ?: (pagerState.currentPage + pagerState.currentPageOffsetFraction))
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
                val isSelected = activeHighlightIndex == index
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
                            dragPosition = null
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
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        rows.forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
    ) {
        CapsuleAppIconImage(
            packageName = item.packageName,
            iconBytes = item.iconBytes,
            contentDescription = item.label,
            size = 44.dp,
            clipShape = null,
            contentScale = ContentScale.Fit,
        )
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
