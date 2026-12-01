package com.auris.app.core.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpsUrlTest {
    private val base = "https://weebcentral.com/".toHttpUrl()

    @Test fun relativeHrefInheritsHttpsBase() {
        assertEquals("https://weebcentral.com/a", HttpsUrl.resolve(base, "/a").toString())
    }

    @Test fun absoluteHttpsHrefIsKept() {
        assertEquals("https://cdn.example/x.jpg", HttpsUrl.resolve(base, "https://cdn.example/x.jpg").toString())
    }

    @Test fun absoluteHttpHrefIsDropped() {
        assertNull(HttpsUrl.resolve(base, "http://cdn.example/x.jpg"))
    }

    @Test fun emptyHrefResolvesToBase() {
        assertEquals("https://weebcentral.com/", HttpsUrl.resolve(base, "").toString())
    }

    @Test fun isAllowedAcceptsOnlyHttpsOnAllowedHosts() {
        val hosts = setOf("github.com")
        assertTrue(HttpsUrl.isAllowed("https://github.com/x/y/releases/tag/v1", hosts))
        assertTrue(!HttpsUrl.isAllowed("http://github.com/x/y", hosts))
        assertTrue(!HttpsUrl.isAllowed("https://evil.example/x", hosts))
        assertTrue(!HttpsUrl.isAllowed("not a url", hosts))
        assertTrue(!HttpsUrl.isAllowed("", hosts))
    }
}
