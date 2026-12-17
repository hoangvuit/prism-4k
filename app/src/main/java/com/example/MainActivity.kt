package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.WallpaperDetailScreen
import com.example.ui.theme.Prism4KTheme
import com.example.ui.viewmodel.WallpaperViewModel

object Routes {
  const val DISCOVER = "discover"
  const val DETAIL = "detail/{wallpaperId}"

  fun detail(id: String): String = "detail/${Uri.encode(id)}"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      Prism4KApp()
    }
  }
}

@Composable
fun Prism4KApp(viewModel: WallpaperViewModel = viewModel()) {
  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val galleryState by viewModel.galleryState.collectAsStateWithLifecycle()
  val detailState by viewModel.detailState.collectAsStateWithLifecycle()

  val navController = rememberNavController()
  val context = LocalContext.current
  var showSettingsSheet by remember { mutableStateOf(false) }

  Prism4KTheme(
    themeMode = preferences.themeMode,
    dynamicColor = preferences.dynamicColor,
  ) {
    NavHost(
      navController = navController,
      startDestination = Routes.DISCOVER,
      modifier = Modifier.fillMaxSize(),
      enterTransition = { fadeIn() },
      exitTransition = { fadeOut() },
      popEnterTransition = { EnterTransition.None },
      popExitTransition = { ExitTransition.None },
    ) {
      composable(Routes.DISCOVER) {
        DiscoverScreen(
          uiState = galleryState,
          onCategorySelect = viewModel::selectCategory,
          onResolutionSelect = viewModel::selectResolution,
          onSortOrderSelect = viewModel::selectSortOrder,
          onSearchInputChange = viewModel::onSearchInputChange,
          onSearchSubmit = viewModel::submitSearch,
          onClearSearch = viewModel::clearSearch,
          onShuffleClick = viewModel::shuffleWallpapers,
          onOpenSettings = { showSettingsSheet = true },
          onWallpaperClick = { item ->
            navController.navigate(Routes.detail(item.id))
          },
          onLoadMore = viewModel::loadNextPage,
          onRetry = viewModel::retry,
        )
      }

      composable(
        route = Routes.DETAIL,
        arguments = listOf(navArgument("wallpaperId") { type = NavType.StringType }),
      ) { backStackEntry ->
        val rawId = backStackEntry.arguments?.getString("wallpaperId").orEmpty()
        val wallpaperId = Uri.decode(rawId)
        val wallpaper = remember(wallpaperId) { viewModel.getWallpaperById(wallpaperId) }

        WallpaperDetailScreen(
          wallpaper = wallpaper,
          detailState = detailState,
          defaultCropMode = preferences.cropMode,
          onBack = { navController.popBackStack() },
          onApplyWallpaper = { item, target, cropMode ->
            viewModel.applyWallpaper(context, item, target, cropMode)
          },
          onSaveWallpaper = { item ->
            viewModel.saveWallpaper(context, item)
          },
          onCompleteSafSave = { uri ->
            viewModel.completeSafSave(context, uri)
          },
          onShareWallpaper = { item, onLaunchChooser ->
            viewModel.shareWallpaper(context, item, onLaunchChooser)
          },
          onCropModeChange = viewModel::setCropMode,
          onClearFeedback = viewModel::clearDetailFeedback,
        )
      }
    }

    if (showSettingsSheet) {
      SettingsSheet(
        preferences = preferences,
        onDismiss = { showSettingsSheet = false },
        onThemeModeChange = viewModel::setThemeMode,
        onDynamicColorChange = viewModel::setDynamicColor,
        onDefaultResolutionChange = { res ->
          viewModel.selectResolution(res)
        },
        onCropModeChange = viewModel::setCropMode,
      )
    }
  }
}
