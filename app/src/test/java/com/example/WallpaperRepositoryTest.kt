package com.example

import com.example.data.model.ResolutionFilter
import com.example.data.model.SortOrder
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperSource
import com.example.data.remote.BingArchiveResponse
import com.example.data.remote.BingBackdropApi
import com.example.data.remote.BingImageDto
import com.example.data.remote.CommonsImageInfo
import com.example.data.remote.CommonsPage
import com.example.data.remote.CommonsQuery
import com.example.data.remote.CommonsResponse
import com.example.data.remote.NasaCollection
import com.example.data.remote.NasaData
import com.example.data.remote.NasaImagesApi
import com.example.data.remote.NasaItem
import com.example.data.remote.NasaLink
import com.example.data.remote.NasaSearchResponse
import com.example.data.remote.NexWallApi
import com.example.data.remote.NexWallCategoryDto
import com.example.data.remote.NexWallResponse
import com.example.data.remote.NexWallWallpaperDto
import com.example.data.remote.WallhavenApi
import com.example.data.remote.WallhavenDto
import com.example.data.remote.WallhavenMeta
import com.example.data.remote.WallhavenSearchResponse
import com.example.data.remote.WallhavenThumbs
import com.example.data.remote.WikimediaCommonsApi
import com.example.data.repository.WallpaperRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperRepositoryTest {

  private class FakeWallhavenApi(
    private val handler: (query: String?, categories: String, atleast: String?, ratios: String?, sorting: String, topRange: String?) -> WallhavenSearchResponse,
  ) : WallhavenApi {
    val recordedQueries = mutableListOf<String?>()
    val recordedAtleast = mutableListOf<String?>()
    val recordedRatios = mutableListOf<String?>()
    val recordedCategories = mutableListOf<String>()

    override suspend fun searchWallpapers(
      query: String?,
      categories: String,
      purity: String,
      atleast: String?,
      ratios: String?,
      sorting: String,
      topRange: String?,
      order: String,
      page: Int,
      seed: String?,
    ): WallhavenSearchResponse {
      recordedQueries.add(query)
      recordedAtleast.add(atleast)
      recordedRatios.add(ratios)
      recordedCategories.add(categories)
      return handler(query, categories, atleast, ratios, sorting, topRange)
    }
  }

  private class FakeCommonsApi(
    private val response: CommonsResponse,
  ) : WikimediaCommonsApi {
    override suspend fun searchHighResImages(
      action: String,
      generator: String,
      search: String,
      namespace: Int,
      limit: Int,
      offset: Int,
      prop: String,
      iiprop: String,
      thumbWidth: Int,
      format: String,
    ): CommonsResponse = response
  }

  private class FakeNasaApi : NasaImagesApi {
    var called = false

    override suspend fun searchSpaceImages(
      query: String,
      mediaType: String,
      page: Int,
      pageSize: Int,
    ): NasaSearchResponse {
      called = true
      return NasaSearchResponse(
        NasaCollection(
          listOf(
            NasaItem(
              href = "",
              data = listOf(NasaData("n1", "Carina Nebula")),
              links = listOf(NasaLink("https://example.com/nebula.jpg", "preview")),
            ),
          ),
        ),
      )
    }

    override suspend fun fetchAssetManifest(url: String): List<String> = emptyList()
  }

  private class FakeBingBackdropApi : BingBackdropApi {
    override suspend fun getUhdBackdrops(
      format: String,
      index: Int,
      count: Int,
      market: String,
      uhd: Int,
      uhdWidth: Int,
      uhdHeight: Int,
    ): BingArchiveResponse {
      return if (index == 0) {
        BingArchiveResponse(
          images =
            listOf(
              BingImageDto(
                startdate = "20261217",
                urlbase = "/th?id=OHR.DolomitesWinter",
                copyright = "Dolomites Peaks (© Photographer)",
                title = "Dolomites Winter",
              ),
            ),
        )
      } else {
        BingArchiveResponse(images = emptyList())
      }
    }
  }

  private class FakeNexWallApi(
    private val response: NexWallResponse = NexWallResponse(),
  ) : NexWallApi {
    val recordedSearches = mutableListOf<String?>()
    val recordedSorts = mutableListOf<String>()

    override suspend fun getDemoWallpapers(
      search: String?,
      sort: String,
      perPage: Int,
      type: String,
    ): NexWallResponse {
      recordedSearches.add(search)
      recordedSorts.add(sort)
      return response
    }
  }

  @Test
  fun categoryAndResolutionFiltersPassCorrectWallhavenParameters() = runTest {
    val wallhaven =
      FakeWallhavenApi { _, _, _, _, _, _ ->
        WallhavenSearchResponse(
          data =
            listOf(
              WallhavenDto(
                id = "abc",
                dimensionX = 3840,
                dimensionY = 2160,
                path = "https://example.com/full.jpg",
                thumbs = WallhavenThumbs(large = "https://example.com/thumb.jpg"),
              ),
            ),
          meta = WallhavenMeta(currentPage = 1, lastPage = 2, total = 24),
        )
      }
    val repo =
      WallpaperRepository(
        wallhavenApi = wallhaven,
        commonsApi = FakeCommonsApi(CommonsResponse()),
        nasaApi = FakeNasaApi(),
        bingBackdropApi = FakeBingBackdropApi(),
        nexWallApi = FakeNexWallApi(),
      )

    val result =
      repo.fetchWallpapers(
        query = "",
        category = WallpaperCategory.NATURE,
        resolutionFilter = ResolutionFilter.FOUR_K,
        sortOrder = SortOrder.TOPLIST,
        page = 1,
      )

    assertTrue(result.isSuccess)
    assertEquals("nature", wallhaven.recordedQueries.single())
    assertEquals("3840x2160", wallhaven.recordedAtleast.single())
    assertEquals("100", wallhaven.recordedCategories.single())
    assertEquals("4K UHD", result.getOrThrow().items.single().resolutionBadge)
  }

  @Test
  fun portraitFilterFallsBackTo1080x1920When1440x2560IsEmpty() = runTest {
    val wallhaven =
      FakeWallhavenApi { _, _, atleast, _, _, _ ->
        if (atleast == "1440x2560") {
          WallhavenSearchResponse(data = emptyList())
        } else {
          WallhavenSearchResponse(
            data =
              listOf(
                WallhavenDto(
                  id = "p1",
                  dimensionX = 1080,
                  dimensionY = 1920,
                  path = "https://example.com/p1.jpg",
                ),
              ),
          )
        }
      }
    val repo =
      WallpaperRepository(
        wallhavenApi = wallhaven,
        commonsApi = FakeCommonsApi(CommonsResponse()),
        nasaApi = FakeNasaApi(),
        bingBackdropApi = FakeBingBackdropApi(),
        nexWallApi = FakeNexWallApi(),
      )

    val result =
      repo.fetchWallpapers(
        query = "",
        category = WallpaperCategory.MINIMAL,
        resolutionFilter = ResolutionFilter.PORTRAIT_QHD,
        sortOrder = SortOrder.TOPLIST,
        page = 1,
      )

    assertTrue(result.isSuccess)
    assertEquals(listOf("1440x2560", "1080x1920"), wallhaven.recordedAtleast)
    assertEquals(listOf("portrait", "portrait"), wallhaven.recordedRatios)
    assertEquals(1, result.getOrThrow().items.size)
  }

  @Test
  fun commonsFallbackStrictlyRespectsResolutionAndOrientationFilters() = runTest {
    val failingWallhaven = FakeWallhavenApi { _, _, _, _, _, _ -> error("HTTP 429") }
    val commons =
      FakeCommonsApi(
        CommonsResponse(
          query =
            CommonsQuery(
              pages =
                mapOf(
                  "1" to
                    CommonsPage(
                      pageid = 1L,
                      title = "File:Small_Photo.jpg",
                      imageinfo =
                        listOf(
                          CommonsImageInfo(
                            url = "https://example.com/small.jpg",
                            width = 1920,
                            height = 1080,
                            mime = "image/jpeg",
                          ),
                        ),
                    ),
                  "2" to
                    CommonsPage(
                      pageid = 2L,
                      title = "File:True_4K_Landscape.jpg",
                      imageinfo =
                        listOf(
                          CommonsImageInfo(
                            url = "https://example.com/4k.jpg",
                            width = 4096,
                            height = 2304,
                            mime = "image/jpeg",
                          ),
                        ),
                    ),
                  "3" to
                    CommonsPage(
                      pageid = 3L,
                      title = "File:Portrait_Tower.jpg",
                      imageinfo =
                        listOf(
                          CommonsImageInfo(
                            url = "https://example.com/portrait.jpg",
                            width = 2160,
                            height = 3840,
                            mime = "image/jpeg",
                          ),
                        ),
                    ),
                ),
            ),
        ),
      )
    val nasa = FakeNasaApi()
    val repo =
      WallpaperRepository(
        wallhavenApi = failingWallhaven,
        commonsApi = commons,
        nasaApi = nasa,
        bingBackdropApi = FakeBingBackdropApi(),
        nexWallApi = FakeNexWallApi(),
      )

    val fourKResult =
      repo.fetchWallpapers(
        query = "",
        category = WallpaperCategory.ARCHITECTURE,
        resolutionFilter = ResolutionFilter.FOUR_K,
        sortOrder = SortOrder.TOPLIST,
        page = 1,
      )
    assertTrue(fourKResult.isSuccess)
    assertEquals(2, fourKResult.getOrThrow().items.size)
    assertTrue(fourKResult.getOrThrow().items.none { it.id == "wc_1" })

    val portraitResult =
      repo.fetchWallpapers(
        query = "",
        category = WallpaperCategory.ARCHITECTURE,
        resolutionFilter = ResolutionFilter.PORTRAIT_QHD,
        sortOrder = SortOrder.TOPLIST,
        page = 1,
      )
    assertTrue(portraitResult.isSuccess)
    assertEquals(listOf("wc_3"), portraitResult.getOrThrow().items.map { it.id })
    assertEquals(false, nasa.called)
  }

  @Test
  fun backdropsSourceReturnsUhdAndPortraitUrls() = runTest {
    val repo =
      WallpaperRepository(
        wallhavenApi = FakeWallhavenApi { _, _, _, _, _, _ -> WallhavenSearchResponse() },
        commonsApi = FakeCommonsApi(CommonsResponse()),
        nasaApi = FakeNasaApi(),
        bingBackdropApi = FakeBingBackdropApi(),
        nexWallApi = FakeNexWallApi(),
      )

    val uhd =
      repo.fetchWallpapers(
        query = "",
        category = WallpaperCategory.FEATURED,
        resolutionFilter = ResolutionFilter.FOUR_K,
        sortOrder = SortOrder.TOPLIST,
        source = WallpaperSource.BACKDROPS,
        page = 1,
      )
    assertTrue(uhd.isSuccess)
    assertEquals("https://www.bing.com/th?id=OHR.DolomitesWinter_UHD.jpg", uhd.getOrThrow().items.single().fullUrl)

    val portrait =
      repo.fetchWallpapers(
        query = "",
        category = WallpaperCategory.FEATURED,
        resolutionFilter = ResolutionFilter.PORTRAIT_QHD,
        sortOrder = SortOrder.TOPLIST,
        source = WallpaperSource.BACKDROPS,
        page = 1,
      )
    assertTrue(portrait.isSuccess)
    assertEquals("https://www.bing.com/th?id=OHR.DolomitesWinter_1080x1920.jpg", portrait.getOrThrow().items.single().fullUrl)
  }

  @Test
  fun nexWallSourceMapsTagsResolutionAndSizeCorrectly() = runTest {
    val nexWall =
      FakeNexWallApi(
        NexWallResponse(
          demo = true,
          data =
            listOf(
              NexWallWallpaperDto(
                id = 12042L,
                imageUrl = "https://img.kodnextech.com/wallpapers/tulip.jpg",
                thumbnailUrl = "https://img.kodnextech.com/thumbnails/tulip-thumb.webp",
                tags = "neon flower, red tulip, amoled",
                width = 1440,
                height = 2565,
                fileSizeKb = 175L,
                category = NexWallCategoryDto(id = 1, name = "AMOLED & OLED"),
              ),
              NexWallWallpaperDto(
                id = 999L,
                imageUrl = "https://img.kodnextech.com/wallpapers/paid.jpg",
                isPremium = true,
                width = 1440,
                height = 2560,
              ),
            ),
        ),
      )

    val repo =
      WallpaperRepository(
        wallhavenApi = FakeWallhavenApi { _, _, _, _, _, _ -> WallhavenSearchResponse() },
        commonsApi = FakeCommonsApi(CommonsResponse()),
        nasaApi = FakeNasaApi(),
        bingBackdropApi = FakeBingBackdropApi(),
        nexWallApi = nexWall,
      )

    val result =
      repo.fetchWallpapers(
        query = "",
        category = WallpaperCategory.AMOLED,
        resolutionFilter = ResolutionFilter.PORTRAIT_QHD,
        sortOrder = SortOrder.LATEST,
        source = WallpaperSource.NEXWALL,
        page = 1,
      )

    assertTrue(result.isSuccess)
    assertEquals(listOf("amoled"), nexWall.recordedSearches)
    assertEquals(listOf("newest"), nexWall.recordedSorts)
    val item = result.getOrThrow().items.single()
    assertEquals("nw_12042", item.id)
    assertEquals("Neon Flower • Red Tulip", item.title)
    assertEquals("NexWall", item.sourceName)
    assertEquals(175L * 1024L, item.fileSizeBytes)
    assertEquals("2K QHD", item.resolutionBadge)
  }
}
