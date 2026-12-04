package com.example.ui.browser

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.remote.RemoteAction
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.RemoteShortcutFeedback

/**
 * Non-focusable Android TV HUD overlay confirming when a remapped remote shortcut
 * (Short Press or Press & Hold) is triggered.
 */
@Composable
fun RemoteShortcutFeedbackOverlay(
    feedback: RemoteShortcutFeedback?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = feedback != null,
        enter = fadeIn(tween(140)) +
            scaleIn(
                initialScale = 0.90f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) +
            slideInVertically(initialOffsetY = { -it / 3 }),
        exit = fadeOut(tween(180)) +
            scaleOut(targetScale = 0.94f, animationSpec = tween(160)) +
            slideOutVertically(targetOffsetY = { -it / 4 }),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 78.dp, start = 20.dp, end = 20.dp),
    ) {
        if (feedback != null) {
            AnimatedContent(
                targetState = feedback,
                transitionSpec = {
                    (fadeIn(tween(110)) + scaleIn(initialScale = 0.95f, animationSpec = tween(110)))
                        .togetherWith(fadeOut(tween(90)))
                },
                label = "remote_shortcut_hud_content",
            ) { current ->
                RemoteShortcutHudCard(feedback = current)
            }
        }
    }
}

@Composable
private fun RemoteShortcutHudCard(
    feedback: RemoteShortcutFeedback,
) {
    val accentColor = if (feedback.isLongPress) AuroraViolet else EmberOrange
    val triggerTag = if (feedback.isLongPress) "HOLD" else "PRESS"
    val actionIcon = iconForRemoteAction(feedback.action)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightSlate.copy(alpha = 0.96f),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.92f),
                    if (feedback.isLongPress) EmberOrange.copy(alpha = 0.55f) else SolarAmber.copy(alpha = 0.55f),
                ),
            ),
        ),
        shadowElevation = 18.dp,
        modifier = Modifier
            .widthIn(min = 240.dp, max = 440.dp)
            .testTag("remote_shortcut_feedback_hud"),
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            ObsidianMidnight.copy(alpha = 0.18f),
                        ),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accentColor.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = feedback.message,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = 0.24f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = if (feedback.isLongPress) {
                                    Icons.Rounded.TouchApp
                                } else {
                                    Icons.Rounded.SettingsRemote
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = triggerTag,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accentColor,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ElevatedSlate.copy(alpha = 0.9f),
                    ) {
                        Text(
                            text = feedback.keyLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun iconForRemoteAction(action: RemoteAction): ImageVector = when (action) {
    RemoteAction.GO_BACK -> Icons.AutoMirrored.Rounded.ArrowBack
    RemoteAction.GO_FORWARD -> Icons.AutoMirrored.Rounded.ArrowForward
    RemoteAction.RELOAD_OR_STOP -> Icons.Rounded.Refresh
    RemoteAction.GO_HOME -> Icons.Rounded.Home
    RemoteAction.FOCUS_ADDRESS -> Icons.Rounded.Search
    RemoteAction.VOICE_SEARCH -> Icons.Rounded.Mic
    RemoteAction.OPEN_TABS -> Icons.Rounded.Tab
    RemoteAction.NEW_TAB -> Icons.Rounded.Add
    RemoteAction.NEW_PRIVATE_TAB -> Icons.Rounded.VisibilityOff
    RemoteAction.CLOSE_TAB -> Icons.Rounded.Close
    RemoteAction.NEXT_TAB -> Icons.Rounded.SwapHoriz
    RemoteAction.OPEN_BOOKMARKS, RemoteAction.TOGGLE_BOOKMARK -> Icons.Rounded.Bookmark
    RemoteAction.OPEN_DOWNLOADS -> Icons.Rounded.Download
    RemoteAction.OPEN_EXTENSIONS -> Icons.Rounded.Extension
    RemoteAction.OPEN_HISTORY -> Icons.Rounded.History
    RemoteAction.OPEN_SETTINGS -> Icons.Rounded.Settings
    RemoteAction.TOGGLE_NAV_MODE -> Icons.Rounded.Mouse
    RemoteAction.TOGGLE_DESKTOP_MODE -> Icons.Rounded.DesktopWindows
    RemoteAction.TOGGLE_TOOLBAR -> Icons.Rounded.VisibilityOff
    RemoteAction.SCROLL_UP -> Icons.Rounded.ArrowUpward
    RemoteAction.SCROLL_DOWN -> Icons.Rounded.ArrowDownward
    RemoteAction.SCROLL_TOP -> Icons.Rounded.VerticalAlignTop
    RemoteAction.ZOOM_IN -> Icons.Rounded.ZoomIn
    RemoteAction.ZOOM_OUT -> Icons.Rounded.ZoomOut
    RemoteAction.CYCLE_ORIENTATION -> Icons.Rounded.ScreenRotation
    RemoteAction.DEFAULT, RemoteAction.NONE -> Icons.Rounded.SettingsRemote
}
