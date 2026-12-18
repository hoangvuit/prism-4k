package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.CropMode
import com.example.data.model.WallpaperCropSpec
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperTarget
import com.example.ui.viewmodel.DetailUiState
import kotlin.math.abs

private enum class MockupMode(val label: String) {
  NONE("Clean"),
  LOCK("Lock Preview"),
  HOME("Home Preview"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperDetailScreen(
  wallpaper: WallpaperItem?,
  detailState: DetailUiState,
  defaultCropMode: CropMode,
  isFavorite: Boolean,
  onBack: () -> Unit,
  onToggleFavorite: (WallpaperItem) -> Unit,
  onApplyWallpaper: (WallpaperItem, WallpaperTarget, CropMode, WallpaperCropSpec) -> Unit,
  onSaveWallpaper: (WallpaperItem) -> Unit,
  onCompleteSafSave: (android.net.Uri?) -> Unit,
  onShareWallpaper: (WallpaperItem, (Intent) -> Unit) -> Unit,
  onCropModeChange: (CropMode) -> Unit,
  onClearFeedback: () -> Unit,
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  var showHud by remember { mutableStateOf(true) }
  var mockupMode by remember { mutableStateOf(MockupMode.NONE) }
  var showApplySheet by remember { mutableStateOf(false) }

  var scale by remember(wallpaper?.id) { mutableFloatStateOf(1f) }
  var offset by remember(wallpaper?.id) { mutableStateOf(Offset.Zero) }
  var loadedAspectRatio by remember(wallpaper?.id) { mutableStateOf<Float?>(null) }
  var isFullImageLoading by remember(wallpaper?.id) { mutableStateOf(true) }

  val safCreateDocumentLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("image/jpeg"),
    ) { uri ->
      onCompleteSafSave(uri)
    }

  LaunchedEffect(detailState.pendingSafSaveBytes, detailState.pendingSafFileName) {
    if (detailState.pendingSafSaveBytes != null && detailState.pendingSafFileName != null) {
      safCreateDocumentLauncher.launch(detailState.pendingSafFileName)
    }
  }

  LaunchedEffect(detailState.statusMessage, detailState.errorMessage) {
    val msg = detailState.statusMessage ?: detailState.errorMessage
    if (msg != null) {
      if (detailState.statusMessage != null) {
        showApplySheet = false
      }
      snackbarHostState.showSnackbar(msg)
      onClearFeedback()
    }
  }

  BackHandler(enabled = showApplySheet || mockupMode != MockupMode.NONE) {
    when {
      showApplySheet -> showApplySheet = false
      mockupMode != MockupMode.NONE -> mockupMode = MockupMode.NONE
    }
  }

  if (wallpaper == null) {
    Box(
      modifier = Modifier.fillMaxSize().background(Color.Black),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Wallpaper not found", color = Color.White)
        Button(onClick = onBack) { Text("Back to Gallery") }
      }
    }
    return
  }

  Scaffold(
    containerColor = Color.Black,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { _ ->
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().background(Color.Black).clipToBounds(),
      contentAlignment = Alignment.Center,
    ) {
      val density = LocalDensity.current
      val viewportW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
      val viewportH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
      val viewAspect = viewportW / viewportH

      val defaultImgAspect =
        if (wallpaper.width > 0 && wallpaper.height > 0) {
          wallpaper.width.toFloat() / wallpaper.height.toFloat()
        } else {
          wallpaper.aspectRatio
        }
      val imgAspect = (loadedAspectRatio ?: defaultImgAspect).coerceIn(0.25f, 4f)

      val baseW: Float
      val baseH: Float
      if (imgAspect > viewAspect) {
        baseH = viewportH
        baseW = viewportH * imgAspect
      } else {
        baseW = viewportW
        baseH = viewportW / imgAspect
      }
      val baseWidthDp = with(density) { baseW.toDp() }
      val baseHeightDp = with(density) { baseH.toDp() }

      val maxPanX = ((baseW * scale - viewportW) / 2f).coerceAtLeast(0f)
      val maxPanY = ((baseH * scale - viewportH) / 2f).coerceAtLeast(0f)
      val canPanAtDefault = ((baseW - viewportW) > 12f) || ((baseH - viewportH) > 12f)
      val isPannedOrZoomed = scale > 1.02f || abs(offset.x) > 4f || abs(offset.y) > 4f

      val currentBaseW by rememberUpdatedState(baseW)
      val currentBaseH by rememberUpdatedState(baseH)
      val currentViewW by rememberUpdatedState(viewportW)
      val currentViewH by rememberUpdatedState(viewportH)

      val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 4f)
        val newMaxX = ((currentBaseW * newScale - currentViewW) / 2f).coerceAtLeast(0f)
        val newMaxY = ((currentBaseH * newScale - currentViewH) / 2f).coerceAtLeast(0f)
        scale = newScale
        offset =
          Offset(
            x = (offset.x + panChange.x).coerceIn(-newMaxX, newMaxX),
            y = (offset.y + panChange.y).coerceIn(-newMaxY, newMaxY),
          )
      }

