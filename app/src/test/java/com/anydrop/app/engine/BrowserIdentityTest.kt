package com.anydrop.app.engine

import androidx.webkit.UserAgentMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserIdentityTest {

    private fun brand(name: String, major: String) = UserAgentMetadata.BrandVersion.Builder()
        .setBrand(name).setMajorVersion(major).setFullVersion("$major.0.1.2").build()

    @Test
    fun withoutWebViewBrand_dropsThatNameAndKeepsTheRest() {
        val own = UserAgentMetadata.Builder()
            .setBrandVersionList(listOf(brand("Android WebView", "159"), brand("Not/A)Brand", "8"), brand("Chromium", "159")))
            .setFullVersion("159.0.1.2").setPlatform("Android").setPlatformVersion("17.0.0").setModel("Phone").setMobile(true)
            .build()

        val changed = MediaSniffer.withoutWebViewBrand(own)!!

        assertEquals(listOf("Not/A)Brand", "Chromium"), changed.brandVersionList.map { it.brand })
        assertEquals(listOf("8", "159"), changed.brandVersionList.map { it.majorVersion })
        assertEquals("159.0.1.2", changed.fullVersion)
        assertEquals("Android", changed.platform)
        assertEquals("17.0.0", changed.platformVersion)
        assertEquals("Phone", changed.model)
        assertTrue(changed.isMobile)
    }

    @Test
    fun withoutWebViewBrand_leavesAnIdentityWithoutThatNameAlone() {
        val own = UserAgentMetadata.Builder()
            .setBrandVersionList(listOf(brand("Not/A)Brand", "8"), brand("Chromium", "159"))).build()
        assertNull(MediaSniffer.withoutWebViewBrand(own))
        // An engine that names nothing else keeps its one name: an empty list would say less than before.
        val only = UserAgentMetadata.Builder().setBrandVersionList(listOf(brand("Android WebView", "159"))).build()
        assertNull(MediaSniffer.withoutWebViewBrand(only))
    }
}
