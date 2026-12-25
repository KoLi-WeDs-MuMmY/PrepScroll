package com.example

import com.example.data.ChapterProgress
import com.example.data.ConceptLesson
import com.example.data.CurriculumSequencer
import com.example.data.DailyStat
import com.example.data.Difficulty
import com.example.data.OfficialSyllabusCatalog
import com.example.data.QuizAttempt
import com.example.data.StudyRecallAlgorithm
import com.example.data.Subject
import com.example.data.UnitLockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SequentialCurriculumTest {

    @Test
    fun canonicalLineup_rotatesAllSubjectsInterleavedAndCoversAllUnits() {
        val lineup = CurriculumSequencer.canonicalInterleavedUnits
        assertEquals(OfficialSyllabusCatalog.allUnits.size, lineup.size)
        assertEquals(lineup.size, lineup.map { it.id }.toSet().size)

        // First rotation must be PHY 1 -> CHEM 1 -> MATH 1 -> BIO 1
        assertEquals(Subject.PHYSICS, lineup[0].subject)
        assertEquals(1, lineup[0].unitNumber)
        assertEquals(Subject.CHEMISTRY, lineup[1].subject)
        assertEquals(1, lineup[1].unitNumber)
        assertEquals(Subject.MATHS, lineup[2].subject)
        assertEquals(1, lineup[2].unitNumber)
        assertEquals(Subject.BIOLOGY, lineup[3].subject)
        assertEquals(1, lineup[3].unitNumber)

        // Second rotation starts with PHY 2
        assertEquals(Subject.PHYSICS, lineup[4].subject)
        assertEquals(2, lineup[4].unitNumber)

        // After unit 10 (BIO ends), unit 11 should contain PHY, CHEM, MATH only
        val unit11Subjects = lineup.filter { it.unitNumber == 11 }.map { it.subject }
        assertEquals(listOf(Subject.PHYSICS, Subject.CHEMISTRY, Subject.MATHS), unit11Subjects)

        // After unit 14 (MATH ends), unit 15 should contain PHY, CHEM only
        val unit15Subjects = lineup.filter { it.unitNumber == 15 }.map { it.subject }
        assertEquals(listOf(Subject.PHYSICS, Subject.CHEMISTRY), unit15Subjects)
    }

    @Test
    fun lockStatuses_followZero65And80Thresholds() {
        // Zero progress: Ch 1 active, Ch 2 locked
        val initial = CurriculumSequencer.resolveLockStatuses(emptyList())
        assertEquals(UnitLockStatus.ACTIVE, initial["phy_01"])
        assertEquals(UnitLockStatus.LOCKED, initial["phy_02"])
        assertEquals(UnitLockStatus.ACTIVE, initial["chem_01"])
        assertEquals(UnitLockStatus.LOCKED, initial["chem_02"])
        assertEquals("phy_01", CurriculumSequencer.globalActiveUnit(emptyList()).id)

        // Below 65%: no preview teaser yet
        val at64 = listOf(ChapterProgress(id = "phy_01", unitId = "phy_01", subject = "PHYSICS", masteryScore = 64L))
        val statuses64 = CurriculumSequencer.resolveLockStatuses(at64)
        assertEquals(UnitLockStatus.ACTIVE, statuses64["phy_01"])
        assertEquals(UnitLockStatus.LOCKED, statuses64["phy_02"])
        val plan64 = CurriculumSequencer.nextLessonPlan(at64)
        assertFalse(plan64.isPreviewTeaser)
        assertEquals("phy_01", plan64.unit.id)

        // At 65%: easy preview unlocked for Ch 2, global active remains Ch 1
        val at65 = listOf(ChapterProgress(id = "phy_01", unitId = "phy_01", subject = "PHYSICS", masteryScore = 65L))
        val statuses65 = CurriculumSequencer.resolveLockStatuses(at65)
        assertEquals(UnitLockStatus.ACTIVE, statuses65["phy_01"])
        assertEquals(UnitLockStatus.PREVIEW_UNLOCKED, statuses65["phy_02"])
        assertEquals(UnitLockStatus.LOCKED, statuses65["phy_03"])
        val plan65 = CurriculumSequencer.nextLessonPlan(at65)
        assertTrue(plan65.isPreviewTeaser)
        assertEquals("phy_02", plan65.unit.id)
        assertEquals(Difficulty.FOUNDATION, plan65.difficulty)
        assertEquals("phy_01", plan65.activeUnit.id)

        // At 80%: Ch 1 mastered/completed, Ch 2 active, global rotation moves to CHEM 1
        val at80 = listOf(ChapterProgress(id = "phy_01", unitId = "phy_01", subject = "PHYSICS", masteryScore = 80L))
        val statuses80 = CurriculumSequencer.resolveLockStatuses(at80)
        assertEquals(UnitLockStatus.COMPLETED, statuses80["phy_01"])
        assertEquals(UnitLockStatus.ACTIVE, statuses80["phy_02"])
        assertEquals(UnitLockStatus.LOCKED, statuses80["phy_03"])
        assertEquals("chem_01", CurriculumSequencer.globalActiveUnit(at80).id)
    }

    @Test
    fun orderConceptsForGuidedFeed_prioritizesActiveThenPreviewThenCompleted() {
        val progress = listOf(
            ChapterProgress(id = "phy_01", unitId = "phy_01", subject = "PHYSICS", masteryScore = 70L),
            ChapterProgress(id = "chem_01", unitId = "chem_01", subject = "CHEMISTRY", masteryScore = 85L, completed = true),
        )
        val cLocked = ConceptLesson(id = "c_lock", title = "Locked Phy 3", subject = "PHYSICS", syllabusUnitId = "phy_03")
        val cCompleted = ConceptLesson(id = "c_done", title = "Done Chem 1", subject = "CHEMISTRY", syllabusUnitId = "chem_01")
        val cPreview = ConceptLesson(id = "c_prev", title = "Preview Phy 2", subject = "PHYSICS", syllabusUnitId = "phy_02")
        val cActive = ConceptLesson(id = "c_act", title = "Active Phy 1", subject = "PHYSICS", syllabusUnitId = "phy_01")

        val ordered = CurriculumSequencer.orderConceptsForGuidedFeed(
            listOf(cLocked, cCompleted, cPreview, cActive),
            progress,
        )
        assertEquals(listOf("c_act", "c_prev", "c_done", "c_lock"), ordered.map { it.id })
    }

    @Test
    fun recallAlgorithm_ranksMissedAndYesterdayTopicsAboveMastered() {
        val weak = ConceptLesson(
            id = "weak_1",
            title = "Dimensional Analysis Errors",
            subject = "PHYSICS",
            syllabusUnitId = "phy_01",
            masteryScore = 30L,
            watchedProgress = 60L,
        )
        val yesterday = ConceptLesson(
            id = "yest_1",
            title = "Significant Figures",
            subject = "PHYSICS",
            syllabusUnitId = "phy_01",
            masteryScore = 60L,
            watchedProgress = 100L,
            covered = true,
        )
        val mastered = ConceptLesson(
            id = "mast_1",
            title = "SI Base Units",
            subject = "PHYSICS",
            syllabusUnitId = "phy_01",
            masteryScore = 92L,
            watchedProgress = 100L,
            covered = true,
        )
        val dailyStats = listOf(
            DailyStat(
                dateKey = "2026-12-24",
                studySeconds = 600L,
                conceptsCovered = 2L,
                questionsSolved = 4L,
                questionsCorrect = 2L,
                studiedConceptIds = listOf("yest_1", "weak_1"),
            )
        )
        val attempts = listOf(
            QuizAttempt(
                id = "a1",
                questionSummaries = listOf(
                    mapOf("conceptId" to "weak_1", "correct" to false, "prompt" to "Error in A*B"),
                    mapOf("conceptId" to "weak_1", "correct" to false, "prompt" to "Percentage error"),
                    mapOf("conceptId" to "mast_1", "correct" to true, "prompt" to "SI unit of force"),
                    mapOf("conceptId" to "mast_1", "correct" to true, "prompt" to "SI unit of energy"),
                ),
            )
        )

        val blueprint = StudyRecallAlgorithm.buildRecapBlueprint(
            todayKey = "2026-12-25",
            yesterdayKey = "2026-12-24",
            dailyStats = dailyStats,
            concepts = listOf(mastered, yesterday, weak),
            attempts = attempts,
            progressList = emptyList(),
            quizCount = 5,
        )

        assertTrue(blueprint.isYesterday)
        assertEquals("Yesterday's Quick Recap", blueprint.label)
        assertEquals(50, blueprint.accuracyPercent)
        assertEquals("weak_1", blueprint.weightedQueue.first().conceptId)
        assertEquals("mast_1", blueprint.weightedQueue.last().conceptId)
        assertTrue(blueprint.weightedQueue.first().weight > blueprint.weightedQueue.last().weight)
        assertTrue(blueprint.missedPrompts.size == 2)
    }

    @Test
    fun recallAlgorithm_handlesEmptyFirstDayGracefully() {
        val blueprint = StudyRecallAlgorithm.buildRecapBlueprint(
            todayKey = "2026-12-25",
            yesterdayKey = "2026-12-24",
            dailyStats = emptyList(),
            concepts = emptyList(),
            attempts = emptyList(),
            progressList = emptyList(),
        )
        assertFalse(blueprint.hasPriorStudy)
        assertEquals("First Step: Ch 1 Ready", blueprint.label)
    }
}
