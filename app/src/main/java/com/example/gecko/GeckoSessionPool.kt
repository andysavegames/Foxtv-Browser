package com.example.gecko

import com.example.downloads.FoxDownloadManager
import com.example.viewmodel.PendingDownloadRequest
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse

/**
 * Callbacks emitted by each tab's GeckoSession back into the browser state layer.
 */
interface GeckoSessionCallbacks {
    fun onPageStart(tabId: String, url: String)
    fun onPageStop(tabId: String, success: Boolean)
    fun onProgress(tabId: String, progress: Int)
    fun onLocationChange(tabId: String, url: String)
    fun onSecurityChange(tabId: String, isSecure: Boolean)
    fun onTitleChange(tabId: String, title: String)
    fun onCanGoBack(tabId: String, canGoBack: Boolean)
    fun onCanGoForward(tabId: String, canGoForward: Boolean)
    fun onFullScreen(tabId: String, fullScreen: Boolean)
    fun onTrackerBlocked(tabId: String)
    fun onRequestNewTab(url: String, isPrivate: Boolean)
    fun onSessionRecovered(tabId: String)
    fun onLoadError(tabId: String, uri: String?, message: String)
    fun onExternalDownload(request: PendingDownloadRequest)
    fun onScrollDirection(tabId: String, scrollingDown: Boolean)
}

/**
 * Maintains live GeckoSessions per tab with low-RAM Android TV memory management:
 * - Caps concurrent live GeckoSessions (2 on low-RAM TVs, 4 on high-RAM devices) via LRU hibernation.
 * - Saves SessionState snapshots before hibernating background tabs and transparently restores them on revisit.
 * - Responds to Android onTrimMemory callbacks to immediately reclaim background tab RAM.
 * - Automatically recovers sessions after onCrash / onKill.
 */
