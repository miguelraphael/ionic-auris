package com.auris.app.core.network

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Assert.assertTrue

/** The URL check is a security gate: cleartext http would leak the anon key and tokens. */
class SupabaseUrlTest {

    @Test fun acceptsHttpsAndStripsToBareHost() {
        assertEquals("abc.supabase.co", SupabaseUrl.bareHost("https://abc.supabase.co"))
        assertEquals("abc.supabase.co", SupabaseUrl.bareHost("https://abc.supabase.co/"))
    }

    @Test fun blankUrlIsRejected() {
        val err = runCatching { SupabaseUrl.bareHost("  ") }.exceptionOrNull()
        assertTrue(err is IllegalStateException)
    }

    @Test fun plainHttpIsRejected() {
        val err = runCatching { SupabaseUrl.bareHost("http://abc.supabase.co") }.exceptionOrNull()
        assertTrue(err is IllegalStateException)
    }

    @Test fun schemelessHostIsRejected() {
        val err = runCatching { SupabaseUrl.bareHost("abc.supabase.co") }.exceptionOrNull()
        assertTrue(err is IllegalStateException)
    }
}
