package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.gecko.ExtensionCatalog
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `extension URL normalizer handles slugs AMO links and direct xpi`() {
        assertEquals(
            "https://addons.mozilla.org/firefox/downloads/latest/darkreader/latest.xpi",
            ExtensionCatalog.normalizeInstallUrl("darkreader"),
        )
        assertEquals(
            "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi",
            ExtensionCatalog.normalizeInstallUrl("https://addons.mozilla.org/en-US/firefox/addon/ublock-origin/"),
        )
        assertEquals(
            "https://example.com/custom.xpi",
            ExtensionCatalog.normalizeInstallUrl("https://example.com/custom.xpi"),
        )
        assertNull(ExtensionCatalog.normalizeInstallUrl("   "))
    }
}
