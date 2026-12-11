package com.lernspace.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lernspace.app.ui.theme.LocalIsDarkTheme

/**
 * Clean sliding capsule switch with a constant-size white thumb
 * and solid black ON track.
 */
@Composable
fun LernspaceSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current

    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> Color(0xFF111111)
            isDark -> Color(0xFF27272A)
            else -> Color(0xFFD6D9E0)
        },
        animationSpec = tween(180),
        label = "switch_track"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked && isDark -> Color(0xFF3F3F46)
            checked -> Color(0xFF111111)
            isDark -> Color(0xFF3F3F46)
            else -> Color(0xFFC2C7D0)
        },
        animationSpec = tween(180),
        label = "switch_border"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "switch_thumb"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val baseModifier = modifier
        .size(width = 48.dp, height = 28.dp)
        .alpha(if (enabled) 1f else 0.5f)
        .clip(CircleShape)
        .background(trackColor)
        .border(1.dp, borderColor, CircleShape)

    val finalModifier = if (onCheckedChange != null) {
        baseModifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interactionSource,
            indication = null,
            onValueChange = onCheckedChange
        )
    } else {
        baseModifier
    }

    Box(
        modifier = finalModifier.padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(elevation = 2.dp, shape = CircleShape, clip = false)
                .background(Color.White, CircleShape)
        )
    }
}
