package com.example.ui.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.HighSurfaceSlate

/**
 * Shared D-Pad Enter/OK activation handler for Android TV remotes and Bluetooth keyboards.
 */
fun Modifier.onTvSelectKey(
    enabled: Boolean = true,
    onSelect: () -> Unit,
): Modifier = this.onPreviewKeyEvent { event ->
    if (!enabled) return@onPreviewKeyEvent false
    val isSelectKey = event.key == Key.DirectionCenter ||
        event.key == Key.Enter ||
        event.key == Key.NumPadEnter
    if (isSelectKey && event.type == KeyEventType.KeyUp) {
        onSelect()
        true
    } else if (isSelectKey && event.type == KeyEventType.KeyDown) {
        true
    } else {
        false
    }
}

/**
 * TV-optimized focusable surface with crisp Ember glow ring, spring focus elevation/scale,
 * full D-pad select support, and ripple feedback for touchscreens.
 */
@Composable
fun TvFocusableSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = ElevatedSlate,
    focusedContainerColor: Color = HighSurfaceSlate,
    focusBorderColor: Color = EmberOrange,
    focusedScale: Float = 1.05f,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onFocusStateChanged: ((Boolean) -> Unit)? = null,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) focusedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tv_focus_scale",
    )
    val borderWidth by animateDpAsState(
        targetValue = when {
            isFocused -> 2.5.dp
            selected -> 1.5.dp
            else -> 1.dp
        },
        label = "tv_focus_border_width",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> focusBorderColor
            selected -> focusBorderColor.copy(alpha = 0.65f)
            else -> BorderSubtle.copy(alpha = 0.65f)
        },
        label = "tv_focus_border_color",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> containerColor.copy(alpha = 0.45f)
            isFocused -> focusedContainerColor
            selected -> focusBorderColor.copy(alpha = 0.16f)
            else -> containerColor
        },
        label = "tv_focus_bg_color",
    )

    Surface(
        modifier = modifier
            .zIndex(if (isFocused) 4f else 0f)
            .scale(scale)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .onFocusChanged { focusState ->
                val focusedNow = focusState.isFocused
                isFocused = focusedNow
                onFocusStateChanged?.invoke(focusedNow)
            }
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .onTvSelectKey(enabled = enabled, onSelect = onClick)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = focusBorderColor),
                role = Role.Button,
                onClick = onClick,
            ),
        shape = shape,
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (isFocused) 12.dp else 2.dp,
    ) {
        Box(
            modifier = Modifier.padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            content(isFocused)
        }
    }
}

/**
 * Circular / rounded-square TV-friendly toolbar icon button (minimum 48.dp touch target).
 */
@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    tint: Color? = null,
    focusColor: Color = EmberOrange,
    size: Dp = 48.dp,
) {
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.size(size),
        enabled = enabled,
        selected = active,
        shape = CircleShape,
        containerColor = if (active) focusColor.copy(alpha = 0.18f) else ElevatedSlate.copy(alpha = 0.85f),
        focusedContainerColor = focusColor.copy(alpha = 0.25f),
        focusBorderColor = focusColor,
        focusedScale = 1.1f,
    ) { isFocused ->
        val resolvedTint = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            tint != null -> tint
            isFocused -> Color.White
            active -> focusColor
            else -> MaterialTheme.colorScheme.onSurface
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * Pill-shaped TV action button with icon + concise label.
 */
@Composable
fun TvActionPill(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    focusColor: Color = EmberOrange,
    containerColor: Color = ElevatedSlate,
) {
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier,
        selected = selected,
        shape = RoundedCornerShape(50),
        containerColor = containerColor,
        focusedContainerColor = focusColor.copy(alpha = 0.24f),
        focusBorderColor = focusColor,
        focusedScale = 1.06f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) { isFocused ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isFocused || selected) focusColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
