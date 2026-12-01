package com.auris.app.core.network

import okhttp3.Response
import java.io.IOException

/**
 * Reads an HTTP body as text with a hard byte cap.
 *
 * Unbounded `body?.string()` lets a hostile or misbehaving endpoint exhaust memory; these
 * responses come from third-party anime/manga sources and user-configured extension repos.
 * This is the text-read counterpart of the byte caps in `ExtensionRepositoryClient`.
 */
object BoundedBody {

    /** Generous for JSON API payloads, HTML pages and probe responses. */
    const val DEFAULT_MAX_BYTES: Int = 5 * 1024 * 1024

    /** Returns the empty string when the body is absent; throws [IOException] past [maxBytes]. */
    fun string(response: Response, maxBytes: Int = DEFAULT_MAX_BYTES): String {
        val source = response.body?.source() ?: return ""
        val buffer = okio.Buffer()
        while (!source.exhausted()) {
            if (buffer.size > maxBytes) {
                throw IOException("Response exceeded limit of $maxBytes bytes")
            }
            source.read(buffer, 8192)
        }
        return buffer.readUtf8()
    }
}
