package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.AiRecapSummary
import com.example.data.ConceptLesson
import com.example.data.Difficulty
import com.example.data.QuizAttempt
import com.example.data.RecapBlueprint
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExamTagPill
import com.example.ui.components.QuantaCard
import com.example.ui.components.SubjectPill
import com.example.ui.components.YesterdayRecapCard
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.LocalQuantaStyle
import com.example.viewmodel.QuizSessionState
import androidx.compose.material.icons.rounded.HistoryEdu

@Composable
fun PracticeScreen(
    concepts: List<ConceptLesson>,
    attempts: List<QuizAttempt>,
    sessionState: QuizSessionState,
    dailyChallengeStreak: Long,
    dailyChallengeDoneToday: Boolean,
    dueFlashcardsCount: Int,
    recapBlueprint: RecapBlueprint,
    onStartRecap: () -> Unit,
    onAcknowledgeRecap: () -> Unit,
    onStartDailyChallenge: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onStartMixedQuiz: (Int, Difficulty?) -> Unit,
    onStartTopicQuiz: (ConceptLesson, Int, Difficulty?) -> Unit,
    onSelectAnswer: (Int) -> Unit,
    onNextOrFinish: () -> Unit,
    onExitQuiz: () -> Unit,
    onGoToFeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coveredConcepts = remember(concepts) {
        concepts.filter { it.covered || it.watchedProgress >= 60L }
            .sortedBy { it.masteryScore }
    }
    var questionCount by remember { mutableIntStateOf(5) }
    var selectedDifficulty by remember { mutableStateOf<Difficulty?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotMatrixBackground(),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (sessionState) {
            is QuizSessionState.Generating -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Building ${sessionState.title}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Crafting JEE & NEET MCQs strictly from your covered topics...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is QuizSessionState.Active -> {
                val summary = sessionState.recapSummary
                if (summary != null && !sessionState.recapAcknowledged) {
                    RecapSummaryIntroView(
                        title = sessionState.title,
                        summary = summary,
                        blueprint = recapBlueprint,
                        questionCount = sessionState.questions.size,
                        onStartDrill = onAcknowledgeRecap,
                        onExit = onExitQuiz,
                    )
                } else {
                    ActiveQuizView(
                        state = sessionState,
                        onSelectAnswer = onSelectAnswer,
                        onNextOrFinish = onNextOrFinish,
                        onExit = onExitQuiz,
                    )
                }
            }

            is QuizSessionState.Completed -> {
                CompletedQuizView(
                    state = sessionState,
                    onDone = onExitQuiz,
                    onRetry = {
                        if (coveredConcepts.isNotEmpty()) {
                            onStartMixedQuiz(questionCount, selectedDifficulty)
                        } else {
                            onExitQuiz()
                        }
                    },
                )
            }

            is QuizSessionState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    EmptyStateCard(
                        title = "Couldn't launch quiz",
                        description = sessionState.message,
                        actionLabel = "Back to Practice",
                        onAction = onExitQuiz,
                        icon = Icons.Rounded.Refresh,
                    )
                }
            }

            is QuizSessionState.Idle -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 128.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Practice Arena",
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Adaptive JEE & NEET drills scaled to your mastery ladder.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Yesterday's Quick Recap Hero Card
                    item {
                        YesterdayRecapCard(
                            blueprint = recapBlueprint,
                            onStartRecap = onStartRecap,
                            cardTestTag = "practice_recap_card",
                            buttonTestTag = "practice_start_recap_btn",
                        )
                    }

                    // Daily Timed Micro-Challenge Hero Card
                    item {
                        val style = LocalQuantaStyle.current
                        QuantaCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_challenge_card"),
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = style.warningColor.copy(alpha = 0.55f),
                            elevationOverride = style.floatingElevation,
                            glowColor = style.warningColor.copy(alpha = 0.25f),
                            onClick = onStartDailyChallenge,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = style.warningColor.copy(alpha = 0.2f),
                                    modifier = Modifier.size(46.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = style.warningColor)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (dailyChallengeDoneToday) "Daily Sprint Cleared ✓" else "Daily Timed Sprint",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "5 mixed Qs • 3m timer • +40 bonus XP • ${dailyChallengeStreak}d sprint streak",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Button(
                                    onClick = onStartDailyChallenge,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("start_daily_sprint_btn"),
                                ) {
                                    Text(if (dailyChallengeDoneToday) "Replay" else "Start")
                                }
                            }
                        }
                    }

                    // Formula Flashcards Quick Card
                    item {
                        val style = LocalQuantaStyle.current
                        QuantaCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("practice_flashcards_card"),
                            borderColor = style.positiveColor.copy(alpha = 0.45f),
                            onClick = onOpenFlashcards,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = style.positiveColor.copy(alpha = 0.16f),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Style, contentDescription = null, tint = style.positiveColor)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Formula Flashcards (SM-2)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "$dueFlashcardsCount cards due for quick recall",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenFlashcards,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Flip")
                                }
                            }
                        }
                    }

                    if (coveredConcepts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No covered topics yet",
                                description = "Watch a bite-sized concept in your Feed and tap \"Mark Covered\" to unlock personalized JEE & NEET quizzes.",
                                actionLabel = "Explore Feed",
                                onAction = onGoToFeed,
                                icon = Icons.Rounded.PlayArrow,
                            )
                        }
                    } else {
                        // Smart Mixed Quiz Launcher Card
                        item {
                            QuantaCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(40.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Smart Mixed Quiz",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "Weighted recall: 50% weak • 30% yesterday • 20% active/preview",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(5, 8, 10).forEach { count ->
                                            FilterChip(
                                                selected = questionCount == count,
                                                onClick = { questionCount = count },
                                                label = { Text("$count Qs") },
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = selectedDifficulty == null,
                                            onClick = { selectedDifficulty = null },
                                            label = { Text("Mix") },
                                        )
                                        Difficulty.entries.forEach { diff ->
                                            FilterChip(
                                                selected = selectedDifficulty == diff,
                                                onClick = { selectedDifficulty = diff },
                                                label = { Text(diff.label.take(4)) },
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = { onStartMixedQuiz(questionCount, selectedDifficulty) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("start_mixed_quiz_btn"),
                                    ) {
                                        Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Launch Covered-Topic Quiz", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Covered Topics List
                        item {
                            Text(
                                text = "Drill by Covered Topic (${coveredConcepts.size})",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }

                        items(coveredConcepts, key = { it.id }) { concept ->
                            CoveredTopicRow(
                                concept = concept,
                                onDrillClick = { onStartTopicQuiz(concept, 5, selectedDifficulty) },
                            )
                        }
                    }

                    // Recent Quiz History
                    if (attempts.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recent Attempts",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(attempts.take(6), key = { it.id }) { attempt ->
                            val pct = if (attempt.totalQuestions > 0L) {
                                ((attempt.score * 100L) / attempt.totalQuestions).toInt()
                            } else 0
                            QuantaCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (pct >= 70) {
                                            LocalQuantaStyle.current.positiveColor.copy(alpha = 0.16f)
                                        } else {
                                            LocalQuantaStyle.current.warningColor.copy(alpha = 0.16f)
                                        },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$pct%",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (pct >= 70) LocalQuantaStyle.current.positiveColor else LocalQuantaStyle.current.warningColor,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = attempt.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${attempt.score}/${attempt.totalQuestions} correct • ${attempt.timeSpentSeconds}s",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = "+${attempt.xpEarned} XP",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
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

@Composable
private fun CoveredTopicRow(
    concept: ConceptLesson,
    onDrillClick: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    val masteryColor = when {
        concept.masteryScore >= 75L -> style.positiveColor
        concept.masteryScore >= 40L -> style.warningColor
        else -> MaterialTheme.colorScheme.primary
    }
    QuantaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drill_topic_${concept.id}"),
        onClick = onDrillClick,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = concept.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubjectPill(concept.parsedSubject)
                        ExamTagPill(concept.parsedExamTag)
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                OutlinedButton(
                    onClick = onDrillClick,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Drill", style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LinearProgressIndicator(
                    progress = { (concept.masteryScore / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = masteryColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text(
                    text = "${concept.masteryScore}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = masteryColor,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ActiveQuizView(
    state: QuizSessionState.Active,
    onSelectAnswer: (Int) -> Unit,
    onNextOrFinish: () -> Unit,
    onExit: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    val question = state.currentQuestion
    val chosen = state.selectedAnswers[state.currentIndex]
    val progress = ((state.currentIndex + 1).toFloat() / state.questions.size.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onExit) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit quiz")
                }
                Text(
                    text = "Q${state.currentIndex + 1} / ${state.questions.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.comboStreak >= 2) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Text("${state.comboStreak}x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    val countdown = state.countdownSeconds
                    val urgent = countdown != null && countdown <= 30
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (countdown != null) {
                                    "%d:%02d".format(countdown / 60, countdown % 60)
                                } else {
                                    "${state.elapsedSeconds}s"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (countdown != null) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }

        item {
            QuantaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubjectPill(question.subject)
                        ExamTagPill(question.examTag)
                    }
                    Text(
                        text = question.prompt,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Topic: ${question.conceptTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        question.options.forEachIndexed { idx, optionText ->
            item(key = "${question.id}_opt_$idx") {
                val isSelected = chosen == idx
                val isCorrect = idx == question.correctIndex
                val bgColor = when {
                    !state.revealedCurrent -> MaterialTheme.colorScheme.surface
                    isCorrect -> style.positiveColor.copy(alpha = 0.16f)
                    isSelected && !isCorrect -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                    else -> MaterialTheme.colorScheme.surface
                }
                val borderColor = when {
                    !state.revealedCurrent -> style.borderColor
                    isCorrect -> style.positiveColor
                    isSelected && !isCorrect -> MaterialTheme.colorScheme.error
                    else -> style.borderColor
                }
                QuantaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quiz_option_$idx"),
                    containerColor = bgColor,
                    borderColor = borderColor,
                    onClick = { if (!state.revealedCurrent) onSelectAnswer(idx) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (state.revealedCurrent && isCorrect) style.positiveColor else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = ('A' + idx).toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (state.revealedCurrent && isCorrect) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Text(
                            text = optionText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.revealedCurrent && isCorrect) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Correct", tint = style.positiveColor)
                        }
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = state.revealedCurrent) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuantaCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("Solution Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = question.explanation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (question.shortcutTip.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "Shortcut: ${question.shortcutTip}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onNextOrFinish,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("quiz_next_btn"),
                    ) {
                        Text(
                            text = if (state.currentIndex < state.questions.lastIndex) "Next Question" else "Finish & Claim XP",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompletedQuizView(
    state: QuizSessionState.Completed,
    onDone: () -> Unit,
    onRetry: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    val pct = if (state.total > 0) (state.score * 100) / state.total else 0
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            QuantaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = style.positiveColor.copy(alpha = 0.18f),
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = style.positiveColor, modifier = Modifier.size(34.dp))
                        }
                    }
                    Text(
                        text = "$pct% Accuracy",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${state.score} of ${state.total} correct in ${state.elapsedSeconds}s",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "+${state.xpEarned} XP EARNED",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    if (state.promotedUnits.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = style.positiveColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, style.positiveColor.copy(alpha = 0.45f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = style.positiveColor, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Difficulty Level Up!",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = style.positiveColor,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                state.promotedUnits.forEach { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    if (state.saveError != null) {
                        Text(
                            text = state.saveError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDone,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text("Practice Home")
                        }
                        Button(
                            onClick = onRetry,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text("New Quiz")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapSummaryIntroView(
    title: String,
    summary: AiRecapSummary,
    blueprint: RecapBlueprint,
    questionCount: Int,
    onStartDrill: () -> Unit,
    onExit: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onExit) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit recap")
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.size(48.dp))
            }
        }

        item {
            QuantaCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                elevationOverride = style.floatingElevation,
                glowColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.HistoryEdu,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = summary.headline,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            if (blueprint.hasPriorStudy) {
                                val mins = (blueprint.studySeconds / 60L).coerceAtLeast(if (blueprint.studySeconds > 0L) 1L else 0L)
                                Text(
                                    text = "${mins}m studied • ${blueprint.yesterdayConcepts.size} topics • ${blueprint.accuracyPercent}% accuracy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    summary.bullets.forEachIndexed { idx, bullet ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(0.75.dp, style.borderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    if (summary.focusTip.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = summary.focusTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onStartDrill,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("recap_start_drill_btn"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start $questionCount-Q Recall Drill", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
