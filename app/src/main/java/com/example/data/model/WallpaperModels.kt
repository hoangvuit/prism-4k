package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class WallpaperCropSpec(
  val normLeft: Float,
  val normTop: Float,
  val normRight: Float,
  val normBottom: Float,
)

@Immutable
data class WallpaperItem(
  val id: String,
  val title: String,
  val sourceName: String,
  val thumbUrl: String,
  val fullUrl: String,
  val width: Int,
  val height: Int,
  val fileSizeBytes: Long = 0L,
  val category: String = "Photography",
  val colors: List<String> = emptyList(),
  val author: String? = null,
) {
  val aspectRatio: Float
    get() =
      if (width > 0 && height > 0) {
        (width.toFloat() / height.toFloat()).coerceIn(0.45f, 2.2f)
      } else {
        0.75f
      }

  val dimensionsLabel: String
    get() = if (width > 0 && height > 0) "$width × $height" else "Ultra HD"

  val resolutionBadge: String
    get() {
      val maxDim = maxOf(width, height)
      return when {
        maxDim >= 5120 -> "5K+"
        maxDim >= 3840 || (width.toLong() * height.toLong() >= 8_000_000L) -> "4K UHD"
        maxDim >= 2560 -> "2K QHD"
        else -> "HD+"
      }
    }

  val formattedFileSize: String
    get() =
      when {
        fileSizeBytes <= 0L -> "Original"
        fileSizeBytes >= 1_048_576L ->
          String.format("%.1f MB", fileSizeBytes / 1_048_576f)
        else -> "${(fileSizeBytes / 1024L).coerceAtLeast(1L)} KB"
      }

  fun matchesResolution(filter: ResolutionFilter): Boolean {
    if (width <= 0 || height <= 0) return true
    return when (filter) {
      ResolutionFilter.FOUR_K -> maxOf(width, height) >= 3840 && minOf(width, height) >= 2160
      ResolutionFilter.QHD -> maxOf(width, height) >= 2560 && minOf(width, height) >= 1440
      ResolutionFilter.PORTRAIT_QHD -> height > width && height >= 1920
    }
  }
}

enum class WallpaperSource(val label: String) {
  AUTO("All Sources"),
  BACKDROPS("Backdrops UHD"),
  WALLHAVEN("Wallhaven"),
  COMMONS("Commons UHD"),
  GOOGLE_PHOTOS("Google Photos"),
}

enum class WallpaperCategory(
  val label: String,
  val query: String,
  val commonsQuery: String,
) {
  FEATURED("All 4K", "", "landscape mountain sunset"),
  NATURE("Nature", "nature", "mountain forest valley"),
  COSMOS("Cosmos", "space", "nebula galaxy stars"),
  MINIMAL("Minimal", "minimalism", "minimalist geometric abstract"),
  ARCHITECTURE("Architecture", "architecture", "modern architecture skyscraper"),
  NEON("Neon Night", "cyberpunk", "neon night city lights"),
  OCEAN("Ocean", "ocean", "ocean waves coastline"),
  AMOLED("Dark Studio", "dark", "night sky aurora dark"),
}

enum class ResolutionFilter(
  val label: String,
  val shortLabel: String,
  val atleast: String?,
  val ratios: String?,
) {
  FOUR_K("4K UHD (3840×2160+)", "4K UHD+", "3840x2160", null),
  PORTRAIT_QHD("Phone Portrait (9:16)", "9:16 Phone", "1440x2560", "portrait"),
  QHD("2K QHD (2560×1440+)", "2K QHD+", "2560x1440", null),
}

enum class SortOrder(val label: String, val apiValue: String) {
  TOPLIST("Top 4K", "toplist"),
  VIEWS("Most Viewed", "views"),
  FAVORITES("Most Saved", "favorites"),
  LATEST("Latest", "date_added"),
  RANDOM("Shuffle", "random"),
}

enum class WallpaperTarget(val label: String) {
  HOME("Home Screen"),
  LOCK("Lock Screen"),
  BOTH("Home & Lock Screens"),
}

enum class CropMode(val label: String, val subtitle: String) {
  CENTER_CROP("Fit Screen", "Applies your exact centered or panned preview framing"),
  FULL_FRAME("Full 4K Frame", "Keep full wide image for launcher parallax scrolling"),
}

enum class GalleryLayoutMode(val label: String, val shortLabel: String, val subtitle: String) {
  SHOWCASE_1COL("1-Column Showcase", "1 Col", "Large immersive thumbnails"),
  MASONRY_2COL("2-Column Masonry", "2 Col", "Balanced studio grid"),
  COMPACT_3COL("3-Column Compact", "3 Col", "High-density gallery wall"),
}
