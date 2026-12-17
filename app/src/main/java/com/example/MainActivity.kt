package com.example

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.auth.AuthManager
import com.example.data.auth.authStateFlow
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.WallpaperDetailScreen
import com.example.ui.theme.Prism4KTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.WallpaperViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

object Routes {
  const val DISCOVER = "discover"
  const val FAVORITES = "favorites"
  const val DETAIL = "detail/{wallpaperId}"

  fun detail(id: String): String = "detail/${Uri.encode(id)}"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      Prism4KRoot()
    }
  }
}

@Composable
fun Prism4KRoot() {
  val context = LocalContext.current
  val isFirebaseConfigured = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }

  if (!isFirebaseConfigured) {
    Prism4KTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
      AuthScreen(auth = null)
    }
    return
  }

  val auth = remember { FirebaseAuth.getInstance() }
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

  LaunchedEffect(Unit) {
    if (auth.currentUser == null) {
      AuthManager.attemptAutoSignIn(context, auth)
    }
  }

  if (currentUser == null) {
    Prism4KTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
      AuthScreen(auth = auth)
    }
  } else {
    val user = currentUser!!
    key(user.uid) {
      val application = context.applicationContext as Application
      val viewModel: WallpaperViewModel =
        viewModel(
          key = user.uid,
          factory = WallpaperViewModel.Factory(application, user.uid, auth),
        )
      Prism4KApp(
        user = user,
        auth = auth,
        viewModel = viewModel,
      )
    }
  }
}

@Composable
fun Prism4KApp(
  user: FirebaseUser,
  auth: FirebaseAuth,
  viewModel: WallpaperViewModel,
) {
  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val galleryState by viewModel.galleryState.collectAsStateWithLifecycle()
  val detailState by viewModel.detailState.collectAsStateWithLifecycle()
  val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
  val favoriteItems by viewModel.favoriteItems.collectAsStateWithLifecycle()
  val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
  val isRotatingNow by viewModel.isRotatingNow.collectAsStateWithLifecycle()
  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val showTopLevelNav = currentRoute == Routes.DISCOVER || currentRoute == Routes.FAVORITES

  val context = LocalContext.current
  var showSettingsSheet by remember { mutableStateOf(false) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(snackbarMessage) {
    val msg = snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbarMessage()
    }
  }

  val onNavigateTab: (String) -> Unit = { route ->
    if (currentRoute != route) {
      navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
          saveState = true
        }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  Prism4KTheme(
    themeMode = preferences.themeMode,
    dynamicColor = preferences.dynamicColor,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 600.dp

      Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (showTopLevelNav && !useRail) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
            ) {
              NavigationBarItem(
                selected = currentRoute == Routes.DISCOVER,
                onClick = { onNavigateTab(Routes.DISCOVER) },
                icon = {
                  Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = stringResource(R.string.nav_discover),
                  )
                },
                label = { Text(stringResource(R.string.nav_discover)) },
                modifier = Modifier.testTag("nav_discover"),
              )
              NavigationBarItem(
                selected = currentRoute == Routes.FAVORITES,
                onClick = { onNavigateTab(Routes.FAVORITES) },
                icon = {
                  BadgedBox(
                    badge = {
                      if (favoriteItems.isNotEmpty()) {
                        Badge { Text(favoriteItems.size.toString()) }
                      }
                    },
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Favorite,
                      contentDescription = stringResource(R.string.nav_favorites),
                    )
                  }
                },
                label = { Text(stringResource(R.string.nav_favorites)) },
                modifier = Modifier.testTag("nav_favorites"),
              )
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (showTopLevelNav && useRail) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.fillMaxHeight(),
            ) {
              NavigationRailItem(
                selected = currentRoute == Routes.DISCOVER,
                onClick = { onNavigateTab(Routes.DISCOVER) },
                icon = {
                  Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = stringResource(R.string.nav_discover),
                  )
                },
                label = { Text(stringResource(R.string.nav_discover)) },
                modifier = Modifier.testTag("nav_discover"),
              )
              NavigationRailItem(
                selected = currentRoute == Routes.FAVORITES,
                onClick = { onNavigateTab(Routes.FAVORITES) },
                icon = {
                  BadgedBox(
                    badge = {
                      if (favoriteItems.isNotEmpty()) {
                        Badge { Text(favoriteItems.size.toString()) }
                      }
                    },
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Favorite,
                      contentDescription = stringResource(R.string.nav_favorites),
                    )
                  }
                },
                label = { Text(stringResource(R.string.nav_favorites)) },
                modifier = Modifier.testTag("nav_favorites"),
              )
            }
          }

          Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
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
                  favoriteIds = favoriteIds,
                  onCategorySelect = viewModel::selectCategory,
                  onResolutionSelect = viewModel::selectResolution,
                  onSortOrderSelect = viewModel::selectSortOrder,
                  onSourceSelect = viewModel::selectSource,
                  onSearchInputChange = viewModel::onSearchInputChange,
                  onSearchSubmit = viewModel::submitSearch,
                  onClearSearch = viewModel::clearSearch,
                  onShuffleClick = viewModel::shuffleWallpapers,
                  onOpenSettings = { showSettingsSheet = true },
                  onWallpaperClick = { item ->
                    navController.navigate(Routes.detail(item.id))
                  },
                  onToggleFavorite = viewModel::toggleFavorite,
                  onLoadMore = viewModel::loadNextPage,
                  onRetry = viewModel::retry,
                )
              }

              composable(Routes.FAVORITES) {
                FavoritesScreen(
                  favoritesState = favoritesState,
                  favoriteItems = favoriteItems,
                  preferences = preferences,
                  isRotatingNow = isRotatingNow,
                  onToggleAutoRotate = viewModel::setAutoRotateEnabled,
                  onSelectIntervalHours = viewModel::setAutoRotateIntervalHours,
                  onSelectRotateTarget = viewModel::setAutoRotateTarget,
                  onRotateNow = viewModel::rotateFavoriteNow,
                  onWallpaperClick = { item ->
                    navController.navigate(Routes.detail(item.id))
                  },
                  onRemoveFavorite = viewModel::toggleFavorite,
                  onExploreClick = { onNavigateTab(Routes.DISCOVER) },
                  onOpenSettings = { showSettingsSheet = true },
                )
              }

              composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("wallpaperId") { type = NavType.StringType }),
              ) { backStack ->
                val rawId = backStack.arguments?.getString("wallpaperId").orEmpty()
                val wallpaperId = Uri.decode(rawId)
                val wallpaper =
                  remember(wallpaperId, favoriteItems) {
                    viewModel.getWallpaperById(wallpaperId)
                  }

                WallpaperDetailScreen(
                  wallpaper = wallpaper,
                  detailState = detailState,
                  defaultCropMode = preferences.cropMode,
                  isFavorite = wallpaper != null && wallpaper.id in favoriteIds,
                  onBack = { navController.popBackStack() },
                  onToggleFavorite = viewModel::toggleFavorite,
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
          }
        }
      }

      if (showSettingsSheet) {
        SettingsSheet(
          preferences = preferences,
          userDisplayName = user.displayName,
          userEmail = user.email,
          onDismiss = { showSettingsSheet = false },
          onThemeModeChange = viewModel::setThemeMode,
          onDynamicColorChange = viewModel::setDynamicColor,
          onDefaultResolutionChange = { res ->
            viewModel.selectResolution(res)
          },
          onCropModeChange = viewModel::setCropMode,
          onSignOut = { viewModel.signOut(auth) },
        )
      }
    }
  }
}
