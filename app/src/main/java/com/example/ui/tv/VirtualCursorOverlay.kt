package com.example.ui.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.ObsidianMidnight

/**
 * Renders a crisp, high-visibility virtual TV pointer cursor over the entire browser window
 * (Top Bar, Home Speed Dial, Webpages, and Drawers) with click-ripple feedback.
 */
@Composable
fun VirtualCursorOverlay(
    xFraction: Float,
    yFraction: Float,
    visible: Boolean,
    isPrivate: Boolean,
    clickSeq: Int = 0,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    val animatedX by animateFloatAsState(
        targetValue = xFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 1200f, dampingRatio = 0.90f),
        label = "tv_cursor_x",
    )
    val animatedY by animateFloatAsState(
        targetValue = yFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 1200f, dampingRatio = 0.90f),
        label = "tv_cursor_y",
    )

    val rippleRadius = remember { Animatable(0f) }
    val rippleAlpha = remember { Animatable(0f) }

    LaunchedEffect(clickSeq) {
        if (clickSeq > 0) {
            rippleRadius.snapTo(4f)
            rippleAlpha.snapTo(0.85f)
            rippleRadius.animateTo(34f, animationSpec = tween(220))
            rippleAlpha.animateTo(0f, animationSpec = tween(110))
        }
    }

    val accentColor = if (isPrivate) AuroraViolet else EmberOrange

    Canvas(modifier = modifier.fillMaxSize()) {
        val px = size.width * animatedX
        val py = size.height * animatedY
        val tip = Offset(px, py)

        if (rippleAlpha.value > 0.01f) {
            drawCircle(
                color = accentColor.copy(alpha = rippleAlpha.value),
                radius = rippleRadius.value,
                center = tip,
                style = Stroke(width = 3f),
            )
        }

        // Ambient glow halo so cursor is unmistakable from 10 feet away on any page color
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.40f),
                    accentColor.copy(alpha = 0.12f),
                    Color.Transparent,
                ),
                center = Offset(px + 8f, py + 10f),
                radius = 38f,
            ),
            radius = 38f,
            center = Offset(px + 8f, py + 10f),
        )

        // Precision arrow pointer geometry
        val pointerPath = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(tip.x, tip.y + 32f)
            lineTo(tip.x + 9f, tip.y + 24f)
            lineTo(tip.x + 16f, tip.y + 36f)
            lineTo(tip.x + 21f, tip.y + 33f)
            lineTo(tip.x + 14f, tip.y + 21f)
            lineTo(tip.x + 25f, tip.y + 21f)
            close()
        }

        // Dark outer shadow stroke for readability on bright white websites
        drawPath(
            path = pointerPath,
            color = ObsidianMidnight.copy(alpha = 0.9f),
            style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Bright white fill
        drawPath(
            path = pointerPath,
            color = Color.White,
        )
        // Ember / Violet inner precision rim
        drawPath(
            path = pointerPath,
            color = accentColor,
            style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Exact click-tip hotspot indicator
        drawCircle(
            color = accentColor,
            radius = 3f,
            center = tip,
        )
    }
}
