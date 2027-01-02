package com.raf.capsuleos.presentation.customization

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.domain.model.CapsuleAnimationStyle
import com.raf.capsuleos.domain.model.CapsuleEvent
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.CapsuleVisualState
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleHapticSwitch
import com.raf.capsuleos.presentation.common.CapsuleTactileIconButton
import com.raf.capsuleos.presentation.common.CapsuleTactileOutlinedButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTextButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTonalButton
import com.raf.capsuleos.presentation.common.HelpGuideItem
import com.raf.capsuleos.presentation.common.MenuHelpActionButton
import com.raf.capsuleos.presentation.common.ScrollShadowViewport
import com.raf.capsuleos.presentation.common.rememberIsScrolled
import com.raf.capsuleos.presentation.capsule.ui.computeCapsuleLayoutDpSpec
import com.raf.capsuleos.presentation.common.tactilePress
import com.raf.capsuleos.presentation.setup.SetupViewModel
import com.raf.capsuleos.presentation.setup.components.PrecisionTuningSliderRow
import com.raf.capsuleos.presentation.simulation.SimulationViewModel
import com.raf.capsuleos.presentation.simulation.components.CapsulePhoneMockup
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dedicated Animation Studio screen letting users tune entering/dismissing neuron border &
 * outer screen aura animations with a live interactive [CapsulePhoneMockup] preview and
 * one-tap Enter/Dismiss replay triggers.
 */
