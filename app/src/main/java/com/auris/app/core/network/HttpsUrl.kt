package com.auris.app.core.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Scheme gate for URLs built from untrusted content (HTML attributes, source APIs),
 * shared by the content sources so they all match MangaDex/MangaPill's https-only rule.
 *
 * The platform already blocks cleartext for targetSdk >= 28; this is the in-app gate so
 * an http URL fails at resolution instead of surfacing as a confusing loader error —
 * or slipping through a path that bypasses the platform check (players, custom loaders).
 */
object HttpsUrl {

    /**
     * Resolves [href] against [base] and keeps the result only when it is https.
     * Relative hrefs inherit the base scheme; absolute http hrefs resolve to null —
     * even when the base itself is http, so the gate stays a gate on any source.
     */
    fun resolve(base: HttpUrl, href: String): HttpUrl? {
        if (href.startsWith("http://")) return null
        return base.resolve(href)
    }

    /**
     * True when [url] is an absolute https URL on one of [allowedHosts]. Use before
     * handing any server-supplied URL to an ACTION_VIEW intent.
     */
    fun isAllowed(url: String, allowedHosts: Set<String>): Boolean {
        val parsed = url.toHttpUrlOrNull() ?: return false
        return parsed.isHttps && parsed.host in allowedHosts
    }
}
