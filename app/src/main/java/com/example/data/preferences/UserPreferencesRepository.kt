package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CropMode
import com.example.data.model.GalleryLayoutMode
import com.example.data.model.ResolutionFilter
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperTarget
import com.example.ui.theme.ThemeMode
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "prism4k_prefs")

@JsonClass(generateAdapter = true)
data class CachedFavoriteEntry(
  val id: String,
  val title: String,
  val sourceName: String,
  val thumbUrl: String,
  val fullUrl: String,
  val width: Int,
  val height: Int,
  val fileSizeBytes: Long = 0L,
  val category: String = "Photography",
  val colors: List<String> = emptyList(),
  val author: String? = null,
) {
  fun toWallpaperItem(): WallpaperItem =
    WallpaperItem(
      id = id,
      title = title,
      sourceName = sourceName,
      thumbUrl = thumbUrl,
      fullUrl = fullUrl,
      width = width,
      height = height,
      fileSizeBytes = fileSizeBytes,
      category = category,
      colors = colors,
      author = author,
    )

  companion object {
    fun fromWallpaperItem(item: WallpaperItem): CachedFavoriteEntry =
      CachedFavoriteEntry(
        id = item.id,
        title = item.title,
        sourceName = item.sourceName,
        thumbUrl = item.thumbUrl,
        fullUrl = item.fullUrl,
        width = item.width,
        height = item.height,
        fileSizeBytes = item.fileSizeBytes,
        category = item.category,
        colors = item.colors,
        author = item.author,
      )
  }
}