@Composable
fun AnimationCustomizationScreen(
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
    simulationViewModel: SimulationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val simUiState by simulationViewModel.uiState.collectAsStateWithLifecycle()
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.preferences) {
        simulationViewModel.syncAnimationStudioPreview(
            preferences = uiState.preferences,
            isInitial = !initialized,
        )
        initialized = true
    }

    val isExpandedPreview =
        simUiState.capsuleUiState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED
    val previewSpec = computeCapsuleLayoutDpSpec(simUiState.capsuleUiState)
    val previewTargetDp = if (isExpandedPreview) {
        (previewSpec.topYDp + previewSpec.heightDp + 46f).coerceIn(396f, 464f)
    } else {
        196f
    }
    val previewHeight by animateDpAsState(
        targetValue = previewTargetDp.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 410f),
        label = "animStudioPreviewHeight",
    )

    AnimationCustomizationContent(
        preferences = uiState.preferences,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        onBack = onBack,
        onUpdatePreferences = viewModel::updatePreferences,
        onTestEnter = simulationViewModel::triggerEnterAnimationPreview,
        onTestDismiss = simulationViewModel::triggerDismissAnimationPreview,
        livePreviewContent = {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val effectiveHeight = if (constraints.hasBoundedHeight) {
                    maxHeight.coerceIn(196.dp, 520.dp)
                } else {
                    previewHeight
                }
                CapsulePhoneMockup(
                    uiState = simUiState,
                    viewportHeight = effectiveHeight,
                    onMockupWidthMeasured = simulationViewModel::syncMockupWidthDp,
                    onResolveExpandTarget = simulationViewModel::resolveExpandTarget,
                    onResolveCollapseTarget = simulationViewModel::resolveCollapseTarget,
                    onEvent = simulationViewModel::dispatchCoordinatorEvent,
                    onTogglePlayPause = simulationViewModel::toggleMediaPlaying,
                    onSkipNext = { key -> simulationViewModel.skipTrack(1, key) },
                    onSkipPrevious = { key -> simulationViewModel.skipTrack(-1, key) },
                    onSeekTo = { key, ms -> simulationViewModel.seekMediaTo(ms, key) },
                    onSelectMediaSession = simulationViewModel::selectMediaSession,
                    onOpenAudioOutput = {
                        simulationViewModel.recordSandboxAction("Sandbox Audio Output Switcher opened")
                    },
                    onToggleTorch = simulationViewModel::setTorchEnabled,
                    onSetTorchStrength = simulationViewModel::setTorchStrength,
                    onSetStreamVolume = simulationViewModel::setStreamVolume,
                    onCycleRingerMode = simulationViewModel::cycleRingerMode,
                    onSetRingerMode = simulationViewModel::setRingerMode,
                    onSetBrightnessPercent = simulationViewModel::setBrightnessPercent,
                    onToggleAutoBrightness = simulationViewModel::toggleAutoBrightness,
                    onAnswerCall = { simulationViewModel.answerMockCall() },
                    onDeclineCall = { simulationViewModel.declineMockCall() },
                    onOpenCallApp = { call ->
                        simulationViewModel.recordSandboxAction("Sandbox Open Call App (${call.callerName})")
                    },
                    onOpenLiveActivityApp = { live ->
                        simulationViewModel.recordSandboxAction("Sandbox Open Live Activity (${live.title})")
                        simulationViewModel.dispatchCoordinatorEvent(CapsuleEvent.CollapseCapsule)
                    },
                    onTriggerLiveActivityAction = simulationViewModel::handleSandboxLiveActivityAction,
                    onOpenSystemStatusSettings = { kind ->
                        simulationViewModel.recordSandboxAction("Sandbox Open Settings (${kind.name})")
                        simulationViewModel.dispatchCoordinatorEvent(CapsuleEvent.CollapseCapsule)
                    },
                    onOpenBluetoothSettings = {
                        simulationViewModel.recordSandboxAction("Sandbox Open Bluetooth Settings")
                    },
                    onOpenHotspotSettings = {
                        simulationViewModel.recordSandboxAction("Sandbox Open Hotspot Settings")
                    },
                    onLockScreenButton = { simulationViewModel.triggerSandboxLockScreen("Now Brief Lock") },
                    onOpenNotificationShade = {
                        simulationViewModel.recordSandboxAction("Sandbox Open Notification Shade")
                        simulationViewModel.dispatchCoordinatorEvent(CapsuleEvent.CollapseCapsule)
                    },
                    onWakeFromLock = simulationViewModel::wakeFromSandboxLock,
                    onOpenNotification = { alert ->
                        simulationViewModel.recordSandboxAction("Sandbox Open Notification (${alert.appName})")
                        simulationViewModel.dispatchCoordinatorEvent(CapsuleEvent.CollapseCapsule)
                    },
                    onTriggerNotificationAction = simulationViewModel::handleSandboxNotificationAction,
                    onDismissNotification = simulationViewModel::dismissSandboxNotification,
                    onOpenMediaApp = { simulationViewModel.recordSandboxAction("Sandbox Open Media App") },
                    onOpenClock = { simulationViewModel.recordSandboxAction("Sandbox Open Clock App") },
                )
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun AnimationCustomizationContent(
    modifier: Modifier = Modifier,
    preferences: CapsulePreferences,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    onUpdatePreferences: ((CapsulePreferences) -> CapsulePreferences) -> Unit,
    onTestEnter: () -> Unit,
    onTestDismiss: () -> Unit,
    livePreviewContent: @Composable () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val haptics = LocalHapticFeedback.current
    val sharedContainerModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "nav_animation_studio"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
            )
        }
    } else {
        Modifier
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
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stringResource(R.string.title_animation_studio),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.msg_animation_studio_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    MenuHelpActionButton(
                        title = stringResource(R.string.title_animation_studio),
                        summary = stringResource(R.string.help_animation_summary),
                        items = listOf(
                            HelpGuideItem(
                                title = stringResource(R.string.help_animation_item_style_title),
                                description = stringResource(R.string.help_animation_item_style_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_animation_item_speed_title),
                                description = stringResource(R.string.help_animation_item_speed_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_animation_item_layers_title),
                                description = stringResource(R.string.help_animation_item_layers_desc),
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
        val startPad = innerPadding.calculateStartPadding(layoutDirection) + 20.dp
        val endPad = innerPadding.calculateEndPadding(layoutDirection) + 20.dp
        val topPad = innerPadding.calculateTopPadding() + 8.dp
        val bottomPad = innerPadding.calculateBottomPadding() + 20.dp

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscapeSplit = maxWidth >= 640.dp
            if (isLandscapeSplit) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .padding(start = startPad, top = topPad, bottom = bottomPad),
                    ) {
                        livePreviewContent()
                    }
                    val landscapeScroll = rememberScrollState()
                    ScrollShadowViewport(
                        isScrolled = rememberIsScrolled(landscapeScroll),
                        clipShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .padding(top = topPad, end = endPad),
                    ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(landscapeScroll)
                            .padding(bottom = bottomPad),
                    ) {
                        AnimationTestActionRow(
                            onTestEnter = onTestEnter,
                            onTestDismiss = onTestDismiss,
                            onReset = {
                                onUpdatePreferences(::resetAnimationPreferences)
                                onTestEnter()
                            },
                        )
                        AnimationControlsCard(
                            preferences = preferences,
                            onUpdatePreferences = onUpdatePreferences,
                            onStyleChanged = onTestEnter,
                        )
                    }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxWidth()
                            .padding(start = startPad, end = endPad, top = topPad),
                    ) {
                        livePreviewContent()
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val portraitScroll = rememberScrollState()
                    ScrollShadowViewport(
                        isScrolled = rememberIsScrolled(portraitScroll),
                        clipShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 1040.dp)
                            .fillMaxWidth()
                            .padding(start = startPad, end = endPad),
                    ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(portraitScroll)
                            .padding(bottom = bottomPad),
                    ) {
                        AnimationTestActionRow(
                            onTestEnter = onTestEnter,
                            onTestDismiss = onTestDismiss,
                            onReset = {
                                onUpdatePreferences(::resetAnimationPreferences)
                                onTestEnter()
                            },
                        )
                        AnimationControlsCard(
                            preferences = preferences,
                            onUpdatePreferences = onUpdatePreferences,
                            onStyleChanged = onTestEnter,
                        )
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimationTestActionRow(
    modifier: Modifier = Modifier,
    onTestEnter: () -> Unit,
    onTestDismiss: () -> Unit,
    onReset: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        CapsuleTactileTonalButton(
            onClick = onTestEnter,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.action_test_enter_animation),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CapsuleTactileOutlinedButton(
            onClick = onTestDismiss,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Rounded.Replay,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.action_test_dismiss_animation),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CapsuleTactileTextButton(onClick = onReset) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = stringResource(R.string.action_reset_defaults),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AnimationControlsCard(
    modifier: Modifier = Modifier,
    preferences: CapsulePreferences,
    onUpdatePreferences: ((CapsulePreferences) -> CapsulePreferences) -> Unit,
    onStyleChanged: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.label_animation_style),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            val styleOptions = listOf(
                CapsuleAnimationStyle.GEMINI_FLOW to R.string.label_anim_style_gemini,
                CapsuleAnimationStyle.AURORA_SOFT to R.string.label_anim_style_aurora,
                CapsuleAnimationStyle.STARLIGHT_DOTS to R.string.label_anim_style_starlight,
                CapsuleAnimationStyle.MINIMAL_EDGE to R.string.label_anim_style_minimal,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                styleOptions.forEach { (style, labelRes) ->
                    val interactionSource = remember { MutableInteractionSource() }
                    FilterChip(
                        selected = preferences.animationStyle == style,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdatePreferences { it.copy(animationStyle = style) }
                            onStyleChanged()
                        },
                        label = {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        interactionSource = interactionSource,
                        modifier = Modifier.tactilePress(
                            interactionSource = interactionSource,
                            pressedScale = 0.96f,
                        ),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            AnimationToggleRow(
                label = stringResource(R.string.label_enable_neuron_glow),
                checked = preferences.enableNeuronGlow,
                onCheckedChange = { checked ->
                    onUpdatePreferences { it.copy(enableNeuronGlow = checked) }
                },
            )
            AnimationToggleRow(
                label = stringResource(R.string.label_enable_outer_neuron_glow),
                checked = preferences.enableOuterNeuronGlow,
                onCheckedChange = { checked ->
                    onUpdatePreferences { it.copy(enableOuterNeuronGlow = checked) }
                },
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            PrecisionTuningSliderRow(
                label = stringResource(R.string.label_animation_speed),
                valueLabel = String.format(Locale.US, "%.1f×", preferences.animationSpeed),
                value = preferences.animationSpeed.coerceIn(0.4f, 2.0f),
                valueRange = 0.4f..2.0f,
                stepSize = 0.1f,
                onValueChange = { next ->
                    val snapped = ((next * 10f).roundToInt() / 10f).coerceIn(0.4f, 2.0f)
                    onUpdatePreferences { it.copy(animationSpeed = snapped) }
                },
            )
            PrecisionTuningSliderRow(
                label = stringResource(R.string.label_dot_neuron_density),
                valueLabel = "${(preferences.dotNeuronDensity * 100f).roundToInt()}%",
                value = preferences.dotNeuronDensity.coerceIn(0f, 1.5f),
                valueRange = 0f..1.5f,
                stepSize = 0.1f,
                onValueChange = { next ->
                    val snapped = ((next * 10f).roundToInt() / 10f).coerceIn(0f, 1.5f)
                    onUpdatePreferences { it.copy(dotNeuronDensity = snapped) }
                },
            )
            PrecisionTuningSliderRow(
                label = stringResource(R.string.label_inner_glow_intensity),
                valueLabel = "${(preferences.innerGlowIntensity * 100f).roundToInt()}%",
                value = preferences.innerGlowIntensity.coerceIn(0.3f, 1.5f),
                valueRange = 0.3f..1.5f,
                stepSize = 0.1f,
                onValueChange = { next ->
                    val snapped = ((next * 10f).roundToInt() / 10f).coerceIn(0.3f, 1.5f)
                    onUpdatePreferences { it.copy(innerGlowIntensity = snapped) }
                },
            )
            PrecisionTuningSliderRow(
                label = stringResource(R.string.label_outer_glow_intensity),
                valueLabel = "${(preferences.outerGlowIntensity * 100f).roundToInt()}%",
                value = preferences.outerGlowIntensity.coerceIn(0.3f, 1.5f),
                valueRange = 0.3f..1.5f,
                stepSize = 0.1f,
                onValueChange = { next ->
                    val snapped = ((next * 10f).roundToInt() / 10f).coerceIn(0.3f, 1.5f)
                    onUpdatePreferences { it.copy(outerGlowIntensity = snapped) }
                },
            )
            PrecisionTuningSliderRow(
                label = stringResource(R.string.label_outer_glow_spread),
                valueLabel = "${preferences.outerGlowSpreadDp.roundToInt()} dp",
                value = preferences.outerGlowSpreadDp.coerceIn(40f, 110f),
                valueRange = 40f..110f,
                stepSize = 4f,
                onValueChange = { next ->
                    val snapped = ((next / 4f).roundToInt() * 4f).coerceIn(40f, 110f)
                    onUpdatePreferences { it.copy(outerGlowSpreadDp = snapped) }
                },
            )
            PrecisionTuningSliderRow(
                label = stringResource(R.string.label_enter_anim_duration),
                valueLabel = String.format(Locale.US, "%.1fs", preferences.enterAnimationDurationMs / 1000f),
                value = (preferences.enterAnimationDurationMs / 1000f).coerceIn(1.0f, 4.0f),
                valueRange = 1.0f..4.0f,
                stepSize = 0.2f,
                onValueChange = { next ->
                    val snappedMs = ((next * 5f).roundToInt() * 200L).coerceIn(1_000L, 4_000L)
                    onUpdatePreferences { it.copy(enterAnimationDurationMs = snappedMs) }
                },
            )
            PrecisionTuningSliderRow(
                label = stringResource(R.string.label_dismiss_anim_duration),
                valueLabel = String.format(Locale.US, "%.2fs", preferences.dismissAnimationDurationMs / 1000f),
                value = (preferences.dismissAnimationDurationMs / 1000f).coerceIn(0.5f, 2.0f),
                valueRange = 0.5f..2.0f,
                stepSize = 0.1f,
                onValueChange = { next ->
                    val snappedMs = ((next * 10f).roundToInt() * 100L).coerceIn(500L, 2_000L)
                    onUpdatePreferences { it.copy(dismissAnimationDurationMs = snappedMs) }
                },
            )
        }
    }
}

@Composable
private fun AnimationToggleRow(
    modifier: Modifier = Modifier,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        )
        CapsuleHapticSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

private fun resetAnimationPreferences(current: CapsulePreferences): CapsulePreferences {
    val defaults = CapsulePreferences()
    return current.copy(
        enableNeuronGlow = defaults.enableNeuronGlow,
        enableOuterNeuronGlow = defaults.enableOuterNeuronGlow,
        animationStyle = defaults.animationStyle,
        animationSpeed = defaults.animationSpeed,
        innerGlowIntensity = defaults.innerGlowIntensity,
        outerGlowIntensity = defaults.outerGlowIntensity,
        outerGlowSpreadDp = defaults.outerGlowSpreadDp,
        dotNeuronDensity = defaults.dotNeuronDensity,
        enterAnimationDurationMs = defaults.enterAnimationDurationMs,
        dismissAnimationDurationMs = defaults.dismissAnimationDurationMs,
    )
}
