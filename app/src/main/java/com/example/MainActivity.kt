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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.data.auth.findActivity
import com.example.data.model.WallpaperItem
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HelpFaqScreen
import com.example.ui.screens.WallpaperDetailScreen
import com.example.ui.theme.Prism4KTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.WallpaperViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

object Routes {
  const val DISCOVER = "discover"
  const val FAVORITES = "favorites"
  const val HELP = "help"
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
  val scope = rememberCoroutineScope()
  val isFirebaseConfigured = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
  val auth = remember(isFirebaseConfigured) {
    if (isFirebaseConfigured) FirebaseAuth.getInstance() else null
  }

  val authFlow = remember(auth) { auth?.authStateFlow() ?: flowOf(null) }
  val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = auth?.currentUser)

  val prefsRepo = remember(context) { UserPreferencesRepository(context.applicationContext) }
  val hasSkippedSignIn by remember(prefsRepo) {
    prefsRepo.preferencesFlow.map { it.hasSkippedSignIn }
  }.collectAsStateWithLifecycle(initialValue = null)

  var isSigningIn by remember { mutableStateOf(false) }
  var signInErrorMessage by remember { mutableStateOf<String?>(null) }
  var pendingFavoriteAfterSignIn by remember { mutableStateOf<WallpaperItem?>(null) }
  var pendingFavoritePrompt by remember { mutableStateOf<WallpaperItem?>(null) }

  LaunchedEffect(auth, hasSkippedSignIn) {
    if (auth != null && auth.currentUser == null && hasSkippedSignIn == false) {
      AuthManager.attemptAutoSignIn(context, auth)
    }
  }

  if (currentUser == null && hasSkippedSignIn == null) {
    Prism4KTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
      Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    }
    return
  }

  val showMainApp = currentUser != null || hasSkippedSignIn == true
  if (!showMainApp) {
    Prism4KTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
      AuthScreen(
        auth = auth,
        onContinueAsGuest = {
          scope.launch { prefsRepo.setHasSkippedSignIn(true) }
        },
      )
    }
    return
  }

  val activeUser = currentUser
  val instanceKey = activeUser?.uid ?: "guest"
  val application = context.applicationContext as Application
  val viewModel: WallpaperViewModel =
    viewModel(
      key = instanceKey,
      factory = WallpaperViewModel.Factory(application, activeUser?.uid, auth),
    )

  LaunchedEffect(activeUser?.uid, pendingFavoriteAfterSignIn) {
    val pending = pendingFavoriteAfterSignIn
    if (activeUser != null && pending != null) {
      viewModel.ensureFavorite(pending)
      pendingFavoriteAfterSignIn = null
      pendingFavoritePrompt = null
    }
  }

  val triggerGoogleSignIn: (WallpaperItem?) -> Unit = { pendingItem ->
    if (!isSigningIn) {
      if (auth == null) {
        signInErrorMessage = "Firebase configuration (google-services.json) is missing in this build."
      } else {
        val activity = context.findActivity()
        if (activity == null) {
          signInErrorMessage = "Unable to access sign-in window."
        } else {
          scope.launch {
            isSigningIn = true
            signInErrorMessage = null
            pendingFavoriteAfterSignIn = pendingItem
            AuthManager.signInWithGoogleInteractive(activity, auth)
              .onSuccess {
                prefsRepo.setHasSkippedSignIn(false)
                pendingFavoritePrompt = null
              }
              .onFailure { err ->
                pendingFavoriteAfterSignIn = null
                signInErrorMessage = err.localizedMessage ?: "Google Sign-In failed"
              }
            isSigningIn = false
          }
        }
      }
    }
  }

  Prism4KApp(
    user = activeUser,
    auth = auth,
    viewModel = viewModel,
    isSigningIn = isSigningIn,
    signInErrorMessage = signInErrorMessage,
    pendingFavoritePrompt = pendingFavoritePrompt,
    onRequestFavoriteSignIn = { item ->
      signInErrorMessage = null
      pendingFavoritePrompt = item
    },
    onDismissFavoriteSignIn = {
      if (!isSigningIn) {
        pendingFavoritePrompt = null
        signInErrorMessage = null
      }
    },
    onSignInWithGoogle = { pendingItem ->
      triggerGoogleSignIn(pendingItem)
    },
    onClearSignInError = { signInErrorMessage = null },
  )
}

