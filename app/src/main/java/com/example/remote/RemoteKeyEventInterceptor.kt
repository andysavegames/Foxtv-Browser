package com.example.remote

import android.view.KeyEvent
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.BrowserUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Activity-level Android TV hardware key interceptor supporting both Short Press
 * and Press & Hold (500 ms) bindings across preset and custom captured remote keys.
 *
 * Safety rules:
 * - Capture mode intercepts any non-protected hardware key (Back cancels capture).
 * - Back always closes open panels, dialogs, address bar, fullscreen video, or voice search
 *   so users can never get trapped; custom Back remappings activate while browsing webpages.
 * - Number/text keys (0-9) pass through untouched while editing text inputs.
 */
class RemoteKeyEventInterceptor(
    private val scope: CoroutineScope,
    private val getState: () -> BrowserUiState,
    private val isVoiceListening: () -> Boolean,
    private val isEditableFocusActive: () -> Boolean,
    private val onKeyCaptured: (Int) -> Unit,
    private val onCancelKeyCapture: () -> Unit,
    private val onExecuteAction: (action: RemoteAction, keyCode: Int, isLongPress: Boolean) -> Unit,
) {
    private val holdJobs = mutableMapOf<Int, Job>()
    private val interceptedDownKeys = mutableSetOf<Int>()
    private val longPressTriggeredKeys = mutableSetOf<Int>()

    fun onDispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val state = getState()

        // 1. Key Capture Mode in Settings -> Remote Button Remapper
        if (state.isCapturingRemoteKey) {
            return handleCaptureMode(event)
        }

        // Never hijack protected TV navigation/volume/power keys
        if (RemoteKeyRegistry.isProtectedKey(keyCode)) {
            return false
        }

        // Clean up any stray ACTION_UP for keys we did not intercept on ACTION_DOWN
        if (event.action == KeyEvent.ACTION_UP && keyCode !in interceptedDownKeys) {
            return false
        }

        // 2. Context-aware passthrough for text entry (numbers/letters)
        val inTextEntryContext = state.isEditingAddress ||
            state.showAddShortcutDialog ||
            state.activePanel == BrowserPanel.DOWNLOADS ||
            isEditableFocusActive()
        if (inTextEntryContext && RemoteKeyRegistry.isNumberOrTextKey(keyCode)) {
            return false
        }

        // 3. Back button safety guard: only remap Back while browsing a webpage with no overlay open
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            val hasOpenOverlay = state.activePanel != BrowserPanel.NONE ||
                state.downloadPopup != null ||
                state.isEditingAddress ||
                state.showAddShortcutDialog ||
                state.pendingDownload != null ||
                state.pendingDeleteDownload != null ||
                state.pendingExtensionPrompt != null ||
                state.editingRemoteKeySlot != null ||
                state.isFullscreenVideo ||
                isVoiceListening() ||
                state.activeTab.isHome

            if (hasOpenOverlay && keyCode !in interceptedDownKeys) {
                return false
            }
        }

        // 4. Resolve custom binding for this keyCode
        val binding = state.settings.remoteKeyBindings[keyCode]
        if (binding == null || !binding.isCustomized) {
            // Let FoxTV's standard key/back handlers run when no custom binding exists
            return false
        }

        return when (event.action) {
            KeyEvent.ACTION_DOWN -> handleInterceptedDown(event, binding)
            KeyEvent.ACTION_UP -> handleInterceptedUp(keyCode, binding)
            else -> false
        }
    }

    fun clearPending() {
        holdJobs.values.forEach { it.cancel() }
        holdJobs.clear()
        interceptedDownKeys.clear()
        longPressTriggeredKeys.clear()
    }

    private fun handleCaptureMode(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) {
                onCancelKeyCapture()
            }
            return true
        }
        if (RemoteKeyRegistry.isProtectedKey(keyCode)) {
            return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            onKeyCaptured(keyCode)
        }
        return true
    }

    private fun handleInterceptedDown(event: KeyEvent, binding: RemoteKeyBinding): Boolean {
        val keyCode = event.keyCode
        // Ignore auto-repeat DOWN events while holding a remapped button
        if (event.repeatCount > 0) {
            return keyCode in interceptedDownKeys
        }

        interceptedDownKeys.add(keyCode)
        longPressTriggeredKeys.remove(keyCode)
        holdJobs.remove(keyCode)?.cancel()

        if (binding.longPress != RemoteAction.DEFAULT) {
            holdJobs[keyCode] = scope.launch {
                delay(HOLD_THRESHOLD_MS)
                if (keyCode in interceptedDownKeys) {
                    longPressTriggeredKeys.add(keyCode)
                    holdJobs.remove(keyCode)
                    if (binding.longPress != RemoteAction.NONE) {
                        onExecuteAction(binding.longPress, keyCode, true)
                    }
                }
            }
        }
        return true
    }

    private fun handleInterceptedUp(keyCode: Int, binding: RemoteKeyBinding): Boolean {
        interceptedDownKeys.remove(keyCode)
        holdJobs.remove(keyCode)?.cancel()

        if (longPressTriggeredKeys.remove(keyCode)) {
            // Long-press action already fired while holding; suppress short press on release
            return true
        }

        val resolvedShort = when (binding.shortPress) {
            RemoteAction.NONE -> return true
            RemoteAction.DEFAULT -> RemoteKeyRegistry.builtInDefaultFor(keyCode)
            else -> binding.shortPress
        }

        if (resolvedShort != null) {
            onExecuteAction(resolvedShort, keyCode, false)
        }
        return true
    }

    companion object {
        private const val HOLD_THRESHOLD_MS = 500L
    }
}
