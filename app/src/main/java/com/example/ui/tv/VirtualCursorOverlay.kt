package com.example.ui.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
 * Renders a crisp, high-visibility virtual TV pointer cursor over the active WebView
 * when the user is navigating a web page in Virtual Cursor Mode with a TV remote.
 */
@Composable
fun VirtualCursorOverlay(
    xFraction: Float,
    yFraction: Float,
    visible: Boolean,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    val animatedX by animateFloatAsState(
        targetValue = xFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 950f, dampingRatio = 0.88f),
        label = "tv_cursor_x",
    )
    val animatedY by animateFloatAsState(
        targetValue = yFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 950f, dampingRatio = 0.88f),
        label = "tv_cursor_y",
    )
    val accentColor = if (isPrivate) AuroraViolet else EmberOrange

    Canvas(modifier = modifier.fillMaxSize()) {
        val px = size.width * animatedX
        val py = size.height * animatedY
        val tip = Offset(px, py)

        // Ambient glow halo so cursor is unmistakable from 10 feet away on any page color
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.45f),
                    accentColor.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
                center = Offset(px + 8f, py + 10f),
                radius = 44f,
            ),
            radius = 44f,
            center = Offset(px + 8f, py + 10f),
        )

        // Precision arrow pointer geometry
        val pointerPath = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(tip.x, tip.y + 38f)
            lineTo(tip.x + 11f, tip.y + 28f)
            lineTo(tip.x + 19f, tip.y + 42f)
            lineTo(tip.x + 25f, tip.y + 39f)
            lineTo(tip.x + 17f, tip.y + 25f)
            lineTo(tip.x + 30f, tip.y + 25f)
            close()
        }

        // Dark outer shadow stroke for readability on bright white websites
        drawPath(
            path = pointerPath,
            color = ObsidianMidnight.copy(alpha = 0.9f),
            style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round),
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
            style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Exact click-tip hotspot indicator
        drawCircle(
            color = accentColor,
            radius = 3.5f,
            center = tip,
        )
    }
}
