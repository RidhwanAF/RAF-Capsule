package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raf.capsuleos.domain.model.AppUpdateInfo
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleAppIconImage
import com.raf.capsuleos.presentation.common.CapsuleTactileOutlinedButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTonalButton
import java.util.Locale

/**
 * State 3 expanded card shown when the user taps the Update Available detached status bubble.
 * Surfaces the app icon (honoring themed icon mode), version label, APK size, concise release
 * notes, and tactile Download / Later actions.
 */
@Composable
fun AppUpdateExpandedContent(
    modifier: Modifier = Modifier,
    info: AppUpdateInfo,
    topClearanceDp: Float,
    contentPaddingDp: Float = 16f,
    interactionsEnabled: Boolean = true,
    onDownloadUpdate: () -> Unit,
    onDismissLater: () -> Unit,
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val sizeText = remember(info.sizeBytes) {
        if (info.sizeBytes > 0L) {
            val mb = info.sizeBytes / (1024f * 1024f)
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            ""
        }
    }
    val notesPreview = remember(info.releaseNotes) {
        info.releaseNotes.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .take(3)
            .joinToString(separator = " • ")
    }

    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = contentPaddingDp.dp,
                end = contentPaddingDp.dp,
                top = topClearanceDp.dp,
                bottom = (contentPaddingDp * 0.85f).coerceAtLeast(12f).dp,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            CapsuleAppIconImage(
                packageName = context.packageName,
                contentDescription = stringResource(R.string.app_name),
                size = 42.dp,
                clipShape = RoundedCornerShape(12.dp),
                fallbackVector = Icons.Rounded.SystemUpdate,
                fallbackTint = primary,
                contentScale = ContentScale.Fit,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.title_update_available_bubble, info.versionName),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (sizeText.isNotEmpty()) {
                    Text(
                        text = sizeText,
                        color = primary.copy(alpha = 0.90f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        if (notesPreview.isNotBlank()) {
            Text(
                text = notesPreview,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            CapsuleTactileOutlinedButton(
                enabled = interactionsEnabled,
                onClick = onDismissLater,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .height(38.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_update_later),
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            CapsuleTactileTonalButton(
                enabled = interactionsEnabled,
                onClick = onDownloadUpdate,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(0.58f)
                    .height(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_download_update),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}
