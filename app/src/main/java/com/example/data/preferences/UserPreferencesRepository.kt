package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CropMode
import com.example.data.model.ResolutionFilter
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "prism4k_prefs")

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val dynamicColor: Boolean = false,
  val defaultResolution: ResolutionFilter = ResolutionFilter.FOUR_K,
  val cropMode: CropMode = CropMode.CENTER_CROP,
  val lastAppliedTitle: String? = null,
  val lastAppliedThumbUrl: String? = null,
  val lastAppliedTarget: String? = null,
)

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
    val CROP_MODE = stringPreferencesKey("crop_mode")
    val LAST_APPLIED_TITLE = stringPreferencesKey("last_applied_title")
    val LAST_APPLIED_THUMB = stringPreferencesKey("last_applied_thumb")
    val LAST_APPLIED_TARGET = stringPreferencesKey("last_applied_target")
  }

  val preferencesFlow: Flow<UserPreferences> =
    context.dataStore.data.map { prefs ->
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
          } ?: CropMode.CENTER_CROP,
        lastAppliedTitle = prefs[Keys.LAST_APPLIED_TITLE],
        lastAppliedThumbUrl = prefs[Keys.LAST_APPLIED_THUMB],
        lastAppliedTarget = prefs[Keys.LAST_APPLIED_TARGET],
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
}
