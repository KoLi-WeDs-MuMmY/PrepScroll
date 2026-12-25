package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdaptiveDifficultyEngine
import com.example.data.ChapterProgress
import com.example.data.ConceptLesson
import com.example.data.CurriculumSequencer
import com.example.data.Difficulty
import com.example.data.OfficialSyllabusCatalog
import com.example.data.Subject
import com.example.data.SyllabusUnit
import com.example.data.UnitLockStatus
import com.example.ui.components.DifficultyPill
import com.example.ui.components.DualThresholdProgressBar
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
    var bySubjectMode by remember { mutableStateOf(false) }
    var selectedSubject by remember { mutableStateOf<Subject?>(null) }
    var expandedUnitId by remember { mutableStateOf<String?>(null) }

    val progressMap = remember(chapterProgress) { chapterProgress.associateBy { it.unitId } }
    val conceptsByUnit = remember(concepts) { concepts.groupBy { it.resolvedSyllabusUnit.id } }
    val lockStatuses = remember(chapterProgress) { CurriculumSequencer.resolveLockStatuses(chapterProgress) }
    val nextPlan = remember(chapterProgress, concepts) {
        CurriculumSequencer.nextLessonPlan(chapterProgress, concepts)
    }

    val totalUnits = CurriculumSequencer.canonicalInterleavedUnits.size
    val completedUnits = remember(lockStatuses) {
        lockStatuses.values.count { it == UnitLockStatus.COMPLETED }
    }
    val overallPct = if (totalUnits == 0) 0f else completedUnits.toFloat() / totalUnits.toFloat()

    val displayedUnits = remember(bySubjectMode, selectedSubject) {
        val base = if (bySubjectMode) {
            OfficialSyllabusCatalog.allUnits
        } else {
            CurriculumSequencer.canonicalInterleavedUnits
        }
        if (selectedSubject == null) base else base.filter { it.subject == selectedSubject }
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
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Syllabus Lineup",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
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
                            text = "Sequential PHY → CHEM → MATH → BIO • $totalUnits official units",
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
                            Text(
                                text = "Active: ${nextPlan.activeUnit.subject.shortLabel} Ch ${nextPlan.activeUnit.unitNumber} • Lineup ${nextPlan.lineupIndex}/${nextPlan.totalUnits}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "65% opens easy preview • 80% unlocks next chapter",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Order toggle + Subject filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !bySubjectMode && selectedSubject == null,
                        onClick = {
                            bySubjectMode = false
                            selectedSubject = null
                        },
                        label = { Text("Lineup Order") },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("roadmap_mode_lineup"),
                    )
                    FilterChip(
                        selected = bySubjectMode && selectedSubject == null,
                        onClick = {
                            bySubjectMode = true
                            selectedSubject = null
                        },
                        label = { Text("By Subject") },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                        modifier = Modifier.testTag("roadmap_mode_subject"),
                    )
                    Subject.entries.forEach { subj ->
                        val units = OfficialSyllabusCatalog.unitsForSubject(subj)
                        val done = units.count { lockStatuses[it.id] == UnitLockStatus.COMPLETED }
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = {
                                selectedSubject = if (selectedSubject == subj) null else subj
                            },
                            label = { Text("${subj.shortLabel} $done/${units.size}") },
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
            items(displayedUnits, key = { it.id }) { unit ->
                val progress = progressMap[unit.id]
                val status = lockStatuses[unit.id] ?: UnitLockStatus.LOCKED
                val unitConcepts = conceptsByUnit[unit.id].orEmpty()
                val expanded = expandedUnitId == unit.id
                val isGeneratingThis = generatingUnitId == unit.id

                RoadmapUnitCard(
                    unit = unit,
                    status = status,
                    lineupIndex = CurriculumSequencer.lineupPosition(unit),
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
                        if (status == UnitLockStatus.ACTIVE || status == UnitLockStatus.COMPLETED) {
                            onToggleCompleted(unit, status != UnitLockStatus.COMPLETED)
                        }
                    },
                    onTeachNext = {
                        if (status != UnitLockStatus.LOCKED) onTeachUnit(unit)
                    },
                    onQuizUnit = {
                        if (status != UnitLockStatus.LOCKED) onQuizUnit(unit, unitConcepts)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoadmapUnitCard(
    unit: SyllabusUnit,
    status: UnitLockStatus,
    lineupIndex: Int,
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
    val mastery = CurriculumSequencer.effectiveMastery(unit, progressMap)
    val isCompleted = status == UnitLockStatus.COMPLETED
    val isActive = status == UnitLockStatus.ACTIVE
    val isPreview = status == UnitLockStatus.PREVIEW_UNLOCKED
    val isLocked = status == UnitLockStatus.LOCKED
    val canToggleComplete = isActive || isCompleted

    val rung = if (isPreview) {
        Difficulty.FOUNDATION
    } else {
        AdaptiveDifficultyEngine.recommendedDifficultyForUnit(unit, progressMap, allProgress)
    }
    val rememberedTopics = progress?.coveredTopicTitles.orEmpty()

    val borderColor = when (status) {
        UnitLockStatus.COMPLETED -> style.positiveColor.copy(alpha = 0.55f)
        UnitLockStatus.ACTIVE -> accent.copy(alpha = 0.72f)
        UnitLockStatus.PREVIEW_UNLOCKED -> style.warningColor.copy(alpha = 0.6f)
        UnitLockStatus.LOCKED -> style.borderColor
    }
    val glowColor = when (status) {
        UnitLockStatus.COMPLETED -> style.positiveColor.copy(alpha = 0.16f)
        UnitLockStatus.ACTIVE -> accent.copy(alpha = 0.28f)
        UnitLockStatus.PREVIEW_UNLOCKED -> style.warningColor.copy(alpha = 0.2f)
        UnitLockStatus.LOCKED -> style.shadowColor
    }

    QuantaCard(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isLocked) 0.74f else 1f)
            .testTag("roadmap_unit_${unit.id}"),
        borderColor = borderColor,
        elevationOverride = if (isActive) style.floatingElevation else style.cardElevation,
        glowColor = glowColor,
        onClick = onToggleExpand,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = onToggleDone,
                    enabled = canToggleComplete,
                    modifier = Modifier.testTag("roadmap_check_${unit.id}"),
                ) {
                    Icon(
                        imageVector = when (status) {
                            UnitLockStatus.COMPLETED -> Icons.Rounded.CheckCircle
                            UnitLockStatus.ACTIVE -> Icons.Rounded.RadioButtonUnchecked
                            UnitLockStatus.PREVIEW_UNLOCKED -> Icons.Rounded.LockOpen
                            UnitLockStatus.LOCKED -> Icons.Rounded.Lock
                        },
                        contentDescription = when (status) {
                            UnitLockStatus.COMPLETED -> "Mark incomplete"
                            UnitLockStatus.ACTIVE -> "Mark complete"
                            UnitLockStatus.PREVIEW_UNLOCKED -> "Easy preview unlocked"
                            UnitLockStatus.LOCKED -> "Chapter locked"
                        },
                        tint = when (status) {
                            UnitLockStatus.COMPLETED -> style.positiveColor
                            UnitLockStatus.ACTIVE -> accent
                            UnitLockStatus.PREVIEW_UNLOCKED -> style.warningColor
                            UnitLockStatus.LOCKED -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "#$lineupIndex • Ch ${unit.unitNumber} • ${unit.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SubjectPill(unit.subject)
                        ExamTagPill(unit.examTag)
                        DifficultyPill(rung)
                        when (status) {
                            UnitLockStatus.ACTIVE -> StatusBadge(text = "ACTIVE", color = accent, onColor = MaterialTheme.colorScheme.onPrimary)
                            UnitLockStatus.PREVIEW_UNLOCKED -> StatusBadge(text = "EASY PREVIEW", color = style.warningColor, onColor = Color.Black)
                            UnitLockStatus.COMPLETED -> StatusBadge(text = "MASTERED", color = style.positiveColor, onColor = Color.Black)
                            UnitLockStatus.LOCKED -> StatusBadge(
                                text = "LOCKED",
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                onColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse unit" else "Expand unit",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isActive || isCompleted || mastery > 0) {
                DualThresholdProgressBar(
                    masteryPercent = mastery,
                    accentColor = accent,
                    showLabels = isActive,
                )
            }

            if (isLocked) {
                val prevNum = (unit.unitNumber - 1).coerceAtLeast(1)
                Text(
                    text = "Reach 80% in ${unit.subject.shortLabel} Ch $prevNum to unlock",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                            enabled = !isGenerating && !isLocked,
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
                            } else if (isLocked) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Locked")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    when {
                                        isPreview -> "Preview Lesson"
                                        isActive -> "Continue Lesson"
                                        else -> "Revisit Lesson"
                                    }
                                )
                            }
                        }
                        if (!isLocked && unitConcepts.isNotEmpty()) {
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

@Composable
private fun StatusBadge(
    text: String,
    color: Color,
    onColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = onColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}
