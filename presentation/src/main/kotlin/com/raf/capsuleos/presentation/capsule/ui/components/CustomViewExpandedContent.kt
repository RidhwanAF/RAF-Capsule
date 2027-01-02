package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CustomViewActionButton
import com.raf.capsuleos.domain.model.CustomViewActionType
import com.raf.capsuleos.domain.model.CustomViewConfig
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleExpressiveSurface
import com.raf.capsuleos.presentation.common.rememberCachedImageBitmap

/**
 * State 3 expanded card displaying the user's single Custom View slot: optional banner image,
 * headline, scrollable body text, and up to 3 customizable interactive action buttons.
 */
@Composable
fun CustomViewExpandedContent(
    modifier: Modifier = Modifier,
    customView: CustomViewConfig,
    imageBytes: ByteArray? = null,
    interactionsEnabled: Boolean = true,
    onUserInteraction: () -> Unit = {},
    onExecuteAction: (CustomViewActionButton) -> Unit = {},
) {
    val primary = MaterialTheme.colorScheme.primary
    val bannerBitmap = rememberCachedImageBitmap(bytes = imageBytes)
    val title = customView.expandedTitle.ifBlank {
        customView.pillText.ifBlank { stringResource(R.string.title_custom_view) }
    }
    val visibleActions = customView.actions.take(CustomViewConfig.MAX_ACTION_BUTTONS)

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (bannerBitmap != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
            ) {
                Image(
                    bitmap = bannerBitmap,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (customView.expandedBody.isNotBlank()) {
                Text(
                    text = customView.expandedBody,
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                )
            }
        }

        if (visibleActions.isNotEmpty()) {
            Spacer(modifier = Modifier.weight(1f, fill = true))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                visibleActions.forEach { action ->
                    val icon = when (action.actionType) {
                        CustomViewActionType.OPEN_LINK -> Icons.AutoMirrored.Rounded.OpenInNew
                        CustomViewActionType.OPEN_APP -> Icons.Rounded.Apps
                        CustomViewActionType.COPY_TEXT -> Icons.Rounded.ContentCopy
                        CustomViewActionType.SHARE_TEXT -> Icons.Rounded.Share
                    }
                    CapsuleExpressiveSurface(
                        enabled = interactionsEnabled,
                        onClick = {
                            onUserInteraction()
                            onExecuteAction(action)
                        },
                        restCornerDp = 16f,
                        pressedCornerDp = 9f,
                        backgroundColor = primary.copy(alpha = 0.22f),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = action.label.ifBlank { stringResource(R.string.action_open) },
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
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

/** Overload accepting a resolved [CapsuleContent.CustomView] payload directly. */
@Composable
fun CustomViewExpandedContent(
    modifier: Modifier = Modifier,
    customView: CapsuleContent.CustomView,
    interactionsEnabled: Boolean = true,
    onUserInteraction: () -> Unit = {},
    onExecuteAction: (CustomViewActionButton) -> Unit = {},
) {
    CustomViewExpandedContent(
        customView = CustomViewConfig(
            enabled = true,
            pillIcon = customView.pillIcon,
            pillText = customView.pillText,
            expandedTitle = customView.expandedTitle,
            expandedBody = customView.expandedBody,
            actions = customView.actions,
        ),
        imageBytes = customView.imageBytes,
        interactionsEnabled = interactionsEnabled,
        onUserInteraction = onUserInteraction,
        onExecuteAction = onExecuteAction,
        modifier = modifier,
    )
}
