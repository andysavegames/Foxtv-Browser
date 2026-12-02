package com.example.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsVoice
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.voice.VoiceSearchPhase
import com.example.voice.VoiceSearchState

/**
 * High-contrast 10-foot Android TV listening modal with real-time audio-level rings,
 * live partial voice transcription, and D-pad focusable controls.
 */
@Composable
fun VoiceSearchOverlay(
    voiceState: VoiceSearchState,
    isPrivate: Boolean,
    onRetry: () -> Unit,
    onSubmitPartial: () -> Unit,
    onUseSystemVoice: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = if (isPrivate) AuroraViolet else EmberOrange
    val primaryActionFocus = remember { FocusRequester() }

    LaunchedEffect(voiceState.phase) {
        if (voiceState.isActive) {
            runCatching { primaryActionFocus.requestFocus() }
        }
    }

    AnimatedVisibility(
        visible = voiceState.isActive,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.95f, animationSpec = tween(150)),
        modifier = modifier.fillMaxSize(),
    ) {
        val isError = voiceState.phase == VoiceSearchPhase.ERROR
        val orbColor = if (isError) CrimsonAlert else accentColor

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianMidnight.copy(alpha = 0.80f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCancel,
                )
                .testTag("voice_search_overlay"),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(min = 300.dp, max = 520.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(28.dp),
                color = MidnightSlate.copy(alpha = 0.98f),
                border = BorderStroke(1.5.dp, orbColor.copy(alpha = 0.65f)),
                shadowElevation = 24.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    VoicePulseOrb(
                        phase = voiceState.phase,
                        audioLevel = voiceState.audioLevel,
                        accentColor = orbColor,
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    val headline = when {
                        voiceState.partialText.isNotBlank() -> "“${voiceState.partialText}”"
                        voiceState.phase == VoiceSearchPhase.STARTING -> stringResource(R.string.voice_starting_title)
                        voiceState.phase == VoiceSearchPhase.LISTENING -> stringResource(R.string.voice_listening_title)
                        voiceState.phase == VoiceSearchPhase.PROCESSING -> stringResource(R.string.voice_processing_title)
                        isError -> stringResource(R.string.nav_voice_search)
                        else -> stringResource(R.string.nav_voice_search)
                    }

                    Text(
                        text = headline,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("voice_search_transcript"),
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val subtitle = when {
                        isError -> voiceState.errorMessage
                            ?: stringResource(R.string.voice_error_generic)
                        else -> stringResource(R.string.voice_listening_subtitle)
                    }

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isError) CrimsonAlert.copy(alpha = 0.92f) else TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isError) {
                            TvActionPill(
                                label = stringResource(R.string.voice_try_again),
                                icon = Icons.Rounded.Refresh,
                                selected = true,
                                focusColor = accentColor,
                                onClick = onRetry,
                                modifier = Modifier
                                    .focusRequester(primaryActionFocus)
                                    .testTag("voice_retry_button"),
                            )
                            if (voiceState.canUseSystemFallback) {
                                TvActionPill(
                                    label = stringResource(R.string.voice_system_fallback),
                                    icon = Icons.Rounded.SettingsVoice,
                                    focusColor = accentColor,
                                    containerColor = ElevatedSlate,
                                    onClick = onUseSystemVoice,
                                    modifier = Modifier.testTag("voice_system_fallback_button"),
                                )
                            }
                            TvActionPill(
                                label = stringResource(R.string.voice_cancel),
                                icon = Icons.Rounded.Close,
                                focusColor = TextMuted,
                                containerColor = ElevatedSlate,
                                onClick = onCancel,
                                modifier = Modifier.testTag("voice_cancel_button"),
                            )
                        } else {
                            if (voiceState.partialText.isNotBlank()) {
                                TvActionPill(
                                    label = stringResource(R.string.voice_search_now),
                                    icon = Icons.Rounded.Search,
                                    selected = true,
                                    focusColor = accentColor,
                                    onClick = onSubmitPartial,
                                    modifier = Modifier
                                        .focusRequester(primaryActionFocus)
                                        .testTag("voice_submit_partial_button"),
                                )
                            }
                            TvActionPill(
                                label = stringResource(R.string.voice_cancel),
                                icon = Icons.Rounded.Close,
                                focusColor = accentColor,
                                containerColor = ElevatedSlate,
                                onClick = onCancel,
                                modifier = Modifier
                                    .then(
                                        if (voiceState.partialText.isBlank()) {
                                            Modifier.focusRequester(primaryActionFocus)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("voice_cancel_button"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoicePulseOrb(
    phase: VoiceSearchPhase,
    audioLevel: Float,
    accentColor: Color,
) {
    val infinite = rememberInfiniteTransition(label = "voice_pulse_transition")
    val idleBreath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "voice_idle_breath",
    )
    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "voice_audio_level",
    )

    val isListening = phase == VoiceSearchPhase.LISTENING || phase == VoiceSearchPhase.STARTING
    val isError = phase == VoiceSearchPhase.ERROR

    Box(
        modifier = Modifier.size(132.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxRadius = size.minDimension / 2f
            val baseRadius = maxRadius * 0.48f
            val reactiveBoost = if (isListening) {
                (smoothLevel * 0.34f + idleBreath * 0.14f) * maxRadius
            } else {
                0f
            }

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isListening) 0.36f else 0.18f),
                        Color.Transparent,
                    ),
                    radius = (baseRadius + reactiveBoost + maxRadius * 0.18f).coerceAtMost(maxRadius),
                ),
                radius = (baseRadius + reactiveBoost + maxRadius * 0.18f).coerceAtMost(maxRadius),
            )

            if (isListening) {
                val outerRing = (baseRadius + reactiveBoost).coerceAtMost(maxRadius - 2.dp.toPx())
                drawCircle(
                    color = accentColor.copy(alpha = 0.32f + smoothLevel * 0.25f),
                    radius = outerRing,
                    style = Stroke(width = 2.dp.toPx()),
                )
                val innerRing = (baseRadius + reactiveBoost * 0.55f).coerceAtMost(maxRadius - 4.dp.toPx())
                drawCircle(
                    color = accentColor.copy(alpha = 0.52f),
                    radius = innerRing,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = if (isError) CrimsonAlert.copy(alpha = 0.18f) else accentColor,
            border = if (isError) BorderStroke(2.dp, CrimsonAlert) else null,
            shadowElevation = if (isListening) 14.dp else 4.dp,
            modifier = Modifier.size(68.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isError) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.nav_voice_search),
                    tint = if (isError) CrimsonAlert else Color.White,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}
