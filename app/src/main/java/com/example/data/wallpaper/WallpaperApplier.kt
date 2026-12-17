package com.example.data.wallpaper

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.CropMode
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperTarget
import com.example.data.remote.NetworkModule
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

object WallpaperApplier {

  suspend fun applyWallpaper(
    context: Context,
    wallpaper: WallpaperItem,
    target: WallpaperTarget,
    cropMode: CropMode,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes = downloadImageBytes(wallpaper.fullUrl)
        val displayMetrics = context.resources.displayMetrics
        val screenW = displayMetrics.widthPixels.coerceAtLeast(1080)
        val screenH = displayMetrics.heightPixels.coerceAtLeast(1920)

        val decoded = decodeSampledBitmap(bytes, maxDimension = 3840)
          ?: throw IllegalStateException("Failed to decode 4K image")

        val finalBitmap =
          when (cropMode) {
            CropMode.CENTER_CROP -> centerCropBitmap(decoded, screenW, screenH)
            CropMode.FULL_FRAME -> decoded
          }

        val wallpaperManager = WallpaperManager.getInstance(context.applicationContext)
        val flags =
          when (target) {
            WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
            WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
            WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
          }

        wallpaperManager.setBitmap(finalBitmap, null, true, flags)

        if (finalBitmap !== decoded) {
          decoded.recycle()
        }
        finalBitmap.recycle()
      }
    }

  suspend fun downloadBytesForSave(url: String): Result<ByteArray> =
    withContext(Dispatchers.IO) { runCatching { downloadImageBytes(url) } }

  suspend fun saveToGalleryMediaStore(
    context: Context,
    wallpaper: WallpaperItem,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes = downloadImageBytes(wallpaper.fullUrl)
        val safeName =
          wallpaper.title
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(36)
            .ifBlank { wallpaper.id }
        val fileName = "${safeName}_4K.jpg"

        val resolver = context.contentResolver
        val contentValues =
          ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/Prism4K",
              )
              put(MediaStore.Images.Media.IS_PENDING, 1)
            }
          }

        val uri =
          resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: throw IllegalStateException("Could not create MediaStore entry")

        resolver.openOutputStream(uri)?.use { stream -> stream.write(bytes) }
          ?: throw IllegalStateException("Could not write image to MediaStore")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          contentValues.clear()
          contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
          resolver.update(uri, contentValues, null, null)
        }
        "Saved to Pictures/Prism4K"
      }
    }

  suspend fun createShareIntent(context: Context, wallpaper: WallpaperItem): Result<Intent> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes = downloadImageBytes(wallpaper.fullUrl)
        val cacheDir = File(context.cacheDir, "wallpapers").apply { mkdirs() }
        val outFile = File(cacheDir, "${wallpaper.id}.jpg")
        FileOutputStream(outFile).use { it.write(bytes) }
        val uri: Uri =
          FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
          )
        Intent(Intent.ACTION_SEND).apply {
          type = "image/jpeg"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(
            Intent.EXTRA_TEXT,
            "${wallpaper.title} (${wallpaper.dimensionsLabel})",
          )
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      }
    }

  private fun downloadImageBytes(url: String): ByteArray {
    val request = Request.Builder().url(url).build()
    NetworkModule.okHttpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IllegalStateException("Image download failed (HTTP ${response.code})")
      }
      return response.body?.bytes()
        ?: throw IllegalStateException("Empty image response")
    }
  }

  private fun decodeSampledBitmap(bytes: ByteArray, maxDimension: Int): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
    val rawW = boundsOpts.outWidth
    val rawH = boundsOpts.outHeight
    if (rawW <= 0 || rawH <= 0) return null

    var sampleSize = 1
    while (rawW / sampleSize > maxDimension || rawH / sampleSize > maxDimension) {
      sampleSize *= 2
    }

    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
  }

  private fun centerCropBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
    if (source.width <= 0 || source.height <= 0) return source
    val targetRatio = targetW.toFloat() / targetH.toFloat()
    val sourceRatio = source.width.toFloat() / source.height.toFloat()

    val cropW: Int
    val cropH: Int
    if (sourceRatio > targetRatio) {
      cropH = source.height
      cropW = min(source.width, (cropH * targetRatio).roundToInt().coerceAtLeast(1))
    } else {
      cropW = source.width
      cropH = min(source.height, (cropW / targetRatio).roundToInt().coerceAtLeast(1))
    }

    val x = max(0, (source.width - cropW) / 2)
    val y = max(0, (source.height - cropH) / 2)
    return Bitmap.createBitmap(source, x, y, cropW, cropH)
  }
}
