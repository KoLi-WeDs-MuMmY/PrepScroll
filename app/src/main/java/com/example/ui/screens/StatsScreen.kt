package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdaptiveDifficultyEngine
import com.example.data.BadgeCatalog
import com.example.data.BadgeDef
import com.example.data.ChapterProgress
import com.example.data.ConceptLesson
import com.example.data.DailyStat
import com.example.data.OfficialSyllabusCatalog
import com.example.data.RankCatalog
import com.example.data.Subject
import com.example.data.UserProfile
import com.example.ui.components.DifficultyPill
import com.example.ui.components.QuantaCard
import com.example.ui.components.SubjectPill
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.LocalQuantaStyle

@Composable
fun StatsScreen(
    profile: UserProfile?,
    concepts: List<ConceptLesson>,
    chapterProgress: List<ChapterProgress>,
    dailyStats: List<DailyStat>,
    recent49Dates: List<String>,
    recent7Dates: List<String>,
    weekdayLabel: (String) -> String,
    onOpenConcept: (ConceptLesson) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalQuantaStyle.current
    val safeProfile = profile ?: UserProfile()
    val completedUnitsCount = remember(chapterProgress) { chapterProgress.count { it.completed } }
    val totalUnitsCount = OfficialSyllabusCatalog.allUnits.size
    val rank = remember(safeProfile.totalXp) { RankCatalog.resolve(safeProfile.totalXp) }
    val statsByDate = remember(dailyStats) { dailyStats.associateBy { it.dateKey } }

    val subjectBreakdown = remember(concepts) {
        Subject.entries.map { subj ->
            val items = concepts.filter { it.parsedSubject == subj }
            val covered = items.count { it.covered }
            val avgMastery = if (items.isEmpty()) 0 else items.map { it.masteryScore.toInt() }.average().toInt()
            Triple(subj, covered to items.size, avgMastery)
        }
    }

    val weakTopics = remember(concepts) {
        concepts.filter { it.covered && it.masteryScore < 75L }
            .sortedBy { it.masteryScore }
            .take(4)
    }

    val totalMinutes = (safeProfile.totalStudySeconds / 60L).toInt()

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
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "Study Stats",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Hero Rank & XP Progress Ring
            item {
                QuantaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        val primary = MaterialTheme.colorScheme.primary
                        val track = MaterialTheme.colorScheme.surfaceVariant
                        Box(
                            modifier = Modifier.size(92.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = track,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke,
                                )
                                drawArc(
                                    color = primary,
                                    startAngle = -90f,
                                    sweepAngle = 360f * rank.progress.coerceAtLeast(0.03f),
                                    useCenter = false,
                                    style = stroke,
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "LV ${rank.level}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${safeProfile.totalXp}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primary,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = rank.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${rank.currentLevelXp} / ${rank.nextLevelXp} XP to next rank",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { rank.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = primary,
                                trackColor = track,
                            )
                        }
                    }
                }
            }

            // 2x2 Bento KPI Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile(
                            icon = Icons.Rounded.LocalFireDepartment,
                            accent = MaterialTheme.colorScheme.primary,
                            label = "STREAK",
                            value = "${safeProfile.currentStreak}d",
                            sub = "Best: ${safeProfile.longestStreak}d",
                            modifier = Modifier.weight(1f),
                        )
                        KpiTile(
                            icon = Icons.Rounded.CheckCircle,
                            accent = style.positiveColor,
                            label = "COVERED",
                            value = "${concepts.count { it.covered }}",
                            sub = "of ${concepts.size} lessons",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile(
                            icon = Icons.Rounded.TrackChanges,
                            accent = style.warningColor,
                            label = "ACCURACY",
                            value = "${safeProfile.accuracyPercent}%",
                            sub = "${safeProfile.totalQuestionsCorrect}/${safeProfile.totalQuestionsSolved} MCQs",
                            modifier = Modifier.weight(1f),
                        )
                        KpiTile(
                            icon = Icons.Rounded.Schedule,
                            accent = style.subjectColor(Subject.PHYSICS),
                            label = "STUDY TIME",
                            value = "${totalMinutes}m",
                            sub = "Synced cloud total",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Weekly Activity Bar Chart
            item {
                QuantaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Weekly XP Momentum", style = MaterialTheme.typography.titleLarge)
                            Text("Last 7 days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val barValues = recent7Dates.map { statsByDate[it]?.xpEarned?.toFloat() ?: 0f }
                        val maxVal = (barValues.maxOrNull() ?: 0f).coerceAtLeast(100f)
                        val barColor = MaterialTheme.colorScheme.primary
                        val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        ) {
                            val count = barValues.size.coerceAtLeast(1)
                            val gap = 12.dp.toPx()
                            val barWidth = (size.width - gap * (count - 1)) / count
                            barValues.forEachIndexed { idx, value ->
                                val hRatio = (value / maxVal).coerceIn(0f, 1f)
                                val barHeight = (size.height * hRatio).coerceAtLeast(6.dp.toPx())
                                val x = idx * (barWidth + gap)
                                drawRoundRect(
                                    color = emptyBarColor,
                                    topLeft = Offset(x, 0f),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                )
                                drawRoundRect(
                                    color = if (value > 0f) barColor else emptyBarColor,
                                    topLeft = Offset(x, size.height - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            recent7Dates.forEach { d ->
                                Text(
                                    text = weekdayLabel(d),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // 7-Week Streak Heatmap
            item {
                QuantaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("49-Day Consistency Heatmap", style = MaterialTheme.typography.titleLarge)
                        val heatColors = listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.56f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.80f),
                            MaterialTheme.colorScheme.primary,
                        )
                        val grid = recent49Dates.chunked(7)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            grid.forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    week.forEach { key ->
                                        val xp = statsByDate[key]?.xpEarned ?: 0L
                                        val level = when {
                                            xp <= 0L -> 0
                                            xp < 60L -> 1
                                            xp < 140L -> 2
                                            xp < 250L -> 3
                                            else -> 4
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1.4f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(heatColors[level])
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Subject Mastery Breakdown
            item {
                QuantaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Adaptive Syllabus Mastery", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "$completedUnitsCount/$totalUnitsCount units",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        subjectBreakdown.forEach { (subject, counts, mastery) ->
                            val accent = style.subjectColor(subject)
                            val rung = AdaptiveDifficultyEngine.subjectDifficulty(subject, chapterProgress)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        SubjectPill(subject)
                                        DifficultyPill(rung)
                                        Text(
                                            text = "${counts.first}/${counts.second}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = "$mastery%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (mastery / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = accent,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Weak-Topic Focus List
            if (weakTopics.isNotEmpty()) {
                item {
                    Text(
                        text = "Focus Topics to Revise",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                items(weakTopics, key = { it.id }) { concept ->
                    QuantaCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenConcept(concept) },
                        borderColor = style.warningColor.copy(alpha = 0.45f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = concept.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Mastery ${concept.masteryScore}% • Tap to rewatch",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = style.warningColor,
                                )
                            }
                            SubjectPill(concept.parsedSubject)
                        }
                    }
                }
            }

            // Achievements Grid
            item {
                Text(
                    text = "Achievements (${safeProfile.unlockedBadges.size}/${BadgeCatalog.all.size})",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            item {
                val badgeRows = BadgeCatalog.all.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    badgeRows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { badge ->
                                val unlocked = badge.id in safeProfile.unlockedBadges
                                BadgeTile(badge, unlocked, Modifier.weight(1f))
                            }
                            if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiTile(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    QuantaCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BadgeTile(
    badge: BadgeDef,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val icon = when (badge.symbol) {
        "bolt" -> Icons.Rounded.Bolt
        "flame" -> Icons.Rounded.LocalFireDepartment
        "trophy" -> Icons.Rounded.EmojiEvents
        "explore" -> Icons.Rounded.Explore
        "quiz" -> Icons.Rounded.Quiz
        "target" -> Icons.Rounded.TrackChanges
        "stars" -> Icons.Rounded.AutoAwesome
        else -> Icons.Rounded.Bookmark
    }
    QuantaCard(
        modifier = modifier,
        containerColor = if (unlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        borderColor = if (unlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else LocalQuantaStyle.current.borderColor,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (unlocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = badge.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (unlocked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = badge.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
