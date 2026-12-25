package com.example.data

enum class UnitLockStatus {
    COMPLETED,
    ACTIVE,
    PREVIEW_UNLOCKED,
    LOCKED,
}

data class NextLessonPlan(
    val unit: SyllabusUnit,
    val difficulty: Difficulty,
    val isPreviewTeaser: Boolean,
    val activeUnit: SyllabusUnit,
    val activeMastery: Int,
    val lineupIndex: Int,
    val totalUnits: Int,
)

/**
 * Enforces strict sequential progression across the 64 official NTA JEE Main & NMC NEET UG units.
 *
 * Order rotates Chapter 1 of each subject (PHY → CHEM → MATH → BIO), then Chapter 2, and so on.
 * Once shorter subjects complete (BIO at Unit 10, MATH at Unit 14), remaining subjects continue rotating.
 *
 * Thresholds:
 * - Below 65% mastery on active chapter: 100% of new content stays inside active chapter.
 * - 65%–79% mastery: unlocks an easy FOUNDATION preview teaser from Ch N+1 of that subject in between.
 * - 80%+ mastery (or marked completed): unlocks Ch N+1 as active and advances the rotation.
 */
object CurriculumSequencer {

    const val PREVIEW_THRESHOLD = 65
    const val UNLOCK_THRESHOLD = 80

    private val subjectRotationOrder = listOf(
        Subject.PHYSICS,
        Subject.CHEMISTRY,
        Subject.MATHS,
        Subject.BIOLOGY,
    )

    val canonicalInterleavedUnits: List<SyllabusUnit> = buildList {
        val maxUnitNum = OfficialSyllabusCatalog.allUnits.maxOfOrNull { it.unitNumber } ?: 20
        val bySubjectAndNum = OfficialSyllabusCatalog.allUnits.associateBy { it.subject to it.unitNumber }
        for (unitNum in 1..maxUnitNum) {
            for (subject in subjectRotationOrder) {
                bySubjectAndNum[subject to unitNum]?.let(::add)
            }
        }
    }

    private val positionById: Map<String, Int> =
        canonicalInterleavedUnits.mapIndexed { idx, unit -> unit.id to (idx + 1) }.toMap()

    fun lineupPosition(unit: SyllabusUnit): Int = positionById[unit.id] ?: 1

    fun effectiveMastery(unit: SyllabusUnit, progressMap: Map<String, ChapterProgress>): Int {
        val prog = progressMap[unit.id] ?: return 0
        val raw = prog.masteryScore.toInt().coerceIn(0, 100)
        return if (prog.completed && raw < UNLOCK_THRESHOLD) UNLOCK_THRESHOLD else raw
    }

    fun isUnitCompleted(unit: SyllabusUnit, progressMap: Map<String, ChapterProgress>): Boolean {
        val prog = progressMap[unit.id] ?: return false
        return prog.completed || prog.masteryScore >= UNLOCK_THRESHOLD
    }

    fun nextUnitInSubject(unit: SyllabusUnit): SyllabusUnit? {
        return OfficialSyllabusCatalog.unitsForSubject(unit.subject)
            .firstOrNull { it.unitNumber == unit.unitNumber + 1 }
    }

    fun previousUnitInSubject(unit: SyllabusUnit): SyllabusUnit? {
        if (unit.unitNumber <= 1) return null
        return OfficialSyllabusCatalog.unitsForSubject(unit.subject)
            .firstOrNull { it.unitNumber == unit.unitNumber - 1 }
    }

