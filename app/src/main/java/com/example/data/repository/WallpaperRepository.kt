package com.example.data.repository

import com.example.data.model.ResolutionFilter
import com.example.data.model.SortOrder
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.remote.NetworkModule
import com.example.data.remote.WallhavenDto
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class WallpaperPageResult(
  val items: List<WallpaperItem>,
  val hasMore: Boolean,
  val activeSource: String,
)

class WallpaperRepository {
  private val wallhavenApi = NetworkModule.wallhavenApi
  private val commonsApi = NetworkModule.wikimediaCommonsApi
  private val nasaApi = NetworkModule.nasaImagesApi

  private val itemCache = ConcurrentHashMap<String, WallpaperItem>()

  fun getCachedWallpaper(id: String): WallpaperItem? = itemCache[id]

  fun cacheWallpapers(items: List<WallpaperItem>) {
    items.forEach { itemCache[it.id] = it }
  }

  suspend fun fetchWallpapers(
    query: String,
    category: WallpaperCategory,
    resolutionFilter: ResolutionFilter,
    sortOrder: SortOrder,
    page: Int,
    randomSeed: String? = null,
  ): Result<WallpaperPageResult> =
    withContext(Dispatchers.IO) {
      val effectiveQuery =
        query.trim().ifBlank { category.query }.takeIf { it.isNotBlank() }

      // For Cosmos / Space, optionally enrich or fallback seamlessly with NASA 4K archive
      if (category == WallpaperCategory.COSMOS && query.isBlank() && page == 1) {
        val wallhavenResult =
          runCatching {
            fetchFromWallhaven(
              query = effectiveQuery,
              category = category,
              resolutionFilter = resolutionFilter,
              sortOrder = sortOrder,
              page = page,
              randomSeed = randomSeed,
            )
          }
        if (wallhavenResult.isSuccess && wallhavenResult.getOrThrow().items.isNotEmpty()) {
          val result = wallhavenResult.getOrThrow()
          cacheWallpapers(result.items)
          return@withContext Result.success(result)
        }
        val nasaResult = runCatching { fetchFromNasa("nebula galaxy cosmos", page) }
        if (nasaResult.isSuccess && nasaResult.getOrThrow().items.isNotEmpty()) {
          val result = nasaResult.getOrThrow()
          cacheWallpapers(result.items)
          return@withContext Result.success(result)
        }
      }

      // Primary: Wallhaven 4K API
      val wallhavenAttempt =
        runCatching {
          fetchFromWallhaven(
            query = effectiveQuery,
            category = category,
            resolutionFilter = resolutionFilter,
            sortOrder = sortOrder,
            page = page,
            randomSeed = randomSeed,
          )
        }

      if (wallhavenAttempt.isSuccess && wallhavenAttempt.getOrThrow().items.isNotEmpty()) {
        val result = wallhavenAttempt.getOrThrow()
        cacheWallpapers(result.items)
        return@withContext Result.success(result)
      }

      // Secondary resilient fallback: Wikimedia Commons High-Res Bitmaps (2560px+ / 4K+)
      val commonsAttempt =
        runCatching {
          val commonsQuery = query.trim().ifBlank { category.commonsQuery }
          fetchFromCommons(commonsQuery, category.label, page)
        }

      if (commonsAttempt.isSuccess && commonsAttempt.getOrThrow().items.isNotEmpty()) {
        val result = commonsAttempt.getOrThrow()
        cacheWallpapers(result.items)
        return@withContext Result.success(result)
      }

      // Tertiary fallback for any query: NASA High-Res Space Imagery
      val nasaAttempt =
        runCatching {
          val nasaQuery = query.trim().ifBlank { "earth space nebula" }
          fetchFromNasa(nasaQuery, page)
        }

      if (nasaAttempt.isSuccess && nasaAttempt.getOrThrow().items.isNotEmpty()) {
        val result = nasaAttempt.getOrThrow()
        cacheWallpapers(result.items)
        return@withContext Result.success(result)
      }

      val failure =
        wallhavenAttempt.exceptionOrNull()
          ?: commonsAttempt.exceptionOrNull()
          ?: nasaAttempt.exceptionOrNull()
          ?: IllegalStateException("Unable to load 4K wallpapers. Check your connection.")
      Result.failure(failure)
    }

