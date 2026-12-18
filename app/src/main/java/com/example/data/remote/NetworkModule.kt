package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

object NetworkModule {
  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .addInterceptor { chain ->
        val request =
          chain
            .request()
            .newBuilder()
            .header(
              "User-Agent",
              "Prism4KAndroid/1.0 (https://prism4k.app; high-res wallpaper viewer)",
            )
            .header("Accept", "application/json, image/*")
            .build()
        chain.proceed(request)
      }
      .addInterceptor(
        HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
      )
      .build()

  val wallhavenApi: WallhavenApi =
    Retrofit.Builder()
      .baseUrl("https://wallhaven.cc/api/v1/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(WallhavenApi::class.java)

  val wikimediaCommonsApi: WikimediaCommonsApi =
    Retrofit.Builder()
      .baseUrl("https://commons.wikimedia.org/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(WikimediaCommonsApi::class.java)

  val nasaImagesApi: NasaImagesApi =
    Retrofit.Builder()
      .baseUrl("https://images-api.nasa.gov/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(NasaImagesApi::class.java)

  val bingBackdropApi: BingBackdropApi =
    Retrofit.Builder()
      .baseUrl("https://www.bing.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(BingBackdropApi::class.java)

  val nexWallApi: NexWallApi =
    Retrofit.Builder()
      .baseUrl("https://nexwall.kodnextech.com/api/developer/v1/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(NexWallApi::class.java)
}
