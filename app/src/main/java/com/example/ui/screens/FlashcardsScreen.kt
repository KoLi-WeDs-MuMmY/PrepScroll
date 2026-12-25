package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ConceptLesson
import com.example.data.Flashcard
import com.example.data.FlashcardRating
import com.example.data.Subject
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuantaCard
import com.example.ui.components.SubjectPill
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.LocalQuantaStyle

@Composable
fun FlashcardsScreen(
    flashcards: List<Flashcard>,
    concepts: List<ConceptLesson>,
    onReviewCard: (Flashcard, FlashcardRating) -> Unit,
    onSeedFromCovered: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val style = LocalQuantaStyle.current
    val density = LocalDensity.current.density
    var selectedSubject by remember { mutableStateOf<Subject?>(null) }
    var isFlipped by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val filtered = remember(flashcards, selectedSubject) {
        if (selectedSubject == null) flashcards else flashcards.filter { it.parsedSubject == selectedSubject }
    }
    val dueCards = remember(filtered, now) {
        filtered.filter { it.isDue(now) }
    }
    val activeCard = dueCards.firstOrNull() ?: filtered.firstOrNull()

    val flipAngle by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "flashcardFlip",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotMatrixBackground()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("flashcards_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Formula Flashcards",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${dueCards.size} due now • ${filtered.size} total cards (SM-2)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Subject filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedSubject == null,
                onClick = {
                    selectedSubject = null
                    isFlipped = false
                },
                label = { Text("All (${flashcards.size})") },
                shape = RoundedCornerShape(999.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
            Subject.entries.forEach { subj ->
                val count = flashcards.count { it.parsedSubject == subj }
                FilterChip(
                    selected = selectedSubject == subj,
                    onClick = {
                        selectedSubject = subj
                        isFlipped = false
                    },
                    label = { Text("${subj.shortLabel} ($count)") },
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = style.subjectColor(subj),
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (filtered.isEmpty()) {
            val coveredCount = concepts.count { it.covered }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 520.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateCard(
                    title = "No formula cards yet",
                    description = if (coveredCount > 0) {
                        "Generate spaced-repetition cards instantly from your $coveredCount covered lessons."
                    } else {
                        "Watch a lesson and tap \"Mark Covered\" to automatically build your formula deck."
                    },
                    actionLabel = if (coveredCount > 0) "Build Cards from Covered" else "Back",
                    onAction = if (coveredCount > 0) onSeedFromCovered else onBack,
                    icon = Icons.Rounded.Style,
                )
            }
        } else if (activeCard != null) {
            val accent = style.subjectColor(activeCard.parsedSubject)
            val cardProgress = if (filtered.isEmpty()) 0f else ((filtered.size - dueCards.size).toFloat() / filtered.size.toFloat()).coerceIn(0f, 1f)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LinearProgressIndicator(
                    progress = { cardProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = style.positiveColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )

                // 3D Flip Card
                val shape = RoundedCornerShape(26.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .graphicsLayer {
                            rotationY = flipAngle
                            cameraDistance = 14f * density
                        }
                        .shadow(
                            elevation = style.floatingElevation,
                            shape = shape,
                            ambientColor = accent.copy(alpha = 0.3f),
                            spotColor = accent.copy(alpha = 0.3f),
                        )
                        .clip(shape)
                        .clickable { isFlipped = !isFlipped }
                        .testTag("flashcard_flip_surface"),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.5f)),
                ) {
                    if (flipAngle <= 90f) {
                        // FRONT
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SubjectPill(activeCard.parsedSubject)
                                Text(
                                    text = if (activeCard.isDue(now)) "DUE NOW" else "REVIEW EARLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeCard.isDue(now)) MaterialTheme.colorScheme.primary else style.positiveColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = activeCard.frontPrompt,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                if (activeCard.repetitions > 0L) {
                                    Text(
                                        text = "Ease ${activeCard.easeFactor} • Rep #${activeCard.repetitions}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Tap card to reveal formula & answer",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        // BACK (mirrored so text reads cleanly!)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationY = 180f }
                                .padding(24.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SubjectPill(activeCard.parsedSubject)
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (activeCard.formula.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = accent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                                    ) {
                                        Text(
                                            text = activeCard.formula,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = activeCard.backAnswer,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                if (activeCard.examTrap.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = style.warningColor.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, style.warningColor.copy(alpha = 0.45f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = style.warningColor,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = activeCard.examTrap,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Rate your recall below",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // SM-2 Rating Buttons
                if (isFlipped) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlashcardRating.entries.forEach { rating ->
                            val tint = when (rating) {
                                FlashcardRating.AGAIN -> MaterialTheme.colorScheme.error
                                FlashcardRating.HARD -> style.warningColor
                                FlashcardRating.GOOD -> style.positiveColor
                                FlashcardRating.EASY -> MaterialTheme.colorScheme.primary
                            }
                            QuantaCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("flashcard_rate_${rating.name.lowercase()}"),
                                containerColor = tint.copy(alpha = if (style.isDark) 0.18f else 0.12f),
                                borderColor = tint.copy(alpha = 0.5f),
                                onClick = {
                                    onReviewCard(activeCard, rating)
                                    isFlipped = false
                                },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = rating.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tint,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = rating.hint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = { isFlipped = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp)
                            .height(52.dp)
                            .testTag("flashcard_reveal_btn"),
                    ) {
                        Text("Show Answer", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
