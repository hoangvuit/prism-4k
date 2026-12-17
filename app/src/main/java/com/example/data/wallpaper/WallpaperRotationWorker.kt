package com.example.data.wallpaper

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.model.WallpaperItem
import com.example.data.preferences.UserPreferencesRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class WallpaperRotationWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val forceNow = inputData.getBoolean(KEY_FORCE_NOW, false)
    val prefsRepo = UserPreferencesRepository(applicationContext)
    val prefs = prefsRepo.preferencesFlow.first()

    if (!forceNow && !prefs.autoRotateEnabled) {
      return Result.success()
    }

    val favorites = prefs.cachedFavorites
    if (favorites.isEmpty()) {
      return Result.success()
    }

    val nextWallpaper = pickNextWallpaper(favorites, prefs.lastRotatedWallpaperId)
    val applyResult =
      WallpaperApplier.applyWallpaper(
        context = applicationContext,
        wallpaper = nextWallpaper,
        target = prefs.autoRotateTarget,
        cropMode = prefs.cropMode,
      )

    return applyResult.fold(
      onSuccess = {
        prefsRepo.recordLastApplied(
          title = nextWallpaper.title,
          thumbUrl = nextWallpaper.thumbUrl,
          targetLabel = prefs.autoRotateTarget.label,
        )
        prefsRepo.recordAutoRotated(
          wallpaperId = nextWallpaper.id,
          timestampMillis = System.currentTimeMillis(),
        )
        Result.success()
      },
      onFailure = {
        if (runAttemptCount < 2) Result.retry() else Result.failure()
      },
    )
  }

  companion object {
    const val KEY_FORCE_NOW = "force_now"

    fun pickNextWallpaper(
      favorites: List<WallpaperItem>,
      lastRotatedId: String?,
    ): WallpaperItem {
      if (favorites.size == 1 || lastRotatedId.isNullOrBlank()) {
        return favorites.first()
      }
      val currentIdx = favorites.indexOfFirst { it.id == lastRotatedId }
      return if (currentIdx == -1) {
        favorites.first()
      } else {
        favorites[(currentIdx + 1) % favorites.size]
      }
    }
  }
}

object WallpaperScheduler {
  private const val UNIQUE_PERIODIC_WORK = "prism4k_auto_wallpaper"
  private const val UNIQUE_IMMEDIATE_WORK = "prism4k_rotate_now"

  fun syncSchedule(
    context: Context,
    enabled: Boolean,
    intervalHours: Int,
  ) {
    val workManager = WorkManager.getInstance(context.applicationContext)
    if (!enabled) {
      workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
      return
    }

    val constraints =
      Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val periodicRequest =
      PeriodicWorkRequestBuilder<WallpaperRotationWorker>(
        intervalHours.toLong().coerceIn(1L, 24L),
        TimeUnit.HOURS,
      )
        .setConstraints(constraints)
        .build()

    workManager.enqueueUniquePeriodicWork(
      UNIQUE_PERIODIC_WORK,
      ExistingPeriodicWorkPolicy.UPDATE,
      periodicRequest,
    )
  }

  fun triggerNow(context: Context) {
    val workManager = WorkManager.getInstance(context.applicationContext)
    val constraints =
      Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    val request =
      OneTimeWorkRequestBuilder<WallpaperRotationWorker>()
        .setConstraints(constraints)
        .setInputData(workDataOf(WallpaperRotationWorker.KEY_FORCE_NOW to true))
        .build()

    workManager.enqueueUniqueWork(
      UNIQUE_IMMEDIATE_WORK,
      ExistingWorkPolicy.REPLACE,
      request,
    )
  }

  fun cancelAll(context: Context) {
    val workManager = WorkManager.getInstance(context.applicationContext)
    workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
    workManager.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK)
  }
}
