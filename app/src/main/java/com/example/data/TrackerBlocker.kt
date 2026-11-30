package com.example.data

import android.net.Uri

/**
 * Lightweight domain-based tracker and ad-script filter for privacy-first TV browsing.
 */
object TrackerBlocker {
    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "adservice.google.com",
        "connect.facebook.net",
        "pixel.facebook.com",
        "scorecardresearch.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "adnxs.com",
        "amazon-adsystem.com",
        "hotjar.com",
        "mixpanel.com",
        "segment.io",
        "quantserve.com",
        "ads-twitter.com",
        "analytics.tiktok.com",
        "moatads.com",
    )

    fun shouldBlock(uri: Uri?): Boolean {
        val host = uri?.host?.lowercase() ?: return false
        return blockedHosts.any { blocked ->
            host == blocked || host.endsWith(".$blocked")
        }
    }
}
