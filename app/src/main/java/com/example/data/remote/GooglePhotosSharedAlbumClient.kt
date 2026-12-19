package com.example.data.remote

import com.example.data.model.WallpaperItem
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

data class GooglePhotosAlbum(
  val sourceUrl: String,
  val title: String,
  val items: List<WallpaperItem>,
  val fetchedAtMillis: Long,
)

class GooglePhotosSharedAlbumClient(
  baseClient: OkHttpClient = NetworkModule.okHttpClient,
  private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
  // Never auto-follow redirects so every hop is validated against the Google Photos allowlist.
  private val safeClient: OkHttpClient =
    baseClient.newBuilder()
      .followRedirects(false)
      .followSslRedirects(false)
      .build()

  private val cache = ConcurrentHashMap<String, GooglePhotosAlbum>()

  fun clearCache(url: String? = null) {
    if (url.isNullOrBlank()) {
      cache.clear()
    } else {
      validateAlbumUrl(url)?.let { cache.remove(it) } ?: cache.remove(url.trim())
    }
  }

  suspend fun fetchAlbum(
    rawUrl: String,
    forceRefresh: Boolean = false,
  ): Result<GooglePhotosAlbum> =
    withContext(Dispatchers.IO) {
      val validatedUrl =
        validateAlbumUrl(rawUrl)
          ?: return@withContext Result.failure(
            IllegalArgumentException(
              "Enter a valid Google Photos shared link (https://photos.app.goo.gl/… or https://photos.google.com/share/…).",
            ),
          )

      val now = clockMillis()
      if (!forceRefresh) {
        val cached = cache[validatedUrl]
        if (cached != null && now - cached.fetchedAtMillis < CACHE_TTL_MILLIS) {
          return@withContext Result.success(cached)
        }
      }

      runCatching {
        val html = fetchAllowedHtmlWithRedirects(validatedUrl)
        val album = parseAlbumHtml(sourceUrl = validatedUrl, html = html, fetchedAtMillis = now)
        if (album.items.isEmpty()) {
          throw IllegalStateException(
            "No photos were found in that album. Make sure link sharing is enabled and the album contains images.",
          )
        }
        cache[validatedUrl] = album
        album
      }
    }

  private fun fetchAllowedHtmlWithRedirects(startUrl: String): String {
    var currentUrl = startUrl
    repeat(MAX_REDIRECTS + 1) { hop ->
      val httpUrl =
        currentUrl.toHttpUrlOrNull()
          ?: throw IllegalArgumentException("Invalid Google Photos album link.")

      val request =
        Request.Builder()
          .url(httpUrl)
          .header("Accept", "text/html,application/xhtml+xml")
          .build()

      safeClient.newCall(request).execute().use { response ->
        if (response.code in 300..399) {
          if (hop >= MAX_REDIRECTS) {
            throw IOException("Too many redirects while opening the Google Photos album.")
          }
          val location =
            response.header("Location")?.trim()
              ?: throw IOException("Google Photos returned a redirect without a destination.")
          val resolved =
            httpUrl.resolve(location)?.toString()
              ?: throw IllegalArgumentException("Google Photos returned an invalid redirect link.")
          currentUrl =
            validateAlbumUrl(resolved)
              ?: throw SecurityException("Blocked redirect outside Google Photos shared albums.")
          return@use
        }

        if (!response.isSuccessful) {
          throw IOException("Could not load album (HTTP ${response.code}). Check that the link is public.")
        }

        val contentType = response.header("Content-Type").orEmpty()
        if (contentType.isNotBlank() && !contentType.contains("text/html", ignoreCase = true)) {
          throw IOException("The link did not return a Google Photos album page.")
        }

        val body = response.body ?: throw IOException("Empty response from Google Photos.")
        val bytes = readLimitedBytes(body.byteStream(), MAX_HTML_BYTES)
        return bytes.toString(Charsets.UTF_8)
      }
    }
    throw IOException("Too many redirects while opening the Google Photos album.")
  }

  companion object {
    private const val MAX_REDIRECTS = 5
    private const val MAX_HTML_BYTES = 5 * 1024 * 1024
    private const val CACHE_TTL_MILLIS = 10 * 60 * 1000L

    private val ALLOWED_HOSTS = setOf("photos.app.goo.gl", "photos.google.com")
    private val SHORT_LINK_PATH_REGEX = Regex("^/[A-Za-z0-9_-]{4,64}/?$")
    private val SHARE_LINK_PATH_REGEX = Regex("^/share/[A-Za-z0-9_/-]+$")
    private val PHOTO_BASE_URL_REGEX =
      Regex("^https://lh3\\.googleusercontent\\.com/pw/[A-Za-z0-9_-]+$")
    private val PHOTO_WITH_DIMS_REGEX =
      Regex("\"(https://lh3\\.googleusercontent\\.com/pw/[A-Za-z0-9_-]+)\"\\s*,\\s*(\\d{2,5})\\s*,\\s*(\\d{2,5})")
    private val PHOTO_URL_ONLY_REGEX =
      Regex("https://lh3\\.googleusercontent\\.com/pw/[A-Za-z0-9_-]+")
    private val OG_TITLE_REGEX =
      Regex("<meta[^>]+property=[\"']og:title[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
    private val HTML_TITLE_REGEX =
      Regex("<title>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    /**
     * Validates that [raw] is an HTTPS link pointing directly to a public Google Photos shared album.
     * Returns a normalized URL string if allowed, or null otherwise.
     */
    fun validateAlbumUrl(raw: String): String? {
      val trimmed = raw.trim()
      if (trimmed.isEmpty() || trimmed.length > 1024) return null
      if (trimmed.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) return null

      val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
      if (!"https".equals(uri.scheme, ignoreCase = true)) return null
      if (uri.rawUserInfo != null) return null
      if (uri.port != -1 && uri.port != 443) return null

      val host = uri.host?.lowercase() ?: return null
      if (host !in ALLOWED_HOSTS) return null

      val path = uri.rawPath.orEmpty()
      val pathValid =
        when (host) {
          "photos.app.goo.gl" -> SHORT_LINK_PATH_REGEX.matches(path)
          "photos.google.com" -> SHARE_LINK_PATH_REGEX.matches(path)
          else -> false
        }
      if (!pathValid) return null

      val queryPart = uri.rawQuery?.let { "?$it" }.orEmpty()
      return "https://$host$path$queryPart"
    }

    internal fun readLimitedBytes(input: java.io.InputStream, maxBytes: Int): ByteArray {
      val output = ByteArrayOutputStream()
      val buffer = ByteArray(16 * 1024)
      var total = 0
      while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        total += read
        if (total > maxBytes) {
          throw IOException("Album page is too large to parse safely.")
        }
        output.write(buffer, 0, read)
      }
      return output.toByteArray()
    }

    internal fun parseAlbumHtml(
      sourceUrl: String,
      html: String,
      fetchedAtMillis: Long = System.currentTimeMillis(),
    ): GooglePhotosAlbum {
      val title = extractAlbumTitle(html)

      val dimsByUrl = LinkedHashMap<String, Pair<Int, Int>>()
      PHOTO_WITH_DIMS_REGEX.findAll(html).forEach { match ->
        val url = match.groupValues[1]
        if (!PHOTO_BASE_URL_REGEX.matches(url)) return@forEach
        val width = match.groupValues[2].toIntOrNull() ?: 0
        val height = match.groupValues[3].toIntOrNull() ?: 0
        if (width >= 200 && height >= 200 && url !in dimsByUrl) {
          dimsByUrl[url] = width to height
        }
      }

      if (dimsByUrl.isEmpty()) {
        PHOTO_URL_ONLY_REGEX.findAll(html).forEach { match ->
          val url = match.value
          if (PHOTO_BASE_URL_REGEX.matches(url) && url !in dimsByUrl) {
            dimsByUrl[url] = 0 to 0
          }
        }
      }

      val items =
        dimsByUrl.entries.mapIndexed { index, (baseUrl, dims) ->
          val (width, height) = dims
          val stableHash = (baseUrl.substringAfterLast('/').takeLast(16) + "_" + index)
          val id = "gp_${stableHash.hashCode().toUInt().toString(16)}"
          WallpaperItem(
            id = id,
            title = "$title #${index + 1}",
            sourceName = title,
            thumbUrl = "$baseUrl=w720-no",
            fullUrl = "$baseUrl=s0",
            width = width,
            height = height,
            category = "Google Photos",
            author = "Shared Album",
          )
        }

      return GooglePhotosAlbum(
        sourceUrl = sourceUrl,
        title = title,
        items = items,
        fetchedAtMillis = fetchedAtMillis,
      )
    }

    internal fun extractAlbumTitle(html: String): String {
      val ogRaw = OG_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
      val htmlRaw = HTML_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
      val cleaned =
        ogRaw
          ?.let { decodeHtmlEntities(it) }
          ?.substringBefore("·")
          ?.trim()
          ?.takeIf { it.isNotBlank() && !it.equals("Google Photos", ignoreCase = true) }
          ?: htmlRaw
            ?.let { decodeHtmlEntities(it) }
            ?.replace(Regex("\\s*-\\s*Google Photos\\s*$", RegexOption.IGNORE_CASE), "")
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals("Google Photos", ignoreCase = true) }
      return cleaned?.take(48) ?: "Google Photos Album"
    }

    private fun decodeHtmlEntities(input: String): String {
      return input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace(Regex("&#(\\d+);")) { m ->
          val code = m.groupValues[1].toIntOrNull()
          if (code != null && code in 32..0x10FFFF) {
            String(Character.toChars(code))
          } else {
            m.value
          }
        }
    }
  }
}
