package com.example.remote

import android.view.KeyEvent
import java.util.Locale

enum class RemoteActionCategory(val label: String) {
    SYSTEM("Default & Clear"),
    NAVIGATION("Navigation"),
    TABS_PANELS("Tabs & Panels"),
    CONTROLS("Page & TV Controls"),
}

enum class RemoteAction(
    val label: String,
    val category: RemoteActionCategory,
) {
    DEFAULT("Default", RemoteActionCategory.SYSTEM),
    NONE("Disabled (No Action)", RemoteActionCategory.SYSTEM),

    // Navigation
    GO_BACK("Browser Back", RemoteActionCategory.NAVIGATION),
    GO_FORWARD("Browser Forward", RemoteActionCategory.NAVIGATION),
    RELOAD_OR_STOP("Refresh / Stop", RemoteActionCategory.NAVIGATION),
    GO_HOME("Go Home", RemoteActionCategory.NAVIGATION),
    FOCUS_ADDRESS("Focus Address Bar", RemoteActionCategory.NAVIGATION),
    VOICE_SEARCH("Voice Search", RemoteActionCategory.NAVIGATION),

    // Tabs & Panels
    OPEN_TABS("Open Tabs", RemoteActionCategory.TABS_PANELS),
    NEW_TAB("New Tab", RemoteActionCategory.TABS_PANELS),
    NEW_PRIVATE_TAB("New Private Tab", RemoteActionCategory.TABS_PANELS),
    CLOSE_TAB("Close Current Tab", RemoteActionCategory.TABS_PANELS),
    NEXT_TAB("Switch to Next Tab", RemoteActionCategory.TABS_PANELS),
    OPEN_BOOKMARKS("Open Bookmarks", RemoteActionCategory.TABS_PANELS),
    TOGGLE_BOOKMARK("Toggle Bookmark", RemoteActionCategory.TABS_PANELS),
    OPEN_DOWNLOADS("Open Downloads", RemoteActionCategory.TABS_PANELS),
    OPEN_EXTENSIONS("Open Extensions", RemoteActionCategory.TABS_PANELS),
    OPEN_HISTORY("Open History", RemoteActionCategory.TABS_PANELS),
    OPEN_SETTINGS("Open Settings", RemoteActionCategory.TABS_PANELS),

    // Page & TV Controls
    TOGGLE_NAV_MODE("Toggle Cursor / D-Pad", RemoteActionCategory.CONTROLS),
    TOGGLE_DESKTOP_MODE("Toggle Desktop / Mobile", RemoteActionCategory.CONTROLS),
    TOGGLE_TOOLBAR("Show / Hide Toolbar", RemoteActionCategory.CONTROLS),
    SCROLL_UP("Scroll Page Up", RemoteActionCategory.CONTROLS),
    SCROLL_DOWN("Scroll Page Down", RemoteActionCategory.CONTROLS),
    SCROLL_TOP("Scroll to Top", RemoteActionCategory.CONTROLS),
    ZOOM_IN("Zoom In", RemoteActionCategory.CONTROLS),
    ZOOM_OUT("Zoom Out", RemoteActionCategory.CONTROLS),
    TOGGLE_REMOTE_PAD("Toggle On-Screen Pad", RemoteActionCategory.CONTROLS),
    CYCLE_ORIENTATION("Cycle Orientation", RemoteActionCategory.CONTROLS),
}

enum class RemotePressType(val label: String) {
    SHORT_PRESS("Press"),
    LONG_PRESS("Press & Hold"),
}

enum class RemoteKeyGroup(val label: String) {
    ALL("All"),
    NAV_MENU("Nav & Menu"),
    NUMBERS("0–9"),
    MEDIA_CHANNEL("Ch & Media"),
    COLOR_CUSTOM("Color & Custom"),
}

data class RemoteKeyBinding(
    val keyCode: Int,
    val shortPress: RemoteAction = RemoteAction.DEFAULT,
    val longPress: RemoteAction = RemoteAction.DEFAULT,
) {
    val isCustomized: Boolean
        get() = shortPress != RemoteAction.DEFAULT || longPress != RemoteAction.DEFAULT
}

