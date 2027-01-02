package com.raf.capsuleos.presentation.profeatures

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.domain.model.CustomViewActionButton
import com.raf.capsuleos.domain.model.CustomViewActionType
import com.raf.capsuleos.domain.model.CustomViewConfig
import com.raf.capsuleos.domain.model.CustomViewIconKind
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.capsule.service.CapsuleTestAction
import com.raf.capsuleos.presentation.capsule.ui.components.CustomViewExpandedContent
import com.raf.capsuleos.presentation.common.CapsuleHapticSwitch
import com.raf.capsuleos.presentation.common.CapsuleLoadingContent
import com.raf.capsuleos.presentation.common.CapsuleTactileIconButton
import com.raf.capsuleos.presentation.common.CapsuleTactileOutlinedButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTextButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTonalButton
import com.raf.capsuleos.presentation.common.HelpGuideItem
import com.raf.capsuleos.presentation.common.InstalledAppInfo
import com.raf.capsuleos.presentation.common.MenuHelpActionButton
import com.raf.capsuleos.presentation.common.ScrollShadowViewport
import com.raf.capsuleos.presentation.common.customViewIconVector
import com.raf.capsuleos.presentation.common.loadInstalledLauncherApps
import com.raf.capsuleos.presentation.common.rememberIsScrolled
import com.raf.capsuleos.presentation.setup.SetupViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds

private const val MAX_PILL_TEXT_LEN = 18
private const val MAX_EXPANDED_TITLE_LEN = 48
private const val MAX_EXPANDED_BODY_LEN = 240
private const val MAX_ACTION_LABEL_LEN = 18

