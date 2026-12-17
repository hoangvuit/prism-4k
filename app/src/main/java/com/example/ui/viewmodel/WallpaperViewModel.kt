package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CropMode
import com.example.data.model.ResolutionFilter
import com.example.data.model.SortOrder
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperTarget
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.WallpaperRepository
import com.example.data.wallpaper.WallpaperApplier
import com.example.ui.theme.ThemeMode
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GalleryUiState(
  val wallpapers: List<WallpaperItem> = emptyList(),
  val isLoading: Boolean = true,
  val isLoadingMore: Boolean = false,
  val hasMore: Boolean = true,
  val errorMessage: String? = null,
  val activeSource: String = "Wallhaven 4K",
  val selectedCategory: WallpaperCategory = WallpaperCategory.FEATURED,
  val resolutionFilter: ResolutionFilter = ResolutionFilter.FOUR_K,
  val sortOrder: SortOrder = SortOrder.TOPLIST,
  val searchInput: String = "",
  val activeQuery: String = "",
  val currentPage: Int = 1,
)

data class DetailUiState(
  val isApplying: Boolean = false,
  val isSaving: Boolean = false,
  val isSharing: Boolean = false,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val pendingSafSaveBytes: ByteArray? = null,
  val pendingSafFileName: String? = null,
)

class WallpaperViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = WallpaperRepository()
  private val prefsRepository = UserPreferencesRepository(application.applicationContext)

  val preferences: StateFlow<UserPreferences> =
    prefsRepository.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = UserPreferences(),
    )

  private val _galleryState = MutableStateFlow(GalleryUiState())
  val galleryState: StateFlow<GalleryUiState> = _galleryState.asStateFlow()

  private val _detailState = MutableStateFlow(DetailUiState())
  val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

  private var loadJob: Job? = null
  private var randomSeed: String = UUID.randomUUID().toString().take(6)

  init {
    viewModelScope.launch {
      val initialPrefs = prefsRepository.preferencesFlow.first()
      _galleryState.update { it.copy(resolutionFilter = initialPrefs.defaultResolution) }
      fetchFirstPage()
    }
  }

  fun selectCategory(category: WallpaperCategory) {
    if (_galleryState.value.selectedCategory == category && _galleryState.value.activeQuery.isBlank()) {
      return
    }
    _galleryState.update {
      it.copy(
        selectedCategory = category,
        searchInput = "",
        activeQuery = "",
      )
    }
    fetchFirstPage()
  }

  fun selectResolution(filter: ResolutionFilter) {
    if (_galleryState.value.resolutionFilter == filter) return
    _galleryState.update { it.copy(resolutionFilter = filter) }
    viewModelScope.launch { prefsRepository.setDefaultResolution(filter) }
    fetchFirstPage()
  }

  fun selectSortOrder(sortOrder: SortOrder) {
    if (sortOrder == SortOrder.RANDOM) {
      randomSeed = UUID.randomUUID().toString().take(6)
    }
    _galleryState.update { it.copy(sortOrder = sortOrder) }
    fetchFirstPage()
  }

  fun shuffleWallpapers() {
    randomSeed = UUID.randomUUID().toString().take(6)
    _galleryState.update { it.copy(sortOrder = SortOrder.RANDOM) }
    fetchFirstPage()
  }

  fun onSearchInputChange(input: String) {
    _galleryState.update { it.copy(searchInput = input) }
  }

  fun submitSearch() {
    val query = _galleryState.value.searchInput.trim()
    _galleryState.update { it.copy(activeQuery = query) }
    fetchFirstPage()
  }

  fun clearSearch() {
    _galleryState.update { it.copy(searchInput = "", activeQuery = "") }
    fetchFirstPage()
  }

  fun retry() {
    fetchFirstPage()
  }

  private fun fetchFirstPage() {
    loadJob?.cancel()
    val state = _galleryState.value
    loadJob =
      viewModelScope.launch {
        _galleryState.update {
          it.copy(
            isLoading = true,
            isLoadingMore = false,
            errorMessage = null,
            currentPage = 1,
          )
        }
        val result =
          repository.fetchWallpapers(
            query = state.activeQuery,
            category = state.selectedCategory,
            resolutionFilter = state.resolutionFilter,
            sortOrder = state.sortOrder,
            page = 1,
            randomSeed = randomSeed,
          )
        result
          .onSuccess { pageResult ->
            _galleryState.update {
              it.copy(
                wallpapers = pageResult.items,
                isLoading = false,
                hasMore = pageResult.hasMore,
                activeSource = pageResult.activeSource,
                errorMessage =
                  if (pageResult.items.isEmpty()) "No 4K wallpapers matched your search." else null,
              )
            }
          }
          .onFailure { error ->
            _galleryState.update {
              it.copy(
                isLoading = false,
                errorMessage = error.localizedMessage ?: "Failed to load 4K wallpapers",
              )
            }
          }
      }
  }

  fun loadNextPage() {
    val state = _galleryState.value
    if (state.isLoading || state.isLoadingMore || !state.hasMore) return

    val nextPage = state.currentPage + 1
    viewModelScope.launch {
      _galleryState.update { it.copy(isLoadingMore = true) }
      val result =
        repository.fetchWallpapers(
          query = state.activeQuery,
          category = state.selectedCategory,
          resolutionFilter = state.resolutionFilter,
          sortOrder = state.sortOrder,
          page = nextPage,
          randomSeed = randomSeed,
        )
      result
        .onSuccess { pageResult ->
          val existingIds = _galleryState.value.wallpapers.mapTo(HashSet()) { it.id }
          val uniqueNew = pageResult.items.filter { it.id !in existingIds }
          _galleryState.update {
            it.copy(
              wallpapers = it.wallpapers + uniqueNew,
              isLoadingMore = false,
              hasMore = pageResult.hasMore && uniqueNew.isNotEmpty(),
              currentPage = nextPage,
              activeSource = pageResult.activeSource,
            )
          }
        }
        .onFailure {
          _galleryState.update { it.copy(isLoadingMore = false) }
        }
    }
  }

  fun getWallpaperById(id: String): WallpaperItem? {
    return repository.getCachedWallpaper(id)
      ?: _galleryState.value.wallpapers.firstOrNull { it.id == id }
  }

  fun applyWallpaper(
    context: Context,
    wallpaper: WallpaperItem,
    target: WallpaperTarget,
    cropMode: CropMode,
  ) {
    if (_detailState.value.isApplying) return
    viewModelScope.launch {
      _detailState.update {
        it.copy(isApplying = true, statusMessage = null, errorMessage = null)
      }
      val result = WallpaperApplier.applyWallpaper(context, wallpaper, target, cropMode)
      result
        .onSuccess {
          prefsRepository.recordLastApplied(
            title = wallpaper.title,
            thumbUrl = wallpaper.thumbUrl,
            targetLabel = target.label,
          )
          _detailState.update {
            it.copy(
              isApplying = false,
              statusMessage = "Applied to ${target.label}",
            )
          }
        }
        .onFailure { error ->
          _detailState.update {
            it.copy(
              isApplying = false,
              errorMessage = error.localizedMessage ?: "Failed to set wallpaper",
            )
          }
        }
    }
  }

  fun saveWallpaper(context: Context, wallpaper: WallpaperItem) {
    if (_detailState.value.isSaving) return
    viewModelScope.launch {
      _detailState.update { it.copy(isSaving = true, statusMessage = null, errorMessage = null) }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        WallpaperApplier.saveToGalleryMediaStore(context, wallpaper)
          .onSuccess { msg ->
            _detailState.update { it.copy(isSaving = false, statusMessage = msg) }
          }
          .onFailure { err ->
            _detailState.update {
              it.copy(isSaving = false, errorMessage = err.localizedMessage ?: "Save failed")
            }
          }
      } else {
        WallpaperApplier.downloadBytesForSave(wallpaper.fullUrl)
          .onSuccess { bytes ->
            val safeName =
              wallpaper.title
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .take(36)
                .ifBlank { wallpaper.id }
            _detailState.update {
              it.copy(
                isSaving = false,
                pendingSafSaveBytes = bytes,
                pendingSafFileName = "${safeName}_4K.jpg",
              )
            }
          }
          .onFailure { err ->
            _detailState.update {
              it.copy(isSaving = false, errorMessage = err.localizedMessage ?: "Download failed")
            }
          }
      }
    }
  }

  fun completeSafSave(context: Context, uri: Uri?) {
    val bytes = _detailState.value.pendingSafSaveBytes
    _detailState.update { it.copy(pendingSafSaveBytes = null, pendingSafFileName = null) }
    if (uri == null || bytes == null) return

    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
              ?: throw IllegalStateException("Unable to open destination file")
          }
        }
      result
        .onSuccess {
          _detailState.update { it.copy(statusMessage = "Saved 4K wallpaper") }
        }
        .onFailure { err ->
          _detailState.update {
            it.copy(errorMessage = err.localizedMessage ?: "Could not save file")
          }
        }
    }
  }

  fun shareWallpaper(
    context: Context,
    wallpaper: WallpaperItem,
    onLaunchChooser: (Intent) -> Unit,
  ) {
    if (_detailState.value.isSharing) return
    viewModelScope.launch {
      _detailState.update { it.copy(isSharing = true, errorMessage = null) }
      WallpaperApplier.createShareIntent(context, wallpaper)
        .onSuccess { intent ->
          _detailState.update { it.copy(isSharing = false) }
          onLaunchChooser(intent)
        }
        .onFailure { err ->
          _detailState.update {
            it.copy(isSharing = false, errorMessage = err.localizedMessage ?: "Share failed")
          }
        }
    }
  }

  fun clearDetailFeedback() {
    _detailState.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { prefsRepository.setThemeMode(mode) }
  }

  fun setDynamicColor(enabled: Boolean) {
    viewModelScope.launch { prefsRepository.setDynamicColor(enabled) }
  }

  fun setCropMode(cropMode: CropMode) {
    viewModelScope.launch { prefsRepository.setCropMode(cropMode) }
  }
}
