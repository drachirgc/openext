package org.openext.app

import java.io.ByteArrayInputStream
import java.net.URI
import org.junit.Assert.*
import org.junit.Test

class NetworkPolicyTest {
    @Test fun `rejects insecure URLs credentials fragments and non URLs`() {
        listOf("http://example.test/a.csv", "file:///tmp/a", "https://user:pass@example.test/a", "https://example.test/a#fragment", "not a url").forEach {
            assertTrue(it, runCatching { HttpsDownloader.parseUrl(it) }.exceptionOrNull() is AppFailure)
        }
        assertEquals("example.test", HttpsDownloader.parseUrl("https://example.test/a.csv").host)
    }
    @Test fun `origin checks account for ports and prevent bearer token leaking`() {
        assertTrue(HttpsDownloader.sameOrigin(URI("https://example.test/a"), URI("https://example.test:443/b")))
        assertFalse(HttpsDownloader.sameOrigin(URI("https://example.test/a"), URI("https://elsewhere.test/a")))
        assertFalse(HttpsDownloader.sameOrigin(URI("https://example.test/a"), URI("https://example.test:8443/a")))
    }
    @Test fun `bounded reader rejects oversized input`() {
        assertEquals(5, readBounded(ByteArrayInputStream(ByteArray(5))).size)
        assertTrue(runCatching { readBounded(ByteArrayInputStream(ByteArray(MAX_BYTES + 1))) }.exceptionOrNull() is AppFailure)
    }
}
