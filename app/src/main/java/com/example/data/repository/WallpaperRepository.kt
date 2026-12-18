package com.example.data.repository

import com.example.data.model.ResolutionFilter
import com.example.data.model.SortOrder
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperSource
import com.example.data.remote.BingBackdropApi
import com.example.data.remote.NasaImagesApi
import com.example.data.remote.NetworkModule
import com.example.data.remote.NexWallApi
import com.example.data.remote.NexWallWallpaperDto
import com.example.data.remote.WallhavenApi
import com.example.data.remote.WallhavenDto
import com.example.data.remote.WikimediaCommonsApi
import java.util.Locale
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

class WallpaperRepository(
  private val wallhavenApi: WallhavenApi = NetworkModule.wallhavenApi,
  private val commonsApi: WikimediaCommonsApi = NetworkModule.wikimediaCommonsApi,
  private val nasaApi: NasaImagesApi = NetworkModule.nasaImagesApi,
  private val bingBackdropApi: BingBackdropApi = NetworkModule.bingBackdropApi,
  private val nexWallApi: NexWallApi = NetworkModule.nexWallApi,
) {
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
    source: WallpaperSource = WallpaperSource.AUTO,
    page: Int,
    randomSeed: String? = null,
  ): Result<WallpaperPageResult> =
    withContext(Dispatchers.IO) {
      val trimmedQuery = query.trim()
      val isCustomSearch = trimmedQuery.isNotEmpty()
      val wallhavenQuery = trimmedQuery.ifBlank { category.query }.takeIf { it.isNotBlank() }

      when (source) {

        WallpaperSource.BACKDROPS -> {
          val attempt =
            runCatching {
              fetchFromBingBackdrops(trimmedQuery, category, resolutionFilter, sortOrder, page)
            }
          return@withContext attempt.onSuccess { cacheWallpapers(it.items) }
        }

        WallpaperSource.WALLHAVEN -> {
          val attempt =
            runCatching {
              fetchFromWallhaven(
                query = wallhavenQuery,
                isCustomSearch = isCustomSearch,
                category = category,
                resolutionFilter = resolutionFilter,
                sortOrder = sortOrder,
                page = page,
                randomSeed = randomSeed,
              )
            }
          return@withContext attempt.onSuccess { cacheWallpapers(it.items) }
        }

        WallpaperSource.NEXWALL -> {
          val attempt =
            runCatching {
              fetchFromNexWall(
                customQuery = trimmedQuery,
                category = category,
                resolutionFilter = resolutionFilter,
                sortOrder = sortOrder,
                page = page,
                strictResolution = false,
              )
            }
          return@withContext attempt.onSuccess { cacheWallpapers(it.items) }
        }

        WallpaperSource.COMMONS -> {
          val attempt =
            runCatching {
              val baseTerms = trimmedQuery.ifBlank { category.commonsQuery }
              fetchFromCommons(baseTerms, category.label, resolutionFilter, sortOrder, page)
            }
          return@withContext attempt.onSuccess { cacheWallpapers(it.items) }
        }

        WallpaperSource.AUTO -> Unit
      }

      // AUTO mode:
      // 1) Wallhaven 4K API
      val wallhavenAttempt =
        runCatching {
          fetchFromWallhaven(
            query = wallhavenQuery,
            isCustomSearch = isCustomSearch,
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

      // 3) Bing UHD Backdrops (3840x2160 daily curated backdrops, zero key) when Featured or matching
      if (page == 1 && !isCustomSearch && (category == WallpaperCategory.FEATURED || category == WallpaperCategory.NATURE)) {
        val backdropsAttempt =
          runCatching {
            fetchFromBingBackdrops(trimmedQuery, category, resolutionFilter, sortOrder, page)
          }
        if (backdropsAttempt.isSuccess && backdropsAttempt.getOrThrow().items.isNotEmpty()) {
          val result = backdropsAttempt.getOrThrow()
          cacheWallpapers(result.items)
          return@withContext Result.success(result)
        }
      }

      // 4) Wikimedia Commons High-Res Bitmaps strictly matching category & resolutionFilter
      val commonsAttempt =
        runCatching {
          val baseTerms = trimmedQuery.ifBlank { category.commonsQuery }
          fetchFromCommons(
            searchTerms = baseTerms,
            categoryLabel = category.label,
            resolutionFilter = resolutionFilter,
            sortOrder = sortOrder,
            page = page,
          )
        }
      if (commonsAttempt.isSuccess && commonsAttempt.getOrThrow().items.isNotEmpty()) {
        val result = commonsAttempt.getOrThrow()
        cacheWallpapers(result.items)
        return@withContext Result.success(result)
      }

      // 5) NexWall Portrait Fallback (for Phone Portrait filter or when other sources yield nothing)
      val nexWallAttempt =
        if (page == 1 && resolutionFilter == ResolutionFilter.PORTRAIT_QHD) {
          runCatching {
            fetchFromNexWall(
              customQuery = trimmedQuery,
              category = category,
              resolutionFilter = resolutionFilter,
              sortOrder = sortOrder,
              page = page,
              strictResolution = true,
            )
          }
        } else {
          null
        }
      if (nexWallAttempt?.isSuccess == true && nexWallAttempt.getOrThrow().items.isNotEmpty()) {
        val result = nexWallAttempt.getOrThrow()
        cacheWallpapers(result.items)
        return@withContext Result.success(result)
      }

      // 6) NASA High-Res Space Imagery (for Cosmos or explicit space queries)
      val isSpaceContext =
        category == WallpaperCategory.COSMOS ||
          trimmedQuery.contains("space", ignoreCase = true) ||
          trimmedQuery.contains("galaxy", ignoreCase = true) ||
          trimmedQuery.contains("nebula", ignoreCase = true) ||
          trimmedQuery.contains("planet", ignoreCase = true) ||
          trimmedQuery.contains("nasa", ignoreCase = true)

      if (isSpaceContext && resolutionFilter != ResolutionFilter.PORTRAIT_QHD) {
        val nasaAttempt =
          runCatching {
            val nasaQuery = trimmedQuery.ifBlank { "nebula galaxy cosmos" }
            fetchFromNasa(nasaQuery, page)
          }
        if (nasaAttempt.isSuccess && nasaAttempt.getOrThrow().items.isNotEmpty()) {
          val result = nasaAttempt.getOrThrow()
          cacheWallpapers(result.items)
          return@withContext Result.success(result)
        }
      }

      val failure =
        wallhavenAttempt.exceptionOrNull()
          ?: commonsAttempt.exceptionOrNull()
          ?: nexWallAttempt?.exceptionOrNull()
          ?: IllegalStateException(
            "No ${resolutionFilter.shortLabel} wallpapers found for this filter. Try switching to 2K QHD+ or another category.",
          )
      Result.failure(failure)
    }

  private suspend fun fetchFromNexWall(
    customQuery: String,
    category: WallpaperCategory,
    resolutionFilter: ResolutionFilter,
    sortOrder: SortOrder,
    page: Int,
    strictResolution: Boolean,
  ): WallpaperPageResult {
    if (page > 1) {
      return WallpaperPageResult(
        items = emptyList(),
        hasMore = false,
        activeSource = "NexWall",
      )
    }

    val searchParam =
      customQuery.ifBlank {
        when (category) {
          WallpaperCategory.FEATURED -> ""
          WallpaperCategory.MINIMAL -> "minimal"
          WallpaperCategory.NEON -> "neon"
          WallpaperCategory.AMOLED -> "amoled"
          else -> category.query
        }
      }.takeIf { it.isNotBlank() }

    val sortParam =
      when (sortOrder) {
        SortOrder.LATEST -> "newest"
        SortOrder.RANDOM -> "random"
        SortOrder.TOPLIST,
        SortOrder.VIEWS,
        SortOrder.FAVORITES -> "popular"
      }

    var response =
      nexWallApi.getDemoWallpapers(
        search = searchParam,
        sort = sortParam,
        perPage = 10,
        type = "image",
      )

    if (response.data.isEmpty() && searchParam != null) {
      response =
        nexWallApi.getDemoWallpapers(
          search = null,
          sort = sortParam,
          perPage = 10,
          type = "image",
        )
    }

    val mapped =
      response.data
        .filter { !it.isPremium && it.type == "image" && it.imageUrl.isNotBlank() }
        .map { it.toWallpaperItem(category.label) }

    val filtered =
      if (strictResolution) {
        mapped.filter { it.matchesResolution(resolutionFilter) }
      } else {
        val exact = mapped.filter { it.matchesResolution(resolutionFilter) }
        exact.ifEmpty { mapped.sortedByDescending { it.width.toLong() * it.height.toLong() } }
      }

    return WallpaperPageResult(
      items = filtered,
      hasMore = response.currentPage < response.lastPage,
      activeSource = "NexWall",
    )
  }

  private fun NexWallWallpaperDto.toWallpaperItem(fallbackCategory: String): WallpaperItem {
    val categoryName = category?.name?.takeIf { it.isNotBlank() } ?: fallbackCategory
    val tagSummary =
      tags
        .split(',')
        .map { it.trim() }
        .filter {
          it.isNotBlank() &&
            !it.equals("4k", ignoreCase = true) &&
            !it.equals("wallpaper", ignoreCase = true)
        }
        .take(2)
        .joinToString(" • ") { tag ->
          tag.split(' ').filter { it.isNotBlank() }.joinToString(" ") { word ->
            word.replaceFirstChar { ch ->
              if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }
          }
        }
    val displayTitle =
      when {
        tagSummary.isNotBlank() -> tagSummary
        categoryName.isNotBlank() -> "$categoryName #$id"
        else -> "NexWall #$id"
      }.take(52)

    return WallpaperItem(
      id = "nw_$id",
      title = displayTitle,
      sourceName = "NexWall",
      thumbUrl = thumbnailUrl.ifBlank { imageUrl },
      fullUrl = imageUrl,
      width = width.takeIf { it > 0 } ?: 1440,
      height = height.takeIf { it > 0 } ?: 2560,
      fileSizeBytes = (fileSizeKb.coerceAtLeast(0L)) * 1024L,
      category = categoryName,
    )
  }

  private suspend fun fetchFromBingBackdrops(
    customQuery: String,
    category: WallpaperCategory,
    resolutionFilter: ResolutionFilter,
    sortOrder: SortOrder,
    page: Int,
  ): WallpaperPageResult =
    coroutineScope {
      if (page > 1) {
        return@coroutineScope WallpaperPageResult(
          items = emptyList(),
          hasMore = false,
          activeSource = "Backdrops UHD",
        )
      }

      val batch1 = async { bingBackdropApi.getUhdBackdrops(index = 0, count = 8) }
      val batch2 = async { runCatching { bingBackdropApi.getUhdBackdrops(index = 8, count = 8) }.getOrNull() }
      val combined = (batch1.await().images + batch2.await()?.images.orEmpty()).distinctBy { it.urlbase }

      val mapped =
        combined.mapNotNull { img ->
          if (img.urlbase.isBlank()) return@mapNotNull null
          val isPortrait = resolutionFilter == ResolutionFilter.PORTRAIT_QHD
          val fullUrl =
            if (isPortrait) {
              "https://www.bing.com${img.urlbase}_1080x1920.jpg"
            } else {
              "https://www.bing.com${img.urlbase}_UHD.jpg"
            }
          val thumbUrl =
            if (isPortrait) {
              "https://www.bing.com${img.urlbase}_720x1280.jpg"
            } else {
              "https://www.bing.com${img.urlbase}_1920x1080.jpg"
            }

          val cleanTitle = img.title.ifBlank { img.copyright.substringBefore("(").trim() }.take(52)
          val author =
            img.copyright
              .substringAfter("(", "")
              .substringBefore(")", "")
              .trim()
              .takeIf { it.isNotBlank() }

          WallpaperItem(
            id = "bd_${img.startdate}_${img.urlbase.hashCode()}",
            title = cleanTitle.ifBlank { "UHD Daily Backdrop" },
            sourceName = "Backdrops UHD",
            thumbUrl = thumbUrl,
            fullUrl = fullUrl,
            width = if (isPortrait) 1080 else 3840,
            height = if (isPortrait) 1920 else 2160,
            category = category.label,
            author = author,
          )
        }

      val filterTerm = customQuery.ifBlank { category.query }
      val filtered =
        if (filterTerm.isBlank() || category == WallpaperCategory.FEATURED && customQuery.isBlank()) {
          mapped
        } else {
          val matches =
            mapped.filter {
              it.title.contains(filterTerm, ignoreCase = true) ||
                (it.author?.contains(filterTerm, ignoreCase = true) == true)
            }
          matches.ifEmpty { mapped }
        }

      val sorted = if (sortOrder == SortOrder.RANDOM) filtered.shuffled() else filtered
      WallpaperPageResult(
        items = sorted,
        hasMore = false,
        activeSource = "Backdrops UHD",
      )
    }

  private suspend fun fetchFromWallhaven(
    query: String?,
    isCustomSearch: Boolean,
    category: WallpaperCategory,
    resolutionFilter: ResolutionFilter,
    sortOrder: SortOrder,
    page: Int,
    randomSeed: String?,
  ): WallpaperPageResult {
    val categoriesParam = if (isCustomSearch) "110" else "100"
    val topRangeParam = if (sortOrder == SortOrder.TOPLIST) "1y" else null
    val seedParam = if (sortOrder == SortOrder.RANDOM) randomSeed else null

    var response =
      wallhavenApi.searchWallpapers(
        query = query,
        categories = categoriesParam,
        purity = "100",
        atleast = resolutionFilter.atleast,
        ratios = resolutionFilter.ratios,
        sorting = sortOrder.apiValue,
        topRange = topRangeParam,
        page = page,
        seed = seedParam,
      )

    if (response.data.isEmpty() && resolutionFilter == ResolutionFilter.PORTRAIT_QHD) {
      response =
        wallhavenApi.searchWallpapers(
          query = query,
          categories = categoriesParam,
          purity = "100",
          atleast = "1080x1920",
          ratios = "portrait",
          sorting = sortOrder.apiValue,
          topRange = topRangeParam,
          page = page,
          seed = seedParam,
        )
    }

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
    resolutionFilter: ResolutionFilter,
    sortOrder: SortOrder,
    page: Int,
  ): WallpaperPageResult {
    val offset = ((page - 1).coerceAtLeast(0)) * 50
    val cirusDimensionHint =
      when (resolutionFilter) {
        ResolutionFilter.FOUR_K -> "filewidth:>3800 fileheight:>2100"
        ResolutionFilter.QHD -> "filewidth:>2500 fileheight:>1400"
        ResolutionFilter.PORTRAIT_QHD -> "fileheight:>1900 portrait"
      }

    var response =
      commonsApi.searchHighResImages(
        search = "filetype:bitmap $cirusDimensionHint $searchTerms",
        limit = 50,
        offset = offset,
      )

    var items = mapAndFilterCommonsPages(response.query?.pages?.values.orEmpty(), categoryLabel, resolutionFilter)

    if (items.size < 4) {
      val fallbackHint =
        when (resolutionFilter) {
          ResolutionFilter.PORTRAIT_QHD -> "$searchTerms vertical"
          else -> searchTerms
        }
      response =
        commonsApi.searchHighResImages(
          search = "filetype:bitmap $fallbackHint",
          limit = 50,
          offset = offset,
        )
      items = mapAndFilterCommonsPages(response.query?.pages?.values.orEmpty(), categoryLabel, resolutionFilter)
    }

    val sortedItems =
      when (sortOrder) {
        SortOrder.TOPLIST,
        SortOrder.VIEWS,
        SortOrder.FAVORITES, -> items.sortedByDescending { it.width.toLong() * it.height.toLong() }
        SortOrder.LATEST -> items.sortedByDescending { it.id }
        SortOrder.RANDOM -> items.shuffled()
      }

    return WallpaperPageResult(
      items = sortedItems,
      hasMore = (response.query?.pages?.size ?: 0) >= 40,
      activeSource = "Commons UHD",
    )
  }

  private fun mapAndFilterCommonsPages(
    pages: Collection<com.example.data.remote.CommonsPage>,
    categoryLabel: String,
    resolutionFilter: ResolutionFilter,
  ): List<WallpaperItem> {
    return pages.mapNotNull { pageEntry ->
      val info = pageEntry.imageinfo?.firstOrNull() ?: return@mapNotNull null
      val mime = info.mime.orEmpty()
      if (!mime.startsWith("image/jpeg") && !mime.startsWith("image/png")) return@mapNotNull null
      if (info.url.isBlank()) return@mapNotNull null

      val cleanTitle =
        pageEntry.title
          .removePrefix("File:")
          .substringBeforeLast(".")
          .replace('_', ' ')
          .take(48)

      val item =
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
        )

      if (!item.matchesResolution(resolutionFilter)) return@mapNotNull null
      item
    }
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
