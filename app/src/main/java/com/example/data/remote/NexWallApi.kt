package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class NexWallResponse(
  val demo: Boolean = true,
  val data: List<NexWallWallpaperDto> = emptyList(),
  @Json(name = "current_page") val currentPage: Int = 1,
  @Json(name = "last_page") val lastPage: Int = 1,
  @Json(name = "per_page") val perPage: Int = 10,
  val total: Int = 0,
)

@JsonClass(generateAdapter = true)
data class NexWallWallpaperDto(
  val id: Long,
  @Json(name = "category_id") val categoryId: Int = 0,
  @Json(name = "image_url") val imageUrl: String = "",
  @Json(name = "thumbnail_url") val thumbnailUrl: String = "",
  @Json(name = "is_premium") val isPremium: Boolean = false,
  val type: String = "image",
  val tags: String = "",
  val resolution: String = "",
  val width: Int = 0,
  val height: Int = 0,
  @Json(name = "file_size") val fileSizeKb: Long = 0L,
  val category: NexWallCategoryDto? = null,
)

@JsonClass(generateAdapter = true)
data class NexWallCategoryDto(
  val id: Int = 0,
  val name: String = "",
  val slug: String = "",
)

interface NexWallApi {
  @GET("demo/wallpapers")
  suspend fun getDemoWallpapers(
    @Query("search") search: String? = null,
    @Query("sort") sort: String = "popular",
    @Query("per_page") perPage: Int = 10,
    @Query("type") type: String = "image",
  ): NexWallResponse
}