@Composable
fun Prism4KApp(
  user: FirebaseUser?,
  auth: FirebaseAuth?,
  viewModel: WallpaperViewModel,
  isSigningIn: Boolean,
  signInErrorMessage: String?,
  pendingFavoritePrompt: WallpaperItem?,
  onRequestFavoriteSignIn: (WallpaperItem) -> Unit,
  onDismissFavoriteSignIn: () -> Unit,
  onSignInWithGoogle: (WallpaperItem?) -> Unit,
  onClearSignInError: () -> Unit,
) {
  val isGuest = user == null
  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val galleryState by viewModel.galleryState.collectAsStateWithLifecycle()
  val detailState by viewModel.detailState.collectAsStateWithLifecycle()
  val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
  val favoriteItems by viewModel.favoriteItems.collectAsStateWithLifecycle()
  val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
  val isRotatingNow by viewModel.isRotatingNow.collectAsStateWithLifecycle()
  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
  val isSavingAlbum by viewModel.isSavingAlbum.collectAsStateWithLifecycle()
  val albumErrorMessage by viewModel.albumErrorMessage.collectAsStateWithLifecycle()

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

  val handleToggleFavorite: (WallpaperItem) -> Unit = { item ->
    if (isGuest) {
      onRequestFavoriteSignIn(item)
    } else {
      viewModel.toggleFavorite(item)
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
                onClick = {
                  onClearSignInError()
                  onNavigateTab(Routes.FAVORITES)
                },
                icon = {
                  BadgedBox(
                    badge = {
                      if (!isGuest && favoriteItems.isNotEmpty()) {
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
                onClick = {
                  onClearSignInError()
                  onNavigateTab(Routes.FAVORITES)
                },
                icon = {
                  BadgedBox(
                    badge = {
                      if (!isGuest && favoriteItems.isNotEmpty()) {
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
                  layoutMode = preferences.galleryLayoutMode,
                  onLayoutModeSelect = viewModel::setGalleryLayoutMode,
                  onCategorySelect = viewModel::selectCategory,
                  onResolutionSelect = viewModel::selectResolution,
                  onSortOrderSelect = viewModel::selectSortOrder,
                  onSourceSelect = viewModel::selectSource,
                  googlePhotosAlbums = preferences.googlePhotosAlbums,
                  activeGooglePhotosAlbumUrl = preferences.googlePhotosAlbumUrl,
                  onSelectGooglePhotosAlbum = { url -> viewModel.selectGooglePhotosAlbum(url) },
                  onSearchInputChange = viewModel::onSearchInputChange,
                  onSearchSubmit = viewModel::submitSearch,
                  onClearSearch = viewModel::clearSearch,
                  onShuffleClick = viewModel::shuffleWallpapers,
                  onOpenSettings = {
                    onClearSignInError()
                    showSettingsSheet = true
                  },
                  onWallpaperClick = { item ->
                    navController.navigate(Routes.detail(item.id))
                  },
                  onToggleFavorite = handleToggleFavorite,
                  onLoadMore = viewModel::loadNextPage,
                  onRetry = viewModel::retry,
                  onRefresh = viewModel::refresh,
                )
              }

              composable(Routes.FAVORITES) {
                FavoritesScreen(
                  isGuest = isGuest,
                  isSigningIn = isSigningIn,
                  signInErrorMessage = signInErrorMessage,
                  favoritesState = favoritesState,
                  favoriteItems = favoriteItems,
                  preferences = preferences,
                  isRotatingNow = isRotatingNow,
                  onSignInWithGoogle = { onSignInWithGoogle(null) },
                  onToggleAutoRotate = viewModel::setAutoRotateEnabled,
                  onSelectIntervalHours = viewModel::setAutoRotateIntervalHours,
                  onSelectRotateTarget = viewModel::setAutoRotateTarget,
                  onRotateNow = viewModel::rotateFavoriteNow,
                  onWallpaperClick = { item ->
                    navController.navigate(Routes.detail(item.id))
                  },
                  onRemoveFavorite = handleToggleFavorite,
                  onExploreClick = { onNavigateTab(Routes.DISCOVER) },
                  onOpenSettings = {
                    onClearSignInError()
                    showSettingsSheet = true
                  },
                )
              }

              composable(Routes.HELP) {
                HelpFaqScreen(
                  onBack = { navController.popBackStack() },
                )
              }

              composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("wallpaperId") { type = NavType.StringType }),
              ) { backStack ->
                val rawId = backStack.arguments?.getString("wallpaperId").orEmpty()
                val wallpaperId = Uri.decode(rawId)
                var retainedWallpaper by remember(wallpaperId) {
                  mutableStateOf(viewModel.getWallpaperById(wallpaperId))
                }
                val liveWallpaper =
                  remember(wallpaperId, viewModel, favoriteItems, galleryState.wallpapers) {
                    viewModel.getWallpaperById(wallpaperId)
                  }
                LaunchedEffect(liveWallpaper) {
                  if (liveWallpaper != null) {
                    retainedWallpaper = liveWallpaper
                  }
                }
                val wallpaper = liveWallpaper ?: retainedWallpaper

                WallpaperDetailScreen(
                  wallpaper = wallpaper,
                  detailState = detailState,
                  defaultCropMode = preferences.cropMode,
                  isFavorite = wallpaper != null && wallpaper.id in favoriteIds,
                  onBack = { navController.popBackStack() },
                  onToggleFavorite = handleToggleFavorite,
                  onApplyWallpaper = { item, target, cropMode, cropSpec ->
                    viewModel.applyWallpaper(context, item, target, cropMode, cropSpec)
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
          isGuest = isGuest,
          isSigningIn = isSigningIn,
          signInErrorMessage = signInErrorMessage,
          userDisplayName = user?.displayName,
          userEmail = user?.email,
          onDismiss = {
            if (!isSigningIn) {
              showSettingsSheet = false
              onClearSignInError()
            }
          },
          onThemeModeChange = viewModel::setThemeMode,
          onDynamicColorChange = viewModel::setDynamicColor,
          onDefaultResolutionChange = { res ->
            viewModel.selectResolution(res)
          },
          onCropModeChange = viewModel::setCropMode,
          isGooglePhotosActive =
            galleryState.selectedSource == com.example.data.model.WallpaperSource.GOOGLE_PHOTOS,
          isSavingAlbum = isSavingAlbum,
          albumErrorMessage = albumErrorMessage,
          onSaveGooglePhotosAlbum = { url ->
            viewModel.saveGooglePhotosAlbum(url) {
              showSettingsSheet = false
            }
          },
          onSelectGooglePhotosAlbum = { url ->
            viewModel.selectGooglePhotosAlbum(url) {
              showSettingsSheet = false
            }
          },
          onRemoveGooglePhotosAlbum = viewModel::removeGooglePhotosAlbum,
          onClearAlbumError = viewModel::clearAlbumError,
          onOpenHelpFaq = {
            navController.navigate(Routes.HELP) {
              launchSingleTop = true
            }
          },
          onSignInWithGoogle = { onSignInWithGoogle(null) },
          onSignOut = { viewModel.signOut(auth) },
        )
      }

      if (isGuest && pendingFavoritePrompt != null) {
        SignInForFavoritesSheet(
          wallpaperTitle = pendingFavoritePrompt.title,
          isSigningIn = isSigningIn,
          errorMessage = signInErrorMessage,
          onSignInWithGoogle = { onSignInWithGoogle(pendingFavoritePrompt) },
          onDismiss = onDismissFavoriteSignIn,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignInForFavoritesSheet(
  wallpaperTitle: String,
  isSigningIn: Boolean,
  errorMessage: String?,
  onSignInWithGoogle: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 24.dp)
          .navigationBarsPadding()
          .padding(bottom = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier =
          Modifier.size(52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Favorite,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(24.dp),
        )
      }

      Text(
        text = "Save & Sync Favorites",
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
      )

      Text(
        text = "Sign in with Google to save \"$wallpaperTitle\" to your Favorite Collection and enable automatic wallpaper rotation.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      if (!errorMessage.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      Button(
        onClick = onSignInWithGoogle,
        enabled = !isSigningIn,
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("favorite_prompt_sign_in_button"),
      ) {
        if (isSigningIn) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Signing in…", fontWeight = FontWeight.Bold)
        } else {
          Text(
            text = stringResource(R.string.sign_in_google),
            fontWeight = FontWeight.Bold,
          )
        }
      }

      TextButton(
        onClick = onDismiss,
        enabled = !isSigningIn,
        modifier = Modifier.height(48.dp).testTag("favorite_prompt_dismiss_button"),
      ) {
        Text("Not now", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}
