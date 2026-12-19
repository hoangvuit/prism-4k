package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class FaqEntry(
  val id: String,
  val section: String,
  val icon: ImageVector,
  val question: String,
  val answer: String,
  val defaultExpanded: Boolean = false,
)

private val faqEntries =
  listOf(
    FaqEntry(
      id = "gp_auto_list",
      section = "Google Photos Albums",
      icon = Icons.Rounded.Info,
      question = "Why can't the app list my joined Google Photos albums?",
      answer =
        "Effective March 31, 2025, Google permanently retired the Google Photos Library API permissions that let apps read and list shared or joined albums. Because of this platform change, no third-party app can automatically fetch your album list—even after signing in with Google.\n\nInstead, you can paste any public shared album link directly in Studio Preferences.",
      defaultExpanded = true,
    ),
    FaqEntry(
      id = "gp_how_to_add",
      section = "Google Photos Albums",
      icon = Icons.Rounded.Link,
      question = "How do I add a Google Photos shared album?",
      answer =
        "1. Open the Google Photos app and go to the shared album.\n" +
          "2. Tap Share (or the album menu) and make sure Link sharing is turned on.\n" +
          "3. Tap Copy link (it starts with https://photos.app.goo.gl/ or https://photos.google.com/share/).\n" +
          "4. Open Studio Preferences in this app, paste the link under Google Photos Album, and tap Add & Use Album.",
      defaultExpanded = true,
    ),
    FaqEntry(
      id = "gp_multiple",
      section = "Google Photos Albums",
      icon = Icons.Rounded.PhotoLibrary,
      question = "Can I save and switch between multiple albums?",
      answer =
        "Yes. You can save as many shared album links as you want. All saved albums appear in Studio Preferences (where you can select or remove them) and right inside the Source dropdown on the Discover screen for quick switching.",
    ),
    FaqEntry(
      id = "gp_troubleshooting",
      section = "Google Photos Albums",
      icon = Icons.Rounded.Refresh,
      question = "Why isn't my shared album link loading?",
      answer =
        "Check these common causes:\n" +
          "• Link sharing is turned off or the link was revoked by the album owner.\n" +
          "• The album is empty or contains only videos.\n" +
          "• The URL is not a direct share link (make sure it starts with https://photos.app.goo.gl/ or https://photos.google.com/share/).\n" +
          "• Private or invite-only albums that require a Google login in the browser cannot be loaded via a public share link.",
    ),
    FaqEntry(
      id = "gp_privacy",
      section = "Google Photos Albums",
      icon = Icons.Rounded.Security,
      question = "How are my shared album links handled safely?",
      answer =
        "Your saved album links stay stored locally on your device. Only HTTPS links pointing to Google Photos share addresses are accepted, redirects are verified to stay on Google Photos, pages are size-limited and read strictly as plain text, and only Google Photos image links are loaded.",
    ),
    FaqEntry(
      id = "framing_parallax",
      section = "Wallpapers & Account",
      icon = Icons.Rounded.Crop,
      question = "How do Full 4K Frame and Fit Screen differ?",
      answer =
        "Full 4K Frame keeps the full wide image centered so launchers that support parallax scrolling can pan smoothly across your home screens. Fit Screen applies the exact centered or panned framing you see in the preview.",
    ),
    FaqEntry(
      id = "google_signin",
      section = "Wallpapers & Account",
      icon = Icons.Rounded.Lock,
      question = "Do I need to sign in with Google?",
      answer =
        "No. You can browse all wallpaper sources and add Google Photos shared album links in Guest Mode. Signing in with Google is only needed to sync your Favorites collection and enable automatic wallpaper rotation.",
    ),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpFaqScreen(
  onBack: () -> Unit,
) {
  val albumFaqs = faqEntries.filter { it.section == "Google Photos Albums" }
  val generalFaqs = faqEntries.filter { it.section == "Wallpapers & Account" }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Help & FAQ",
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("help_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).testTag("help_faq_list"),
      ) {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.HelpOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "Google Photos Album Guide",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    "Learn why shared albums require pasting a link, how to save multiple albums, and quick tips for wallpaper framing.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        item {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "GOOGLE PHOTOS ALBUMS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }

        items(albumFaqs, key = { it.id }) { entry ->
          FaqExpandableCard(entry = entry)
        }

        item {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "WALLPAPERS & ACCOUNT",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }

        items(generalFaqs, key = { it.id }) { entry ->
          FaqExpandableCard(entry = entry)
        }

        item {
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }
}

@Composable
private fun FaqExpandableCard(entry: FaqEntry) {
  var expanded by rememberSaveable(entry.id) { mutableStateOf(entry.defaultExpanded) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier =
      Modifier.fillMaxWidth()
        .border(
          width = 1.dp,
          color =
            if (expanded) {
              MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
              MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            },
          shape = RoundedCornerShape(16.dp),
        )
        .clip(RoundedCornerShape(16.dp))
        .clickable { expanded = !expanded }
        .testTag("faq_item_${entry.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(
          imageVector = entry.icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = entry.question,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (expanded) "Collapse answer" else "Expand answer",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(
        visible = expanded,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
      ) {
        Text(
          text = entry.answer,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 10.dp, start = 32.dp),
        )
      }
    }
  }
}