class GeckoSessionPool(
    private val runtime: GeckoRuntime,
    private val maxLiveSessions: Int,
    private val callbacks: GeckoSessionCallbacks,
) {
    private val sessions = mutableMapOf<String, GeckoSession>()
    private val savedStates = mutableMapOf<String, GeckoSession.SessionState>()
    private val lastUrls = mutableMapOf<String, String>()
    private val lastAccessedMs = mutableMapOf<String, Long>()
    private val lastScrollY = mutableMapOf<String, Int>()

    fun getOrCreate(
        tabId: String,
        isPrivate: Boolean,
        desktopMode: Boolean,
        trackerShieldEnabled: Boolean,
    ): GeckoSession {
        lastAccessedMs[tabId] = System.currentTimeMillis()
        val existing = sessions[tabId]
        if (existing != null) {
            if (!existing.isOpen) {
                runCatching { existing.open(runtime) }
            }
            enforceSessionLimit(protectedTabId = tabId)
            return existing
        }

        val created = createSession(tabId, isPrivate, desktopMode, trackerShieldEnabled)
        sessions[tabId] = created

        // Transparently restore a previously hibernated tab's full state
        val cachedState = savedStates[tabId]
        val cachedUrl = lastUrls[tabId]
        if (cachedState != null) {
            runCatching { created.restoreState(cachedState) }
        } else if (!cachedUrl.isNullOrBlank()) {
            runCatching { created.loadUri(cachedUrl) }
        }

        enforceSessionLimit(protectedTabId = tabId)
        return created
    }

    /**
     * Silently boots and warms Gecko's content process while the user is on Home so the very
     * first Google/DuckDuckGo search loads immediately without waiting for cold process spawn.
     */
    fun prewarm(
        tabId: String,
        isPrivate: Boolean,
        desktopMode: Boolean,
        trackerShieldEnabled: Boolean,
    ) {
        if (sessions.containsKey(tabId)) return
        lastAccessedMs[tabId] = System.currentTimeMillis()
        val created = createSession(tabId, isPrivate, desktopMode, trackerShieldEnabled)
        runCatching {
            created.setPriorityHint(GeckoSession.PRIORITY_HIGH)
            created.loadUri("about:blank")
        }
        sessions[tabId] = created
        enforceSessionLimit(protectedTabId = tabId)
    }

    fun get(tabId: String): GeckoSession? = sessions[tabId]

    fun setActiveTab(activeTabId: String?) {
        if (activeTabId != null) {
            lastAccessedMs[activeTabId] = System.currentTimeMillis()
        }
        sessions.forEach { (id, session) ->
            if (session.isOpen) {
                val isActive = id == activeTabId
                session.setActive(isActive)
                runCatching {
                    session.setPriorityHint(
                        if (isActive) GeckoSession.PRIORITY_HIGH
                        else GeckoSession.PRIORITY_DEFAULT
                    )
                }
            }
        }
        enforceSessionLimit(protectedTabId = activeTabId)
    }

    /**
     * Hibernates all inactive background tabs (preserving their SessionState/URL)
     * when Android signals memory pressure via onTrimMemory.
     */
    fun hibernateBackgroundTabs(activeTabId: String?) {
        val victims = sessions.keys.filter { it != activeTabId }
        victims.forEach { tabId ->
            sessions.remove(tabId)?.let { session ->
                runCatching {
                    session.setActive(false)
                    session.close()
                }
            }
        }
    }

    private fun enforceSessionLimit(protectedTabId: String?) {
        val cap = maxLiveSessions.coerceAtLeast(1)
        if (sessions.size <= cap) return
        val candidates = sessions.keys
            .filter { it != protectedTabId }
            .sortedBy { lastAccessedMs[it] ?: 0L }

        var toClose = sessions.size - cap
        for (tabId in candidates) {
            if (toClose <= 0) break
            sessions.remove(tabId)?.let { session ->
                runCatching {
                    session.setActive(false)
                    session.close()
                }
            }
            toClose--
        }
    }

    fun updateSettingsForAll(desktopMode: Boolean, trackerShieldEnabled: Boolean) {
        sessions.values.forEach { session ->
            session.settings.userAgentMode = if (desktopMode) {
                GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
            } else {
                GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            }
            session.settings.viewportMode = if (desktopMode) {
                GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
            } else {
                GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            }
            session.settings.useTrackingProtection = trackerShieldEnabled
        }
    }

    fun retainOnly(aliveTabIds: Set<String>) {
        val stale = sessions.keys.filterNot { it in aliveTabIds }
        stale.forEach { tabId ->
            sessions.remove(tabId)?.let { runCatching { it.close() } }
        }
        savedStates.keys.retainAll(aliveTabIds)
        lastUrls.keys.retainAll(aliveTabIds)
        lastAccessedMs.keys.retainAll(aliveTabIds)
        lastScrollY.keys.retainAll(aliveTabIds)
    }

    fun closeAll() {
        sessions.values.forEach { runCatching { it.close() } }
        sessions.clear()
        savedStates.clear()
        lastUrls.clear()
        lastAccessedMs.clear()
        lastScrollY.clear()
    }

    private fun recoverDeadSession(tabId: String, session: GeckoSession) {
        runCatching {
            if (!session.isOpen) {
                session.open(runtime)
            }
            val savedState = savedStates[tabId]
            val fallbackUrl = lastUrls[tabId]
            when {
                savedState != null -> session.restoreState(savedState)
                !fallbackUrl.isNullOrBlank() -> session.loadUri(fallbackUrl)
            }
        }
        callbacks.onSessionRecovered(tabId)
    }

    private fun createSession(
        tabId: String,
        isPrivate: Boolean,
        desktopMode: Boolean,
        trackerShieldEnabled: Boolean,
    ): GeckoSession {
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(trackerShieldEnabled)
            .userAgentMode(
                if (desktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .viewportMode(
                if (desktopMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
            .allowJavascript(true)
            .build()

        val session = GeckoSession(settings)

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                if (!url.isNullOrBlank() && url != "about:blank") {
                    lastUrls[tabId] = url
                    callbacks.onLocationChange(tabId, url)
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                callbacks.onCanGoBack(tabId, canGoBack)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                callbacks.onCanGoForward(tabId, canGoForward)
            }

            override fun onNewSession(
                session: GeckoSession,
                uri: String,
            ): GeckoResult<GeckoSession>? {
                if (uri.isNotBlank()) {
                    callbacks.onRequestNewTab(uri, isPrivate)
                }
                return GeckoResult.fromValue(null)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError,
            ): GeckoResult<String>? {
                callbacks.onLoadError(tabId, uri, "Unable to load page (code ${error.code})")
                return null
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (url == "about:blank") return
                lastUrls[tabId] = url
                lastScrollY[tabId] = 0
                callbacks.onPageStart(tabId, url)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                if (lastUrls[tabId].isNullOrBlank()) return
                callbacks.onPageStop(tabId, success)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                callbacks.onProgress(tabId, progress)
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
            ) {
                callbacks.onSecurityChange(tabId, securityInfo.isSecure)
            }

            override fun onSessionStateChange(
                session: GeckoSession,
                sessionState: GeckoSession.SessionState,
            ) {
                savedStates[tabId] = sessionState
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onTitleChange(tabId, title)
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                callbacks.onFullScreen(tabId, fullScreen)
            }

            override fun onCrash(session: GeckoSession) {
                recoverDeadSession(tabId, session)
            }

            override fun onKill(session: GeckoSession) {
                recoverDeadSession(tabId, session)
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val uri = response.uri
                if (uri.isBlank()) return
                val headersLower = response.headers.entries.associate { (k, v) -> k.lowercase() to v }
                val disposition = headersLower["content-disposition"]
                val contentType = headersLower["content-type"]
                    ?.substringBefore(';')
                    ?.trim()
                    .orEmpty()
                val contentLength = headersLower["content-length"]?.trim()?.toLongOrNull() ?: -1L
                val fileName = FoxDownloadManager.guessFileNameFromUrl(uri, disposition)
                val mime = contentType.ifBlank { FoxDownloadManager.guessMimeType(fileName) }
                callbacks.onExternalDownload(
                    PendingDownloadRequest(
                        url = uri,
                        fileName = fileName,
                        mimeType = mime,
                        contentLength = contentLength,
                    )
                )
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission,
            ): GeckoResult<Int> {
                val decision = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS,
                    -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                    else -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                }
                return GeckoResult.fromValue(decision)
            }
        }

        session.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(
                session: GeckoSession,
                event: ContentBlocking.BlockEvent,
            ) {
                callbacks.onTrackerBlocked(tabId)
            }
        }

        session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                val previous = lastScrollY[tabId] ?: scrollY
                val delta = scrollY - previous
                when {
                    scrollY <= 12 -> {
                        lastScrollY[tabId] = scrollY
                        callbacks.onScrollDirection(tabId, scrollingDown = false)
                    }
                    delta > 42 -> {
                        lastScrollY[tabId] = scrollY
                        callbacks.onScrollDirection(tabId, scrollingDown = true)
                    }
                    delta < -32 -> {
                        lastScrollY[tabId] = scrollY
                        callbacks.onScrollDirection(tabId, scrollingDown = false)
                    }
                }
            }
        }

        session.open(runtime)
        return session
    }
}
