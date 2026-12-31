package com.raf.capsuleos.presentation.profeatures

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.domain.model.GlowVisualPreset
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleHapticSwitch
import com.raf.capsuleos.presentation.common.CapsuleSlider
import com.raf.capsuleos.presentation.common.CapsuleTactileButton
import com.raf.capsuleos.presentation.common.CapsuleTactileIconButton
import com.raf.capsuleos.presentation.common.CapsuleTactileOutlinedButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTextButton
import com.raf.capsuleos.presentation.common.HelpGuideItem
import com.raf.capsuleos.presentation.common.MenuHelpActionButton
import com.raf.capsuleos.presentation.setup.SetupViewModel
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * Dedicated screen for Glow & Dot-Neuron Style Presets, Beat Sensitivity, Per-Bluetooth-Device
 * Audio Sync Profiles, Interactive Tap-Sync Beat Calibrator, and Smart Car / Driving Mode.
 */
@Composable
fun VisualsAudioDrivingScreen(
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val pairedDevices = remember(uiState.hasBluetoothPermission) {
        viewModel.pairedBluetoothDevices()
    }
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current

    val sharedContainerModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "nav_pro_visuals_audio_driving"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
            )
        }
    } else {
        Modifier
    }

    // Interactive 120 BPM (500 ms interval) Tap-Sync Beat Calibrator state
    val pulseScale = remember { Animatable(1f) }
    var lastBeatMs by remember { mutableLongStateOf(0L) }
    val tapDeltas = remember { mutableStateListOf<Int>() }
    LaunchedEffect(Unit) {
        while (true) {
            lastBeatMs = System.currentTimeMillis()
            pulseScale.snapTo(1.24f)
            pulseScale.animateTo(1f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
            delay(240.milliseconds)
        }
    }
    val medianOffsetMs = remember(tapDeltas.size) {
        if (tapDeltas.isEmpty()) 0 else tapDeltas.sorted()[tapDeltas.size / 2].coerceIn(0, 400)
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
                            text = stringResource(R.string.title_visuals_audio_driving),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.msg_visuals_audio_driving_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    MenuHelpActionButton(
                        title = stringResource(R.string.title_visuals_audio_driving),
                        summary = stringResource(R.string.help_visuals_summary),
                        items = listOf(
                            HelpGuideItem(
                                title = stringResource(R.string.help_visuals_item_presets_title),
                                description = stringResource(R.string.help_visuals_item_presets_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_visuals_item_sync_title),
                                description = stringResource(R.string.help_visuals_item_sync_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_visuals_item_driving_title),
                                description = stringResource(R.string.help_visuals_item_driving_desc),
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
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection) + 20.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection) + 20.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
        ) {
            val cardMod = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxWidth()

            // Card 1: Glow & Dot-Neuron Style Presets + Beat Sensitivity
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = cardMod,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.title_glow_presets),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    val presets = listOf(
                        GlowVisualPreset.GEMINI_STARDUST to R.string.preset_gemini_stardust,
                        GlowVisualPreset.AURORA_MIST to R.string.preset_aurora_mist,
                        GlowVisualPreset.MINIMAL_RIM to R.string.preset_minimal_rim,
                        GlowVisualPreset.CLASSIC_DOTS to R.string.preset_classic_dots,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEach { (preset, labelRes) ->
                                    val selected = prefs.glowVisualPreset == preset
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                viewModel.updatePreferences { it.copy(glowVisualPreset = preset) }
                                            },
                                    ) {
                                        Text(
                                            text = stringResource(labelRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.label_beat_sensitivity),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            text = "${"%.2f".format(Locale.US, prefs.beatSensitivity)}x",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    CapsuleSlider(
                        value = prefs.beatSensitivity.coerceIn(0.5f, 1.5f),
                        onValueChange = { value ->
                            viewModel.updatePreferences { it.copy(beatSensitivity = (value * 20f).roundToInt() / 20f) }
                        },
                        valueRange = 0.5f..1.5f,
                    )
                }
            }

            // Card 2: Interactive Tap-Sync Beat Calibrator
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = cardMod,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.title_tap_sync_calibrator),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = stringResource(R.string.msg_tap_sync_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .scale(pulseScale.value)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_tap_sync_result, medianOffsetMs, tapDeltas.size),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.label_global_bt_offset, prefs.bluetoothAudioSyncOffsetMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CapsuleTactileButton(
                            onClick = {
                                val delta = abs(System.currentTimeMillis() - lastBeatMs).toInt().coerceIn(0, 400)
                                if (tapDeltas.size >= 8) tapDeltas.removeAt(0)
                                tapDeltas.add(delta)
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.action_tap_beat))
                        }
                        CapsuleTactileOutlinedButton(
                            enabled = tapDeltas.isNotEmpty(),
                            onClick = {
                                viewModel.updatePreferences { it.copy(bluetoothAudioSyncOffsetMs = medianOffsetMs) }
                            },
                        ) {
                            Text(text = stringResource(R.string.action_apply_offset))
                        }
                    }
                }
            }

            // Card 3: Per-Bluetooth-Device Audio Sync Profiles
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = cardMod,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.BluetoothAudio, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.title_per_bt_profiles),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (!uiState.hasBluetoothPermission || pairedDevices.isEmpty()) {
                        Text(
                            text = stringResource(R.string.msg_no_paired_bt_devices),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        pairedDevices.forEach { device ->
                            val currentOffset = prefs.perDeviceBluetoothSyncOffsetsMs[device.address]
                                ?: prefs.bluetoothAudioSyncOffsetMs
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${currentOffset} ms",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    CapsuleTactileTextButton(onClick = {
                                        viewModel.updatePreferences {
                                            it.copy(perDeviceBluetoothSyncOffsetsMs = it.perDeviceBluetoothSyncOffsetsMs - device.address)
                                        }
                                    }) {
                                        Text(text = stringResource(R.string.action_reset))
                                    }
                                }
                                CapsuleSlider(
                                    value = currentOffset.toFloat(),
                                    onValueChange = { raw ->
                                        val ms = raw.roundToInt().coerceIn(0, 400)
                                        viewModel.updatePreferences {
                                            it.copy(
                                                perDeviceBluetoothSyncOffsetsMs =
                                                    it.perDeviceBluetoothSyncOffsetsMs + (device.address to ms),
                                            )
                                        }
                                    },
                                    valueRange = 0f..400f,
                                )
                            }
                        }
                    }
                }
            }

            // Card 4: Smart Car / Driving Mode
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = cardMod,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = stringResource(R.string.title_driving_mode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.msg_driving_mode_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        CapsuleHapticSwitch(
                            checked = prefs.enableDrivingMode,
                            onCheckedChange = { enabled ->
                                viewModel.updatePreferences { it.copy(enableDrivingMode = enabled) }
                            },
                        )
                    }

                    HorizontalDivider()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.label_driving_mute_non_vip),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        CapsuleHapticSwitch(
                            checked = prefs.drivingModeMuteNonVipNotifications,
                            onCheckedChange = { checked ->
                                viewModel.updatePreferences { it.copy(drivingModeMuteNonVipNotifications = checked) }
                            },
                        )
                    }

                    if (pairedDevices.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.label_driving_trigger_devices),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        pairedDevices.forEach { device ->
                            val selected = device.address in prefs.drivingModeDeviceAddresses
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.updatePreferences { current ->
                                            val next = if (selected) {
                                                current.drivingModeDeviceAddresses - device.address
                                            } else {
                                                current.drivingModeDeviceAddresses + device.address
                                            }
                                            current.copy(drivingModeDeviceAddresses = next)
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                            ) {
                                Checkbox(
                                    checked = selected,
                                    onCheckedChange = { checked ->
                                        viewModel.updatePreferences { current ->
                                            val next = if (checked) {
                                                current.drivingModeDeviceAddresses + device.address
                                            } else {
                                                current.drivingModeDeviceAddresses - device.address
                                            }
                                            current.copy(drivingModeDeviceAddresses = next)
                                        }
                                    },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = device.address,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
