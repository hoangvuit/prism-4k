package com.example.data.wallpaper

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Point
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.WindowManager
import androidx.core.content.FileProvider
import com.example.data.model.CropMode
import com.example.data.model.WallpaperCropSpec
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
    cropSpec: WallpaperCropSpec? = null,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes = downloadImageBytes(wallpaper.fullUrl)
        val (screenW, screenH) = getRealScreenSize(context)

        val decoded = decodeSampledBitmap(bytes, maxDimension = 3840)
          ?: throw IllegalStateException("Failed to decode 4K image")

        val wallpaperManager = WallpaperManager.getInstance(context.applicationContext)
        val flags =
          when (target) {
            WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
            WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
            WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
          }

        val cropRect = computeCropRect(
          sourceW = decoded.width,
          sourceH = decoded.height,
          targetW = screenW,
          targetH = screenH,
          cropMode = cropMode,
          cropSpec = cropSpec,
        )

        when (cropMode) {
          CropMode.CENTER_CROP -> {
            val cropped = Bitmap.createBitmap(
              decoded,
              cropRect.left,
              cropRect.top,
              cropRect.width(),
              cropRect.height(),
            )
            val finalBitmap =
              if (cropped.width != screenW || cropped.height != screenH) {
                Bitmap.createScaledBitmap(cropped, screenW, screenH, true)
              } else {
                cropped
              }

            wallpaperManager.setBitmap(
              finalBitmap,
              Rect(0, 0, finalBitmap.width, finalBitmap.height),
              true,
              flags,
            )

            if (finalBitmap !== cropped) {
              finalBitmap.recycle()
            }
            if (cropped !== decoded) {
              cropped.recycle()
            }
            decoded.recycle()
          }

          CropMode.FULL_FRAME -> {
            wallpaperManager.setBitmap(decoded, cropRect, true, flags)
            decoded.recycle()
          }
        }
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

  private fun getRealScreenSize(context: Context): Pair<Int, Int> {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    if (wm != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = wm.maximumWindowMetrics.bounds
        if (bounds.width() > 0 && bounds.height() > 0) {
          return bounds.width() to bounds.height()
        }
      } else {
        @Suppress("DEPRECATION")
        val display = wm.defaultDisplay
        if (display != null) {
          val size = Point()
          @Suppress("DEPRECATION")
          display.getRealSize(size)
          if (size.x > 0 && size.y > 0) {
            return size.x to size.y
          }
        }
      }
    }
    val dm = context.resources.displayMetrics
    return dm.widthPixels.coerceAtLeast(1080) to dm.heightPixels.coerceAtLeast(1920)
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

  private fun computeCropRect(
    sourceW: Int,
    sourceH: Int,
    targetW: Int,
    targetH: Int,
    cropMode: CropMode,
    cropSpec: WallpaperCropSpec?,
  ): Rect {
    if (sourceW <= 0 || sourceH <= 0) return Rect(0, 0, 1, 1)

    val targetRatio = targetW.toFloat() / targetH.toFloat()

    if (cropMode == CropMode.FULL_FRAME) {
      // Parallax mode: width is double screen ratio (2 * targetRatio) for home screen horizontal scrolling / parallax
      val parallaxRatio = targetRatio * 2f
      val sourceRatio = sourceW.toFloat() / sourceH.toFloat()

      val cropH: Int
      val cropW: Int
      if (sourceRatio > parallaxRatio) {
        cropH = sourceH
        cropW = min(sourceW, (cropH * parallaxRatio).roundToInt().coerceAtLeast(1))
      } else {
        cropW = min(sourceW, sourceW)
        cropH = min(sourceH, (cropW / parallaxRatio).roundToInt().coerceAtLeast(1))
      }

      val x: Int
      val y: Int
      if (cropSpec != null) {
        val centerX = ((cropSpec.normLeft + cropSpec.normRight) / 2f * sourceW).roundToInt()
        val centerY = ((cropSpec.normTop + cropSpec.normBottom) / 2f * sourceH).roundToInt()
        x = (centerX - cropW / 2).coerceIn(0, (sourceW - cropW).coerceAtLeast(0))
        y = (centerY - cropH / 2).coerceIn(0, (sourceH - cropH).coerceAtLeast(0))
      } else {
        x = max(0, (sourceW - cropW) / 2)
        y = max(0, (sourceH - cropH) / 2)
      }
      return Rect(x, y, x + cropW, y + cropH)
    } else {
      if (cropSpec != null) {
        val left = (cropSpec.normLeft * sourceW).roundToInt().coerceIn(0, sourceW - 1)
        val top = (cropSpec.normTop * sourceH).roundToInt().coerceIn(0, sourceH - 1)
        val right = (cropSpec.normRight * sourceW).roundToInt().coerceIn(left + 1, sourceW)
        val bottom = (cropSpec.normBottom * sourceH).roundToInt().coerceIn(top + 1, sourceH)
        return Rect(left, top, right, bottom)
      }

      val sourceRatio = sourceW.toFloat() / sourceH.toFloat()
      val cropW: Int
      val cropH: Int
      if (sourceRatio > targetRatio) {
        cropH = sourceH
        cropW = min(sourceW, (cropH * targetRatio).roundToInt().coerceAtLeast(1))
      } else {
        cropW = sourceW
        cropH = min(sourceH, (cropW / targetRatio).roundToInt().coerceAtLeast(1))
      }

      val x = max(0, (sourceW - cropW) / 2)
      val y = max(0, (sourceH - cropH) / 2)
      return Rect(x, y, x + cropW, y + cropH)
    }
  }
}
