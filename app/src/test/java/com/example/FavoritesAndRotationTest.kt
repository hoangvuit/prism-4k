package com.example

import com.example.data.model.WallpaperItem
import com.example.data.model.sanitizeFavoriteDocId
import com.example.data.model.toFavoriteCreateMap
import com.example.data.wallpaper.WallpaperRotationWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesAndRotationTest {

  private fun sampleItem(id: String, title: String = "Sample 4K") =
    WallpaperItem(
      id = id,
      title = title,
      sourceName = "Wallhaven",
      thumbUrl = "https://example.com/$id-thumb.jpg",
      fullUrl = "https://example.com/$id-full.jpg",
      width = 3840,
      height = 2160,
      category = "Nature",
      colors = listOf("#112233"),
    )

  @Test
  fun sanitizeFavoriteDocIdProducesRulesCompatibleIdentifier() {
    val sanitized = sanitizeFavoriteDocId("bd_2026/12:17?foo=bar")
    assertTrue(sanitized.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
    assertTrue(sanitized.length in 1..128)
  }

  @Test
  fun toFavoriteCreateMapExcludesDocumentIdAndEnforcesBounds() {
    val longTitle = "A".repeat(220)
    val map = sampleItem(id = "wh_99", title = longTitle).toFavoriteCreateMap("alice_uid")

    assertFalse(map.containsKey("id"))
    assertEquals("alice_uid", map["userId"])
    assertEquals("wh_99", map["wallpaperId"])
    assertEquals(160, (map["title"] as String).length)
    assertTrue(map.containsKey("createdAt"))
    assertTrue(map.containsKey("updatedAt"))
  }

  @Test
  fun pickNextWallpaperCyclesWithoutImmediateRepeat() {
    val items = listOf(sampleItem("wp_1"), sampleItem("wp_2"), sampleItem("wp_3"))

    assertEquals("wp_1", WallpaperRotationWorker.pickNextWallpaper(items, null).id)
    assertEquals("wp_2", WallpaperRotationWorker.pickNextWallpaper(items, "wp_1").id)
    assertEquals("wp_3", WallpaperRotationWorker.pickNextWallpaper(items, "wp_2").id)
    assertEquals("wp_1", WallpaperRotationWorker.pickNextWallpaper(items, "wp_3").id)
    assertEquals("wp_1", WallpaperRotationWorker.pickNextWallpaper(listOf(items.first()), "wp_1").id)
  }
}
