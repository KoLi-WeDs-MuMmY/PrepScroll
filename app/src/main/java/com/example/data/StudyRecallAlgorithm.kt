package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class TopicPriorityWeight(
    val conceptId: String,
    val conceptTitle: String,
    val subject: Subject,
    val unitId: String,
    val weight: Int,
    val wrongCount: Int,
    val rightCount: Int,
    val studiedYesterday: Boolean,
    val masteryScore: Int,
)

data class RecapBlueprint(
    val label: String,
    val targetDateKey: String?,
    val isYesterday: Boolean,
    val studySeconds: Long,
    val questionsSolved: Long,
    val questionsCorrect: Long,
    val yesterdayConcepts: List<ConceptLesson>,
    val weakConcepts: List<ConceptLesson>,
    val missedPrompts: List<String>,
    val weightedQueue: List<TopicPriorityWeight>,
    val suggestedQuizConcepts: List<ConceptLesson>,
    val suggestedQuizCount: Int,
) {
    val accuracyPercent: Int
        get() = if (questionsSolved <= 0L) 0 else ((questionsCorrect * 100L) / questionsSolved).toInt()
    val hasPriorStudy: Boolean
        get() = targetDateKey != null || yesterdayConcepts.isNotEmpty() || weakConcepts.isNotEmpty() || questionsSolved > 0L
}

data class AiRecapSummary(
    val headline: String,
    val bullets: List<String>,
    val focusTip: String,
)

/**
 * Weighted recall & recap generator driven strictly by real study activity:
 * - Missed question penalty: +40 per wrong answer
 * - Low mastery boost: +(100 - masteryScore) * 0.6
 * - Yesterday / recent study recency boost: +35
 * - Partial understanding boost (watched 20%–99%): +20
 * - Mastered decay: -25 when answered right 2+ times and mastery >= 85%
 *
 * Suggested drill mix targets ~50% missed/weak, ~30% yesterday's studied topics,
 * and ~20% active-chapter progression (or unlocked Ch N+1 easy teaser at 65%+).
 */
object StudyRecallAlgorithm {

    const val WEIGHT_MISSED_PER_QUESTION = 40
    const val WEIGHT_YESTERDAY_BOOST = 35
    const val WEIGHT_PARTIAL_PROGRESS = 20
    const val WEIGHT_MASTERED_DECAY = -25