    fun resolveLockStatuses(progressList: List<ChapterProgress>): Map<String, UnitLockStatus> {
        val progressMap = progressList.associateBy { it.unitId }
        val statuses = mutableMapOf<String, UnitLockStatus>()

        for (subject in subjectRotationOrder) {
            val units = OfficialSyllabusCatalog.unitsForSubject(subject).sortedBy { it.unitNumber }
            var foundActive = false
            var previewUnlocked = false

            for (unit in units) {
                when {
                    !foundActive && isUnitCompleted(unit, progressMap) -> {
                        statuses[unit.id] = UnitLockStatus.COMPLETED
                    }
                    !foundActive -> {
                        foundActive = true
                        statuses[unit.id] = UnitLockStatus.ACTIVE
                        val mastery = effectiveMastery(unit, progressMap)
                        if (mastery >= PREVIEW_THRESHOLD) {
                            previewUnlocked = true
                        }
                    }
                    previewUnlocked -> {
                        statuses[unit.id] = UnitLockStatus.PREVIEW_UNLOCKED
                        previewUnlocked = false
                    }
                    else -> {
                        statuses[unit.id] = UnitLockStatus.LOCKED
                    }
                }
            }
        }
        return statuses
    }

    fun globalActiveUnit(progressList: List<ChapterProgress>): SyllabusUnit {
        val progressMap = progressList.associateBy { it.unitId }
        return canonicalInterleavedUnits.firstOrNull { !isUnitCompleted(it, progressMap) }
            ?: canonicalInterleavedUnits.last()
    }

    fun nextLessonPlan(
        progressList: List<ChapterProgress>,
        recentConcepts: List<ConceptLesson> = emptyList(),
    ): NextLessonPlan {
        val progressMap = progressList.associateBy { it.unitId }
        val activeUnit = globalActiveUnit(progressList)
        val activeMastery = effectiveMastery(activeUnit, progressMap)
        val nextInSubject = nextUnitInSubject(activeUnit)

        val shouldServePreview = if (
            activeMastery in PREVIEW_THRESHOLD until UNLOCK_THRESHOLD &&
            nextInSubject != null
        ) {
            val latestForActiveIdx = recentConcepts.indexOfFirst { it.resolvedSyllabusUnit.id == activeUnit.id }
            val latestForPreviewIdx = recentConcepts.indexOfFirst { it.resolvedSyllabusUnit.id == nextInSubject.id }
            // Serve preview teaser if none exists yet or if the newest active-chapter lesson is more recent than the teaser.
            latestForPreviewIdx == -1 || (latestForActiveIdx in 0 until latestForPreviewIdx)
        } else {
            false
        }

        val targetUnit = if (shouldServePreview && nextInSubject != null) nextInSubject else activeUnit
        val targetDifficulty = if (shouldServePreview) {
            Difficulty.FOUNDATION
        } else {
            AdaptiveDifficultyEngine.recommendedDifficultyForUnit(activeUnit, progressMap, progressList)
        }

        return NextLessonPlan(
            unit = targetUnit,
            difficulty = targetDifficulty,
            isPreviewTeaser = shouldServePreview,
            activeUnit = activeUnit,
            activeMastery = activeMastery,
            lineupIndex = lineupPosition(activeUnit),
            totalUnits = canonicalInterleavedUnits.size,
        )
    }

    fun isPreviewConcept(
        concept: ConceptLesson,
        progressList: List<ChapterProgress>,
    ): Boolean {
        val statuses = resolveLockStatuses(progressList)
        return statuses[concept.resolvedSyllabusUnit.id] == UnitLockStatus.PREVIEW_UNLOCKED
    }

    fun orderConceptsForGuidedFeed(
        concepts: List<ConceptLesson>,
        progressList: List<ChapterProgress>,
    ): List<ConceptLesson> {
        val statuses = resolveLockStatuses(progressList)
        return concepts.sortedWith(
            compareBy<ConceptLesson>(
                { c ->
                    when (statuses[c.resolvedSyllabusUnit.id]) {
                        UnitLockStatus.ACTIVE -> 0
                        UnitLockStatus.PREVIEW_UNLOCKED -> 1
                        UnitLockStatus.COMPLETED -> 2
                        UnitLockStatus.LOCKED, null -> 3
                    }
                },
                { c -> if (c.covered) 1 else 0 },
                { c -> lineupPosition(c.resolvedSyllabusUnit) },
                { c -> c.partNumber },
            )
        )
    }
}
