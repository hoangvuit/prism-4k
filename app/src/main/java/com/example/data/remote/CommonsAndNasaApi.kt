package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class CommonsResponse(val query: CommonsQuery? = null)

@JsonClass(generateAdapter = true)
data class CommonsQuery(val pages: Map<String, CommonsPage>? = null)

@JsonClass(generateAdapter = true)
data class CommonsPage(
  val pageid: Long = 0L,
  val title: String = "",
  val imageinfo: List<CommonsImageInfo>? = null,
)

@JsonClass(generateAdapter = true)
data class CommonsImageInfo(
  val url: String = "",
  val thumburl: String? = null,
  val width: Int = 0,
  val height: Int = 0,
  val size: Long = 0L,
  val mime: String? = null,
  val extmetadata: Map<String, CommonsMetadataValue>? = null,
)

@JsonClass(generateAdapter = true)
data class CommonsMetadataValue(val value: String? = null)

interface WikimediaCommonsApi {
  @GET("w/api.php")
  suspend fun searchHighResImages(
    @Query("action") action: String = "query",
    @Query("generator") generator: String = "search",
    @Query("gsrsearch") search: String,
    @Query("gsrnamespace") namespace: Int = 6,
    @Query("gsrlimit") limit: Int = 30,
    @Query("gsroffset") offset: Int = 0,
    @Query("prop") prop: String = "imageinfo",
    @Query("iiprop") iiprop: String = "url|size|mime|extmetadata",
    @Query("iiurlwidth") thumbWidth: Int = 900,
    @Query("format") format: String = "json",
  ): CommonsResponse
}

@JsonClass(generateAdapter = true)
data class NasaSearchResponse(val collection: NasaCollection? = null)

@JsonClass(generateAdapter = true)
data class NasaCollection(val items: List<NasaItem> = emptyList())

@JsonClass(generateAdapter = true)
data class NasaItem(
  val href: String = "",
  val data: List<NasaData> = emptyList(),
  val links: List<NasaLink> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NasaData(
  @Json(name = "nasa_id") val nasaId: String = "",
  val title: String = "",
  val photographer: String? = null,
  val center: String? = null,
)

@JsonClass(generateAdapter = true)
data class NasaLink(
  val href: String = "",
  val rel: String = "",
  val render: String? = null,
)

interface NasaImagesApi {
  @GET("search")
  suspend fun searchSpaceImages(
    @Query("q") query: String,
    @Query("media_type") mediaType: String = "image",
    @Query("page") page: Int = 1,
    @Query("page_size") pageSize: Int = 24,
  ): NasaSearchResponse

  @GET
  suspend fun fetchAssetManifest(@retrofit2.http.Url url: String): List<String>
}
