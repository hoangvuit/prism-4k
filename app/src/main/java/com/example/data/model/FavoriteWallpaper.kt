package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class FavoriteWallpaper(
  @DocumentId val id: String = "",
  val userId: String = "",
  val wallpaperId: String = "",
  val title: String = "",
  val sourceName: String = "",
  val thumbUrl: String = "",
  val fullUrl: String = "",
  val width: Int = 0,
  val height: Int = 0,
  val fileSizeBytes: Long = 0L,
  val category: String = "Photography",
  val colors: List<String> = emptyList(),
  val author: String? = null,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toWallpaperItem(): WallpaperItem =
    WallpaperItem(
      id = wallpaperId.ifBlank { id },
      title = title.ifBlank { "4K Wallpaper" },
      sourceName = sourceName.ifBlank { "Prism 4K" },
      thumbUrl = thumbUrl,
      fullUrl = fullUrl,
      width = width,
      height = height,
      fileSizeBytes = fileSizeBytes,
      category = category.ifBlank { "Photography" },
      colors = colors,
      author = author,
    )
}

fun sanitizeFavoriteDocId(wallpaperId: String): String {
  val sanitized = wallpaperId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
  return sanitized.ifBlank { "fav_${wallpaperId.hashCode().toUInt()}" }
}

fun WallpaperItem.toFavoriteCreateMap(userId: String): Map<String, Any?> =
  buildMap<String, Any?> {
    put("userId", userId)
    put("wallpaperId", id.take(128).ifBlank { "wp_${fullUrl.hashCode().toUInt()}" })
    put("title", title.trim().take(160).ifBlank { "4K Wallpaper" })
    put("sourceName", sourceName.trim().take(80).ifBlank { "Prism 4K" })
    put("thumbUrl", thumbUrl.trim().take(2048))
    put("fullUrl", fullUrl.trim().take(2048))
    put("width", width.coerceIn(0, 20_000))
    put("height", height.coerceIn(0, 20_000))
    put("fileSizeBytes", fileSizeBytes.coerceAtLeast(0L))
    put("category", category.trim().take(80).ifBlank { "Photography" })
    put("colors", colors.take(16))
    val cleanAuthor = author?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
    if (cleanAuthor != null) {
      put("author", cleanAuthor)
    }
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }

fun WallpaperItem.toFavoriteUpdateMap(): Map<String, Any?> =
  buildMap<String, Any?> {
    put("title", title.trim().take(160).ifBlank { "4K Wallpaper" })
    put("sourceName", sourceName.trim().take(80).ifBlank { "Prism 4K" })
    put("thumbUrl", thumbUrl.trim().take(2048))
    put("fullUrl", fullUrl.trim().take(2048))
    put("width", width.coerceIn(0, 20_000))
    put("height", height.coerceIn(0, 20_000))
    put("fileSizeBytes", fileSizeBytes.coerceAtLeast(0L))
    put("category", category.trim().take(80).ifBlank { "Photography" })
    put("colors", colors.take(16))
    val cleanAuthor = author?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
    put("author", cleanAuthor)
    put("updatedAt", FieldValue.serverTimestamp())
  }