  private suspend fun fetchFromWallhaven(
    query: String?,
    category: WallpaperCategory,
    resolutionFilter: ResolutionFilter,
    sortOrder: SortOrder,
    page: Int,
    randomSeed: String?,
  ): WallpaperPageResult {
    val response =
      wallhavenApi.searchWallpapers(
        query = query,
        categories = "110",
        purity = "100",
        atleast = resolutionFilter.atleast,
        ratios = resolutionFilter.ratios,
        sorting = sortOrder.apiValue,
        topRange = if (sortOrder == SortOrder.TOPLIST) "1M" else null,
        page = page,
        seed = if (sortOrder == SortOrder.RANDOM) randomSeed else null,
      )

    val items =
      response.data
        .filter { it.path.isNotBlank() }
        .map { dto -> dto.toWallpaperItem(category.label) }

    val hasMore = (response.meta?.currentPage ?: page) < (response.meta?.lastPage ?: page)
    return WallpaperPageResult(
      items = items,
      hasMore = hasMore,
      activeSource = "Wallhaven 4K",
    )
  }

  private fun WallhavenDto.toWallpaperItem(fallbackCategory: String): WallpaperItem {
    val thumb =
      thumbs?.large?.takeIf { it.isNotBlank() }
        ?: thumbs?.original?.takeIf { it.isNotBlank() }
        ?: path
    return WallpaperItem(
      id = "wh_$id",
      title = "4K ${category.replaceFirstChar { it.uppercase() }} #$id",
      sourceName = "Wallhaven",
      thumbUrl = thumb,
      fullUrl = path,
      width = dimensionX,
      height = dimensionY,
      fileSizeBytes = fileSize,
      category = fallbackCategory,
      colors = colors,
    )
  }

  private suspend fun fetchFromCommons(
    searchTerms: String,
    categoryLabel: String,
    page: Int,
  ): WallpaperPageResult {
    val offset = ((page - 1).coerceAtLeast(0)) * 24
    val response =
      commonsApi.searchHighResImages(
        search = "filetype:bitmap $searchTerms",
        limit = 30,
        offset = offset,
      )

    val pages = response.query?.pages?.values.orEmpty()
    val items =
      pages.mapNotNull { pageEntry ->
        val info = pageEntry.imageinfo?.firstOrNull() ?: return@mapNotNull null
        val mime = info.mime.orEmpty()
        if (!mime.startsWith("image/jpeg") && !mime.startsWith("image/png")) return@mapNotNull null
        if (maxOf(info.width, info.height) < 1920) return@mapNotNull null
        val cleanTitle =
          pageEntry.title
            .removePrefix("File:")
            .substringBeforeLast(".")
            .replace('_', ' ')
            .take(48)
        val artistRaw = info.extmetadata?.get("Artist")?.value.orEmpty()
        val artistClean =
          artistRaw.replace(Regex("<[^>]*>"), "").trim().take(40).takeIf { it.isNotBlank() }
        WallpaperItem(
          id = "wc_${pageEntry.pageid}",
          title = cleanTitle.ifBlank { "Commons Ultra HD" },
          sourceName = "Wikimedia Commons",
          thumbUrl = info.thumburl ?: info.url,
          fullUrl = info.url,
          width = info.width,
          height = info.height,
          fileSizeBytes = info.size,
          category = categoryLabel,
          author = artistClean,
        )
      }

    return WallpaperPageResult(
      items = items,
      hasMore = pages.size >= 24,
      activeSource = "Commons UHD",
    )
  }

  private suspend fun fetchFromNasa(query: String, page: Int): WallpaperPageResult =
    coroutineScope {
      val response = nasaApi.searchSpaceImages(query = query, page = page, pageSize = 18)
      val rawItems = response.collection?.items.orEmpty().take(16)

      val items =
        rawItems
          .map { item ->
            async {
              val meta = item.data.firstOrNull() ?: return@async null
              val previewUrl =
                item.links.firstOrNull { it.rel == "preview" }?.href
                  ?: return@async null
              val manifestUrls =
                if (item.href.isNotBlank()) {
                  runCatching { nasaApi.fetchAssetManifest(item.href) }.getOrNull().orEmpty()
                } else {
                  emptyList()
                }
              val fullUrl =
                manifestUrls.firstOrNull {
                  it.endsWith("~orig.jpg", ignoreCase = true) ||
                    it.endsWith("~large.jpg", ignoreCase = true)
                }
                  ?: manifestUrls.firstOrNull { it.endsWith(".jpg", ignoreCase = true) }
                  ?: previewUrl

              val safeFullUrl = fullUrl.replace("http://", "https://")
              val safePreviewUrl = previewUrl.replace("http://", "https://")

              WallpaperItem(
                id = "nasa_${meta.nasaId.ifBlank { item.hashCode().toString() }}",
                title = meta.title.take(54).ifBlank { "NASA Deep Space" },
                sourceName = "NASA Archive",
                thumbUrl = safePreviewUrl,
                fullUrl = safeFullUrl,
                width = 3840,
                height = 2160,
                category = "Cosmos",
                author = meta.photographer ?: meta.center,
              )
            }
          }
          .awaitAll()
          .filterNotNull()

      WallpaperPageResult(
        items = items,
        hasMore = rawItems.size >= 16,
        activeSource = "NASA 4K",
      )
    }
}
