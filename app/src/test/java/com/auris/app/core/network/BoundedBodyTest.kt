package com.auris.app.core.network

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BoundedBodyTest {
    private val server = MockWebServer()
    private val client = OkHttpClient()

    private fun get(): okhttp3.Response {
        server.start()
        val response = client.newCall(
            Request.Builder().url(server.url("/")).build()
        ).execute()
        return response
    }

    @Test fun smallBodyIsReadFully() {
        server.enqueue(MockResponse().setBody("hello"))
        get().use { response ->
            assertEquals("hello", BoundedBody.string(response))
        }
        server.shutdown()
    }

    @Test fun oversizedBodyThrowsInsteadOfAllocatingUnbounded() {
        server.enqueue(MockResponse().setBody("x".repeat(BoundedBody.DEFAULT_MAX_BYTES + 1)))
        val thrown = runCatching {
            get().use { response -> BoundedBody.string(response, maxBytes = 1024) }
        }.exceptionOrNull()
        assertTrue(thrown is IOException)
        server.shutdown()
    }
}
