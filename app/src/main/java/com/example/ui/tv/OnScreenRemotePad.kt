package com.example.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.viewmodel.RemoteNavMode

/**
 * Optional floating on-screen D-Pad controller so users on phones or emulators can test
 * and drive TV remote navigation without needing a physical Android TV remote paired.
 */
@Composable
fun OnScreenRemotePad(
    navMode: RemoteNavMode,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onCenter: () -> Unit,
    onBack: () -> Unit,
    onMenu: () -> Unit,
    onToggleMode: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag("on_screen_remote_pad"),
        shape = RoundedCornerShape(24.dp),
        color = MidnightSlate.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, BorderSubtle),
        shadowElevation = 16.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "TV Remote",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmberOrange,
                )
                Spacer(modifier = Modifier.width(36.dp))
                FilledTonalIconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("remote_pad_close"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = ElevatedSlate,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hide remote pad",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Up button
            RemoteKeyButton(
                onClick = onUp,
                icon = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "D-Pad Up",
                modifier = Modifier.testTag("remote_dpad_up"),
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Left - OK - Right row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RemoteKeyButton(
                    onClick = onLeft,
                    icon = Icons.Rounded.KeyboardArrowLeft,
                    contentDescription = "D-Pad Left",
                    modifier = Modifier.testTag("remote_dpad_left"),
                )
                FilledTonalIconButton(
                    onClick = onCenter,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("remote_dpad_ok"),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = EmberOrange,
                        contentColor = ObsidianMidnight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RadioButtonChecked,
                        contentDescription = "OK Select",
                        modifier = Modifier.size(24.dp),
                    )
                }
                RemoteKeyButton(
                    onClick = onRight,
                    icon = Icons.Rounded.KeyboardArrowRight,
                    contentDescription = "D-Pad Right",
                    modifier = Modifier.testTag("remote_dpad_right"),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Down button
            RemoteKeyButton(
                onClick = onDown,
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "D-Pad Down",
                modifier = Modifier.testTag("remote_dpad_down"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Back / Menu / Mode quick keys
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RemoteKeyButton(
                    onClick = onBack,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Remote Back",
                    modifier = Modifier.testTag("remote_back"),
                )
                RemoteKeyButton(
                    onClick = onMenu,
                    icon = Icons.Rounded.Menu,
                    contentDescription = "Remote Menu",
                    modifier = Modifier.testTag("remote_menu"),
                )
                RemoteKeyButton(
                    onClick = onToggleMode,
                    icon = if (navMode == RemoteNavMode.CURSOR) Icons.Rounded.Mouse else Icons.Rounded.SwapVert,
                    contentDescription = "Toggle Cursor or D-Pad Scroll mode",
                    tint = EmberOrange,
                    modifier = Modifier.testTag("remote_toggle_mode"),
                )
            }
        }
    }
}

@Composable
private fun RemoteKeyButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = ElevatedSlate,
            contentColor = tint,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp),
        )
    }
}
