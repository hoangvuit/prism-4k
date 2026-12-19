package com.example

import com.example.data.remote.GooglePhotosSharedAlbumClient
import java.io.ByteArrayInputStream
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GooglePhotosAlbumTest {

  @Test
  fun validateAlbumUrlAllowsValidGooglePhotosShareLinks() {
    assertEquals(
      "https://photos.app.goo.gl/YDm4syEpZbAb94MX8",
      GooglePhotosSharedAlbumClient.validateAlbumUrl("  https://photos.app.goo.gl/YDm4syEpZbAb94MX8  "),
    )
    assertEquals(
      "https://photos.google.com/share/AF1QipMK5VyPO3ymn9?key=abc123",
      GooglePhotosSharedAlbumClient.validateAlbumUrl(
        "https://photos.google.com/share/AF1QipMK5VyPO3ymn9?key=abc123",
      ),
    )
  }

  @Test
  fun validateAlbumUrlRejectsUnsafeOrUnrelatedUrls() {
    val rejected =
      listOf(
        "",
        "http://photos.app.goo.gl/YDm4syEpZbAb94MX8",
        "https://evil.example/YDm4syEpZbAb94MX8",
        "https://photos.app.goo.gl.evil.example/YDm4syEpZbAb94MX8",
        "https://photos.google.com/albums/not-a-share-link",
        "https://user:pass@photos.app.goo.gl/YDm4syEpZbAb94MX8",
        "https://photos.app.goo.gl:8443/YDm4syEpZbAb94MX8",
        "https://127.0.0.1/share/abc",
        "https://localhost/share/abc",
        "javascript:alert(1)",
        "https://photos.app.goo.gl/YDm4syEpZbAb94MX8\nHeader: x",
      )

    rejected.forEach { url ->
      assertNull("Expected URL to be rejected: $url", GooglePhotosSharedAlbumClient.validateAlbumUrl(url))
    }
  }

  @Test
  fun parseAlbumHtmlExtractsTitleDimensionsAndUniqueUrls() {
    val base1 = "https://lh3.googleusercontent.com/pw/AP1GczTestPhotoOne_12345"
    val base2 = "https://lh3.googleusercontent.com/pw/AP1GczTestPhotoTwo_67890"
    val html =
      """
      <html>
        <head>
          <meta property="og:title" content="Sony &amp; Xperia Wallpapers · Oct 12, 2008 – Dec 12, 2026">
          <title>Sony &amp; Xperia Wallpapers - Google Photos</title>
        </head>
        <body>
          <script>
            ["$base1",1080,2340,null],
            ["$base1",1080,2340,null],
            ["$base2",3840,2160,null],
            ["https://evil.example/pw/NotAllowed"]
          </script>
        </body>
      </html>
      """.trimIndent()

    val album = GooglePhotosSharedAlbumClient.parseAlbumHtml(
      sourceUrl = "https://photos.app.goo.gl/YDm4syEpZbAb94MX8",
      html = html,
      fetchedAtMillis = 1000L,
    )

    assertEquals("Sony & Xperia Wallpapers", album.title)
    assertEquals(2, album.items.size)
    assertEquals("$base1=w720-no", album.items[0].thumbUrl)
    assertEquals("$base1=s0", album.items[0].fullUrl)
    assertEquals(1080, album.items[0].width)
    assertEquals(2340, album.items[0].height)
    assertEquals(3840, album.items[1].width)
    assertEquals(2160, album.items[1].height)
  }

  @Test
  fun fetchAlbumBlocksRedirectOutsideAllowlist() = runTest {
    val client =
      OkHttpClient.Builder()
        .addInterceptor { chain ->
          Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(302)
            .message("Found")
            .header("Location", "http://127.0.0.1/internal")
            .body("".toResponseBody("text/plain".toMediaType()))
            .build()
        }
        .build()

    val albumClient = GooglePhotosSharedAlbumClient(baseClient = client)
    val result = albumClient.fetchAlbum("https://photos.app.goo.gl/YDm4syEpZbAb94MX8")

    assertTrue(result.isFailure)
    assertTrue(result.exceptionOrNull() is SecurityException)
  }

  @Test
  fun fetchAlbumFollowsValidGooglePhotosRedirectAndParses() = runTest {
    val photoBase = "https://lh3.googleusercontent.com/pw/AP1GczRedirectedPhoto"
    val client =
      OkHttpClient.Builder()
        .addInterceptor { chain ->
          val url = chain.request().url.toString()
          if (url.startsWith("https://photos.app.goo.gl/")) {
            Response.Builder()
              .request(chain.request())
              .protocol(Protocol.HTTP_1_1)
              .code(302)
              .message("Found")
              .header("Location", "https://photos.google.com/share/AF1QipValidShare?key=xyz")
              .body("".toResponseBody("text/plain".toMediaType()))
              .build()
          } else {
            val html = "<title>My Wallpapers - Google Photos</title>[\"$photoBase\",1440,3200]"
            Response.Builder()
              .request(chain.request())
              .protocol(Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .header("Content-Type", "text/html; charset=utf-8")
              .body(html.toResponseBody("text/html".toMediaType()))
              .build()
          }
        }
        .build()

    val albumClient = GooglePhotosSharedAlbumClient(baseClient = client)
    val result = albumClient.fetchAlbum("https://photos.app.goo.gl/YDm4syEpZbAb94MX8")

    assertTrue(result.isSuccess)
    val album = result.getOrNull()
    assertNotNull(album)
    assertEquals("My Wallpapers", album?.title)
    assertEquals(1, album?.items?.size)
  }

  @Test(expected = IOException::class)
  fun readLimitedBytesRejectsOversizedPayload() {
    val data = ByteArray(1024) { 65 }
    GooglePhotosSharedAlbumClient.readLimitedBytes(ByteArrayInputStream(data), maxBytes = 512)
  }

  @Test
  fun userPreferencesResolvesActiveAlbumAndFallsBackToFirst() {
    val a1 = com.example.data.preferences.GooglePhotosAlbumEntry(
      url = "https://photos.app.goo.gl/AlbumOne1111",
      title = "Album One",
    )
    val a2 = com.example.data.preferences.GooglePhotosAlbumEntry(
      url = "https://photos.app.goo.gl/AlbumTwo2222",
      title = "Album Two",
    )

    val withSecondActive =
      com.example.data.preferences.UserPreferences(
        googlePhotosAlbums = listOf(a1, a2),
        activeGooglePhotosAlbumUrl = a2.url,
      )
    assertEquals(a2, withSecondActive.activeGooglePhotosAlbum)
    assertEquals("Album Two", withSecondActive.googlePhotosAlbumTitle)

    val withStaleActive =
      com.example.data.preferences.UserPreferences(
        googlePhotosAlbums = listOf(a1, a2),
        activeGooglePhotosAlbumUrl = "https://photos.app.goo.gl/Missing9999",
      )
    assertEquals(a1, withStaleActive.activeGooglePhotosAlbum)
    assertEquals(a1.url, withStaleActive.googlePhotosAlbumUrl)
  }
}
