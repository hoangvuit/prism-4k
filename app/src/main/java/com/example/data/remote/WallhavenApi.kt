package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class WallhavenSearchResponse(
  val data: List<WallhavenDto> = emptyList(),
  val meta: WallhavenMeta? = null,
)

@JsonClass(generateAdapter = true)
data class WallhavenMeta(
  @Json(name = "current_page") val currentPage: Int = 1,
  @Json(name = "last_page") val lastPage: Int = 1,
  val total: Int = 0,
)

@JsonClass(generateAdapter = true)
data class WallhavenDto(
  val id: String,
  val url: String = "",
  val category: String = "general",
  val purity: String = "sfw",
  @Json(name = "dimension_x") val dimensionX: Int = 3840,
  @Json(name = "dimension_y") val dimensionY: Int = 2160,
  val resolution: String = "3840x2160",
  @Json(name = "file_size") val fileSize: Long = 0L,
  val colors: List<String> = emptyList(),
  val path: String = "",
  val thumbs: WallhavenThumbs? = null,
)

@JsonClass(generateAdapter = true)
data class WallhavenThumbs(
  val large: String = "",
  val original: String = "",
  val small: String = "",
)

interface WallhavenApi {
  @GET("search")
  suspend fun searchWallpapers(
    @Query("q") query: String? = null,
    @Query("categories") categories: String = "110",
    @Query("purity") purity: String = "100",
    @Query("atleast") atleast: String? = "3840x2160",
    @Query("ratios") ratios: String? = null,
    @Query("sorting") sorting: String = "toplist",
    @Query("topRange") topRange: String? = "1M",
    @Query("order") order: String = "desc",
    @Query("page") page: Int = 1,
    @Query("seed") seed: String? = null,
  ): WallhavenSearchResponse
}
