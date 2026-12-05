package com.example.gecko

import android.net.Uri

data class InstalledExtensionUi(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val enabled: Boolean,
    val allowedInPrivateBrowsing: Boolean,
    val optionsPageUrl: String?,
    val isBuiltIn: Boolean,
)

data class FeaturedExtension(
    val id: String,
    val slug: String,
    val name: String,
    val subtitle: String,
    val xpiUrl: String,
    val accentColorArgb: Long,
)

data class ExtensionInstallPrompt(
    val extensionId: String,
    val name: String,
    val version: String,
    val permissions: List<String>,
    val origins: List<String>,
    val onRespond: (allow: Boolean, allowInPrivate: Boolean) -> Unit,
)

object ExtensionCatalog {
    const val FIREFOX_WEB_STORE_URL = "https://addons.mozilla.org/en-US/firefox/extensions/"

    const val FAST_ADBLOCK_ID = "foxtv-fast-adblock@foxtv.local"
    const val FAST_ADBLOCK_ASSET_URI = "resource://android/assets/foxtv_fast_adblock/"

    const val UBLOCK_ORIGIN_ID = "uBlock0@raymondhill.net"
    const val UBLOCK_ORIGIN_XPI_URL =
        "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"

    const val SPONSORBLOCK_ID = "sponsorBlocker@ajay.app"
    const val SPONSORBLOCK_XPI_URL =
        "https://addons.mozilla.org/firefox/downloads/latest/sponsorblock/latest.xpi"

    val featured: List<FeaturedExtension> = listOf(
        FeaturedExtension(
            id = UBLOCK_ORIGIN_ID,
            slug = "ublock-origin",
            name = "uBlock Origin",
            subtitle = "Full network & cosmetic ad blocker for web and streaming sites",
            xpiUrl = UBLOCK_ORIGIN_XPI_URL,
            accentColorArgb = 0xFFFF3B5C,
        ),
        FeaturedExtension(
            id = SPONSORBLOCK_ID,
            slug = "sponsorblock",
            name = "SponsorBlock for YouTube",
            subtitle = "Automatically skips sponsored segments, intros, and promos on YouTube",
            xpiUrl = SPONSORBLOCK_XPI_URL,
            accentColorArgb = 0xFF2CEAA3,
        ),
    )

    /**
     * Converts a user-entered AMO slug (e.g. "darkreader"), an addons.mozilla.org add-on page URL,
     * or a direct .xpi URL into a valid GeckoView installable .xpi URL.
     */
    fun normalizeInstallUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // Direct .xpi download URL
        if ((trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)) &&
            trimmed.substringBefore("?").endsWith(".xpi", ignoreCase = true)
        ) {
            return trimmed
        }

        // Standard addons.mozilla.org add-on page link -> latest.xpi
        if (trimmed.contains("addons.mozilla.org", ignoreCase = true)) {
            val uri = runCatching { Uri.parse(if (trimmed.startsWith("http")) trimmed else "https://$trimmed") }
                .getOrNull()
            val segments = uri?.pathSegments.orEmpty()
            val addonIndex = segments.indexOf("addon")
            if (addonIndex >= 0 && addonIndex + 1 < segments.size) {
                val slug = segments[addonIndex + 1].trim()
                if (slug.isNotEmpty()) {
                    return "https://addons.mozilla.org/firefox/downloads/latest/$slug/latest.xpi"
                }
            }
            return if (trimmed.startsWith("http")) trimmed else "https://$trimmed"
        }

        // Full custom URL
        if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return trimmed
        }

        // Plain AMO slug (e.g. "darkreader" or "ublock-origin")
        if (!trimmed.contains(" ") && trimmed.matches(Regex("^[a-zA-Z0-9._-]+$"))) {
            return "https://addons.mozilla.org/firefox/downloads/latest/$trimmed/latest.xpi"
        }

        return null
    }
}
