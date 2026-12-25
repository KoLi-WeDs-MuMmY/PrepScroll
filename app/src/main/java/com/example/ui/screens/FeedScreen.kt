package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiModelOption
import com.example.data.ChapterProgress
import com.example.data.ConceptLesson
import com.example.data.CurriculumSequencer
import com.example.data.NextLessonPlan
import com.example.data.RecapBlueprint
import com.example.data.Subject
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AiModelBadgeChip
import com.example.ui.components.ConceptVideoCard
import com.example.ui.components.DifficultyPill
import com.example.ui.components.DualThresholdProgressBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExamTagPill
import com.example.ui.components.QuantaCard
import com.example.ui.components.ShimmerConceptCard
import com.example.ui.components.SubjectPill
import com.example.ui.components.SubjectThumbnailImage
import com.example.ui.components.YesterdayRecapCard
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.LocalQuantaStyle

@Composable
fun FeedScreen(
    conceptsState: UiState<List<ConceptLesson>>,
    profile: UserProfile?,
    chapterProgress: List<ChapterProgress>,
    nextLessonPlan: NextLessonPlan,
    recapBlueprint: RecapBlueprint,
    isGenerating: Boolean,
    currentTheme: ThemeMode,
    selectedAiModel: AiModelOption,
    dueFlashcardsCount: Int,
    dailyChallengeDoneToday: Boolean,
    onCycleTheme: () -> Unit,
    onOpenAiSwitcher: () -> Unit,
    onStartRecap: () -> Unit,
    onStartDailyChallenge: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onLoadNextGuidedLesson: () -> Unit,
    onOpenConcept: (ConceptLesson) -> Unit,
    onToggleBookmark: (ConceptLesson) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalQuantaStyle.current
    val allConcepts = (conceptsState as? UiState.Success)?.data.orEmpty()

    val orderedConcepts = remember(allConcepts, chapterProgress) {
        CurriculumSequencer.orderConceptsForGuidedFeed(allConcepts, chapterProgress)
    }

    val heroConcept = remember(orderedConcepts) {
        orderedConcepts.firstOrNull { !it.covered } ?: orderedConcepts.firstOrNull()
    }
    val feedList = remember(orderedConcepts, heroConcept) {
        if (heroConcept != null && orderedConcepts.size > 1) {
            orderedConcepts.filter { it.id != heroConcept.id }
        } else {
            orderedConcepts
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotMatrixBackground(),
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
                            text = "Guided Stream • ${currentTheme.label}",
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

            // Yesterday's Quick Recap Hero Card
            item(span = { GridItemSpan(maxLineSpan) }) {
                YesterdayRecapCard(
                    blueprint = recapBlueprint,
                    onStartRecap = onStartRecap,
                    cardTestTag = "feed_recap_card",
                    buttonTestTag = "start_recap_btn",
                )
            }

            // Active Chapter Lineup Progress Strip (replaces manual search & filter chips)
            item(span = { GridItemSpan(maxLineSpan) }) {
                ActiveLineupProgressStrip(
                    plan = nextLessonPlan,
                    isGenerating = isGenerating,
                    onLoadNext = onLoadNextGuidedLesson,
                )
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
                        actionLabel = "Load Next Guided Lesson",
                        onAction = onLoadNextGuidedLesson,
                        icon = Icons.Rounded.Refresh,
                    )
                }
            }

            // Shimmer / generating status banner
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
                                    val tag = if (nextLessonPlan.isPreviewTeaser) {
                                        "easy Ch ${nextLessonPlan.unit.unitNumber} preview"
                                    } else {
                                        "${nextLessonPlan.unit.subject.shortLabel} Ch ${nextLessonPlan.unit.unitNumber}"
                                    }
                                    "Crafting your next guided lesson ($tag)..."
                                } else {
                                    "Syncing your guided syllabus stream..."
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

            // Empty library state
            if (conceptsState is UiState.Success && !isGenerating && orderedConcepts.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateCard(
                        title = "Starting at ${nextLessonPlan.activeUnit.subject.shortLabel} Ch ${nextLessonPlan.activeUnit.unitNumber}",
                        description = "Tap below to load your very first sequential lesson in ${nextLessonPlan.activeUnit.title}.",
                        actionLabel = "Start Chapter ${nextLessonPlan.activeUnit.unitNumber}",
                        onAction = onLoadNextGuidedLesson,
                    )
                }
            }

            // Featured hero spotlight card (full span)
            if (heroConcept != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val heroIsPreview = CurriculumSequencer.isPreviewConcept(heroConcept, chapterProgress)
                    HeroConceptSpotlight(
                        concept = heroConcept,
                        isPreviewTeaser = heroIsPreview,
                        onPlay = { onOpenConcept(heroConcept) },
                        onNextGuided = onLoadNextGuidedLesson,
                    )
                }
            }

            // Section header
            if (feedList.isNotEmpty() && orderedConcepts.size > 1) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Sequential Queue",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${orderedConcepts.size} lessons",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Guided Video Grid
            items(
                items = if (orderedConcepts.size > 1) feedList else orderedConcepts,
                key = { it.id },
            ) { concept ->
                val isPreview = CurriculumSequencer.isPreviewConcept(concept, chapterProgress)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isPreview) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = style.warningColor.copy(alpha = 0.16f),
                            border = BorderStroke(0.75.dp, style.warningColor.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = "Preview unlocked",
                                    tint = style.warningColor,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "PREVIEW • Ch ${concept.resolvedSyllabusUnit.unitNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = style.warningColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    ConceptVideoCard(
                        concept = concept,
                        onWatchClick = { onOpenConcept(concept) },
                        onBookmarkClick = { onToggleBookmark(concept) },
                    )
                }
            }

            // Bottom "Continue Guided Stream" card
            if (orderedConcepts.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val nextLabel = if (nextLessonPlan.isPreviewTeaser) {
                        "Preview Easy Lesson • ${nextLessonPlan.unit.subject.shortLabel} Ch ${nextLessonPlan.unit.unitNumber}"
                    } else {
                        "Continue Guided Stream → Next Lesson"
                    }
                    QuantaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided_next_lesson_btn"),
                        onClick = { if (!isGenerating) onLoadNextGuidedLesson() },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isGenerating) "Loading next sequential lesson..." else nextLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveLineupProgressStrip(
    plan: NextLessonPlan,
    isGenerating: Boolean,
    onLoadNext: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    val active = plan.activeUnit
    val accent = style.subjectColor(active.subject)
    val nextInSubject = remember(active.id) { CurriculumSequencer.nextUnitInSubject(active) }

    QuantaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_lineup_strip"),
        borderColor = accent.copy(alpha = 0.45f),
        elevationOverride = style.cardElevation + 3.dp,
        glowColor = accent.copy(alpha = 0.18f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Lineup ${plan.lineupIndex}/${plan.totalUnits} • ${active.subject.shortLabel} Ch ${active.unitNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                DifficultyPill(plan.difficulty)
            }

            Text(
                text = active.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            DualThresholdProgressBar(
                masteryPercent = plan.activeMastery,
                accentColor = accent,
                showLabels = true,
            )

            val statusText = when {
                plan.activeMastery >= CurriculumSequencer.UNLOCK_THRESHOLD ->
                    "Chapter mastered! Next unit unlocked in your lineup."
                plan.activeMastery >= CurriculumSequencer.PREVIEW_THRESHOLD ->
                    "65%+ reached! Easy Ch ${nextInSubject?.unitNumber ?: active.unitNumber + 1} preview teasers are woven in."
                else ->
                    "Focused mode: all new lessons stay inside Ch ${active.unitNumber} until 65%."
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (nextInSubject != null) {
                val teaserOpen = plan.activeMastery >= CurriculumSequencer.PREVIEW_THRESHOLD
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (teaserOpen) {
                        style.warningColor.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        0.75.dp,
                        if (teaserOpen) style.warningColor.copy(alpha = 0.45f) else style.borderColor,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (teaserOpen) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = if (teaserOpen) "Preview unlocked" else "Locked chapter",
                            tint = if (teaserOpen) style.warningColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (teaserOpen) {
                                "Easy preview open: Ch ${nextInSubject.unitNumber} • ${nextInSubject.title}"
                            } else {
                                "Locked next: Ch ${nextInSubject.unitNumber} • ${nextInSubject.title}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (teaserOpen) style.warningColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (plan.isPreviewTeaser && !isGenerating) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = style.warningColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onLoadNext),
                            ) {
                                Text(
                                    text = "Teaser",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
private fun HeroConceptSpotlight(
    concept: ConceptLesson,
    isPreviewTeaser: Boolean,
    onPlay: () -> Unit,
    onNextGuided: () -> Unit,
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
                .clip(RoundedCornerShape(style.cardCornerRadius)),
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
                    ),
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
                    color = if (isPreviewTeaser) style.warningColor else MaterialTheme.colorScheme.primary,
                ) {
                    Text(
                        text = when {
                            isPreviewTeaser -> "PREVIEW • CH ${concept.resolvedSyllabusUnit.unitNumber}"
                            concept.covered -> "REWATCH PICK"
                            else -> "ACTIVE CHAPTER"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPreviewTeaser) Color.Black else MaterialTheme.colorScheme.onPrimary,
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
                            .clickable(onClick = onNextGuided),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = subjectAccent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Next Lesson",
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