/**
 * Dedicated screen configuring the user's single Custom View capsule slot: horizontal pill
 * icon & right text, optional banner image (via zero-permission Photo Picker), expanded title/body,
 * and up to 3 interactive action buttons, with live previews, loading states, landscape 2-column
 * split, and smooth top scroll-edge shadow gradients.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomViewSettingsScreen(
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onBack: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val config = uiState.preferences.customView
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()

    val sharedContainerModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "nav_pro_custom_view"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
            )
        }
    } else {
        Modifier
    }

    var isProcessingImage by remember { mutableStateOf(false) }
    var previewImageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pickingAppForActionId by remember { mutableStateOf<String?>(null) }
    var draftPillText by remember { mutableStateOf<String?>(null) }
    var draftExpandedTitle by remember { mutableStateOf<String?>(null) }
    var draftExpandedBody by remember { mutableStateOf<String?>(null) }
    val draftActionLabels = remember { mutableStateMapOf<String, String>() }
    val draftActionTargets = remember { mutableStateMapOf<String, String>() }
    val targetSyncTokens = remember { mutableStateMapOf<String, Int>() }

    val previewConfig = remember(
        config,
        draftPillText,
        draftExpandedTitle,
        draftExpandedBody,
        draftActionLabels.toMap(),
        draftActionTargets.toMap(),
    ) {
        config.copy(
            pillText = draftPillText ?: config.pillText,
            expandedTitle = draftExpandedTitle ?: config.expandedTitle,
            expandedBody = draftExpandedBody ?: config.expandedBody,
            actions = config.actions.map { btn ->
                btn.copy(
                    label = draftActionLabels[btn.id] ?: btn.label,
                    targetValue = draftActionTargets[btn.id] ?: btn.targetValue,
                )
            },
        )
    }

    LaunchedEffect(config.imagePath) {
        val path = config.imagePath
        previewImageBytes = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (file.isFile) file.readBytes() else null
                }.getOrNull()
            }
        }
    }

    fun updateConfig(transform: (CustomViewConfig) -> CustomViewConfig) {
        viewModel.updatePreferences { prefs -> prefs.copy(customView = transform(prefs.customView)) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isProcessingImage = true
        scope.launch {
            try {
                val saved = persistCustomViewBanner(context, uri)
                if (saved != null) {
                    previewImageBytes = saved.second
                    updateConfig { it.copy(imagePath = saved.first) }
                }
            } finally {
                isProcessingImage = false
            }
        }
    }

    pickingAppForActionId?.let { actionId ->
        CustomViewAppPickerDialog(
            onDismiss = { pickingAppForActionId = null },
            onSelectPackage = { pkg ->
                draftActionTargets[actionId] = pkg
                targetSyncTokens[actionId] = (targetSyncTokens[actionId] ?: 0) + 1
                updateConfig { cur ->
                    cur.copy(
                        actions = cur.actions.map { btn ->
                            if (btn.id == actionId) btn.copy(targetValue = pkg) else btn
                        },
                    )
                }
                pickingAppForActionId = null
            },
        )
    }

    val previewAndEnableColumn: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DashboardCustomize,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_custom_view_enable),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.msg_custom_view_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        CapsuleHapticSwitch(
                            checked = config.enabled,
                            onCheckedChange = { enabled -> updateConfig { it.copy(enabled = enabled) } },
                        )
                    }
                    CapsuleTactileTonalButton(
                        enabled = uiState.isCapsuleRunning && config.enabled,
                        onClick = { viewModel.triggerTestAction(CapsuleTestAction.CUSTOM_VIEW) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_custom_view_preview))
                    }
                }
            }

            // Live Mini Preview Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.label_custom_view_live_preview),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.Start),
                    )
                    // Horizontal Pill preview
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = customViewIconVector(previewConfig.pillIcon),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1A1D24)),
                            )
                            Text(
                                text = previewConfig.pillText.ifBlank { stringResource(R.string.title_custom_view) },
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    // Full Expanded Card preview
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Black,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 280.dp),
                    ) {
                        CustomViewExpandedContent(
                            customView = previewConfig,
                            imageBytes = previewImageBytes,
                            interactionsEnabled = false,
                        )
                    }
                }
            }
        }
    }

    val editorColumn: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Horizontal Pill Editor
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.section_custom_view_pill),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CustomViewIconKind.entries.forEach { kind ->
                            val selected = config.pillIcon == kind
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                    )
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(12.dp),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        updateConfig { it.copy(pillIcon = kind) }
                                    },
                            ) {
                                Icon(
                                    imageVector = customViewIconVector(kind),
                                    contentDescription = kind.name,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    CustomViewClearableTextField(
                        value = config.pillText,
                        label = stringResource(R.string.label_custom_view_pill_text),
                        maxLength = MAX_PILL_TEXT_LEN,
                        singleLine = true,
                        onLocalChange = { draftPillText = it },
                        onCommit = { committed ->
                            draftPillText = null
                            updateConfig { it.copy(pillText = committed) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Expanded Card Editor
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.section_custom_view_expanded),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CapsuleTactileTonalButton(
                            enabled = !isProcessingImage,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isProcessingImage) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.msg_loading_image))
                            } else {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_custom_view_pick_image))
                            }
                        }
                        if (!config.imagePath.isNullOrBlank()) {
                            CapsuleTactileOutlinedButton(
                                onClick = {
                                    previewImageBytes = null
                                    updateConfig { it.copy(imagePath = null) }
                                },
                            ) {
                                Text(stringResource(R.string.action_remove))
                            }
                        }
                    }
                    CustomViewClearableTextField(
                        value = config.expandedTitle,
                        label = stringResource(R.string.label_custom_view_title),
                        maxLength = MAX_EXPANDED_TITLE_LEN,
                        singleLine = true,
                        onLocalChange = { draftExpandedTitle = it },
                        onCommit = { committed ->
                            draftExpandedTitle = null
                            updateConfig { it.copy(expandedTitle = committed) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CustomViewClearableTextField(
                        value = config.expandedBody,
                        label = stringResource(R.string.label_custom_view_body),
                        maxLength = MAX_EXPANDED_BODY_LEN,
                        singleLine = false,
                        minLines = 3,
                        maxLines = 5,
                        onLocalChange = { draftExpandedBody = it },
                        onCommit = { committed ->
                            draftExpandedBody = null
                            updateConfig { it.copy(expandedBody = committed) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Action Buttons Editor (0..3)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.section_custom_view_actions,
                            config.actions.size,
                            CustomViewConfig.MAX_ACTION_BUTTONS,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    config.actions.forEachIndexed { idx, action ->
                        key(action.id) {
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CustomViewClearableTextField(
                                        value = action.label,
                                        label = stringResource(R.string.label_custom_view_action_name),
                                        maxLength = MAX_ACTION_LABEL_LEN,
                                        singleLine = true,
                                        onLocalChange = { draftActionLabels[action.id] = it },
                                        onCommit = { committed ->
                                            draftActionLabels.remove(action.id)
                                            updateConfig { cur ->
                                                cur.copy(
                                                    actions = cur.actions.map { btn ->
                                                        if (btn.id == action.id) btn.copy(label = committed) else btn
                                                    },
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    CapsuleTactileIconButton(
                                        onClick = {
                                            draftActionLabels.remove(action.id)
                                            draftActionTargets.remove(action.id)
                                            targetSyncTokens.remove(action.id)
                                            updateConfig { cur ->
                                                cur.copy(actions = cur.actions.filterNot { it.id == action.id })
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_remove),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val types = listOf(
                                        CustomViewActionType.OPEN_LINK to R.string.label_action_open_link,
                                        CustomViewActionType.OPEN_APP to R.string.label_action_open_app,
                                        CustomViewActionType.COPY_TEXT to R.string.label_action_copy_text,
                                        CustomViewActionType.SHARE_TEXT to R.string.label_action_share_text,
                                    )
                                    types.forEach { (type, res) ->
                                        FilterChip(
                                            selected = action.actionType == type,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                updateConfig { cur ->
                                                    cur.copy(
                                                        actions = cur.actions.map { btn ->
                                                            if (btn.id == action.id) btn.copy(actionType = type) else btn
                                                        },
                                                    )
                                                }
                                            },
                                            label = { Text(stringResource(res)) },
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CustomViewClearableTextField(
                                        value = action.targetValue,
                                        label = stringResource(
                                            when (action.actionType) {
                                                CustomViewActionType.OPEN_LINK -> R.string.hint_custom_view_url
                                                CustomViewActionType.OPEN_APP -> R.string.hint_custom_view_package
                                                CustomViewActionType.COPY_TEXT,
                                                CustomViewActionType.SHARE_TEXT,
                                                -> R.string.hint_custom_view_text_payload
                                            },
                                        ),
                                        maxLength = 512,
                                        singleLine = true,
                                        externalSyncToken = targetSyncTokens[action.id] ?: 0,
                                        externalText = draftActionTargets[action.id],
                                        onLocalChange = { draftActionTargets[action.id] = it },
                                        onCommit = { committed ->
                                            draftActionTargets.remove(action.id)
                                            updateConfig { cur ->
                                                cur.copy(
                                                    actions = cur.actions.map { btn ->
                                                        if (btn.id == action.id) btn.copy(targetValue = committed) else btn
                                                    },
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (action.actionType == CustomViewActionType.OPEN_APP) {
                                        CapsuleTactileTonalButton(
                                            onClick = { pickingAppForActionId = action.id },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        ) {
                                            Text(stringResource(R.string.title_pick_app))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (config.actions.size < CustomViewConfig.MAX_ACTION_BUTTONS) {
                        val defaultActionLabel = stringResource(R.string.action_open)
                        CapsuleTactileOutlinedButton(
                            onClick = {
                                val nextId = "btn_${System.currentTimeMillis()}_${config.actions.size + 1}"
                                updateConfig { cur ->
                                    cur.copy(
                                        actions = cur.actions + CustomViewActionButton(
                                            id = nextId,
                                            label = defaultActionLabel,
                                            actionType = CustomViewActionType.OPEN_LINK,
                                        ),
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_custom_view_add_button))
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
                    Text(
                        text = stringResource(R.string.title_custom_view),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    MenuHelpActionButton(
                        title = stringResource(R.string.title_custom_view),
                        summary = stringResource(R.string.help_custom_view_summary),
                        items = listOf(
                            HelpGuideItem(
                                title = stringResource(R.string.help_custom_view_item_pill_title),
                                description = stringResource(R.string.help_custom_view_item_pill_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_custom_view_item_actions_title),
                                description = stringResource(R.string.help_custom_view_item_actions_desc),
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
                val rightScroll = rememberScrollState()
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
                            .weight(0.44f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(leftScroll)
                                .padding(top = 8.dp, bottom = bottomPad),
                        ) {
                            previewAndEnableColumn()
                        }
                    }
                    ScrollShadowViewport(
                        isScrolled = rememberIsScrolled(rightScroll),
                        clipShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rightScroll)
                                .padding(top = 8.dp, bottom = bottomPad),
                        ) {
                            editorColumn()
                        }
                    }
                }
            } else {
                val scrollState = rememberScrollState()
                ScrollShadowViewport(
                    isScrolled = rememberIsScrolled(scrollState),
                    clipShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = startPad, end = endPad, top = topPad),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(top = 4.dp, bottom = bottomPad),
                    ) {
                        previewAndEnableColumn()
                        editorColumn()
                    }
                }
            }
        }
    }
}

/**
 * Local-buffer, focus-guarded [OutlinedTextField] with a trailing clear (`X`) icon button
 * and debounced DataStore persistence so async emissions never reorder characters mid-typing.
 */
