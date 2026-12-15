package com.jkassen.tailremote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ShellColor = Color(0xFF171B1D)
private val InsetColor = Color(0xFF22282B)
private val EdgeColor = Color(0xFF343C40)
private val KeyColor = Color(0xFF30383B)
private val KeyContent = Color(0xFFF3F5F4)
private val MutedColor = Color(0xFF9BA5A8)
private val VoltColor = Color(0xFFD7FF00)
private val OnVolt = Color(0xFF101310)

/**
 * Draws [RemoteLayout] scaled to the available width.
 *
 * In [touchMode] the five D-pad hotspots are replaced by [touchSurface], drawn over the ring.
 */
@Composable
fun RemoteView(
    touchMode: Boolean,
    onKey: (Int) -> Unit,
    touchSurface: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    layout: List<RemoteButton> = RemoteLayout.buttons,
) {
    BoxWithConstraints(
        modifier.fillMaxWidth()
            .widthIn(max = 340.dp)
            .aspectRatio(RemoteLayout.WIDTH.toFloat() / RemoteLayout.HEIGHT),
    ) {
        val unit = maxWidth / RemoteLayout.WIDTH.toFloat()
        val ringSize = unit * RemoteLayout.RING_SIZE.toFloat()

        Box(
            Modifier.matchParentSize()
                .clip(RoundedCornerShape(unit * 28f))
                .background(ShellColor)
                .border(1.dp, EdgeColor, RoundedCornerShape(unit * 28f)),
        )
        Box(
            Modifier.offset(unit * RemoteLayout.RING_X.toFloat(), unit * RemoteLayout.RING_Y.toFloat())
                .size(ringSize)
                .clip(CircleShape)
                .background(InsetColor)
                .border(1.dp, EdgeColor, CircleShape),
        ) {
            if (touchMode) touchSurface()
        }
        for (button in layout) {
            if (touchMode && button.dpad) continue
            RemoteButtonView(
                button = button,
                modifier = Modifier.offset(unit * button.x.toFloat(), unit * button.y.toFloat())
                    .size(unit * button.w.toFloat(), unit * button.h.toFloat()),
                onKey = onKey,
            )
        }
    }
}

@Composable
private fun RemoteButtonView(button: RemoteButton, modifier: Modifier, onKey: (Int) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val shape = if (button.shape == RemoteShape.ROUND) CircleShape else RoundedCornerShape(50)
    val fill = when (button.role) {
        RemoteRole.PRIMARY -> VoltColor
        RemoteRole.KEY -> KeyColor
        RemoteRole.GHOST -> Color.Transparent
    }
    val content = if (button.role == RemoteRole.PRIMARY) OnVolt else KeyContent
    Box(
        modifier.clip(shape)
            .background(fill)
            .clickable(role = Role.Button, onClickLabel = button.label) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onKey(button.keyCode)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (button.role == RemoteRole.PRIMARY) {
            Text("OK", style = MaterialTheme.typography.titleLarge, color = content)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(iconFor(button.id), button.label, tint = content, modifier = Modifier.size(if (button.dpad) 30.dp else 22.dp))
                button.caption?.let {
                    Text(it, color = MutedColor, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.sp)
                }
            }
        }
    }
}

private fun iconFor(id: String): ImageVector = when (id) {
    "search" -> Icons.Filled.Search
    "power" -> Icons.Filled.PowerSettingsNew
    "up" -> Icons.Filled.KeyboardArrowUp
    "down" -> Icons.Filled.KeyboardArrowDown
    "left" -> Icons.AutoMirrored.Filled.KeyboardArrowLeft
    "right" -> Icons.AutoMirrored.Filled.KeyboardArrowRight
    "back" -> Icons.AutoMirrored.Filled.ArrowBack
    "home" -> Icons.Filled.Home
    "menu" -> Icons.Filled.Menu
    "volup" -> Icons.Filled.Add
    "voldown" -> Icons.Filled.Remove
    "mute" -> Icons.AutoMirrored.Filled.VolumeOff
    "settings" -> Icons.Filled.Settings
    "rew" -> Icons.Filled.FastRewind
    "play" -> Icons.Filled.PlayArrow
    "ff" -> Icons.Filled.FastForward
    else -> Icons.Filled.Menu
}
