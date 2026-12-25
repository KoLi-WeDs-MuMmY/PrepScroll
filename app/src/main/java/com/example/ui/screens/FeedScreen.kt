package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiModelOption
import com.example.data.ConceptLesson
import com.example.data.ConceptType
import com.example.data.Subject
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AiModelBadgeChip
import com.example.ui.components.ConceptVideoCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExamTagPill
import com.example.ui.components.QuantaCard
import com.example.ui.components.ShimmerConceptCard
import com.example.ui.components.SubjectPill
import com.example.ui.components.SubjectThumbnailImage
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.LocalQuantaStyle
import com.example.viewmodel.FeedFilter

@Composable
fun FeedScreen(
    conceptsState: UiState<List<ConceptLesson>>,
    profile: UserProfile?,
    selectedFilter: FeedFilter,
    isGenerating: Boolean,
    currentTheme: ThemeMode,
    selectedAiModel: AiModelOption,
    dueFlashcardsCount: Int,
    dailyChallengeDoneToday: Boolean,
    onSelectFilter: (FeedFilter) -> Unit,
    onCycleTheme: () -> Unit,
    onOpenAiSwitcher: () -> Unit,
    onStartDailyChallenge: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onGenerateFreshDrop: () -> Unit,
    onRequestCustomTopic: (String) -> Unit,
    onOpenConcept: (ConceptLesson) -> Unit,
    onToggleBookmark: (ConceptLesson) -> Unit,
    modifier: Modifier = Modifier,
) {
    var topicQuery by remember { mutableStateOf("") }
    val style = LocalQuantaStyle.current

    val allConcepts = (conceptsState as? UiState.Success)?.data.orEmpty()
    val filteredConcepts = remember(allConcepts, selectedFilter) {
        when (selectedFilter) {
            FeedFilter.ALL -> allConcepts
            FeedFilter.PHYSICS -> allConcepts.filter { it.parsedSubject == Subject.PHYSICS }
            FeedFilter.CHEMISTRY -> allConcepts.filter { it.parsedSubject == Subject.CHEMISTRY }
            FeedFilter.MATHS -> allConcepts.filter { it.parsedSubject == Subject.MATHS }
            FeedFilter.BIOLOGY -> allConcepts.filter { it.parsedSubject == Subject.BIOLOGY }
            FeedFilter.SERIES -> allConcepts.filter { it.parsedConceptType == ConceptType.SERIES_PART }
            FeedFilter.MICRO -> allConcepts.filter { it.parsedConceptType == ConceptType.MICRO }
        }
    }

    val heroConcept = remember(filteredConcepts) {
        filteredConcepts.firstOrNull { !it.covered } ?: filteredConcepts.firstOrNull()
    }
    val feedList = remember(filteredConcepts, heroConcept) {
        if (heroConcept != null && filteredConcepts.size > 1) {
            filteredConcepts.filter { it.id != heroConcept.id }
        } else {
            filteredConcepts
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotMatrixBackground()
    ) {
        val columns = when {
            maxWidth >= 960.dp -> 3
            maxWidth >= 600.dp -> 2
            else -> 1
        }
        val horizontalPad = if (columns >= 2) 20.dp else 16.dp

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = 12.dp,
                bottom = 128.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Header bar (full span)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, style.borderColor),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_quanta_emblem_clean),
                            contentDescription = "Quanta logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "QUANTA",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = currentTheme.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    AiModelBadgeChip(
                        selectedModel = selectedAiModel,
                        onClick = onOpenAiSwitcher,
                    )

                    // Streak chip
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Daily streak",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${profile?.currentStreak ?: 0L}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    // Quick theme cycler
                    IconButton(
                        onClick = onCycleTheme,
                        modifier = Modifier.testTag("quick_theme_cycle_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Switch visual theme",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            // Custom topic generator search bar (full span)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = topicQuery,
                        onValueChange = { topicQuery = it },
                        placeholder = {
                            Text(
                                "Ask Gemini to teach any topic...",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = style.borderColor,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (topicQuery.trim().length >= 3 && !isGenerating) {
                                    onRequestCustomTopic(topicQuery.trim())
                                    topicQuery = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_topic_input"),
                    )

                    Button(
                        onClick = {
                            if (topicQuery.trim().length >= 3) {
                                onRequestCustomTopic(topicQuery.trim())
                                topicQuery = ""
                            } else {
                                onGenerateFreshDrop()
                            }
                        },
                        enabled = !isGenerating,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("fresh_drop_btn"),
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (topicQuery.trim().length >= 3) "Teach" else "Drop",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Mixed subject / format filter chips (NO JEE/NEET toggle!)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FeedFilter.entries.forEach { filter ->
                        val selected = filter == selectedFilter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFilter(filter) },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = style.borderColor,
                                selectedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            // Floating Daily Sprint & Formula Deck quick-action strip
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuantaCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("feed_daily_sprint_card"),
                        containerColor = if (dailyChallengeDoneToday) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        borderColor = if (dailyChallengeDoneToday) {
                            style.positiveColor.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        },
                        elevationOverride = style.cardElevation + 4.dp,
                        glowColor = if (dailyChallengeDoneToday) {
                            style.positiveColor.copy(alpha = 0.28f)
                        } else {
                            style.glowColor
                        },
                        onClick = onStartDailyChallenge,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (dailyChallengeDoneToday) {
                                    style.positiveColor.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = "Daily timed sprint",
                                        tint = if (dailyChallengeDoneToday) {
                                            style.positiveColor
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (dailyChallengeDoneToday) "Daily Cleared" else "Daily Sprint",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "5 Qs • 3m • +40 XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    QuantaCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("feed_flashcards_card"),
                        containerColor = MaterialTheme.colorScheme.surface,
                        borderColor = style.subjectColor(Subject.CHEMISTRY).copy(alpha = 0.45f),
                        elevationOverride = style.cardElevation + 4.dp,
                        glowColor = style.subjectColor(Subject.CHEMISTRY).copy(alpha = 0.24f),
                        onClick = onOpenFlashcards,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = style.subjectSoftBg(Subject.CHEMISTRY),
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Style,
                                        contentDescription = "Formula flashcards",
                                        tint = style.subjectColor(Subject.CHEMISTRY),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (dueFlashcardsCount > 0) "$dueFlashcardsCount Due Cards" else "Formula Deck",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "SM-2 Recall",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Error state
            if (conceptsState is UiState.Error) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateCard(
                        title = "Feed couldn't load",
                        description = conceptsState.message,
                        actionLabel = "Generate Fresh Drop",
                        onAction = onGenerateFreshDrop,
                        icon = Icons.Rounded.Refresh,
                    )
                }
            }

            // Shimmer loading state when generating or initial load
            if (isGenerating || conceptsState is UiState.Loading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (isGenerating) {
                                    "Gemini is crafting brand-new JEE & NEET concepts..."
                                } else {
                                    "Syncing your concept library..."
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                if (allConcepts.isEmpty()) {
                    items(columns * 2) { ShimmerConceptCard() }
                }
            }

            // Empty filtered state
            if (conceptsState is UiState.Success && !isGenerating && filteredConcepts.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateCard(
                        title = "No concepts in ${selectedFilter.label} yet",
                        description = "Tap below to drop fresh ${selectedFilter.label} micro-lessons crafted by Gemini.",
                        actionLabel = "Drop Fresh Concepts",
                        onAction = onGenerateFreshDrop,
                    )
                }
            }

            // Featured hero spotlight card (full span)
            if (heroConcept != null && (selectedFilter == FeedFilter.ALL || filteredConcepts.size == 1)) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HeroConceptSpotlight(
                        concept = heroConcept,
                        onPlay = { onOpenConcept(heroConcept) },
                        onSurpriseNew = onGenerateFreshDrop,
                    )
                }
            }

            // Section header
            if (feedList.isNotEmpty() && filteredConcepts.size > 1) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (selectedFilter == FeedFilter.ALL) "Up Next in Your Stream" else "${selectedFilter.label} Stream",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${filteredConcepts.size} lessons",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Video Grid
            items(
                items = if (selectedFilter == FeedFilter.ALL && filteredConcepts.size > 1) feedList else filteredConcepts,
                key = { it.id },
            ) { concept ->
                ConceptVideoCard(
                    concept = concept,
                    onWatchClick = { onOpenConcept(concept) },
                    onBookmarkClick = { onToggleBookmark(concept) },
                )
            }

            // Bottom "Load More Fresh Concepts" action card
            if (filteredConcepts.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    QuantaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("load_more_concepts_card"),
                        onClick = { if (!isGenerating) onGenerateFreshDrop() },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isGenerating) "Crafting fresh batch..." else "Drop 4 More Unseen Concepts",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroConceptSpotlight(
    concept: ConceptLesson,
    onPlay: () -> Unit,
    onSurpriseNew: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    val subjectAccent = style.subjectColor(concept.parsedSubject)
    QuantaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_concept_card"),
        onClick = onPlay,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(style.cardCornerRadius))
        ) {
            SubjectThumbnailImage(
                subject = concept.parsedSubject,
                contentDescription = "Featured lesson ${concept.title}",
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.25f),
                            0.35f to Color.Black.copy(alpha = 0.35f),
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Text(
                        text = if (concept.covered) "REWATCH PICK" else "UP NEXT FOR YOU",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                SubjectPill(concept.parsedSubject)
                ExamTagPill(concept.parsedExamTag)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = concept.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = concept.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onPlay,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_watch_btn"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Watch • ${concept.estimatedMinutes}m", fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onSurpriseNew),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = subjectAccent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "New Drop",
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
