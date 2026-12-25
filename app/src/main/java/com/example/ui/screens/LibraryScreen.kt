package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiModelOption
import com.example.data.ConceptLesson
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.ui.components.ConceptVideoCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuantaCard
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.BentoCanvas
import com.example.ui.theme.BentoIndigo
import com.example.ui.theme.BentoMint
import com.example.ui.theme.ClaudeTerracotta
import com.example.ui.theme.LocalQuantaStyle
import com.example.ui.theme.NothingRed
import com.example.ui.theme.PaperCanvas
import com.example.ui.theme.VoidBlack

private enum class LibraryTab(val label: String) {
    SAVED("Saved"),
    LIKED("Liked"),
    HISTORY("History"),
}

@Composable
fun LibraryScreen(
    profile: UserProfile?,
    concepts: List<ConceptLesson>,
    currentTheme: ThemeMode,
    dynamicAccent: Boolean,
    narrationEnabled: Boolean,
    selectedAiModel: AiModelOption,
    dueFlashcardsCount: Int,
    totalFlashcardsCount: Int,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDynamicAccent: (Boolean) -> Unit,
    onToggleNarration: (Boolean) -> Unit,
    onOpenAiSwitcher: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenConcept: (ConceptLesson) -> Unit,
    onToggleBookmark: (ConceptLesson) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(LibraryTab.SAVED) }
    val filtered = remember(concepts, activeTab) {
        when (activeTab) {
            LibraryTab.SAVED -> concepts.filter { it.bookmarked }
            LibraryTab.LIKED -> concepts.filter { it.liked }
            LibraryTab.HISTORY -> concepts.filter { it.watchedProgress > 0L || it.covered }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotMatrixBackground(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Profile Card
            item {
                QuantaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.displayName ?: "Quanta Learner",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = profile?.email ?: "Google Cloud Sync Active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sign_out_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            // Quick AI Engine & Flashcard Deck Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuantaCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_ai_engine_card"),
                        onClick = onOpenAiSwitcher,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Gemini ${selectedAiModel.label}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Tap to switch model",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    QuantaCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_flashcards_card"),
                        onClick = onOpenFlashcards,
                        borderColor = LocalQuantaStyle.current.positiveColor.copy(alpha = 0.4f),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Style, contentDescription = null, tint = LocalQuantaStyle.current.positiveColor, modifier = Modifier.size(20.dp))
                            Text(
                                text = "$dueFlashcardsCount Due Cards",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$totalFlashcardsCount formula cards",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Live 3-Theme Studio
            item {
                QuantaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Theme Studio", style = MaterialTheme.typography.titleLarge)
                        }

                        ThemeMode.entries.forEach { mode ->
                            val selected = mode == currentTheme
                            val swatches = when (mode) {
                                ThemeMode.AMOLED_VOID -> listOf(VoidBlack, NothingRed, Color.White)
                                ThemeMode.WARM_PAPER -> listOf(PaperCanvas, ClaudeTerracotta, Color(0xFF4C7A68))
                                ThemeMode.PLAYFUL_BENTO -> listOf(BentoCanvas, BentoIndigo, BentoMint)
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectTheme(mode) }
                                    .testTag("theme_card_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else LocalQuantaStyle.current.borderColor,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                        swatches.forEach { color ->
                                            Surface(
                                                shape = CircleShape,
                                                color = color,
                                                border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.4f)),
                                                modifier = Modifier.size(22.dp),
                                            ) {}
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = mode.tagline,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected theme",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }

                        if (currentTheme == ThemeMode.AMOLED_VOID) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Dynamic System Accent", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Blend wallpaper Material You accent on pure OLED black",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = dynamicAccent,
                                    onCheckedChange = onToggleDynamicAccent,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Voice Narration on Play", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Speak concept chapters aloud inside Watch Player",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = narrationEnabled,
                                onCheckedChange = onToggleNarration,
                            )
                        }
                    }
                }
            }

            // Saved / Liked / History tabs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LibraryTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeTab = tab }
                                .testTag("library_tab_${tab.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else LocalQuantaStyle.current.borderColor),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = when (tab) {
                                        LibraryTab.SAVED -> Icons.Rounded.Bookmark
                                        LibraryTab.LIKED -> Icons.Rounded.Favorite
                                        LibraryTab.HISTORY -> Icons.Rounded.History
                                    },
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Nothing in ${activeTab.label} yet",
                        description = when (activeTab) {
                            LibraryTab.SAVED -> "Tap the bookmark icon on any concept card to keep it handy for revision."
                            LibraryTab.LIKED -> "Tap the heart button inside the Watch Player on your favorite explanations."
                            LibraryTab.HISTORY -> "Start watching a concept to build your synced history."
                        },
                        icon = when (activeTab) {
                            LibraryTab.SAVED -> Icons.Rounded.Bookmark
                            LibraryTab.LIKED -> Icons.Rounded.Favorite
                            LibraryTab.HISTORY -> Icons.Rounded.History
                        },
                    )
                }
            } else {
                items(filtered, key = { it.id }) { concept ->
                    ConceptVideoCard(
                        concept = concept,
                        onWatchClick = { onOpenConcept(concept) },
                        onBookmarkClick = { onToggleBookmark(concept) },
                    )
                }
            }
        }
    }
}
