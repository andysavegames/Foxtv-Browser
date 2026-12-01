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
}

/**
 * Maintains one live GeckoSession per open browser tab, caches SessionState for automatic
 * crash/OOM recovery (onCrash/onKill), and pauses inactive background sessions to conserve RAM.
 */
class GeckoSessionPool(
    private val runtime: GeckoRuntime,
    private val callbacks: GeckoSessionCallbacks,
) {
    private val sessions = mutableMapOf<String, GeckoSession>()
    private val savedStates = mutableMapOf<String, GeckoSession.SessionState>()
    private val lastUrls = mutableMapOf<String, String>()

    fun getOrCreate(
        tabId: String,
        isPrivate: Boolean,
        desktopMode: Boolean,
        trackerShieldEnabled: Boolean,
    ): GeckoSession {
        val existing = sessions[tabId]
        if (existing != null) {
            if (!existing.isOpen) {
                runCatching { existing.open(runtime) }
            }
            return existing
        }
        return createSession(tabId, isPrivate, desktopMode, trackerShieldEnabled).also {
            sessions[tabId] = it
        }
    }

    fun get(tabId: String): GeckoSession? = sessions[tabId]

    fun setActiveTab(activeTabId: String?) {
        sessions.forEach { (id, session) ->
            if (session.isOpen) {
                session.setActive(id == activeTabId)
            }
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
            sessions.remove(tabId)?.close()
            savedStates.remove(tabId)
            lastUrls.remove(tabId)
        }
    }

    fun closeAll() {
        sessions.values.forEach { runCatching { it.close() } }
        sessions.clear()
        savedStates.clear()
        lastUrls.clear()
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
                if (!url.isNullOrBlank()) {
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
                lastUrls[tabId] = url
                callbacks.onPageStart(tabId, url)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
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

        session.open(runtime)
        return session
    }
}
