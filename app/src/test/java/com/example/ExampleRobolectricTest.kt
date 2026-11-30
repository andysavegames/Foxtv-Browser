package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.TrackerBlocker
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches FoxTV`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("FoxTV", appName)
    }

    @Test
    fun `address resolver detects domains and search queries`() {
        assertEquals(
            "https://github.com/mozilla-firefox/firefox",
            BrowserViewModel.resolveInputToUrl("github.com/mozilla-firefox/firefox", SearchEngine.DUCKDUCKGO),
        )
        assertEquals(
            "https://duckduckgo.com/?q=android%20tv%20browser",
            BrowserViewModel.resolveInputToUrl("android tv browser", SearchEngine.DUCKDUCKGO),
        )
    }

    @Test
    fun `tracker blocker filters analytics hosts and allows normal sites`() {
        assertTrue(TrackerBlocker.shouldBlock(Uri.parse("https://www.google-analytics.com/analytics.js")))
        assertFalse(TrackerBlocker.shouldBlock(Uri.parse("https://www.mozilla.org/en-US/")))
    }
}
