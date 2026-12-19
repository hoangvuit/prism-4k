package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Water
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.GalleryLayoutMode
import com.example.data.model.ResolutionFilter
import com.example.data.model.SortOrder
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperSource
import com.example.data.preferences.GooglePhotosAlbumEntry
import com.example.ui.viewmodel.GalleryUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
  uiState: GalleryUiState,
  favoriteIds: Set<String>,
  layoutMode: GalleryLayoutMode,
  onLayoutModeSelect: (GalleryLayoutMode) -> Unit,
  onCategorySelect: (WallpaperCategory) -> Unit,
  onResolutionSelect: (ResolutionFilter) -> Unit,
  onSortOrderSelect: (SortOrder) -> Unit,
  onSourceSelect: (WallpaperSource) -> Unit,
  googlePhotosAlbums: List<GooglePhotosAlbumEntry> = emptyList(),
  activeGooglePhotosAlbumUrl: String = "",
  onSelectGooglePhotosAlbum: (String) -> Unit = {},
  onSearchInputChange: (String) -> Unit,
  onSearchSubmit: () -> Unit,
  onClearSearch: () -> Unit,
  onShuffleClick: () -> Unit,
  onOpenSettings: () -> Unit,
  onWallpaperClick: (WallpaperItem) -> Unit,
  onToggleFavorite: (WallpaperItem) -> Unit,
  onLoadMore: () -> Unit,
  onRetry: () -> Unit,
  onRefresh: () -> Unit,
) {
  val gridState = rememberLazyStaggeredGridState()
  val focusManager = LocalFocusManager.current
  val scope = rememberCoroutineScope()

  val shouldLoadMore by remember {
    derivedStateOf {
      val layoutInfo = gridState.layoutInfo
      val totalItems = layoutInfo.totalItemsCount
      val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
      totalItems >= 6 && lastVisible >= totalItems - 5
    }
  }

  val showScrollToTop by remember {
    derivedStateOf { gridState.firstVisibleItemIndex >= 5 }
  }

  LaunchedEffect(shouldLoadMore, uiState.wallpapers.size) {
    if (shouldLoadMore && !uiState.isLoading && !uiState.isLoadingMore && uiState.hasMore) {
      onLoadMore()
    }
  }

  // Only reset scroll to top when the user actually changes filters/search or receives a fresh batch
  // (such as Shuffle), never when returning from WallpaperDetailScreen.
  val filterKey =
    "${uiState.selectedCategory.name}|${uiState.resolutionFilter.name}|${uiState.sortOrder.name}|${uiState.selectedSource.name}|${uiState.activeQuery}"
  val firstWallpaperId = uiState.wallpapers.firstOrNull()?.id.orEmpty()
  var lastFilterKey by rememberSaveable { mutableStateOf(filterKey) }
  var lastFirstId by rememberSaveable { mutableStateOf(firstWallpaperId) }

  LaunchedEffect(filterKey, firstWallpaperId, uiState.isLoading) {
    val filterChanged = lastFilterKey != filterKey
    val freshBatchLoaded = !uiState.isLoading && firstWallpaperId.isNotEmpty() && lastFirstId.isNotEmpty() && lastFirstId != firstWallpaperId
    if (filterChanged || freshBatchLoaded) {
      lastFilterKey = filterKey
      lastFirstId = firstWallpaperId
      gridState.scrollToItem(0)
    } else if (!uiState.isLoading && firstWallpaperId.isNotEmpty() && lastFirstId.isEmpty()) {
      lastFirstId = firstWallpaperId
    }
  }

  val isScrolled by remember {
    derivedStateOf {
      gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 35
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).statusBarsPadding(),
    ) {
      // Top Studio Header (hides when scrolling)
      AnimatedVisibility(
        visible = !isScrolled,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
      ) {
        StudioTopHeader(
          activeSource = uiState.activeSource,
          layoutMode = layoutMode,
          onLayoutModeSelect = onLayoutModeSelect,
          onShuffleClick = onShuffleClick,
          onOpenSettings = onOpenSettings,
        )
      }

      // Search Pill (Sticky at top)
      SearchBarRow(
        value = uiState.searchInput,
        onValueChange = onSearchInputChange,
        onSearch = {
          focusManager.clearFocus()
          onSearchSubmit()
        },
        onClear = {
          focusManager.clearFocus()
          onClearSearch()
        },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
      )

      // Categories Row & Filter Sort Bar (hide when scrolling)
      AnimatedVisibility(
        visible = !isScrolled,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
      ) {
        Column {
          CategoryChipsRow(
            selectedCategory = uiState.selectedCategory,
            hasActiveSearch = uiState.activeQuery.isNotBlank(),
            onCategorySelect = onCategorySelect,
          )
          FilterSortBar(
            resolutionFilter = uiState.resolutionFilter,
            sortOrder = uiState.sortOrder,
            selectedSource = uiState.selectedSource,
            googlePhotosAlbums = googlePhotosAlbums,
            activeGooglePhotosAlbumUrl = activeGooglePhotosAlbumUrl,
            onResolutionSelect = onResolutionSelect,
            onSortOrderSelect = onSortOrderSelect,
            onSourceSelect = onSourceSelect,
            onSelectGooglePhotosAlbum = onSelectGooglePhotosAlbum,
          )
        }
      }

      // Main Content Area
      PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          when {
            uiState.isLoading -> {
              LoadingSkeletonGrid(layoutMode = layoutMode)
            }
            uiState.wallpapers.isEmpty() -> {
              EmptyOrErrorState(
                message = uiState.errorMessage ?: "No 4K wallpapers found.",
                onRetry = onRetry,
              )
            }
            else -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
              val columns =
                when (layoutMode) {
                  GalleryLayoutMode.SHOWCASE_1COL -> 1
                  GalleryLayoutMode.MASONRY_2COL -> if (maxWidth >= 900.dp) 3 else 2
                  GalleryLayoutMode.COMPACT_3COL -> if (maxWidth >= 900.dp) 4 else 3
                }

              val spacing =
                when (layoutMode) {
                  GalleryLayoutMode.SHOWCASE_1COL -> 16.dp
                  GalleryLayoutMode.MASONRY_2COL -> 12.dp
                  GalleryLayoutMode.COMPACT_3COL -> 8.dp
                }

              LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columns),
                state = gridState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalItemSpacing = spacing,
                modifier = Modifier.fillMaxSize().navigationBarsPadding().testTag("wallpaper_grid"),
              ) {
                itemsIndexed(
                  items = uiState.wallpapers,
                  key = { _, item -> item.id },
                  span = { index, _ ->
                    if (layoutMode == GalleryLayoutMode.MASONRY_2COL && index == 0) {
                      StaggeredGridItemSpan.FullLine
                    } else {
                      StaggeredGridItemSpan.SingleLane
                    }
                  },
                ) { index, item ->
                  val isFav = item.id in favoriteIds
                  when (layoutMode) {
                    GalleryLayoutMode.SHOWCASE_1COL -> {
                      ShowcaseWallpaperCard(
                        item = item,
                        isFavorite = isFav,
                        isFeatured = index == 0,
                        onClick = { onWallpaperClick(item) },
                        onToggleFavorite = { onToggleFavorite(item) },
                      )
                    }
                    GalleryLayoutMode.MASONRY_2COL -> {
                      if (index == 0) {
                        FeaturedSpotlightCard(
                          item = item,
                          isFavorite = isFav,
                          onClick = { onWallpaperClick(item) },
                          onToggleFavorite = { onToggleFavorite(item) },
                        )
                      } else {
                        MasonryWallpaperCard(
                          item = item,
                          isFavorite = isFav,
                          onClick = { onWallpaperClick(item) },
                          onToggleFavorite = { onToggleFavorite(item) },
                        )
                      }
                    }
                    GalleryLayoutMode.COMPACT_3COL -> {
                      CompactWallpaperCard(
                        item = item,
                        isFavorite = isFav,
                        onClick = { onWallpaperClick(item) },
                        onToggleFavorite = { onToggleFavorite(item) },
                      )
                    }
                  }
                }

                if (uiState.isLoadingMore) {
                  item(span = StaggeredGridItemSpan.FullLine) {
                    Box(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
              }

              androidx.compose.animation.AnimatedVisibility(
                visible = showScrollToTop,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 16.dp),
              ) {
                Surface(
                  onClick = { scope.launch { gridState.animateScrollToItem(0) } },
                  shape = RoundedCornerShape(20.dp),
                  color = Color(0xFF101829).copy(alpha = 0.88f),
                  tonalElevation = 6.dp,
                  shadowElevation = 6.dp,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("scroll_to_top_button"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.KeyboardArrowUp,
                      contentDescription = "Back to top",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = "Top",
                      style = MaterialTheme.typography.labelLarge,
                      color = Color.White,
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
}

@Composable
private fun StudioTopHeader(
  activeSource: String,
  layoutMode: GalleryLayoutMode,
  onLayoutModeSelect: (GalleryLayoutMode) -> Unit,
  onShuffleClick: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  var showLayoutMenu by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
        ) {
          Text(
            text = "4K UHD",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
      }
      Text(
        text = "Curated from $activeSource",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      Box {
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = { showLayoutMenu = true })
              .testTag("layout_mode_button"),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = layoutMode.icon(),
                contentDescription = "Change list layout",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
              )
              Text(
                text = layoutMode.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        DropdownMenu(
          expanded = showLayoutMenu,
          onDismissRequest = { showLayoutMenu = false },
        ) {
          GalleryLayoutMode.entries.forEach { option ->
            DropdownMenuItem(
              leadingIcon = {
                Icon(
                  imageVector = option.icon(),
                  contentDescription = null,
                  tint =
                    if (option == layoutMode) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
              },
              text = {
                Column {
                  Text(
                    text = option.label,
                    fontWeight = if (option == layoutMode) FontWeight.SemiBold else FontWeight.Normal,
                  )
                  Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              },
              trailingIcon =
                if (option == layoutMode) {
                  {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Selected",
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                } else {
                  null
                },
              onClick = {
                showLayoutMenu = false
                onLayoutModeSelect(option)
              },
            )
          }
        }
      }

      IconButton(
        onClick = onShuffleClick,
        modifier = Modifier.testTag("shuffle_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Shuffle,
          contentDescription = "Shuffle 4K wallpapers",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(21.dp),
        )
      }
      IconButton(
        onClick = onOpenSettings,
        modifier = Modifier.testTag("settings_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Settings,
          contentDescription = stringResource(R.string.settings),
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(21.dp),
        )
      }
    }
  }
}

@Composable
private fun SearchBarRow(
  value: String,
  onValueChange: (String) -> Unit,
  onSearch: () -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth().height(50.dp),
    shape = RoundedCornerShape(26.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    tonalElevation = 2.dp,
  ) {
    Row(
      modifier =
        Modifier.fillMaxSize()
          .border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            shape = RoundedCornerShape(26.dp),
          )
          .padding(start = 16.dp, end = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) {
          Text(
            text = stringResource(R.string.search_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BasicTextField(
          value = value,
          onValueChange = onValueChange,
          singleLine = true,
          textStyle =
            MaterialTheme.typography.bodyLarge.copy(
              color = MaterialTheme.colorScheme.onSurface,
            ),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { onSearch() }),
          modifier = Modifier.fillMaxWidth().testTag("search_input"),
        )
      }
      AnimatedVisibility(
        visible = value.isNotEmpty(),
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        IconButton(
          onClick = onClear,
          modifier = Modifier.testTag("clear_search_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Clear search",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun CategoryChipsRow(
  selectedCategory: WallpaperCategory,
  hasActiveSearch: Boolean,
  onCategorySelect: (WallpaperCategory) -> Unit,
) {
  LazyRow(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(WallpaperCategory.entries) { category ->
      val isSelected = !hasActiveSearch && selectedCategory == category
      FilterChip(
        selected = isSelected,
        onClick = { onCategorySelect(category) },
        modifier = Modifier.testTag("category_${category.name.lowercase()}"),
        label = {
          Text(
            text = category.label,
            style = MaterialTheme.typography.labelLarge,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = category.icon(),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        shape = RoundedCornerShape(16.dp),
        colors =
          FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
          ),
        border =
          FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = isSelected,
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
          ),
      )
    }
  }
}

@Composable
private fun FilterSortBar(
  resolutionFilter: ResolutionFilter,
  sortOrder: SortOrder,
  selectedSource: WallpaperSource,
  googlePhotosAlbums: List<GooglePhotosAlbumEntry>,
  activeGooglePhotosAlbumUrl: String,
  onResolutionSelect: (ResolutionFilter) -> Unit,
  onSortOrderSelect: (SortOrder) -> Unit,
  onSourceSelect: (WallpaperSource) -> Unit,
  onSelectGooglePhotosAlbum: (String) -> Unit,
) {
  var showSortMenu by remember { mutableStateOf(false) }
  var showSourceMenu by remember { mutableStateOf(false) }
  val activeAlbumTitle =
    googlePhotosAlbums.firstOrNull { it.url == activeGooglePhotosAlbumUrl }?.title
      ?: googlePhotosAlbums.firstOrNull()?.title
  val sourceChipLabel =
    if (selectedSource == WallpaperSource.GOOGLE_PHOTOS && !activeAlbumTitle.isNullOrBlank()) {
      activeAlbumTitle
    } else {
      selectedSource.label
    }

  LazyRow(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item {
      Box {
        FilterChip(
          selected = selectedSource != WallpaperSource.AUTO,
          onClick = { showSourceMenu = true },
          modifier = Modifier.testTag("source_filter_chip"),
          shape = RoundedCornerShape(14.dp),
          label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = sourceChipLabel,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        )

        DropdownMenu(
          expanded = showSourceMenu,
          onDismissRequest = { showSourceMenu = false },
        ) {
          WallpaperSource.entries.forEach { option ->
            if (option == WallpaperSource.GOOGLE_PHOTOS && googlePhotosAlbums.isNotEmpty()) {
              return@forEach
            }
            DropdownMenuItem(
              text = { Text(option.label) },
              onClick = {
                showSourceMenu = false
                onSourceSelect(option)
              },
              trailingIcon =
                if (option == selectedSource) {
                  {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                } else {
                  null
                },
            )
          }

          if (googlePhotosAlbums.isNotEmpty()) {
            HorizontalDivider(
              modifier = Modifier.padding(vertical = 4.dp),
              color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            )
            Text(
              text = "GOOGLE PHOTOS ALBUMS",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            googlePhotosAlbums.forEach { album ->
              val isSelected =
                selectedSource == WallpaperSource.GOOGLE_PHOTOS &&
                  album.url == activeGooglePhotosAlbumUrl
              DropdownMenuItem(
                text = {
                  Text(
                    text = album.title.ifBlank { "Google Photos Album" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                onClick = {
                  showSourceMenu = false
                  onSelectGooglePhotosAlbum(album.url)
                },
                trailingIcon =
                  if (isSelected) {
                    {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  } else {
                    null
                  },
              )
            }
          }
        }
      }
    }

    items(ResolutionFilter.entries) { option ->
      val selected = resolutionFilter == option
      FilterChip(
        selected = selected,
        onClick = { onResolutionSelect(option) },
        modifier = Modifier.testTag("resolution_${option.name.lowercase()}"),
        label = {
          Text(text = option.shortLabel, style = MaterialTheme.typography.labelMedium)
        },
        leadingIcon =
          if (selected) {
            {
              Icon(
                imageVector = Icons.Rounded.HighQuality,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
          } else {
            null
          },
        shape = RoundedCornerShape(14.dp),
        colors =
          FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.tertiary,
          ),
        border =
          FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            selectedBorderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f),
          ),
      )
    }

    item {
      Box {
        FilterChip(
          selected = false,
          onClick = { showSortMenu = true },
          modifier = Modifier.testTag("sort_filter_chip"),
          shape = RoundedCornerShape(14.dp),
          label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(text = sortOrder.label, style = MaterialTheme.typography.labelMedium)
              Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
          },
        )

        DropdownMenu(
          expanded = showSortMenu,
          onDismissRequest = { showSortMenu = false },
        ) {
          SortOrder.entries.forEach { option ->
            DropdownMenuItem(
              text = { Text(option.label) },
              onClick = {
                showSortMenu = false
                onSortOrderSelect(option)
              },
              trailingIcon =
                if (option == sortOrder) {
                  {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                } else {
                  null
                },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ShowcaseWallpaperCard(
  item: WallpaperItem,
  isFavorite: Boolean,
  isFeatured: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val context = LocalContext.current
  val cardAspect = item.aspectRatio.coerceIn(0.76f, 1.38f)
  val highResRequest =
    remember(item.fullUrl) {
      ImageRequest.Builder(context)
        .data(item.fullUrl)
        .size(1280)
        .crossfade(220)
        .build()
    }

  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .aspectRatio(cardAspect)
        .clip(RoundedCornerShape(26.dp))
        .border(
          width = 1.dp,
          color = Color.White.copy(alpha = 0.11f),
          shape = RoundedCornerShape(26.dp),
        )
        .clickable(onClick = onClick)
        .testTag("wallpaper_card_${item.id}"),
    shape = RoundedCornerShape(26.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    tonalElevation = 4.dp,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model = highResRequest,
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
                    Color(0xFF060910).copy(alpha = 0.16f),
                    Color.Transparent,
                    Color(0xFF060910).copy(alpha = 0.35f),
                    Color(0xFF060910).copy(alpha = 0.88f),
                  ),
              ),
            ),
      )

      Row(
        modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (isFeatured) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primary,
          ) {
            Text(
              text = "SPOTLIGHT",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFF0A0F1A).copy(alpha = 0.68f),
          modifier =
            Modifier.border(
              width = 0.75.dp,
              color = Color.White.copy(alpha = 0.16f),
              shape = RoundedCornerShape(12.dp),
            ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = item.resolutionBadge,
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFFBBF24),
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "•  ${item.dimensionsLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.9f),
            )
          }
        }
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).testTag("favorite_toggle_${item.id}"),
      ) {
        Box(
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(Color(0xFF0A0F1A).copy(alpha = 0.65f))
              .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove ${item.title} from favorites" else "Add ${item.title} to favorites",
            tint = if (isFavorite) Color(0xFFF43F5E) else Color.White,
            modifier = Modifier.size(19.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart).padding(18.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(3.dp))
          val metaParts =
            buildList {
              add(item.sourceName)
              if (!item.author.isNullOrBlank()) add(item.author)
              if (item.fileSizeBytes > 0) add(item.formattedFileSize)
            }
          Text(
            text = metaParts.joinToString("  •  "),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (item.colors.isNotEmpty()) {
          Spacer(modifier = Modifier.width(12.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            item.colors.take(4).forEach { hex ->
              val parsed = parseHexColorOrNull(hex)
              if (parsed != null) {
                Box(
                  modifier =
                    Modifier.size(15.dp)
                      .clip(CircleShape)
                      .background(parsed)
                      .border(1.dp, Color.White.copy(alpha = 0.78f), CircleShape),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FeaturedSpotlightCard(
  item: WallpaperItem,
  isFavorite: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val context = LocalContext.current
  val highResRequest =
    remember(item.fullUrl) {
      ImageRequest.Builder(context)
        .data(item.fullUrl)
        .size(1280)
        .crossfade(220)
        .build()
    }

  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .height(228.dp)
        .clip(RoundedCornerShape(24.dp))
        .border(
          width = 1.dp,
          color = Color.White.copy(alpha = 0.11f),
          shape = RoundedCornerShape(24.dp),
        )
        .clickable(onClick = onClick)
        .testTag("wallpaper_card_${item.id}"),
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    tonalElevation = 4.dp,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model = highResRequest,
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
                    Color(0xFF060910).copy(alpha = 0.12f),
                    Color(0xFF060910).copy(alpha = 0.25f),
                    Color(0xFF060910).copy(alpha = 0.86f),
                  ),
              ),
            ),
      )

      Row(
        modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primary,
        ) {
          Text(
            text = "SPOTLIGHT ${item.resolutionBadge}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
          )
        }
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.align(Alignment.TopEnd).testTag("favorite_toggle_${item.id}"),
      ) {
        Box(
          modifier =
            Modifier.size(34.dp)
              .clip(CircleShape)
              .background(Color(0xFF0A0F1A).copy(alpha = 0.65f))
              .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove ${item.title} from favorites" else "Add ${item.title} to favorites",
            tint = if (isFavorite) Color(0xFFF43F5E) else Color.White,
            modifier = Modifier.size(19.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart).padding(16.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "${item.dimensionsLabel}  •  ${item.sourceName}",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.82f),
          )
        }

        if (item.colors.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            item.colors.take(3).forEach { hex ->
              val parsed = parseHexColorOrNull(hex)
              if (parsed != null) {
                Box(
                  modifier =
                    Modifier.size(14.dp)
                      .clip(CircleShape)
                      .background(parsed)
                      .border(1.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MasonryWallpaperCard(
  item: WallpaperItem,
  isFavorite: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val context = LocalContext.current
  val cardAspect = item.aspectRatio.coerceIn(0.58f, 1.35f)
  val thumbRequest =
    remember(item.thumbUrl) {
      ImageRequest.Builder(context)
        .data(item.thumbUrl)
        .crossfade(220)
        .build()
    }

  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .aspectRatio(cardAspect)
        .clip(RoundedCornerShape(22.dp))
        .border(
          width = 1.dp,
          color = Color.White.copy(alpha = 0.09f),
          shape = RoundedCornerShape(22.dp),
        )
        .clickable(onClick = onClick)
        .testTag("wallpaper_card_${item.id}"),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    tonalElevation = 2.dp,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model = thumbRequest,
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
                    Color(0xFF060910).copy(alpha = 0.18f),
                    Color.Transparent,
                    Color(0xFF060910).copy(alpha = 0.80f),
                  ),
              ),
            ),
      )

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.align(Alignment.TopStart).testTag("favorite_toggle_${item.id}"),
      ) {
        Box(
          modifier =
            Modifier.size(32.dp)
              .clip(CircleShape)
              .background(Color(0xFF0A0F1A).copy(alpha = 0.62f))
              .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove ${item.title} from favorites" else "Add ${item.title} to favorites",
            tint = if (isFavorite) Color(0xFFF43F5E) else Color.White,
            modifier = Modifier.size(17.dp),
          )
        }
      }

      Surface(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(10.dp)
            .border(
              width = 0.75.dp,
              color = Color.White.copy(alpha = 0.15f),
              shape = RoundedCornerShape(9.dp),
            ),
        shape = RoundedCornerShape(9.dp),
        color = Color(0xFF0A0F1A).copy(alpha = 0.64f),
      ) {
        Text(
          text = item.resolutionBadge,
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFFBBF24),
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = item.dimensionsLabel,
          style = MaterialTheme.typography.labelMedium,
          color = Color.White.copy(alpha = 0.92f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (item.colors.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
            item.colors.take(3).forEach { hex ->
              val parsed = parseHexColorOrNull(hex)
              if (parsed != null) {
                Box(
                  modifier =
                    Modifier.size(11.dp)
                      .clip(CircleShape)
                      .background(parsed)
                      .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CompactWallpaperCard(
  item: WallpaperItem,
  isFavorite: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val context = LocalContext.current
  val cardAspect = item.aspectRatio.coerceIn(0.62f, 1.0f)
  val thumbRequest =
    remember(item.thumbUrl) {
      ImageRequest.Builder(context)
        .data(item.thumbUrl)
        .crossfade(220)
        .build()
    }

  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .aspectRatio(cardAspect)
        .clip(RoundedCornerShape(16.dp))
        .border(
          width = 1.dp,
          color = Color.White.copy(alpha = 0.09f),
          shape = RoundedCornerShape(16.dp),
        )
        .clickable(onClick = onClick)
        .testTag("wallpaper_card_${item.id}"),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    tonalElevation = 2.dp,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model = thumbRequest,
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
                    Color(0xFF060910).copy(alpha = 0.14f),
                    Color.Transparent,
                    Color(0xFF060910).copy(alpha = 0.64f),
                  ),
              ),
            ),
      )

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.align(Alignment.TopEnd).testTag("favorite_toggle_${item.id}"),
      ) {
        Box(
          modifier =
            Modifier.size(28.dp)
              .clip(CircleShape)
              .background(Color(0xFF0A0F1A).copy(alpha = 0.62f))
              .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove ${item.title} from favorites" else "Add ${item.title} to favorites",
            tint = if (isFavorite) Color(0xFFF43F5E) else Color.White,
            modifier = Modifier.size(14.dp),
          )
        }
      }

      Surface(
        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
        shape = RoundedCornerShape(7.dp),
        color = Color(0xFF0A0F1A).copy(alpha = 0.66f),
      ) {
        Text(
          text = item.resolutionBadge,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFFFBBF24),
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
private fun LoadingSkeletonGrid(layoutMode: GalleryLayoutMode) {
  val transition = rememberInfiniteTransition(label = "skeleton")
  val alpha by
    transition.animateFloat(
      initialValue = 0.28f,
      targetValue = 0.62f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 850),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "skeletonAlpha",
    )

  val cols =
    when (layoutMode) {
      GalleryLayoutMode.SHOWCASE_1COL -> 1
      GalleryLayoutMode.MASONRY_2COL -> 2
      GalleryLayoutMode.COMPACT_3COL -> 3
    }
  val spacing = if (cols == 3) 8.dp else 12.dp

  LazyVerticalStaggeredGrid(
    columns = StaggeredGridCells.Fixed(cols),
    contentPadding = PaddingValues(16.dp),
    horizontalArrangement = Arrangement.spacedBy(spacing),
    verticalItemSpacing = spacing,
    modifier = Modifier.fillMaxSize(),
  ) {
    if (cols == 2) {
      item(span = StaggeredGridItemSpan.FullLine) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(228.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)),
        )
      }
    }
    items(if (cols == 1) 3 else 6) { idx ->
      val ratio =
        when (cols) {
          1 -> 1.05f
          3 -> 0.72f
          else -> if (idx % 2 == 0) 0.72f else 0.95f
        }
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(if (cols == 3) 16.dp else 22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)),
      )
    }
  }
}

@Composable
private fun EmptyOrErrorState(
  message: String,
  onRetry: () -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box {
        Image(
          painter = painterResource(id = R.drawable.img_gallery_backdrop_1797511872340),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          alpha = 0.28f,
          modifier = Modifier.matchParentSize(),
        )
        Column(
          modifier = Modifier.fillMaxWidth().padding(28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(
            modifier =
              Modifier.size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.WifiOff,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(28.dp),
            )
          }
          Text(
            text = "Could Not Fetch 4K Feed",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
          )
          Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Button(
            onClick = onRetry,
            shape = RoundedCornerShape(16.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.height(48.dp).testTag("retry_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.retry),
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}

private fun GalleryLayoutMode.icon(): ImageVector =
  when (this) {
    GalleryLayoutMode.SHOWCASE_1COL -> Icons.Rounded.ViewAgenda
    GalleryLayoutMode.MASONRY_2COL -> Icons.Rounded.Dashboard
    GalleryLayoutMode.COMPACT_3COL -> Icons.Rounded.GridView
  }

private fun WallpaperCategory.icon(): ImageVector =
  when (this) {
    WallpaperCategory.FEATURED -> Icons.Outlined.Explore
    WallpaperCategory.NATURE -> Icons.Outlined.Landscape
    WallpaperCategory.COSMOS -> Icons.Outlined.Public
    WallpaperCategory.MINIMAL -> Icons.Outlined.AutoAwesome
    WallpaperCategory.ARCHITECTURE -> Icons.Outlined.Apartment
    WallpaperCategory.NEON -> Icons.Outlined.NightsStay
    WallpaperCategory.OCEAN -> Icons.Outlined.Water
    WallpaperCategory.AMOLED -> Icons.Outlined.DarkMode
  }

fun parseHexColorOrNull(hex: String): Color? {
  return runCatching {
    val clean = hex.trim().removePrefix("#")
    Color(android.graphics.Color.parseColor("#$clean"))
  }.getOrNull()
}
