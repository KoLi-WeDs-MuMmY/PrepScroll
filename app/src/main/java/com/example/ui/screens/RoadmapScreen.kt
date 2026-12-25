package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdaptiveDifficultyEngine
import com.example.data.ChapterProgress
import com.example.data.ConceptLesson
import com.example.data.OfficialSyllabusCatalog
import com.example.data.Subject
import com.example.data.SyllabusUnit
import com.example.ui.components.DifficultyPill
import com.example.ui.components.ExamTagPill
import com.example.ui.components.QuantaCard
import com.example.ui.components.SubjectPill
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.LocalQuantaStyle

@Composable
fun RoadmapScreen(
    chapterProgress: List<ChapterProgress>,
    concepts: List<ConceptLesson>,
    generatingUnitId: String?,
    onTeachUnit: (SyllabusUnit) -> Unit,
    onQuizUnit: (SyllabusUnit, List<ConceptLesson>) -> Unit,
    onToggleCompleted: (SyllabusUnit, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalQuantaStyle.current
    var selectedSubject by remember { mutableStateOf<Subject?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedUnitId by remember { mutableStateOf<String?>(null) }

    val progressMap = remember(chapterProgress) { chapterProgress.associateBy { it.unitId } }
    val conceptsByUnit = remember(concepts) { concepts.groupBy { it.resolvedSyllabusUnit.id } }

    val totalUnits = OfficialSyllabusCatalog.allUnits.size
    val completedUnits = remember(progressMap) {
        OfficialSyllabusCatalog.allUnits.count { progressMap[it.id]?.completed == true }
    }
    val overallPct = if (totalUnits == 0) 0f else completedUnits.toFloat() / totalUnits.toFloat()

    val filteredUnits = remember(selectedSubject, searchQuery) {
        OfficialSyllabusCatalog.allUnits.filter { unit ->
            val matchSubject = selectedSubject == null || unit.subject == selectedSubject
            val q = searchQuery.trim()
            val matchQuery = q.isEmpty() ||
                unit.title.contains(q, ignoreCase = true) ||
                unit.subtopics.any { it.contains(q, ignoreCase = true) }
            matchSubject && matchQuery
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
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + Official badge
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Syllabus Roadmap",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = style.positiveColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Official NTA JEE Main & NMC NEET UG • $totalUnits units",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Mastery Overview Hero Card
            item {
                QuantaCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevationOverride = style.floatingElevation,
                    glowColor = style.glowColor,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val primary = MaterialTheme.colorScheme.primary
                        val track = MaterialTheme.colorScheme.surfaceVariant
                        Box(
                            modifier = Modifier.size(78.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(track, -90f, 360f, false, style = stroke)
                                drawArc(primary, -90f, 360f * overallPct.coerceAtLeast(0.02f), false, style = stroke)
                            }
                            Text(
                                text = "${(overallPct * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "$completedUnits / $totalUnits Units Completed",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val activeSubject = selectedSubject
                            val nextDiff = if (activeSubject != null) {
                                AdaptiveDifficultyEngine.subjectDifficulty(activeSubject, chapterProgress)
                            } else {
                                val avg = if (chapterProgress.isEmpty()) 0 else chapterProgress.map { it.masteryScore }.average().toInt()
                                when {
                                    avg >= 80 -> com.example.data.Difficulty.ADVANCED
                                    avg >= 55 -> com.example.data.Difficulty.MODERATE
                                    else -> com.example.data.Difficulty.FOUNDATION
                                }
                            }
                            Text(
                                text = "Adaptive ladder: ${AdaptiveDifficultyEngine.nextRungLabel(nextDiff)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            DifficultyPill(nextDiff)
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search unit or NCERT chapter...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = style.borderColor,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("roadmap_search_input"),
                )
            }

            // Subject Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedSubject == null,
                        onClick = { selectedSubject = null },
                        label = { Text("All ($totalUnits)") },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                    Subject.entries.forEach { subj ->
                        val count = OfficialSyllabusCatalog.unitsForSubject(subj).size
                        val done = OfficialSyllabusCatalog.unitsForSubject(subj).count { progressMap[it.id]?.completed == true }
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text("${subj.shortLabel} $done/$count") },
                            shape = RoundedCornerShape(999.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = style.subjectColor(subj),
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("roadmap_filter_${subj.name.lowercase()}"),
                        )
                    }
                }
            }

            // Unit Cards
            items(filteredUnits, key = { it.id }) { unit ->
                val progress = progressMap[unit.id]
                val unitConcepts = conceptsByUnit[unit.id].orEmpty()
                val expanded = expandedUnitId == unit.id
                val isGeneratingThis = generatingUnitId == unit.id

                RoadmapUnitCard(
                    unit = unit,
                    progress = progress,
                    unitConcepts = unitConcepts,
                    allProgress = chapterProgress,
                    progressMap = progressMap,
                    expanded = expanded,
                    isGenerating = isGeneratingThis,
                    onToggleExpand = {
                        expandedUnitId = if (expanded) null else unit.id
                    },
                    onToggleDone = {
                        onToggleCompleted(unit, !(progress?.completed ?: false))
                    },
                    onTeachNext = { onTeachUnit(unit) },
                    onQuizUnit = { onQuizUnit(unit, unitConcepts) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoadmapUnitCard(
    unit: SyllabusUnit,
    progress: ChapterProgress?,
    unitConcepts: List<ConceptLesson>,
    allProgress: List<ChapterProgress>,
    progressMap: Map<String, ChapterProgress>,
    expanded: Boolean,
    isGenerating: Boolean,
    onToggleExpand: () -> Unit,
    onToggleDone: () -> Unit,
    onTeachNext: () -> Unit,
    onQuizUnit: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    val accent = style.subjectColor(unit.subject)
    val completed = progress?.completed == true
    val mastery = (progress?.masteryScore ?: 0L).toInt()
    val rung = AdaptiveDifficultyEngine.recommendedDifficultyForUnit(unit, progressMap, allProgress)
    val rememberedTopics = progress?.coveredTopicTitles.orEmpty()

    QuantaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("roadmap_unit_${unit.id}"),
        borderColor = if (completed) style.positiveColor.copy(alpha = 0.55f) else style.borderColor,
        glowColor = if (completed) style.positiveColor.copy(alpha = 0.18f) else style.shadowColor,
        onClick = onToggleExpand,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier.testTag("roadmap_check_${unit.id}"),
                ) {
                    Icon(
                        imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (completed) "Mark incomplete" else "Mark complete",
                        tint = if (completed) style.positiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Unit ${unit.unitNumber} • ${unit.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SubjectPill(unit.subject)
                        ExamTagPill(unit.examTag)
                        DifficultyPill(rung)
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse unit" else "Expand unit",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (mastery > 0 || completed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { (mastery / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (completed) style.positiveColor else accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Text(
                        text = "$mastery%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (completed) style.positiveColor else accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Official Topics & NCERT Chapters",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        unit.subtopics.forEach { sub ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            ) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    if (rememberedTopics.isNotEmpty()) {
                        Text(
                            text = "Remembered Covered Lessons (${rememberedTopics.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = style.positiveColor,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rememberedTopics.forEach { title ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = style.positiveColor.copy(alpha = 0.14f),
                                    border = BorderStroke(0.75.dp, style.positiveColor.copy(alpha = 0.45f)),
                                ) {
                                    Text(
                                        text = "✓ $title",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = style.positiveColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onTeachNext,
                            enabled = !isGenerating,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("teach_unit_btn_${unit.id}"),
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Crafting...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Teach ${rung.label}")
                            }
                        }
                        if (unitConcepts.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onQuizUnit,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("quiz_unit_btn_${unit.id}"),
                            ) {
                                Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Quiz")
                            }
                        }
                    }
                }
            }
        }
    }
}
