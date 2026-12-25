package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumSequencer
import com.example.data.RecapBlueprint
import com.example.ui.theme.LocalQuantaStyle

/**
 * Mastery bar showing the two sequential progression gates:
 * 65% unlocks an easy Foundation teaser from Chapter N+1;
 * 80% completes Chapter N and unlocks Chapter N+1 as active.
 */
@Composable
fun DualThresholdProgressBar(
    masteryPercent: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
) {
    val style = LocalQuantaStyle.current
    val pct = masteryPercent.coerceIn(0, 100)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val previewTickColor = style.warningColor
    val unlockTickColor = style.positiveColor
    val fillColor = when {
        pct >= CurriculumSequencer.UNLOCK_THRESHOLD -> style.positiveColor
        pct >= CurriculumSequencer.PREVIEW_THRESHOLD -> style.warningColor
        else -> accentColor
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            val barHeight = 8.dp.toPx()
            val topY = (size.height - barHeight) / 2f
            val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, barHeight),
                cornerRadius = corner,
            )

            val fillWidth = size.width * (pct / 100f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(0f, topY),
                    size = Size(fillWidth.coerceAtLeast(barHeight).coerceAtMost(size.width), barHeight),
                    cornerRadius = corner,
                )
            }

            val previewX = size.width * (CurriculumSequencer.PREVIEW_THRESHOLD / 100f)
            val unlockX = size.width * (CurriculumSequencer.UNLOCK_THRESHOLD / 100f)
            val tickStroke = 2.dp.toPx()

            drawLine(
                color = previewTickColor,
                start = Offset(previewX, 0f),
                end = Offset(previewX, size.height),
                strokeWidth = tickStroke,
            )
            drawLine(
                color = unlockTickColor,
                start = Offset(unlockX, 0f),
                end = Offset(unlockX, size.height),
                strokeWidth = tickStroke,
            )
        }

        if (showLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$pct% mastered",
                    style = MaterialTheme.typography.labelSmall,
                    color = fillColor,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${CurriculumSequencer.PREVIEW_THRESHOLD}% Preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = style.warningColor,
                        fontWeight = if (pct >= CurriculumSequencer.PREVIEW_THRESHOLD) FontWeight.Bold else FontWeight.Medium,
                    )
                    Text(
                        text = "${CurriculumSequencer.UNLOCK_THRESHOLD}% Unlock",
                        style = MaterialTheme.typography.labelSmall,
                        color = style.positiveColor,
                        fontWeight = if (pct >= CurriculumSequencer.UNLOCK_THRESHOLD) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YesterdayRecapCard(
    blueprint: RecapBlueprint,
    onStartRecap: () -> Unit,
    cardTestTag: String = "recap_hero_card",
    buttonTestTag: String = "start_recap_btn",
    modifier: Modifier = Modifier,
) {
    val style = LocalQuantaStyle.current
    val accent = if (blueprint.hasPriorStudy) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }

    QuantaCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = accent.copy(alpha = 0.55f),
        elevationOverride = style.floatingElevation,
        glowColor = accent.copy(alpha = 0.24f),
        onClick = onStartRecap,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (style.isDark) 0.22f else 0.14f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (blueprint.hasPriorStudy) Icons.Rounded.HistoryEdu else Icons.Rounded.AutoAwesome,
                            contentDescription = blueprint.label,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = blueprint.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (blueprint.hasPriorStudy) {
                            "3-bullet AI summary + ${blueprint.suggestedQuizCount} weighted recall MCQs"
                        } else {
                            "Quick warm-up on Chapter 1 before your guided stream starts"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (blueprint.hasPriorStudy) {
                val mins = (blueprint.studySeconds / 60L).coerceAtLeast(if (blueprint.studySeconds > 0L) 1L else 0L)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (mins > 0L) {
                        MetricChip(text = "${mins}m studied", tint = accent)
                    }
                    if (blueprint.yesterdayConcepts.isNotEmpty()) {
                        MetricChip(text = "${blueprint.yesterdayConcepts.size} topics", tint = MaterialTheme.colorScheme.primary)
                    }
                    if (blueprint.questionsSolved > 0L) {
                        val accTint = if (blueprint.accuracyPercent >= 70) style.positiveColor else style.warningColor
                        MetricChip(
                            text = "${blueprint.accuracyPercent}% acc (${blueprint.questionsCorrect}/${blueprint.questionsSolved})",
                            tint = accTint,
                        )
                    }
                    blueprint.weakConcepts.take(2).forEach { weak ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TrackChanges,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = weak.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onStartRecap,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(buttonTestTag),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (blueprint.hasPriorStudy) "Start 2-Min Recap" else "Start Ch 1 Warm-Up",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun MetricChip(
    text: String,
    tint: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.4f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}