      LaunchedEffect(maxPanX, maxPanY) {
        offset =
          Offset(
            x = offset.x.coerceIn(-maxPanX, maxPanX),
            y = offset.y.coerceIn(-maxPanY, maxPanY),
          )
      }

      fun buildCurrentCropSpec(): WallpaperCropSpec {
        val scaledW = (baseW * scale).coerceAtLeast(1f)
        val scaledH = (baseH * scale).coerceAtLeast(1f)
        val leftPx = (scaledW / 2f - offset.x) - viewportW / 2f
        val topPx = (scaledH / 2f - offset.y) - viewportH / 2f
        val normLeft = (leftPx / scaledW).coerceIn(0f, 1f)
        val normTop = (topPx / scaledH).coerceIn(0f, 1f)
        val normW = (viewportW / scaledW).coerceIn(0.02f, 1f)
        val normH = (viewportH / scaledH).coerceIn(0.02f, 1f)
        return WallpaperCropSpec(
          normLeft = normLeft,
          normTop = normTop,
          normRight = (normLeft + normW).coerceAtMost(1f),
          normBottom = (normTop + normH).coerceAtMost(1f),
        )
      }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .transformable(state = transformableState)
            .pointerInput(Unit) {
              detectTapGestures(
                onTap = { showHud = !showHud },
                onDoubleTap = {
                  if (scale > 1.05f || abs(offset.x) > 4f || abs(offset.y) > 4f) {
                    scale = 1f
                    offset = Offset.Zero
                  } else {
                    scale = 2f
                  }
                },
              )
            },
        contentAlignment = Alignment.Center,
      ) {
        val imageRequest =
          remember(wallpaper.fullUrl) {
            ImageRequest.Builder(context)
              .data(wallpaper.fullUrl)
              .size(2560)
              .build()
          }

        // Full-bleed 4K Artwork with 1-finger Pan & Pinch-to-Zoom
        SubcomposeAsyncImage(
          model = imageRequest,
          contentDescription = wallpaper.title,
          contentScale = ContentScale.FillBounds,
          onSuccess = { successState ->
            isFullImageLoading = false
            val intrinsic = successState.painter.intrinsicSize
            if (intrinsic.width > 0f && intrinsic.height > 0f) {
              loadedAspectRatio = intrinsic.width / intrinsic.height
            }
          },
          onError = {
            isFullImageLoading = false
          },
          modifier =
            Modifier.requiredSize(baseWidthDp, baseHeightDp)
              .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
              },
          loading = {
            coil.compose.AsyncImage(
              model = wallpaper.thumbUrl,
              contentDescription = null,
              contentScale = ContentScale.FillBounds,
              modifier = Modifier.fillMaxSize(),
            )
          },
        )

        if (isFullImageLoading) {
          LinearProgressIndicator(
            modifier =
              Modifier.fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .height(3.dp),
            color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
          )
        }

      // Realistic Phone Lock / Home Mockup Overlay
      AnimatedVisibility(
        visible = mockupMode != MockupMode.NONE,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        ScreenMockupOverlay(mode = mockupMode)
      }

      // Top Floating HUD
      AnimatedVisibility(
        visible = showHud,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                ),
              )
              .statusBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          FilledTonalIconButton(
            onClick = onBack,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.55f),
                contentColor = Color.White,
              ),
            modifier = Modifier.testTag("back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
              modifier = Modifier.size(22.dp),
            )
          }

          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Black.copy(alpha = 0.55f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = wallpaper.resolutionBadge,
                color = Color(0xFFFBBF24),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "•  ${wallpaper.dimensionsLabel}",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          FilledTonalIconButton(
            onClick = {
              mockupMode =
                when (mockupMode) {
                  MockupMode.NONE -> MockupMode.LOCK
                  MockupMode.LOCK -> MockupMode.HOME
                  MockupMode.HOME -> MockupMode.NONE
                }
            },
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor =
                  if (mockupMode != MockupMode.NONE) {
                    androidx.compose.material3.MaterialTheme.colorScheme.primary
                  } else {
                    Color.Black.copy(alpha = 0.55f)
                  },
                contentColor =
                  if (mockupMode != MockupMode.NONE) {
                    androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
                  } else {
                    Color.White
                  },
              ),
            modifier = Modifier.testTag("mockup_preview_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PhoneAndroid,
              contentDescription = stringResource(R.string.preview_mockup),
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Bottom Floating Studio Controls
      AnimatedVisibility(
        visible = showHud,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      Color.Black.copy(alpha = 0.68f),
                      Color.Black.copy(alpha = 0.90f),
                    ),
                ),
              )
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 18.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Framing Hint / Reset to Center Pill
            if (isPannedOrZoomed || canPanAtDefault) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
              ) {
                if (isPannedOrZoomed) {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                          scale = 1f
                          offset = Offset.Zero
                        }
                        .testTag("reset_framing_button"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = "Center wallpaper",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                      )
                      Text(
                        text = "Reset to Center",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                } else {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.OpenWith,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp),
                      )
                      Text(
                        text = "Drag to pan • Pinch to zoom",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                      )
                    }
                  }
                }
              }
            }

            // Metadata + Palette Row
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = wallpaper.title,
                  color = Color.White,
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val subtitleParts =
                  buildList {
                    add(wallpaper.sourceName)
                    if (!wallpaper.author.isNullOrBlank()) add(wallpaper.author)
                    if (wallpaper.fileSizeBytes > 0) add(wallpaper.formattedFileSize)
                  }
                Text(
                  text = subtitleParts.joinToString("  •  "),
                  color = Color.White.copy(alpha = 0.78f),
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              if (wallpaper.colors.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  wallpaper.colors.take(4).forEach { hex ->
                    val parsed = parseHexColorOrNull(hex)
                    if (parsed != null) {
                      Box(
                        modifier =
                          Modifier.size(20.dp)
                            .clip(CircleShape)
                            .background(parsed)
                            .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                      )
                    }
                  }
                }
              }
            }

            // Primary Action Row
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Button(
                onClick = { showApplySheet = true },
                enabled = !detailState.isApplying,
                shape = RoundedCornerShape(18.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                  ),
                modifier = Modifier.weight(1f).height(52.dp).testTag("set_wallpaper_button"),
              ) {
                if (detailState.isApplying) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text("Applying 4K…", fontWeight = FontWeight.Bold)
                } else {
                  Icon(
                    imageVector = Icons.Rounded.Wallpaper,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = stringResource(R.string.set_wallpaper),
                    fontWeight = FontWeight.Bold,
                  )
                }
              }

              Surface(
                onClick = { onToggleFavorite(wallpaper) },
                shape = RoundedCornerShape(18.dp),
                color =
                  if (isFavorite) {
                    Color(0xFFF43F5E).copy(alpha = 0.25f)
                  } else {
                    Color.White.copy(alpha = 0.16f)
                  },
                modifier = Modifier.size(52.dp).testTag("detail_favorite_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                    tint = if (isFavorite) Color(0xFFF43F5E) else Color.White,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }

              Surface(
                onClick = { onSaveWallpaper(wallpaper) },
                enabled = !detailState.isSaving,
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.size(52.dp).testTag("save_wallpaper_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  if (detailState.isSaving) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      strokeWidth = 2.dp,
                      color = Color.White,
                    )
                  } else {
                    Icon(
                      imageVector = Icons.Rounded.Download,
                      contentDescription = stringResource(R.string.save_to_photos),
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
              }

              Surface(
                onClick = {
                  onShareWallpaper(wallpaper) { shareIntent ->
                    context.startActivity(Intent.createChooser(shareIntent, "Share 4K Wallpaper"))
                  }
                },
                enabled = !detailState.isSharing,
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.size(52.dp).testTag("share_wallpaper_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  if (detailState.isSharing) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      strokeWidth = 2.dp,
                      color = Color.White,
                    )
                  } else {
                    Icon(
                      imageVector = Icons.Rounded.Share,
                      contentDescription = stringResource(R.string.share_wallpaper),
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
      }

      if (showApplySheet) {
        ApplyWallpaperBottomSheet(
          isApplying = detailState.isApplying,
          selectedCropMode = defaultCropMode,
          onCropModeChange = onCropModeChange,
          onApplyTarget = { target ->
            onApplyWallpaper(wallpaper, target, defaultCropMode, buildCurrentCropSpec())
          },
          onDismiss = { if (!detailState.isApplying) showApplySheet = false },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApplyWallpaperBottomSheet(
  isApplying: Boolean,
  selectedCropMode: CropMode,
  onCropModeChange: (CropMode) -> Unit,
  onApplyTarget: (WallpaperTarget) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
    contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 24.dp)
          .navigationBarsPadding()
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "Set 4K Wallpaper",
        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
      )

      // Framing Mode Chips
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Crop,
          contentDescription = null,
          tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        CropMode.entries.forEach { mode ->
          FilterChip(
            selected = selectedCropMode == mode,
            onClick = { if (!isApplying) onCropModeChange(mode) },
            label = { Text(mode.label) },
          )
        }
      }

      if (isApplying) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
            Column {
              Text(
                text = "Downloading 4K Master…",
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Optimizing resolution and applying to device",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        WallpaperTargetOption(
          icon = Icons.Rounded.Home,
          title = stringResource(R.string.home_screen),
          subtitle = "Apply behind your app icons & widgets",
          testTag = "apply_home_button",
          onClick = { onApplyTarget(WallpaperTarget.HOME) },
        )
        WallpaperTargetOption(
          icon = Icons.Rounded.Lock,
          title = stringResource(R.string.lock_screen),
          subtitle = "Apply to your lock screen clock backdrop",
          testTag = "apply_lock_button",
          onClick = { onApplyTarget(WallpaperTarget.LOCK) },
        )
        WallpaperTargetOption(
          icon = Icons.Rounded.Smartphone,
          title = stringResource(R.string.both_screens),
          subtitle = "Seamless 4K backdrop across your whole device",
          highlighted = true,
          testTag = "apply_both_button",
          onClick = { onApplyTarget(WallpaperTarget.BOTH) },
        )
      }
    }
  }
}

@Composable
private fun WallpaperTargetOption(
  icon: ImageVector,
  title: String,
  subtitle: String,
  testTag: String,
  highlighted: Boolean = false,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color =
      if (highlighted) {
        androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer
      } else {
        androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
      },
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier =
          Modifier.size(42.dp)
            .clip(CircleShape)
            .background(
              if (highlighted) {
                androidx.compose.material3.MaterialTheme.colorScheme.primary
              } else {
                androidx.compose.material3.MaterialTheme.colorScheme.surface
              },
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint =
            if (highlighted) {
              androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
            } else {
              androidx.compose.material3.MaterialTheme.colorScheme.primary
            },
          modifier = Modifier.size(20.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
          color =
            if (highlighted) {
              androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer
            } else {
              androidx.compose.material3.MaterialTheme.colorScheme.onSurface
            },
        )
        Text(
          text = subtitle,
          style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
          color =
            if (highlighted) {
              androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            } else {
              androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
      }
      if (highlighted) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun ScreenMockupOverlay(mode: MockupMode) {
  Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
    if (mode == MockupMode.LOCK) {
      Column(
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 84.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Rounded.Lock,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.9f),
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = "09:41",
          color = Color.White,
          fontSize = 72.sp,
          fontWeight = FontWeight.Light,
          letterSpacing = (-2).sp,
        )
        Text(
          text = "Thursday, December 17",
          color = Color.White.copy(alpha = 0.9f),
          fontSize = 16.sp,
          fontWeight = FontWeight.Medium,
        )
      }
    } else if (mode == MockupMode.HOME) {
      Column(
        modifier =
          Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 96.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
          repeat(2) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              repeat(4) {
                Box(
                  modifier =
                    Modifier.size(52.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .background(Color.White.copy(alpha = 0.24f))
                      .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(24.dp),
                  )
                }
              }
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(28.dp),
          color = Color.White.copy(alpha = 0.22f),
          modifier = Modifier.fillMaxWidth().padding(bottom = 80.dp).height(52.dp),
        ) {
          Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            Text(
              text = "Home Screen Dock Preview",
              color = Color.White.copy(alpha = 0.9f),
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }
    }
  }
}
