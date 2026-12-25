package com.example.data

import kotlin.math.roundToInt

data class AdaptiveLadderOutcome(
    val nextDifficulty: Difficulty,
    val masteryScore: Int,
    val promoted: Boolean,
    val demoted: Boolean,
)

data class FlashcardScheduleResult(
    val intervalDays: Int,
    val easeFactor: Double,
    val repetitions: Int,
    val dueAtMillis: Long,
)

object AdaptiveDifficultyEngine {

    private const val ONE_DAY_MS = 86_400_000L

    fun evaluateUnitUpdate(
        previousDifficulty: Difficulty,
        previousMastery: Int,
        previousQuizzesTaken: Int,
        sessionAccuracyPercent: Int?,
        coveredTopicCount: Int,
        averageFlashcardEase: Double = 2.5,
    ): AdaptiveLadderOutcome {
        val quizzesTaken = previousQuizzesTaken + if (sessionAccuracyPercent != null) 1 else 0
        val newMastery = when {
            sessionAccuracyPercent != null && previousQuizzesTaken == 0 ->
                ((sessionAccuracyPercent * 0.8) + (coveredTopicCount.coerceAtMost(3) * 6)).roundToInt()
            sessionAccuracyPercent != null ->
                ((previousMastery * 0.5) + (sessionAccuracyPercent * 0.5)).roundToInt()
            else -> maxOf(previousMastery, (coveredTopicCount * 18).coerceAtMost(50))
        }.coerceIn(0, 100)

        val effectiveAccuracy = sessionAccuracyPercent ?: newMastery

        val target = when {
            effectiveAccuracy >= 80 && (quizzesTaken >= 2 || (quizzesTaken >= 1 && averageFlashcardEase >= 2.65)) ->
                Difficulty.ADVANCED
            effectiveAccuracy >= 55 && (coveredTopicCount >= 1 || quizzesTaken >= 1) ->
                Difficulty.MODERATE
            quizzesTaken >= 2 && effectiveAccuracy < 45 ->
                Difficulty.FOUNDATION
            previousDifficulty == Difficulty.ADVANCED && effectiveAccuracy < 60 ->
                Difficulty.MODERATE
            previousDifficulty == Difficulty.MODERATE && quizzesTaken >= 2 && effectiveAccuracy < 45 ->
                Difficulty.FOUNDATION
            else -> previousDifficulty
        }

        val promoted = target.ordinal > previousDifficulty.ordinal
        val demoted = target.ordinal < previousDifficulty.ordinal
        return AdaptiveLadderOutcome(
            nextDifficulty = target,
            masteryScore = newMastery,
            promoted = promoted,
            demoted = demoted,
        )
    }

    fun subjectDifficulty(subject: Subject, progressList: List<ChapterProgress>): Difficulty {
        val scoped = progressList.filter { it.subject == subject.name && (it.quizzesTaken > 0 || it.coveredTopicTitles.isNotEmpty()) }
        if (scoped.isEmpty()) return Difficulty.FOUNDATION
        val avgMastery = scoped.map { it.masteryScore }.average()
        val totalQuizzes = scoped.sumOf { it.quizzesTaken }
        return when {
            avgMastery >= 80.0 && totalQuizzes >= 2 -> Difficulty.ADVANCED
            avgMastery >= 55.0 -> Difficulty.MODERATE
            else -> Difficulty.FOUNDATION
        }
    }

    fun recommendedDifficultyForUnit(
        unit: SyllabusUnit,
        progressMap: Map<String, ChapterProgress>,
        allProgress: List<ChapterProgress>,
    ): Difficulty {
        progressMap[unit.id]?.let { return it.parsedDifficulty }
        return subjectDifficulty(unit.subject, allProgress)
    }

    fun nextRecommendedUnit(
        allProgress: List<ChapterProgress>,
        preferredSubject: Subject? = null,
    ): SyllabusUnit {
        val pool = if (preferredSubject != null) {
            OfficialSyllabusCatalog.unitsForSubject(preferredSubject)
        } else {
            OfficialSyllabusCatalog.allUnits
        }
        val byUnit = allProgress.associateBy { it.unitId }
        return pool.firstOrNull { unit ->
            val prog = byUnit[unit.id]
            prog != null && !prog.completed && prog.masteryScore in 1..74
        } ?: pool.firstOrNull { unit ->
            byUnit[unit.id] == null
        } ?: pool.minByOrNull { byUnit[it.id]?.masteryScore ?: 0 } ?: OfficialSyllabusCatalog.allUnits.first()
    }

    fun sm2Schedule(
        card: Flashcard,
        rating: FlashcardRating,
        nowMillis: Long = System.currentTimeMillis(),
    ): FlashcardScheduleResult {
        val q = rating.quality.toDouble()
        var ease = card.easeFactor.coerceIn(1.3, 4.0)
        var reps = card.repetitions.coerceAtLeast(0).toInt()
        var interval = card.intervalDays.coerceAtLeast(0).toInt()

        if (rating == FlashcardRating.AGAIN) {
            reps = 0
            interval = 0
            ease = (ease - 0.2).coerceIn(1.3, 4.0)
        } else {
            val delta = 0.1 - (5.0 - q) * (0.08 + (5.0 - q) * 0.02)
            ease = (ease + delta).coerceIn(1.3, 4.0)
            reps += 1
            interval = when (reps) {
                1 -> if (rating == FlashcardRating.EASY) 4 else 1
                2 -> when (rating) {
                    FlashcardRating.HARD -> 3
                    FlashcardRating.EASY -> 8
                    else -> 6
                }
                else -> {
                    val mult = when (rating) {
                        FlashcardRating.HARD -> 1.2
                        FlashcardRating.EASY -> ease * 1.3
                        else -> ease
                    }
                    (interval.coerceAtLeast(1) * mult).roundToInt().coerceIn(1, 365)
                }
            }
        }

        val dueMillis = when (rating) {
            FlashcardRating.AGAIN -> nowMillis + 10L * 60L * 1000L // 10 minutes
            else -> nowMillis + interval.toLong() * ONE_DAY_MS
        }

        return FlashcardScheduleResult(
            intervalDays = interval,
            easeFactor = (ease * 100.0).roundToInt() / 100.0,
            repetitions = reps,
            dueAtMillis = dueMillis,
        )
    }

    fun nextRungLabel(difficulty: Difficulty): String = when (difficulty) {
        Difficulty.FOUNDATION -> "Foundation → Moderate"
        Difficulty.MODERATE -> "Moderate → Advanced"
        Difficulty.ADVANCED -> "Peak JEE/NEET Mastery"
    }
}
