package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.model.CropMode
import com.example.data.model.GalleryLayoutMode
import com.example.data.model.ResolutionFilter
import com.example.data.model.SortOrder
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperCropSpec
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperSource
import com.example.data.model.WallpaperTarget
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FavoritesRepository
import com.example.data.repository.FavoritesUiState
import com.example.data.repository.WallpaperRepository
import com.example.data.wallpaper.WallpaperApplier
import com.example.data.wallpaper.WallpaperRotationWorker
import com.example.data.wallpaper.WallpaperScheduler
import com.example.ui.theme.ThemeMode
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GalleryUiState(
  val wallpapers: List<WallpaperItem> = emptyList(),
  val isLoading: Boolean = true,
  val isRefreshing: Boolean = false,
  val isLoadingMore: Boolean = false,
  val hasMore: Boolean = true,
  val errorMessage: String? = null,
  val activeSource: String = "Wallhaven 4K",
  val selectedCategory: WallpaperCategory = WallpaperCategory.FEATURED,
  val resolutionFilter: ResolutionFilter = ResolutionFilter.FOUR_K,
  val sortOrder: SortOrder = SortOrder.TOPLIST,
  val selectedSource: WallpaperSource = WallpaperSource.AUTO,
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

class WallpaperViewModel(
  application: Application,
  private val userId: String?,
  private val favoritesRepository: FavoritesRepository?,
) : AndroidViewModel(application) {
  private val repository = WallpaperRepository()
  private val prefsRepository = UserPreferencesRepository(application.applicationContext)

  val preferences: StateFlow<UserPreferences> =
    prefsRepository.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = UserPreferences(),
    )

  val favoritesState: StateFlow<FavoritesUiState> =
    if (userId != null && favoritesRepository != null) {
      favoritesRepository.observeFavorites(userId).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FavoritesUiState.Loading,
      )
    } else {
      flowOf<FavoritesUiState>(FavoritesUiState.Success(emptyList())).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FavoritesUiState.Success(emptyList()),
      )
    }

  val favoriteItems: StateFlow<List<WallpaperItem>> =
    favoritesState
      .map { state ->
        when (state) {
          is FavoritesUiState.Success -> state.items.map { it.toWallpaperItem() }
          else -> emptyList()
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
      )

  val favoriteIds: StateFlow<Set<String>> =
    favoriteItems
      .map { list -> list.mapTo(HashSet()) { it.id } }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptySet(),
      )

  private val _galleryState = MutableStateFlow(GalleryUiState())
  val galleryState: StateFlow<GalleryUiState> = _galleryState.asStateFlow()

  private val _detailState = MutableStateFlow(DetailUiState())
  val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

  private val _isRotatingNow = MutableStateFlow(false)
  val isRotatingNow: StateFlow<Boolean> = _isRotatingNow.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  private val _isSavingAlbum = MutableStateFlow(false)
  val isSavingAlbum: StateFlow<Boolean> = _isSavingAlbum.asStateFlow()

  private val _albumErrorMessage = MutableStateFlow<String?>(null)
  val albumErrorMessage: StateFlow<String?> = _albumErrorMessage.asStateFlow()

  private var loadJob: Job? = null
  private var loadMoreJob: Job? = null
  private var randomSeed: String = UUID.randomUUID().toString().take(6)

  init {
    viewModelScope.launch {
      val initialPrefs = prefsRepository.preferencesFlow.first()
      _galleryState.update { it.copy(resolutionFilter = initialPrefs.defaultResolution) }
      fetchFirstPage()
    }

    if (userId != null && favoritesRepository != null) {
      viewModelScope.launch {
        favoritesState.collect { state ->
          if (state is FavoritesUiState.Success) {
            val items = state.items.map { it.toWallpaperItem() }
            repository.cacheWallpapers(items)
            prefsRepository.updateCachedFavorites(items)
          }
        }
      }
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

  fun selectSource(source: WallpaperSource) {
    if (_galleryState.value.selectedSource == source) return
    _galleryState.update { it.copy(selectedSource = source) }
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

  fun refresh() {
    val state = _galleryState.value
    if (state.isRefreshing) return

    val isRandom = state.sortOrder == SortOrder.RANDOM
    if (isRandom) {
      randomSeed = UUID.randomUUID().toString().take(6)
    }
    val targetPage = if (isRandom || !state.hasMore) 1 else state.currentPage + 1
    val wrappedToStart = !isRandom && !state.hasMore

    loadJob?.cancel()
    loadMoreJob?.cancel()
    loadJob =
      viewModelScope.launch {
        _galleryState.update {
          it.copy(
            isRefreshing = true,
            isLoading = false,
            isLoadingMore = false,
            errorMessage = null,
          )
        }
        val albumUrl = preferences.value.googlePhotosAlbumUrl
        var resolvedPage = targetPage
        var result =
          repository.fetchWallpapers(
            query = state.activeQuery,
            category = state.selectedCategory,
            resolutionFilter = state.resolutionFilter,
            sortOrder = state.sortOrder,
            source = state.selectedSource,
            page = targetPage,
            randomSeed = randomSeed,
            googlePhotosAlbumUrl = albumUrl,
          )

        if (result.isSuccess && result.getOrThrow().items.isEmpty() && targetPage > 1) {
          resolvedPage = 1
          result =
            repository.fetchWallpapers(
              query = state.activeQuery,
              category = state.selectedCategory,
              resolutionFilter = state.resolutionFilter,
              sortOrder = state.sortOrder,
              source = state.selectedSource,
              page = 1,
              randomSeed = randomSeed,
              googlePhotosAlbumUrl = albumUrl,
            )
        }

        result
          .onSuccess { pageResult ->
            val previousIds = state.wallpapers.mapTo(HashSet()) { it.id }
            val previousFirstId = state.wallpapers.firstOrNull()?.id
            val freshItems =
              when {
                resolvedPage > 1 -> {
                  val unseen = pageResult.items.filter { it.id !in previousIds }
                  unseen.ifEmpty { pageResult.items }
                }
                wrappedToStart || pageResult.items.firstOrNull()?.id == previousFirstId ->
                  shuffledWithDifferentFirst(pageResult.items, previousFirstId)
                else -> pageResult.items
              }

            _galleryState.update {
              it.copy(
                wallpapers = freshItems.ifEmpty { it.wallpapers },
                isLoading = false,
                isRefreshing = false,
                hasMore = pageResult.hasMore,
                currentPage = resolvedPage,
                activeSource = pageResult.activeSource,
                errorMessage =
                  if (freshItems.isEmpty() && it.wallpapers.isEmpty()) {
                    "No 4K wallpapers matched your search."
                  } else {
                    null
                  },
              )
            }
          }
          .onFailure { error ->
            _galleryState.update {
              it.copy(
                isLoading = false,
                isRefreshing = false,
                errorMessage =
                  if (it.wallpapers.isEmpty()) {
                    error.localizedMessage ?: "Failed to load 4K wallpapers"
                  } else {
                    null
                  },
              )
            }
            if (state.wallpapers.isNotEmpty()) {
              _snackbarMessage.value =
                error.localizedMessage ?: "Couldn't refresh wallpapers right now"
            }
          }
      }
  }

  private fun shuffledWithDifferentFirst(
    items: List<WallpaperItem>,
    previousFirstId: String?,
  ): List<WallpaperItem> {
    if (items.size <= 1) return items
    val shuffled = items.shuffled()
    return if (previousFirstId != null && shuffled.first().id == previousFirstId) {
      shuffled.drop(1) + shuffled.first()
    } else {
      shuffled
    }
  }

  private fun fetchFirstPage(albumUrlOverride: String? = null) {
    loadJob?.cancel()
    loadMoreJob?.cancel()
    val state = _galleryState.value
    loadJob =
      viewModelScope.launch {
        _galleryState.update {
          it.copy(
            isLoading = true,
            isRefreshing = false,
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
            source = state.selectedSource,
            page = 1,
            randomSeed = randomSeed,
            googlePhotosAlbumUrl = albumUrlOverride ?: preferences.value.googlePhotosAlbumUrl,
          )
        result
          .onSuccess { pageResult ->
            _galleryState.update {
              it.copy(
                wallpapers = pageResult.items,
                isLoading = false,
                isRefreshing = false,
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
                isRefreshing = false,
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
    loadMoreJob?.cancel()
    loadMoreJob =
      viewModelScope.launch {
        _galleryState.update { it.copy(isLoadingMore = true) }
        val result =
          repository.fetchWallpapers(
            query = state.activeQuery,
            category = state.selectedCategory,
            resolutionFilter = state.resolutionFilter,
            sortOrder = state.sortOrder,
            source = state.selectedSource,
            page = nextPage,
            randomSeed = randomSeed,
            googlePhotosAlbumUrl = preferences.value.googlePhotosAlbumUrl,
          )
        result
          .onSuccess { pageResult ->
            val current = _galleryState.value
            if (
              current.selectedCategory != state.selectedCategory ||
                current.resolutionFilter != state.resolutionFilter ||
                current.sortOrder != state.sortOrder ||
                current.selectedSource != state.selectedSource ||
                current.activeQuery != state.activeQuery
            ) {
              return@onSuccess
            }
            val existingIds = current.wallpapers.mapTo(HashSet()) { it.id }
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
      ?: favoriteItems.value.firstOrNull { it.id == id }
  }

  fun toggleFavorite(wallpaper: WallpaperItem) {
    val activeUid = userId ?: return
    val repo = favoritesRepository ?: return
    val currentlyFav = wallpaper.id in favoriteIds.value
    viewModelScope.launch {
      val result =
        if (currentlyFav) {
          repo.removeFavorite(activeUid, wallpaper.id)
        } else {
          repo.addFavorite(activeUid, wallpaper)
        }
      result
        .onSuccess {
          _snackbarMessage.value =
            if (currentlyFav) {
              "Removed from Favorites"
            } else {
              "Added to Favorite Collection"
            }
        }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Failed to update favorites"
        }
    }
  }

  fun ensureFavorite(wallpaper: WallpaperItem) {
    val activeUid = userId ?: return
    val repo = favoritesRepository ?: return
    if (wallpaper.id in favoriteIds.value) return
    viewModelScope.launch {
      repo.addFavorite(activeUid, wallpaper)
        .onSuccess {
          _snackbarMessage.value = "Added to Favorite Collection"
        }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Failed to save favorite"
        }
    }
  }

  fun setAutoRotateEnabled(enabled: Boolean) {
    val ctx = getApplication<Application>().applicationContext
    val interval = preferences.value.autoRotateIntervalHours
    viewModelScope.launch {
      prefsRepository.setAutoRotateEnabled(enabled)
      WallpaperScheduler.syncSchedule(ctx, enabled, interval)
      _snackbarMessage.value =
        if (enabled) {
          if (favoriteItems.value.isEmpty()) {
            "Auto-changer armed. Add wallpapers to Favorites to start rotating."
          } else {
            "Auto-changer enabled (every ${interval}h)"
          }
        } else {
          "Auto-changer paused"
        }
    }
  }

  fun setAutoRotateIntervalHours(hours: Int) {
    val ctx = getApplication<Application>().applicationContext
    val isEnabled = preferences.value.autoRotateEnabled
    viewModelScope.launch {
      prefsRepository.setAutoRotateIntervalHours(hours)
      if (isEnabled) {
        WallpaperScheduler.syncSchedule(ctx, true, hours)
      }
    }
  }

  fun setAutoRotateTarget(target: WallpaperTarget) {
    viewModelScope.launch {
      prefsRepository.setAutoRotateTarget(target)
    }
  }

  fun rotateFavoriteNow() {
    if (_isRotatingNow.value) return
    val favorites = favoriteItems.value
    if (favorites.isEmpty()) {
      _snackbarMessage.value = "Add at least one wallpaper to Favorites first."
      return
    }
    val ctx = getApplication<Application>().applicationContext
    val currentPrefs = preferences.value
    val nextWallpaper =
      WallpaperRotationWorker.pickNextWallpaper(favorites, currentPrefs.lastRotatedWallpaperId)

    viewModelScope.launch {
      _isRotatingNow.value = true
      val result =
        WallpaperApplier.applyWallpaper(
          context = ctx,
          wallpaper = nextWallpaper,
          target = currentPrefs.autoRotateTarget,
          cropMode = currentPrefs.cropMode,
        )
      result
        .onSuccess {
          prefsRepository.recordLastApplied(
            title = nextWallpaper.title,
            thumbUrl = nextWallpaper.thumbUrl,
            targetLabel = currentPrefs.autoRotateTarget.label,
          )
          prefsRepository.recordAutoRotated(
            wallpaperId = nextWallpaper.id,
            timestampMillis = System.currentTimeMillis(),
          )
          _isRotatingNow.value = false
          _snackbarMessage.value = "Changed to ${nextWallpaper.title}"
        }
        .onFailure { err ->
          _isRotatingNow.value = false
          _snackbarMessage.value = err.localizedMessage ?: "Failed to rotate wallpaper"
        }
    }
  }

  fun clearSnackbarMessage() {
    _snackbarMessage.value = null
  }

  fun signOut(auth: FirebaseAuth?) {
    val ctx = getApplication<Application>().applicationContext
    viewModelScope.launch {
      withContext(NonCancellable) {
        WallpaperScheduler.cancelAll(ctx)
        prefsRepository.clearUserSessionData()
        auth?.signOut()
      }
    }
  }

  fun applyWallpaper(
    context: Context,
    wallpaper: WallpaperItem,
    target: WallpaperTarget,
    cropMode: CropMode,
    cropSpec: WallpaperCropSpec? = null,
  ) {
    if (_detailState.value.isApplying) return
    viewModelScope.launch {
      _detailState.update {
        it.copy(isApplying = true, statusMessage = null, errorMessage = null)
      }
      val result = WallpaperApplier.applyWallpaper(context, wallpaper, target, cropMode, cropSpec)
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

  fun setGalleryLayoutMode(mode: GalleryLayoutMode) {
    viewModelScope.launch { prefsRepository.setGalleryLayoutMode(mode) }
  }

  fun clearAlbumError() {
    _albumErrorMessage.value = null
  }

  fun saveGooglePhotosAlbum(rawUrl: String, onSuccess: () -> Unit = {}) {
    if (_isSavingAlbum.value) return
    viewModelScope.launch {
      _isSavingAlbum.value = true
      _albumErrorMessage.value = null
      val result = repository.validateAndFetchGooglePhotosAlbum(rawUrl, forceRefresh = true)
      result
        .onSuccess { album ->
          prefsRepository.addOrUpdateGooglePhotosAlbum(url = album.sourceUrl, title = album.title)
          _isSavingAlbum.value = false
          _galleryState.update {
            it.copy(
              selectedSource = WallpaperSource.GOOGLE_PHOTOS,
              activeQuery = "",
              searchInput = "",
              wallpapers = album.items.take(24),
              hasMore = album.items.size > 24,
              currentPage = 1,
              isLoading = false,
              isRefreshing = false,
              errorMessage = null,
              activeSource = album.title.ifBlank { "Google Photos" },
            )
          }
          _snackbarMessage.value = "Loaded ${album.items.size} wallpapers from ${album.title}"
          onSuccess()
        }
        .onFailure { err ->
          _isSavingAlbum.value = false
          _albumErrorMessage.value =
            err.localizedMessage ?: "Couldn't load that Google Photos shared album link."
        }
    }
  }

  fun selectGooglePhotosAlbum(url: String, onDone: () -> Unit = {}) {
    if (url.isBlank()) return
    viewModelScope.launch {
      prefsRepository.selectActiveGooglePhotosAlbum(url)
      _galleryState.update {
        it.copy(
          selectedSource = WallpaperSource.GOOGLE_PHOTOS,
          activeQuery = "",
          searchInput = "",
        )
      }
      fetchFirstPage(albumUrlOverride = url)
      onDone()
    }
  }

  fun removeGooglePhotosAlbum(url: String) {
    viewModelScope.launch {
      val wasActive = preferences.value.googlePhotosAlbumUrl == url.trim()
      repository.clearGooglePhotosCache(url)
      val nextActive = prefsRepository.removeGooglePhotosAlbum(url)
      _albumErrorMessage.value = null
      if (_galleryState.value.selectedSource == WallpaperSource.GOOGLE_PHOTOS && wasActive) {
        if (nextActive != null) {
          fetchFirstPage(albumUrlOverride = nextActive.url)
        } else {
          _galleryState.update { it.copy(selectedSource = WallpaperSource.AUTO) }
          fetchFirstPage()
        }
      }
      _snackbarMessage.value = "Removed Google Photos album"
    }
  }

  class Factory(
    private val application: Application,
    private val userId: String?,
    private val auth: FirebaseAuth?,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val favoritesRepository =
        if (userId != null && auth != null) {
          val dbId = application.getString(R.string.firestore_database_id)
          val firestore = FirebaseFirestore.getInstance(dbId)
          FavoritesRepository(firestore = firestore, auth = auth)
        } else {
          null
        }
      return WallpaperViewModel(
        application = application,
        userId = userId,
        favoritesRepository = favoritesRepository,
      ) as T
    }
  }
}