data class PresetRemoteKey(
    val keyCode: Int,
    val label: String,
    val group: RemoteKeyGroup,
    val builtInDefault: RemoteAction? = null,
)

object RemoteKeyRegistry {

    /**
     * Core TV navigation, volume, and power keys stay protected from capture/remapping
     * so users can never accidentally break remote control or system audio.
     */
    private val protectedKeyCodes: Set<Int> = setOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_SLEEP,
        KeyEvent.KEYCODE_WAKEUP,
        KeyEvent.KEYCODE_HOME,
        KeyEvent.KEYCODE_APP_SWITCH,
    )

    val presetKeys: List<PresetRemoteKey> = listOf(
        // Nav & Menu
        PresetRemoteKey(KeyEvent.KEYCODE_BACK, "Back", RemoteKeyGroup.NAV_MENU, RemoteAction.GO_BACK),
        PresetRemoteKey(KeyEvent.KEYCODE_MENU, "Menu", RemoteKeyGroup.NAV_MENU, RemoteAction.OPEN_SETTINGS),
        PresetRemoteKey(KeyEvent.KEYCODE_INFO, "Info", RemoteKeyGroup.NAV_MENU, RemoteAction.OPEN_SETTINGS),
        PresetRemoteKey(KeyEvent.KEYCODE_GUIDE, "Guide", RemoteKeyGroup.NAV_MENU, RemoteAction.OPEN_SETTINGS),
        PresetRemoteKey(KeyEvent.KEYCODE_SEARCH, "Search", RemoteKeyGroup.NAV_MENU, RemoteAction.FOCUS_ADDRESS),
        PresetRemoteKey(KeyEvent.KEYCODE_BOOKMARK, "Bookmark", RemoteKeyGroup.NAV_MENU, RemoteAction.OPEN_BOOKMARKS),
        PresetRemoteKey(KeyEvent.KEYCODE_CAPTIONS, "Captions / CC", RemoteKeyGroup.NAV_MENU, null),

        // Numbers 0-9
        PresetRemoteKey(KeyEvent.KEYCODE_1, "Number 1", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_2, "Number 2", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_3, "Number 3", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_4, "Number 4", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_5, "Number 5", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_6, "Number 6", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_7, "Number 7", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_8, "Number 8", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_9, "Number 9", RemoteKeyGroup.NUMBERS, null),
        PresetRemoteKey(KeyEvent.KEYCODE_0, "Number 0", RemoteKeyGroup.NUMBERS, null),

        // Channel & Media
        PresetRemoteKey(KeyEvent.KEYCODE_CHANNEL_UP, "Channel Up", RemoteKeyGroup.MEDIA_CHANNEL, RemoteAction.SCROLL_UP),
        PresetRemoteKey(KeyEvent.KEYCODE_CHANNEL_DOWN, "Channel Down", RemoteKeyGroup.MEDIA_CHANNEL, RemoteAction.SCROLL_DOWN),
        PresetRemoteKey(KeyEvent.KEYCODE_PAGE_UP, "Page Up", RemoteKeyGroup.MEDIA_CHANNEL, RemoteAction.SCROLL_UP),
        PresetRemoteKey(KeyEvent.KEYCODE_PAGE_DOWN, "Page Down", RemoteKeyGroup.MEDIA_CHANNEL, RemoteAction.SCROLL_DOWN),
        PresetRemoteKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play / Pause", RemoteKeyGroup.MEDIA_CHANNEL, null),
        PresetRemoteKey(KeyEvent.KEYCODE_MEDIA_REWIND, "Rewind", RemoteKeyGroup.MEDIA_CHANNEL, null),
        PresetRemoteKey(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, "Fast Forward", RemoteKeyGroup.MEDIA_CHANNEL, null),
        PresetRemoteKey(KeyEvent.KEYCODE_MEDIA_STOP, "Media Stop", RemoteKeyGroup.MEDIA_CHANNEL, null),
        PresetRemoteKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Previous", RemoteKeyGroup.MEDIA_CHANNEL, null),
        PresetRemoteKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Next", RemoteKeyGroup.MEDIA_CHANNEL, null),

        // Color & Extra TV Keys
        PresetRemoteKey(KeyEvent.KEYCODE_PROG_RED, "Red Key", RemoteKeyGroup.COLOR_CUSTOM, null),
        PresetRemoteKey(KeyEvent.KEYCODE_PROG_GREEN, "Green Key", RemoteKeyGroup.COLOR_CUSTOM, null),
        PresetRemoteKey(KeyEvent.KEYCODE_PROG_YELLOW, "Yellow Key", RemoteKeyGroup.COLOR_CUSTOM, null),
        PresetRemoteKey(KeyEvent.KEYCODE_PROG_BLUE, "Blue Key", RemoteKeyGroup.COLOR_CUSTOM, null),
        PresetRemoteKey(KeyEvent.KEYCODE_TV_INPUT, "TV Input", RemoteKeyGroup.COLOR_CUSTOM, null),
        PresetRemoteKey(KeyEvent.KEYCODE_STB_INPUT, "STB Input", RemoteKeyGroup.COLOR_CUSTOM, null),
    )

    private val presetMap: Map<Int, PresetRemoteKey> = presetKeys.associateBy { it.keyCode }

    fun isProtectedKey(keyCode: Int): Boolean = keyCode in protectedKeyCodes

    fun isNumberOrTextKey(keyCode: Int): Boolean {
        return keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 ||
            keyCode in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 ||
            keyCode in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z ||
            keyCode == KeyEvent.KEYCODE_SPACE ||
            keyCode == KeyEvent.KEYCODE_DEL
    }

    fun builtInDefaultFor(keyCode: Int): RemoteAction? = presetMap[keyCode]?.builtInDefault

    fun labelForKeyCode(keyCode: Int): String {
        presetMap[keyCode]?.let { return it.label }
        val raw = runCatching { KeyEvent.keyCodeToString(keyCode) }.getOrNull().orEmpty()
        if (raw.startsWith("KEYCODE_")) {
            val formatted = raw.removePrefix("KEYCODE_")
                .split('_')
                .filter { it.isNotBlank() }
                .joinToString(" ") { token ->
                    token.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }
                }
            if (formatted.isNotBlank()) return formatted
        }
        return "Remote Key #$keyCode"
    }

    fun groupForKeyCode(keyCode: Int): RemoteKeyGroup {
        return presetMap[keyCode]?.group ?: RemoteKeyGroup.COLOR_CUSTOM
    }

    fun encodeBindings(bindings: Map<Int, RemoteKeyBinding>): String {
        return bindings.values
            .filter { it.isCustomized }
            .sortedBy { it.keyCode }
            .joinToString(";") { binding ->
                "${binding.keyCode}=${binding.shortPress.name}:${binding.longPress.name}"
            }
    }

    fun decodeBindings(raw: String): Map<Int, RemoteKeyBinding> {
        if (raw.isBlank()) return emptyMap()
        val result = linkedMapOf<Int, RemoteKeyBinding>()
        raw.split(';').forEach { entry ->
            val eqIdx = entry.indexOf('=')
            if (eqIdx <= 0) return@forEach
            val keyCode = entry.substring(0, eqIdx).toIntOrNull() ?: return@forEach
            val actions = entry.substring(eqIdx + 1).split(':')
            if (actions.size != 2) return@forEach
            val shortAction = runCatching { RemoteAction.valueOf(actions[0]) }.getOrDefault(RemoteAction.DEFAULT)
            val longAction = runCatching { RemoteAction.valueOf(actions[1]) }.getOrDefault(RemoteAction.DEFAULT)
            val binding = RemoteKeyBinding(
                keyCode = keyCode,
                shortPress = shortAction,
                longPress = longAction,
            )
            if (binding.isCustomized) {
                result[keyCode] = binding
            }
        }
        return result
    }
}
