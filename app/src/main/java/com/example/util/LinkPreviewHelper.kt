package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

data class LinkPreviewData(
    val url: String,
    val host: String,
    val title: String,
    val description: String
)

object LinkPreviewHelper {
    private val URL_REGEX = Regex("""(https://[^\s<>"]+)""", RegexOption.IGNORE_CASE)
    private val cache = LruCache<String, LinkPreviewData>(100)

    private fun isPublicRoutableAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress ||
            addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
        ) {
            return false
        }
        val bytes = addr.address
        // Block carrier-grade NAT 100.64.0.0/10 and IPv6 unique local fc00::/7
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0 || (b0 == 100 && b1 in 64..127) || (b0 == 169 && b1 == 254)) {
                return false
            }
        } else if (bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            if ((b0 and 0xFE) == 0xFC) return false
        }
        return true
    }

    private fun isAllowedPublicHost(host: String): Boolean {
        val clean = host.trim().lowercase()
        if (clean.isBlank() || clean == "localhost" || clean.endsWith(".local")) return false
        return runCatching {
            val addrs = InetAddress.getAllByName(clean)
            addrs.isNotEmpty() && addrs.all(::isPublicRoutableAddress)
        }.getOrDefault(false)
    }

    private val safeDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addrs = Dns.SYSTEM.lookup(hostname)
            if (addrs.isEmpty() || addrs.any { !isPublicRoutableAddress(it) }) {
                throw IOException("Blocked non-public host")
            }
            return addrs
        }
    }

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .dns(safeDns)
            .followRedirects(true)
            .addNetworkInterceptor { chain ->
                val req = chain.request()
                if (!req.url.isHttps) {
                    throw IOException("Blocked non-HTTPS link preview redirect")
                }
                chain.proceed(req)
            }
            .build()
    }

    fun extractFirstUrl(text: String): String? {
        if (!text.contains("https://", ignoreCase = true)) return null
        val match = URL_REGEX.find(text)?.value ?: return null
        return match.trimEnd('.', ',', ';', ')', ']', '!', '?')
    }

    fun openUrlSafely(context: Context, rawUrl: String): Boolean {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return false
        val uri = runCatching { Uri.parse(clean) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if ((scheme != "https" && scheme != "http") || uri.host.isNullOrBlank()) {
            return false
        }
        return runCatching {
            SystemPromptSuppression.suppressNextBiometricRelock()
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun getCachedPreview(url: String): LinkPreviewData? = cache.get(url)

    suspend fun fetchPreview(url: String): LinkPreviewData? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://", ignoreCase = true)) return@withContext null
        cache.get(url)?.let { return@withContext it }
        val rawHost = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
        val host = rawHost.removePrefix("www.").ifBlank { "Enlace web" }

        val fallback = LinkPreviewData(
            url = url,
            host = host,
            title = host.replaceFirstChar { it.uppercase() },
            description = url.take(100)
        )

        if (rawHost.isBlank() || !isAllowedPublicHost(rawHost)) {
            cache.put(url, fallback)
            return@withContext fallback
        }

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android; Mobile) FamiChat/2.9")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    cache.put(url, fallback)
                    return@withContext fallback
                }
                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("text/html", ignoreCase = true)) {
                    cache.put(url, fallback)
                    return@withContext fallback
                }
                val bodySnippet = response.body?.source()?.let { source ->
                    source.request(48_000)
                    source.buffer.clone().readString(
                        minOf(source.buffer.size, 48_000L),
                        Charsets.UTF_8
                    )
                }.orEmpty()

                val ogTitle = extractMetaContent(bodySnippet, "og:title")
                    ?: extractMetaContent(bodySnippet, "twitter:title")
                    ?: extractHtmlTitle(bodySnippet)
                val ogDesc = extractMetaContent(bodySnippet, "og:description")
                    ?: extractMetaContent(bodySnippet, "description")
                    ?: extractMetaContent(bodySnippet, "twitter:description")

                val preview = LinkPreviewData(
                    url = url,
                    host = host,
                    title = decodeHtmlEntities(ogTitle ?: host).trim().take(90).ifBlank { host },
                    description = decodeHtmlEntities(ogDesc ?: url).trim().take(140)
                )
                cache.put(url, preview)
                preview
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            cache.put(url, fallback)
            fallback
        }
    }

    private fun extractMetaContent(html: String, key: String): String? {
        val pattern1 = Regex(
            """<meta[^>]+(?:property|name)\s*=\s*["']${Regex.escape(key)}["'][^>]+content\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        pattern1.find(html)?.groupValues?.getOrNull(1)?.let { return it }

        val pattern2 = Regex(
            """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["']${Regex.escape(key)}["']""",
            RegexOption.IGNORE_CASE
        )
        return pattern2.find(html)?.groupValues?.getOrNull(1)
    }

    private fun extractHtmlTitle(html: String): String? {
        val regex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        return regex.find(html)?.groupValues?.getOrNull(1)?.replace(Regex("\\s+"), " ")
    }

    private fun decodeHtmlEntities(raw: String): String {
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
    }
}
