package org.openext.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

const val MAX_BYTES = 2_000_000
fun readBounded(input: InputStream): ByteArray = input.use {
    val out = ByteArrayOutputStream(); val bytes = ByteArray(8192)
    while (true) {
        val n = it.read(bytes); if (n < 0) break
        if (out.size() + n > MAX_BYTES) throw AppFailure("err_size")
        out.write(bytes, 0, n)
    }
    out.toByteArray()
}
data class Download(val body: String? = null, val etag: String = "", val modified: String = "")
interface Downloader { suspend fun fetch(url: String, token: String, etag: String = "", modified: String = ""): Download }
class HttpsDownloader : Downloader {
    override suspend fun fetch(url: String, token: String, etag: String, modified: String): Download = withContext(Dispatchers.IO) {
        var target = parseUrl(url)
        val origin = target
        for (redirect in 0..5) {
            val connection = target.toURL().openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 20_000; connection.readTimeout = 25_000
                connection.setRequestProperty("Accept", "text/csv,text/vcard,text/plain,*/*")
                connection.setRequestProperty("User-Agent", "OpenExt/1.0")
                if (sameOrigin(target, origin)) {
                    if (token.isNotEmpty()) connection.setRequestProperty("Authorization", "Bearer $token")
                    if (etag.isNotEmpty()) connection.setRequestProperty("If-None-Match", etag)
                    if (modified.isNotEmpty()) connection.setRequestProperty("If-Modified-Since", modified)
                }
                val status = connection.responseCode
                if (status in setOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location") ?: throw AppFailure("err_redirect")
                    target = parseUrl(target.resolve(location).toString())
                    if (token.isNotEmpty() && !sameOrigin(origin, target)) throw AppFailure("err_auth_redirect")
                    continue
                }
                if (status == 304) {
                    if (etag.isEmpty() && modified.isEmpty()) throw AppFailure("err_network")
                    return@withContext Download()
                }
                if (status != 200) throw AppFailure("err_http", status.toString())
                val body = readBounded(connection.inputStream).toString(Charsets.UTF_8)
                if (body.trimStart().startsWith('<')) throw AppFailure("err_html")
                return@withContext Download(body, connection.getHeaderField("ETag").orEmpty(), connection.getHeaderField("Last-Modified").orEmpty())
            } finally { connection.disconnect() }
        }
        throw AppFailure("err_redirect")
    }
    companion object {
        fun parseUrl(raw: String): URI {
            val uri = try { URI(raw.trim()) } catch (_: Exception) { throw AppFailure("err_url") }
            if (!uri.scheme.equals("https", true) || uri.host.isNullOrBlank() || uri.userInfo != null || uri.fragment != null)
                throw AppFailure("err_url")
            return uri
        }
        internal fun sameOrigin(a: URI, b: URI) = a.scheme.equals(b.scheme, true) && a.host.equals(b.host, true) &&
            (if (a.port < 0) 443 else a.port) == (if (b.port < 0) 443 else b.port)
    }
}
