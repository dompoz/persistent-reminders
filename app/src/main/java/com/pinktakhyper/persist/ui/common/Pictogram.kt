package com.pinktakhyper.persist.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.domain.StageStyle

fun styleIcon(style: StageStyle?): ImageVector = when (style) {
    StageStyle.QUIET, null -> Icons.Rounded.NotificationsNone
    StageStyle.UNLOCK -> Icons.Rounded.LockOpen
    StageStyle.UNLOCK_INTERVAL -> Icons.Rounded.Repeat
}

val SnoozeIcon: ImageVector get() = Icons.Rounded.Snooze
val DoneIcon: ImageVector get() = Icons.Rounded.Check

/** White glyph in a near-black inset square, as on an overhead sign. */
@Composable
fun Pictogram(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    container: Color = Color(0xFF0B1A20),
    content: Color = Color.White,
) {
    Box(
        modifier
            .size(size)
            .background(container, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.62f))
    }
}
