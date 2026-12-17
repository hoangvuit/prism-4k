package com.example.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class BingArchiveResponse(
  val images: List<BingImageDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class BingImageDto(
  val startdate: String = "",
  val url: String = "",
  val urlbase: String = "",
  val copyright: String = "",
  val title: String = "",
)

interface BingBackdropApi {
  @GET("HPImageArchive.aspx")
  suspend fun getUhdBackdrops(
    @Query("format") format: String = "js",
    @Query("idx") index: Int = 0,
    @Query("n") count: Int = 8,
    @Query("mkt") market: String = "en-US",
    @Query("uhd") uhd: Int = 1,
    @Query("uhdwidth") uhdWidth: Int = 3840,
    @Query("uhdheight") uhdHeight: Int = 2160,
  ): BingArchiveResponse
}
