package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Device-local JSON persistence used exclusively when Firebase config is absent
 * from a sideloaded/CI APK, so the official 64-unit syllabus roadmap and SM-2
 * formula flashcard deck work immediately without locking the user out.
 */
class LocalStudyStore(private val context: Context) {

    private val progressFile: File
        get() = File(context.filesDir, "quanta_local_chapter_progress.json")

    private val flashcardsFile: File
        get() = File(context.filesDir, "quanta_local_flashcards.json")

    private val _chapterProgress = MutableStateFlow<List<ChapterProgress>>(emptyList())
    val chapterProgress: StateFlow<List<ChapterProgress>> = _chapterProgress.asStateFlow()

    private val _flashcards = MutableStateFlow<List<Flashcard>>(emptyList())
    val flashcards: StateFlow<List<Flashcard>> = _flashcards.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        _chapterProgress.value = readProgress()
        _flashcards.value = readFlashcards()
    }

    suspend fun toggleUnitCompleted(unit: SyllabusUnit, completed: Boolean) = withContext(Dispatchers.IO) {
        val current = _chapterProgress.value.toMutableList()
        val idx = current.indexOfFirst { it.unitId == unit.id }
        val updated = if (idx >= 0) {
            current[idx].copy(
                completed = completed,
                masteryScore = if (completed) {
                    maxOf(current[idx].masteryScore, CurriculumSequencer.UNLOCK_THRESHOLD.toLong())
                } else current[idx].masteryScore,
            )
        } else {
            ChapterProgress(
                id = unit.id,
                userId = "local",
                unitId = unit.id,
                subject = unit.subject.name,
                currentDifficulty = Difficulty.FOUNDATION.name,
                masteryScore = if (completed) CurriculumSequencer.UNLOCK_THRESHOLD.toLong() else 0L,
                completed = completed,
            )
        }
        if (idx >= 0) current[idx] = updated else current.add(updated)
        _chapterProgress.value = current
        writeProgress(current)
    }

    suspend fun addFlashcard(
        subject: Subject,
        frontPrompt: String,
        formula: String,
        backAnswer: String,
        examTrap: String,
    ) = withContext(Dispatchers.IO) {
        val card = Flashcard(
            id = UUID.randomUUID().toString(),
            userId = "local",
            conceptId = "",
            unitId = "",
            subject = subject.name,
            frontPrompt = frontPrompt.trim(),
            formula = formula.trim(),
            backAnswer = backAnswer.trim(),
            examTrap = examTrap.trim(),
            intervalDays = 0L,
            easeFactor = 2.5,
            repetitions = 0L,
            dueAtMillis = System.currentTimeMillis(),
        )
        val updated = listOf(card) + _flashcards.value
        _flashcards.value = updated
        writeFlashcards(updated)
    }

    suspend fun reviewFlashcard(card: Flashcard, rating: FlashcardRating): FlashcardScheduleResult = withContext(Dispatchers.IO) {
        val sm2 = AdaptiveDifficultyEngine.sm2Schedule(
            card = card,
            rating = rating,
            nowMillis = System.currentTimeMillis(),
        )
        val updated = _flashcards.value.map { item ->
            if (item.id == card.id) {
                item.copy(
                    intervalDays = sm2.intervalDays.toLong(),
                    easeFactor = sm2.easeFactor,
                    repetitions = sm2.repetitions.toLong(),
                    dueAtMillis = sm2.dueAtMillis,
                )
            } else item
        }
        _flashcards.value = updated
        writeFlashcards(updated)
        sm2
    }

    private fun readProgress(): List<ChapterProgress> = runCatching {
        if (!progressFile.exists()) return emptyList()
        val arr = JSONArray(progressFile.readText())
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val unitId = obj.optString("unitId")
                if (unitId.isBlank()) continue
                add(
                    ChapterProgress(
                        id = unitId,
                        userId = "local",
                        unitId = unitId,
                        subject = obj.optString("subject", Subject.PHYSICS.name),
                        currentDifficulty = obj.optString("currentDifficulty", Difficulty.FOUNDATION.name),
                        masteryScore = obj.optLong("masteryScore", 0L),
                        completed = obj.optBoolean("completed", false),
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun writeProgress(items: List<ChapterProgress>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("unitId", item.unitId)
                        .put("subject", item.subject)
                        .put("currentDifficulty", item.currentDifficulty)
                        .put("masteryScore", item.masteryScore)
                        .put("completed", item.completed)
                )
            }
            progressFile.writeText(arr.toString())
        }
    }

    private fun readFlashcards(): List<Flashcard> = runCatching {
        if (!flashcardsFile.exists()) return emptyList()
        val arr = JSONArray(flashcardsFile.readText())
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id")
                if (id.isBlank()) continue
                add(
                    Flashcard(
                        id = id,
                        userId = "local",
                        subject = obj.optString("subject", Subject.PHYSICS.name),
                        frontPrompt = obj.optString("frontPrompt"),
                        formula = obj.optString("formula"),
                        backAnswer = obj.optString("backAnswer"),
                        examTrap = obj.optString("examTrap"),
                        intervalDays = obj.optLong("intervalDays", 0L),
                        easeFactor = obj.optDouble("easeFactor", 2.5),
                        repetitions = obj.optLong("repetitions", 0L),
                        dueAtMillis = obj.optLong("dueAtMillis", 0L),
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun writeFlashcards(items: List<Flashcard>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("subject", item.subject)
                        .put("frontPrompt", item.frontPrompt)
                        .put("formula", item.formula)
                        .put("backAnswer", item.backAnswer)
                        .put("examTrap", item.examTrap)
                        .put("intervalDays", item.intervalDays)
                        .put("easeFactor", item.easeFactor)
                        .put("repetitions", item.repetitions)
                        .put("dueAtMillis", item.dueAtMillis)
                )
            }
            flashcardsFile.writeText(arr.toString())
        }
    }
}
