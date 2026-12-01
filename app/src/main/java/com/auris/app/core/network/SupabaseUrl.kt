package com.auris.app.core.network

/**
 * Validates the SUPABASE_URL build setting before it becomes a client.
 *
 * The gate is fail-closed: anything that is not an explicit `https://` URL is an error.
 * Plain http (or a bare host, whose scheme supabase-kt would then reconstruct itself)
 * would carry the anon key and auth tokens over an unencrypted channel.
 */
object SupabaseUrl {

    /** Returns the bare host (no scheme, no trailing slash) supabase-kt expects. */
    fun bareHost(raw: String): String {
        val url = raw.trim()
        check(url.isNotBlank()) {
            "SUPABASE_URL is not set. Add SUPABASE_URL / SUPABASE_ANON_KEY to " +
                "local.properties (see local.properties.example)."
        }
        check(url.startsWith("https://")) {
            "SUPABASE_URL must use https:// so the anon key and session tokens are never sent in cleartext."
        }
        val host = url.removePrefix("https://").trimEnd('/')
        check(host.isNotBlank()) { "SUPABASE_URL has no host after https://." }
        return host
    }
}