    fun buildRecapBlueprint(
        todayKey: String,
        yesterdayKey: String,
        dailyStats: List<DailyStat>,
        concepts: List<ConceptLesson>,
        attempts: List<QuizAttempt>,
        progressList: List<ChapterProgress>,
        quizCount: Int = 5,
    ): RecapBlueprint {
        val yesterdayStat = dailyStats.firstOrNull {
            it.dateKey == yesterdayKey && hasActivity(it)
        }
        val targetStat = yesterdayStat ?: dailyStats
            .filter { it.dateKey < todayKey && hasActivity(it) }
            .maxByOrNull { it.dateKey }
            ?: dailyStats.firstOrNull { it.dateKey == todayKey && hasActivity(it) }

        val targetDateKey = targetStat?.dateKey
        val isYesterday = targetDateKey == yesterdayKey

        val wrongByConceptId = mutableMapOf<String, Int>()
        val rightByConceptId = mutableMapOf<String, Int>()
        val missedPrompts = mutableListOf<String>()

        val conceptsById = concepts.associateBy { it.id }
        val conceptsByTitle = concepts.associateBy { it.title.lowercase() }

        attempts.take(25).forEach { attempt ->
            attempt.questionSummaries.forEach { summary ->
                val isCorrect = (summary["correct"] as? Boolean) ?: false
                val rawConceptId = (summary["conceptId"] as? String).orEmpty()
                val rawConceptTitle = (summary["conceptTitle"] as? String).orEmpty()
                val rawPrompt = (summary["prompt"] as? String).orEmpty()
                val rawSubject = (summary["subject"] as? String).orEmpty()

                val matchedId = when {
                    rawConceptId.isNotBlank() && rawConceptId in conceptsById -> rawConceptId
                    rawConceptTitle.isNotBlank() && rawConceptTitle.lowercase() in conceptsByTitle ->
                        conceptsByTitle[rawConceptTitle.lowercase()]?.id.orEmpty()
                    attempt.conceptIds.size == 1 -> attempt.conceptIds.first()
                    else -> concepts.firstOrNull { c ->
                        c.parsedSubject.name.equals(rawSubject, ignoreCase = true) &&
                            rawPrompt.contains(c.title.take(18), ignoreCase = true)
                    }?.id.orEmpty()
                }

                if (isCorrect) {
                    if (matchedId.isNotBlank()) {
                        rightByConceptId[matchedId] = (rightByConceptId[matchedId] ?: 0) + 1
                    }
                } else {
                    if (matchedId.isNotBlank()) {
                        wrongByConceptId[matchedId] = (wrongByConceptId[matchedId] ?: 0) + 1
                    }
                    if (rawPrompt.isNotBlank() && missedPrompts.size < 8) {
                        missedPrompts.add(rawPrompt.take(140))
                    }
                }
            }
        }

        val studiedIdsFromStat = targetStat?.safeStudiedConceptIds.orEmpty().toSet()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val yesterdayIdsFromTimestamps = if (targetDateKey != null) {
            concepts.filter { c ->
                val tsDate = c.updatedAt?.toDate()?.let { d: Date -> fmt.format(d) }
                tsDate == targetDateKey && (c.watchedProgress > 0L || c.covered)
            }.map { it.id }.toSet()
        } else emptySet()

        val targetStudiedIds = (studiedIdsFromStat + yesterdayIdsFromTimestamps).filter { it in conceptsById }.toSet()
        val yesterdayConcepts = concepts.filter { it.id in targetStudiedIds }

        val weightedQueue = concepts.map { c ->
            val wrong = wrongByConceptId[c.id] ?: 0
            val right = rightByConceptId[c.id] ?: 0
            val studiedTarget = c.id in targetStudiedIds
            val mastery = c.masteryScore.toInt().coerceIn(0, 100)
            val lowMasteryBoost = ((100 - mastery) * 0.6).roundToInt()
            val partialBoost = if (c.watchedProgress in 20L..99L) WEIGHT_PARTIAL_PROGRESS else 0
            val decay = if (right >= 2 && mastery >= 85) WEIGHT_MASTERED_DECAY else 0
            val totalWeight = (wrong * WEIGHT_MISSED_PER_QUESTION) +
                lowMasteryBoost +
                (if (studiedTarget) WEIGHT_YESTERDAY_BOOST else 0) +
                partialBoost +
                decay
            TopicPriorityWeight(
                conceptId = c.id,
                conceptTitle = c.title,
                subject = c.parsedSubject,
                unitId = c.resolvedSyllabusUnit.id,
                weight = totalWeight,
                wrongCount = wrong,
                rightCount = right,
                studiedYesterday = studiedTarget,
                masteryScore = mastery,
            )
        }.sortedByDescending { it.weight }

        val weakConcepts = weightedQueue
            .filter { it.wrongCount > 0 || (it.masteryScore in 1..69) }
            .mapNotNull { conceptsById[it.conceptId] }
            .take(5)

        val plan = CurriculumSequencer.nextLessonPlan(progressList, concepts)
        val activePool = concepts.filter { it.resolvedSyllabusUnit.id == plan.unit.id }

        // Compose 50% weak/missed, 30% yesterday's studied topics, 20% active/teaser unit
        val targetWeak = (quizCount * 0.5).roundToInt().coerceAtLeast(1)
        val targetYesterday = (quizCount * 0.3).roundToInt().coerceAtLeast(1)

        val picked = linkedSetOf<ConceptLesson>()
        weakConcepts.take(targetWeak).forEach { picked.add(it) }
        yesterdayConcepts.take(targetYesterday).forEach { picked.add(it) }
        activePool.take(2).forEach { if (picked.size < quizCount) picked.add(it) }
        weightedQueue.mapNotNull { conceptsById[it.conceptId] }.forEach {
            if (picked.size < quizCount) picked.add(it)
        }

        val label = when {
            isYesterday -> "Yesterday's Quick Recap"
            targetDateKey != null && targetDateKey == todayKey -> "Today's Quick Recap"
            targetDateKey != null -> "Recent Session Recap"
            else -> "First Step: Ch 1 Ready"
        }

        return RecapBlueprint(
            label = label,
            targetDateKey = targetDateKey,
            isYesterday = isYesterday,
            studySeconds = targetStat?.studySeconds ?: 0L,
            questionsSolved = targetStat?.questionsSolved ?: 0L,
            questionsCorrect = targetStat?.questionsCorrect ?: 0L,
            yesterdayConcepts = yesterdayConcepts,
            weakConcepts = weakConcepts,
            missedPrompts = missedPrompts,
            weightedQueue = weightedQueue,
            suggestedQuizConcepts = picked.toList(),
            suggestedQuizCount = quizCount.coerceIn(3, 10),
        )
    }

    private fun hasActivity(stat: DailyStat): Boolean {
        return stat.studySeconds > 0L ||
            stat.conceptsCovered > 0L ||
            stat.questionsSolved > 0L ||
            stat.safeStudiedConceptIds.isNotEmpty()
    }
}