@Composable
private fun CustomViewClearableTextField(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    maxLength: Int,
    singleLine: Boolean,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    externalSyncToken: Int = 0,
    externalText: String? = null,
    onLocalChange: (String) -> Unit,
    onCommit: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val latestOnCommit by rememberUpdatedState(onCommit)
    var localText by remember { mutableStateOf(value) }
    var isFocused by remember { mutableStateOf(false) }
    var wasFocused by remember { mutableStateOf(false) }
    var pendingSaveText by remember { mutableStateOf<String?>(null) }
    val latestPendingSave by rememberUpdatedState(pendingSaveText)

    LaunchedEffect(value, isFocused) {
        if (!isFocused && pendingSaveText == null && localText != value) {
            localText = value
        }
    }

    LaunchedEffect(externalSyncToken) {
        if (externalSyncToken > 0) {
            pendingSaveText = null
            localText = (externalText ?: value).take(maxLength)
        }
    }

    LaunchedEffect(pendingSaveText) {
        val pending = pendingSaveText ?: return@LaunchedEffect
        delay(180.milliseconds)
        pendingSaveText = null
        latestOnCommit(pending)
    }

    DisposableEffect(Unit) {
        onDispose {
            latestPendingSave?.let { latestOnCommit(it) }
        }
    }

    OutlinedTextField(
        value = localText,
        onValueChange = { raw ->
            val clamped = raw.take(maxLength)
            localText = clamped
            onLocalChange(clamped)
            pendingSaveText = clamped
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = RoundedCornerShape(14.dp),
        label = { Text(label) },
        trailingIcon = {
            if (localText.isNotEmpty()) {
                CapsuleTactileIconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        localText = ""
                        pendingSaveText = null
                        onLocalChange("")
                        latestOnCommit("")
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.desc_clear_text),
                    )
                }
            }
        },
        modifier = modifier.onFocusChanged { focusState ->
            isFocused = focusState.isFocused
            if (wasFocused && !focusState.isFocused) {
                pendingSaveText?.let { pending ->
                    pendingSaveText = null
                    latestOnCommit(pending)
                }
            }
            wasFocused = focusState.isFocused
        },
    )
}

