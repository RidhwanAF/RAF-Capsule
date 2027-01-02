package com.raf.capsuleos.presentation.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.raf.capsuleos.domain.model.CustomViewIconKind

/** Maps every [CustomViewIconKind] option to its Material Rounded icon vector. */
fun customViewIconVector(kind: CustomViewIconKind): ImageVector = when (kind) {
    CustomViewIconKind.STAR -> Icons.Rounded.Star
    CustomViewIconKind.BOLT -> Icons.Rounded.Bolt
    CustomViewIconKind.BOOKMARK -> Icons.Rounded.Bookmark
    CustomViewIconKind.LINK -> Icons.Rounded.Link
    CustomViewIconKind.ROCKET -> Icons.Rounded.RocketLaunch
    CustomViewIconKind.HEART -> Icons.Rounded.Favorite
    CustomViewIconKind.EVENT -> Icons.Rounded.Event
    CustomViewIconKind.NOTE -> Icons.Rounded.EditNote
    CustomViewIconKind.WALLET -> Icons.Rounded.Wallet
    CustomViewIconKind.PIN -> Icons.Rounded.PushPin
    CustomViewIconKind.HOME -> Icons.Rounded.Home
    CustomViewIconKind.WORK -> Icons.Rounded.Work
    CustomViewIconKind.MUSIC -> Icons.Rounded.MusicNote
    CustomViewIconKind.COFFEE -> Icons.Rounded.Coffee
    CustomViewIconKind.CODE -> Icons.Rounded.Code
    CustomViewIconKind.SHIELD -> Icons.Rounded.Shield
}