@JsonClass(generateAdapter = true)
data class GooglePhotosAlbumEntry(
  val url: String,
  val title: String,
)

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val dynamicColor: Boolean = false,
  val defaultResolution: ResolutionFilter = ResolutionFilter.FOUR_K,
  val cropMode: CropMode = CropMode.FULL_FRAME,
  val lastAppliedTitle: String? = null,
  val lastAppliedThumbUrl: String? = null,
  val lastAppliedTarget: String? = null,
  val autoRotateEnabled: Boolean = false,
  val autoRotateIntervalHours: Int = 6,
  val autoRotateTarget: WallpaperTarget = WallpaperTarget.BOTH,
  val lastRotatedWallpaperId: String? = null,
  val lastRotatedAtMillis: Long = 0L,
  val cachedFavorites: List<WallpaperItem> = emptyList(),
  val hasSkippedSignIn: Boolean = false,
  val galleryLayoutMode: GalleryLayoutMode = GalleryLayoutMode.MASONRY_2COL,
  val googlePhotosAlbums: List<GooglePhotosAlbumEntry> = emptyList(),
  val activeGooglePhotosAlbumUrl: String = "",
) {
  val activeGooglePhotosAlbum: GooglePhotosAlbumEntry?
    get() =
      googlePhotosAlbums.firstOrNull { it.url == activeGooglePhotosAlbumUrl }
        ?: googlePhotosAlbums.firstOrNull()

  val googlePhotosAlbumUrl: String
    get() = activeGooglePhotosAlbum?.url.orEmpty()

  val googlePhotosAlbumTitle: String
    get() = activeGooglePhotosAlbum?.title.orEmpty()
}

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
    val CROP_MODE = stringPreferencesKey("crop_mode")
    val LAST_APPLIED_TITLE = stringPreferencesKey("last_applied_title")
    val LAST_APPLIED_THUMB = stringPreferencesKey("last_applied_thumb")
    val LAST_APPLIED_TARGET = stringPreferencesKey("last_applied_target")
    val AUTO_ROTATE_ENABLED = booleanPreferencesKey("auto_rotate_enabled")
    val AUTO_ROTATE_INTERVAL_HOURS = intPreferencesKey("auto_rotate_interval_hours")
    val AUTO_ROTATE_TARGET = stringPreferencesKey("auto_rotate_target")
    val LAST_ROTATED_WALLPAPER_ID = stringPreferencesKey("last_rotated_wallpaper_id")
    val LAST_ROTATED_AT_MILLIS = longPreferencesKey("last_rotated_at_millis")
    val CACHED_FAVORITES_JSON = stringPreferencesKey("cached_favorites_json")
    val HAS_SKIPPED_SIGN_IN = booleanPreferencesKey("has_skipped_sign_in")
    val GALLERY_LAYOUT_MODE = stringPreferencesKey("gallery_layout_mode")
    val GOOGLE_PHOTOS_ALBUM_URL = stringPreferencesKey("google_photos_album_url")
    val GOOGLE_PHOTOS_ALBUM_TITLE = stringPreferencesKey("google_photos_album_title")
    val GOOGLE_PHOTOS_ALBUMS_JSON = stringPreferencesKey("google_photos_albums_json")
    val ACTIVE_GOOGLE_PHOTOS_ALBUM_URL = stringPreferencesKey("active_google_photos_album_url")
  }

  private val moshi = Moshi.Builder().build()
  private val listType =
    Types.newParameterizedType(List::class.java, CachedFavoriteEntry::class.java)
  private val favoritesAdapter = moshi.adapter<List<CachedFavoriteEntry>>(listType)
  private val albumsListType =
    Types.newParameterizedType(List::class.java, GooglePhotosAlbumEntry::class.java)
  private val albumsAdapter = moshi.adapter<List<GooglePhotosAlbumEntry>>(albumsListType)

  val preferencesFlow: Flow<UserPreferences> =
    context.dataStore.data.map { prefs ->
      val cachedList =
        prefs[Keys.CACHED_FAVORITES_JSON]
          ?.let { raw -> runCatching { favoritesAdapter.fromJson(raw) }.getOrNull() }
          ?.map { it.toWallpaperItem() }
          .orEmpty()

      val savedAlbums =
        prefs[Keys.GOOGLE_PHOTOS_ALBUMS_JSON]
          ?.let { raw -> runCatching { albumsAdapter.fromJson(raw) }.getOrNull() }
          ?.filter { it.url.isNotBlank() }
          .orEmpty()
          .ifEmpty {
            val legacyUrl = prefs[Keys.GOOGLE_PHOTOS_ALBUM_URL].orEmpty().trim()
            if (legacyUrl.isNotBlank()) {
              listOf(
                GooglePhotosAlbumEntry(
                  url = legacyUrl,
                  title = prefs[Keys.GOOGLE_PHOTOS_ALBUM_TITLE].orEmpty().trim().ifBlank { "Google Photos Album" },
                ),
              )
            } else {
              emptyList()
            }
          }

      val rawActiveUrl = prefs[Keys.ACTIVE_GOOGLE_PHOTOS_ALBUM_URL].orEmpty().trim()
      val activeAlbumUrl =
        savedAlbums.firstOrNull { it.url == rawActiveUrl }?.url
          ?: savedAlbums.firstOrNull()?.url.orEmpty()

      UserPreferences(
        themeMode =
          prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
          } ?: ThemeMode.DARK,
        dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
        defaultResolution =
          prefs[Keys.DEFAULT_RESOLUTION]?.let { name ->
            ResolutionFilter.entries.firstOrNull { it.name == name }
          } ?: ResolutionFilter.FOUR_K,
        cropMode =
          prefs[Keys.CROP_MODE]?.let { name ->
            CropMode.entries.firstOrNull { it.name == name }
          } ?: CropMode.FULL_FRAME,
        lastAppliedTitle = prefs[Keys.LAST_APPLIED_TITLE],
        lastAppliedThumbUrl = prefs[Keys.LAST_APPLIED_THUMB],
        lastAppliedTarget = prefs[Keys.LAST_APPLIED_TARGET],
        autoRotateEnabled = prefs[Keys.AUTO_ROTATE_ENABLED] ?: false,
        autoRotateIntervalHours = (prefs[Keys.AUTO_ROTATE_INTERVAL_HOURS] ?: 6).coerceIn(1, 24),
        autoRotateTarget =
          prefs[Keys.AUTO_ROTATE_TARGET]?.let { name ->
            WallpaperTarget.entries.firstOrNull { it.name == name }
          } ?: WallpaperTarget.BOTH,
        lastRotatedWallpaperId = prefs[Keys.LAST_ROTATED_WALLPAPER_ID],
        lastRotatedAtMillis = prefs[Keys.LAST_ROTATED_AT_MILLIS] ?: 0L,
        cachedFavorites = cachedList,
        hasSkippedSignIn = prefs[Keys.HAS_SKIPPED_SIGN_IN] ?: false,
        galleryLayoutMode =
          prefs[Keys.GALLERY_LAYOUT_MODE]?.let { name ->
            GalleryLayoutMode.entries.firstOrNull { it.name == name }
          } ?: GalleryLayoutMode.MASONRY_2COL,
        googlePhotosAlbums = savedAlbums,
        activeGooglePhotosAlbumUrl = activeAlbumUrl,
      )
    }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setDynamicColor(enabled: Boolean) {
    context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
  }

  suspend fun setDefaultResolution(filter: ResolutionFilter) {
    context.dataStore.edit { it[Keys.DEFAULT_RESOLUTION] = filter.name }
  }

  suspend fun setCropMode(mode: CropMode) {
    context.dataStore.edit { it[Keys.CROP_MODE] = mode.name }
  }

  suspend fun recordLastApplied(title: String, thumbUrl: String, targetLabel: String) {
    context.dataStore.edit {
      it[Keys.LAST_APPLIED_TITLE] = title
      it[Keys.LAST_APPLIED_THUMB] = thumbUrl
      it[Keys.LAST_APPLIED_TARGET] = targetLabel
    }
  }

  suspend fun setAutoRotateEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.AUTO_ROTATE_ENABLED] = enabled }
  }

  suspend fun setAutoRotateIntervalHours(hours: Int) {
    context.dataStore.edit { it[Keys.AUTO_ROTATE_INTERVAL_HOURS] = hours.coerceIn(1, 24) }
  }

  suspend fun setAutoRotateTarget(target: WallpaperTarget) {
    context.dataStore.edit { it[Keys.AUTO_ROTATE_TARGET] = target.name }
  }

  suspend fun updateCachedFavorites(items: List<WallpaperItem>) {
    val entries = items.map { CachedFavoriteEntry.fromWallpaperItem(it) }
    val json = favoritesAdapter.toJson(entries)
    context.dataStore.edit { it[Keys.CACHED_FAVORITES_JSON] = json }
  }

  suspend fun recordAutoRotated(wallpaperId: String, timestampMillis: Long) {
    context.dataStore.edit {
      it[Keys.LAST_ROTATED_WALLPAPER_ID] = wallpaperId
      it[Keys.LAST_ROTATED_AT_MILLIS] = timestampMillis
    }
  }

  suspend fun setHasSkippedSignIn(skipped: Boolean) {
    context.dataStore.edit { it[Keys.HAS_SKIPPED_SIGN_IN] = skipped }
  }

  suspend fun setGalleryLayoutMode(mode: GalleryLayoutMode) {
    context.dataStore.edit { it[Keys.GALLERY_LAYOUT_MODE] = mode.name }
  }

  suspend fun addOrUpdateGooglePhotosAlbum(url: String, title: String) {
    val cleanUrl = url.trim()
    val cleanTitle = title.trim().ifBlank { "Google Photos Album" }
    context.dataStore.edit { prefs ->
      val current = readAlbumsLocked(prefs)
      val updated =
        if (current.any { it.url == cleanUrl }) {
          current.map { if (it.url == cleanUrl) GooglePhotosAlbumEntry(cleanUrl, cleanTitle) else it }
        } else {
          current + GooglePhotosAlbumEntry(cleanUrl, cleanTitle)
        }
      prefs[Keys.GOOGLE_PHOTOS_ALBUMS_JSON] = albumsAdapter.toJson(updated)
      prefs[Keys.ACTIVE_GOOGLE_PHOTOS_ALBUM_URL] = cleanUrl
      prefs.remove(Keys.GOOGLE_PHOTOS_ALBUM_URL)
      prefs.remove(Keys.GOOGLE_PHOTOS_ALBUM_TITLE)
    }
  }

  suspend fun selectActiveGooglePhotosAlbum(url: String) {
    val cleanUrl = url.trim()
    context.dataStore.edit { prefs ->
      val current = readAlbumsLocked(prefs)
      if (current.any { it.url == cleanUrl }) {
        prefs[Keys.ACTIVE_GOOGLE_PHOTOS_ALBUM_URL] = cleanUrl
      }
    }
  }

  suspend fun removeGooglePhotosAlbum(url: String): GooglePhotosAlbumEntry? {
    val cleanUrl = url.trim()
    var nextActive: GooglePhotosAlbumEntry? = null
    context.dataStore.edit { prefs ->
      val current = readAlbumsLocked(prefs)
      val updated = current.filterNot { it.url == cleanUrl }
      val currentActive = prefs[Keys.ACTIVE_GOOGLE_PHOTOS_ALBUM_URL].orEmpty().trim()
      nextActive =
        if (currentActive == cleanUrl || updated.none { it.url == currentActive }) {
          updated.firstOrNull()
        } else {
          updated.firstOrNull { it.url == currentActive }
        }
      if (updated.isEmpty()) {
        prefs.remove(Keys.GOOGLE_PHOTOS_ALBUMS_JSON)
        prefs.remove(Keys.ACTIVE_GOOGLE_PHOTOS_ALBUM_URL)
      } else {
        prefs[Keys.GOOGLE_PHOTOS_ALBUMS_JSON] = albumsAdapter.toJson(updated)
        prefs[Keys.ACTIVE_GOOGLE_PHOTOS_ALBUM_URL] = nextActive?.url.orEmpty()
      }
      prefs.remove(Keys.GOOGLE_PHOTOS_ALBUM_URL)
      prefs.remove(Keys.GOOGLE_PHOTOS_ALBUM_TITLE)
    }
    return nextActive
  }

  private fun readAlbumsLocked(prefs: Preferences): List<GooglePhotosAlbumEntry> {
    val parsed =
      prefs[Keys.GOOGLE_PHOTOS_ALBUMS_JSON]
        ?.let { raw -> runCatching { albumsAdapter.fromJson(raw) }.getOrNull() }
        ?.filter { it.url.isNotBlank() }
        .orEmpty()
    if (parsed.isNotEmpty()) return parsed

    val legacyUrl = prefs[Keys.GOOGLE_PHOTOS_ALBUM_URL].orEmpty().trim()
    return if (legacyUrl.isNotBlank()) {
      listOf(
        GooglePhotosAlbumEntry(
          url = legacyUrl,
          title = prefs[Keys.GOOGLE_PHOTOS_ALBUM_TITLE].orEmpty().trim().ifBlank { "Google Photos Album" },
        ),
      )
    } else {
      emptyList()
    }
  }

  suspend fun clearUserSessionData() {
    context.dataStore.edit {
      it[Keys.AUTO_ROTATE_ENABLED] = false
      it[Keys.HAS_SKIPPED_SIGN_IN] = false
      it.remove(Keys.CACHED_FAVORITES_JSON)
      it.remove(Keys.LAST_ROTATED_WALLPAPER_ID)
      it.remove(Keys.LAST_ROTATED_AT_MILLIS)
    }
  }
}