@Composable
private fun CustomViewAppPickerDialog(
    onDismiss: () -> Unit,
    onSelectPackage: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }

    LaunchedEffect(context) {
        try {
            apps = loadInstalledLauncherApps(context, includeIconBytes = false, iconSizePx = 72)
        } finally {
            isLoadingApps = false
        }
    }

    val filtered = remember(apps, query) {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) {
            apps
        } else {
            apps.filter { it.label.lowercase().contains(needle) || it.packageName.lowercase().contains(needle) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.title_pick_app)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.hint_search_apps)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isLoadingApps) {
                    CapsuleLoadingContent(
                        message = stringResource(R.string.msg_loading_apps),
                        modifier = Modifier.heightIn(min = 160.dp, max = 320.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectPackage(app.packageName) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                            ) {
                                val bmp = app.iconBitmap
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape),
                                    )
                                } else {
                                    Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(24.dp))
                                }
                                Text(
                                    text = app.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            CapsuleTactileTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private suspend fun persistCustomViewBanner(
    context: Context,
    sourceUri: Uri,
): Pair<String, ByteArray>? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.filesDir, "custom_view").apply { mkdirs() }
        val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 960) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return@runCatching null
        val jpegBytes = ByteArrayOutputStream().use { out ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        }
        decoded.recycle()
        dir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.startsWith("banner_") && old.name.endsWith(".jpg")) {
                old.delete()
            }
        }
        val outFile = File(dir, "banner_${System.currentTimeMillis()}.jpg")
        outFile.writeBytes(jpegBytes)
        outFile.absolutePath to jpegBytes
    }.getOrNull()
}
