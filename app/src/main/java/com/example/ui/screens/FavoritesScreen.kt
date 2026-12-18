package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.GalleryLayoutMode
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperTarget
import com.example.data.preferences.UserPreferences
import com.example.data.repository.FavoritesUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ROTATION_INTERVAL_HOURS = listOf(1, 3, 6, 12, 24)

@Composable
fun FavoritesScreen(
  isGuest: Boolean,
  isSigningIn: Boolean,
  signInErrorMessage: String?,
  favoritesState: FavoritesUiState,
  favoriteItems: List<WallpaperItem>,
  preferences: UserPreferences,
  isRotatingNow: Boolean,
  onSignInWithGoogle: () -> Unit,
  onToggleAutoRotate: (Boolean) -> Unit,
  onSelectIntervalHours: (Int) -> Unit,
  onSelectRotateTarget: (WallpaperTarget) -> Unit,
  onRotateNow: () -> Unit,
  onWallpaperClick: (WallpaperItem) -> Unit,
  onRemoveFavorite: (WallpaperItem) -> Unit,
  onExploreClick: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).statusBarsPadding(),
    ) {
      // Top Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = stringResource(R.string.nav_favorites),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            if (!isGuest) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = "${favoriteItems.size} SAVED",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }
          Text(
            text =
              if (isGuest) {
                "Sign in to sync Favorites & auto-rotation"
              } else {
                "Synced 4K collection & automatic rotation"
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("favorites_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = stringResource(R.string.settings),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val gridState = rememberLazyStaggeredGridState()
        val columns =
          when (preferences.galleryLayoutMode) {
            GalleryLayoutMode.SHOWCASE_1COL -> 1
            GalleryLayoutMode.MASONRY_2COL -> if (maxWidth >= 900.dp) 3 else 2
            GalleryLayoutMode.COMPACT_3COL -> if (maxWidth >= 900.dp) 4 else 3
          }
        val spacing = if (columns == 3 || columns == 4) 8.dp else 12.dp

        LazyVerticalStaggeredGrid(
          columns = StaggeredGridCells.Fixed(columns),
          state = gridState,
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(spacing),
          verticalItemSpacing = spacing,
          modifier = Modifier.fillMaxSize().testTag("favorites_grid"),
        ) {
          if (isGuest) {
            item(span = StaggeredGridItemSpan.FullLine) {
              GuestFavoritesCard(
                isSigningIn = isSigningIn,
                errorMessage = signInErrorMessage,
                onSignInWithGoogle = onSignInWithGoogle,
                onExploreClick = onExploreClick,
              )
            }
          } else {
            item(span = StaggeredGridItemSpan.FullLine) {
              AutoWallpaperControlCard(
                preferences = preferences,
                favoriteCount = favoriteItems.size,
                isRotatingNow = isRotatingNow,
                onToggleAutoRotate = onToggleAutoRotate,
                onSelectIntervalHours = onSelectIntervalHours,
                onSelectRotateTarget = onSelectRotateTarget,
                onRotateNow = onRotateNow,
              )
            }

            when (favoritesState) {
              is FavoritesUiState.Loading -> {
                item(span = StaggeredGridItemSpan.FullLine) {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                  }
                }
              }

              is FavoritesUiState.Error -> {
                item(span = StaggeredGridItemSpan.FullLine) {
                  Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = favoritesState.message,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                      modifier = Modifier.padding(18.dp),
                    )
                  }
                }
              }

              is FavoritesUiState.Success -> {
                if (favoriteItems.isEmpty()) {
                  item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyFavoritesCard(onExploreClick = onExploreClick)
                  }
                } else {
                  items(
                    items = favoriteItems,
                    key = { it.id },
                  ) { item ->
                    FavoriteWallpaperCard(
                      item = item,
                      onClick = { onWallpaperClick(item) },
                      onRemoveFavorite = { onRemoveFavorite(item) },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoWallpaperControlCard(
  preferences: UserPreferences,
  favoriteCount: Int,
  isRotatingNow: Boolean,
  onToggleAutoRotate: (Boolean) -> Unit,
  onSelectIntervalHours: (Int) -> Unit,
  onSelectRotateTarget: (WallpaperTarget) -> Unit,
  onRotateNow: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    modifier =
      Modifier.fillMaxWidth()
        .border(
          width = 1.dp,
          color =
            if (preferences.autoRotateEnabled) {
              MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
              MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            },
          shape = RoundedCornerShape(24.dp),
        ),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.size(42.dp)
                .clip(CircleShape)
                .background(
                  if (preferences.autoRotateEnabled) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.primaryContainer
                  },
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint =
                if (preferences.autoRotateEnabled) {
                  MaterialTheme.colorScheme.onPrimary
                } else {
                  MaterialTheme.colorScheme.primary
                },
              modifier = Modifier.size(21.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.auto_rotate_title),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                when {
                  !preferences.autoRotateEnabled -> "Cycle through your Favorite Collection automatically"
                  favoriteCount == 0 -> "Armed — add wallpapers below to start rotating"
                  else -> "Rotating every ${preferences.autoRotateIntervalHours}h on ${preferences.autoRotateTarget.label}"
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Switch(
          checked = preferences.autoRotateEnabled,
          onCheckedChange = onToggleAutoRotate,
          modifier = Modifier.testTag("auto_rotate_switch"),
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Change Frequency",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ROTATION_INTERVAL_HOURS.forEach { hours ->
            val selected = preferences.autoRotateIntervalHours == hours
            FilterChip(
              selected = selected,
              onClick = { onSelectIntervalHours(hours) },
              modifier = Modifier.testTag("interval_chip_${hours}h"),
              label = { Text("${hours}h") },
              leadingIcon =
                if (selected) {
                  {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                } else {
                  null
                },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Apply Target",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          WallpaperTarget.entries.forEach { target ->
            val selected = preferences.autoRotateTarget == target
            val shortTarget =
              when (target) {
                WallpaperTarget.HOME -> "Home"
                WallpaperTarget.LOCK -> "Lock"
                WallpaperTarget.BOTH -> "Home & Lock"
              }
            FilterChip(
              selected = selected,
              onClick = { onSelectRotateTarget(target) },
              modifier = Modifier.testTag("rotate_target_${target.name.lowercase()}"),
              label = { Text(shortTarget) },
              leadingIcon =
                if (selected) {
                  {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                } else {
                  null
                },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val statusText =
          if (preferences.lastRotatedAtMillis > 0L) {
            val formatted =
              SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                .format(Date(preferences.lastRotatedAtMillis))
            "Last rotated $formatted"
          } else {
            "$favoriteCount in rotation pool"
          }
        Text(
          text = statusText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.width(10.dp))

        FilledTonalButton(
          onClick = onRotateNow,
          enabled = favoriteCount > 0 && !isRotatingNow,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.height(48.dp).testTag("rotate_now_button"),
        ) {
          if (isRotatingNow) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Applying…")
          } else {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.rotate_now),
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FavoriteWallpaperCard(
  item: WallpaperItem,
  onClick: () -> Unit,
  onRemoveFavorite: () -> Unit,
) {
  val cardAspect = item.aspectRatio.coerceIn(0.56f, 1.35f)
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .aspectRatio(cardAspect)
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onClick)
        .testTag("favorite_card_${item.id}"),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    tonalElevation = 2.dp,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model = item.thumbUrl,
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Black.copy(alpha = 0.22f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.78f),
                  ),
              ),
            ),
      )

      IconButton(
        onClick = onRemoveFavorite,
        modifier = Modifier.align(Alignment.TopStart).testTag("remove_favorite_${item.id}"),
      ) {
        Box(
          modifier =
            Modifier.size(32.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.56f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = "Remove ${item.title} from favorites",
            tint = Color(0xFFF43F5E),
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Surface(
        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
        shape = RoundedCornerShape(8.dp),
        color = Color.Black.copy(alpha = 0.58f),
      ) {
        Text(
          text = item.resolutionBadge,
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFFBBF24),
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
      }

      Column(
        modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart).padding(12.dp),
      ) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = item.dimensionsLabel,
          style = MaterialTheme.typography.labelMedium,
          color = Color.White.copy(alpha = 0.85f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun EmptyFavoritesCard(
  onExploreClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
  ) {
    Box {
      Image(
        painter = painterResource(id = R.drawable.img_gallery_backdrop_1797511872340),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = 0.24f,
        modifier = Modifier.matchParentSize(),
      )
      Column(
        modifier = Modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(54.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp),
          )
        }
        Text(
          text = "Your Favorite Collection is Empty",
          style = MaterialTheme.typography.titleLarge,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "Tap the heart on any 4K wallpaper in Discover to save it here and include it in your automatic rotation pool.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Button(
          onClick = onExploreClick,
          shape = RoundedCornerShape(16.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.height(48.dp).testTag("explore_wallpapers_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Explore,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Explore 4K Wallpapers",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@Composable
private fun GuestFavoritesCard(
  isSigningIn: Boolean,
  errorMessage: String?,
  onSignInWithGoogle: () -> Unit,
  onExploreClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
  ) {
    Box {
      Image(
        painter = painterResource(id = R.drawable.img_gallery_backdrop_1797511872340),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = 0.24f,
        modifier = Modifier.matchParentSize(),
      )
      Column(
        modifier = Modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier =
            Modifier.size(58.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.CloudSync,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
          )
        }
        Text(
          text = "Sync Your Favorite Collection",
          style = MaterialTheme.typography.titleLarge,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "You are currently browsing as a guest. Sign in with Google to save favorite 4K wallpapers across devices and automate backdrop rotation.",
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
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("favorites_sign_in_button"),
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
        OutlinedButton(
          onClick = onExploreClick,
          enabled = !isSigningIn,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("guest_explore_wallpapers_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Explore,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Keep Browsing Wallpapers",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}
