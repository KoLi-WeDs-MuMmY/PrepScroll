package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedConceptDraft(
    val title: String,
    val subtitle: String,
    val subject: Subject,
    val examTag: ExamTag,
    val conceptType: ConceptType,
    val seriesName: String,
    val partNumber: Int,
    val totalParts: Int,
    val difficulty: Difficulty,
    val estimatedMinutes: Int,
    val xpReward: Int,
    val keyTakeaway: String,
    val examTrap: String,
    val memoryHook: String,
    val formulas: List<String>,
    val chapters: List<ConceptChapter>,
    val sourcePrompt: String? = null,
    val syllabusUnitId: String? = null,
)

class GeminiAiRepository(initialModel: AiModelOption = AiModelOption.HYDROGEN) {

    private val _activeModel = MutableStateFlow(initialModel)
    val activeModel: StateFlow<AiModelOption> = _activeModel.asStateFlow()

    private val _lastFallbackNotice = MutableStateFlow<String?>(null)
    val lastFallbackNotice: StateFlow<String?> = _lastFallbackNotice.asStateFlow()

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    fun setPreferredModel(option: AiModelOption) {
        _activeModel.value = option
        _lastFallbackNotice.value = null
    }

    fun clearFallbackNotice() {
        _lastFallbackNotice.value = null
    }

    private fun thinkingLevelFor(option: AiModelOption): ThinkingLevel = when (option) {
        AiModelOption.HYDROGEN -> ThinkingLevel.LOW
        AiModelOption.FLASH -> ThinkingLevel.LOW
        AiModelOption.LITE -> ThinkingLevel.MINIMAL
    }

    private val chapterSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short punchy chapter title (2-5 words)"),
            "visualCue" to Schema.enumeration(
                values = VisualCue.entries.map { it.name },
                description = "Best matching animated visual icon for the lecture stage",
            ),
            "narration" to Schema.string(
                description = "Engaging 2-3 sentence spoken micro-lecture explanation for JEE/NEET students"
            ),
            "highlightFormula" to Schema.string(
                description = "Short formula, reaction, or key relationship in plain unicode math (no LaTeX backslashes)"
            ),
            "keyBullet" to Schema.string(
                description = "One crisp high-yield takeaway bullet"
            ),
        )
    )

    private val conceptItemSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Punchy YouTube-style concept title under 70 chars"),
            "subtitle" to Schema.string(description = "Compelling 1-sentence hook explaining why it matters in JEE/NEET"),
            "subject" to Schema.enumeration(values = Subject.entries.map { it.name }),
            "examTag" to Schema.enumeration(values = ExamTag.entries.map { it.name }),
            "conceptType" to Schema.enumeration(values = ConceptType.entries.map { it.name }),
            "seriesName" to Schema.string(description = "Parent big chapter name if part of a series, or empty string"),
            "partNumber" to Schema.integer(description = "Part number starting at 1"),
            "totalParts" to Schema.integer(description = "Total parts in the series (1 for MICRO)"),
            "difficulty" to Schema.enumeration(values = Difficulty.entries.map { it.name }),
            "estimatedMinutes" to Schema.integer(description = "Realistic micro-lesson length 2 to 8 minutes"),
            "xpReward" to Schema.integer(description = "XP reward between 40 and 120"),
            "keyTakeaway" to Schema.string(description = "The core rule summarized cleanly"),
            "examTrap" to Schema.string(description = "Common mistake examiners exploit in MCQs"),
            "memoryHook" to Schema.string(description = "Fun mnemonic or mental analogy"),
            "syllabusUnitId" to Schema.string(description = "Exact official NTA/NMC unit ID from the provided syllabus list (e.g. phy_11, chem_07, math_08, bio_05)"),
            "formulas" to Schema.array(
                items = Schema.string(),
                description = "1 to 4 key formulas or rules in clean plain unicode notation (e.g. F = qE, ΔG = ΔH - TΔS)",
            ),
            "chapters" to Schema.array(
                items = chapterSchema,
                description = "Exactly 5 sequential interactive lecture chapters: Hook, Core Idea, Visual Breakdown, Exam Trap, Quick Recall",
            ),
        )
    )

    private val conceptDropSchema = Schema.obj(
        properties = mapOf(
            "concepts" to Schema.array(
                items = conceptItemSchema,
                description = "Array of fresh JEE and NEET concepts",
            )
        )
    )

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "conceptTitle" to Schema.string(description = "Exact title of the covered concept or syllabus unit tested"),
                        "subject" to Schema.enumeration(values = Subject.entries.map { it.name }),
                        "examTag" to Schema.enumeration(values = ExamTag.entries.map { it.name }),
                        "difficulty" to Schema.enumeration(values = Difficulty.entries.map { it.name }),
                        "prompt" to Schema.string(description = "Clear JEE/NEET style MCQ question stem in plain unicode"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 distinct plausible answer choices",
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0, 1, 2, or 3) of the correct option"),
                        "explanation" to Schema.string(description = "Concise step-by-step solution"),
                        "shortcutTip" to Schema.string(description = "Fast elimination or exam shortcut tip"),
                    )
                )
            )
        )
    )

    private val recapBundleSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short motivating headline summarizing yesterday's recall session (max 60 chars)"),
            "bullets" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 ultra-clear bullet takeaways refreshing what the student studied and correcting missed spots",
            ),
            "focusTip" to Schema.string(description = "One practical tip for today's study session"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "conceptTitle" to Schema.string(description = "Exact title of the studied topic or syllabus unit tested"),
                        "subject" to Schema.enumeration(values = Subject.entries.map { it.name }),
                        "examTag" to Schema.enumeration(values = ExamTag.entries.map { it.name }),
                        "difficulty" to Schema.enumeration(values = Difficulty.entries.map { it.name }),
                        "prompt" to Schema.string(description = "Clear JEE/NEET MCQ in plain unicode"),
                        "options" to Schema.array(items = Schema.string(), description = "Exactly 4 distinct options"),
                        "correctIndex" to Schema.integer(description = "Zero-based index 0..3"),
                        "explanation" to Schema.string(description = "Concise step-by-step fix"),
                        "shortcutTip" to Schema.string(description = "Snappy memory or elimination trick"),
                    )
                ),
                description = "Exactly 5 weighted recall MCQs",
            ),
        )
    )

    private fun jsonConfig(schema: Schema, maxTokens: Int, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = maxTokens
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val conceptDropSystemInstruction: Content by lazy {
        content {
            text(
                "You are Quanta, an energetic, crystal-clear JEE & NEET visual science educator. " +
                    "You turn intimidating exam concepts into addictive, bite-sized YouTube-style micro-lessons. " +
                    "Use clean plain Unicode symbols (Δ, π, θ, λ, ε₀, →, ², ³, ≤, ≥, √) instead of LaTeX backslashes. " +
                    "STRICT SYLLABUS RULE: Stay 100% inside the official NTA JEE Main (Physics, Chemistry, Mathematics) and NMC NEET UG (Physics, Chemistry, Biology) syllabi. " +
                    "Never teach deleted or out-of-syllabus topics (like mathematical induction, communication systems, environmental chemistry, surface chemistry, states of matter, solid state, s-block, metallurgy, polymers, chemistry in everyday life, or digestion & absorption)."
            )
        }
    }

    private val chatSystemInstruction: Content by lazy {
        content {
            text(
                "You are Quanta's instant JEE/NEET doubt tutor embedded inside a video lesson player. " +
                    "Answer clearly, concisely, and warmly in under 150 words using plain Unicode math/chem symbols. " +
                    "Stay strictly within official NTA JEE Main & NMC NEET UG syllabi. " +
                    "Give an intuitive step, highlight any exam trap, and end with one quick check-in hint."
            )
        }
    }

    private fun getModel(option: AiModelOption, task: String): GenerativeModel {
        val key = "${option.name}_$task"
        return modelCache.getOrPut(key) {
            val level = thinkingLevelFor(option)
            when (task) {
                "drop" -> Firebase.ai.generativeModel(
                    modelName = option.modelId,
                    generationConfig = jsonConfig(conceptDropSchema, maxTokens = 8192, level = level),
                    systemInstruction = conceptDropSystemInstruction,
                )
                "single" -> Firebase.ai.generativeModel(
                    modelName = option.modelId,
                    generationConfig = jsonConfig(conceptItemSchema, maxTokens = 4096, level = level),
                    systemInstruction = conceptDropSystemInstruction,
                )
                "quiz" -> Firebase.ai.generativeModel(
                    modelName = option.modelId,
                    generationConfig = jsonConfig(quizSchema, maxTokens = 8192, level = level),
                    systemInstruction = conceptDropSystemInstruction,
                )
                "recap" -> Firebase.ai.generativeModel(
                    modelName = option.modelId,
                    generationConfig = jsonConfig(recapBundleSchema, maxTokens = 8192, level = level),
                    systemInstruction = conceptDropSystemInstruction,
                )
                else -> Firebase.ai.generativeModel(
                    modelName = option.modelId,
                    generationConfig = textConfig(level),
                    systemInstruction = chatSystemInstruction,
                )
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        task: String,
        block: suspend (GenerativeModel) -> T,
    ): T {
        val chosen = _activeModel.value
        val primary = getModel(chosen, task)
        try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
            _lastFallbackNotice.value = null
            return result
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (chosen == AiModelOption.LITE) throw e
            Log.w(TAG, "${chosen.label} timed out; failing over to Flash Lite", e)
            _lastFallbackNotice.value = "${chosen.label} busy → used Flash Lite"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (chosen == AiModelOption.LITE || !isTransientAiFailure(e)) throw e
            Log.w(TAG, "${chosen.label} transient error; failing over to Flash Lite", e)
            _lastFallbackNotice.value = "${chosen.label} busy → used Flash Lite"
        }
        val fallback = getModel(AiModelOption.LITE, task)
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(task: String, prompt: String): String =
        runWithFallback(task) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

    suspend fun generateConceptDrop(
        existingTitles: List<String>,
        preferredSubject: Subject? = null,
        count: Int = 4,
        subjectDifficulties: Map<Subject, Difficulty> = emptyMap(),
    ): Result<List<GeneratedConceptDraft>> = try {
        val avoidList = existingTitles.take(40).joinToString("; ")
        val subjectDirective = if (preferredSubject != null) {
            val diff = subjectDifficulties[preferredSubject] ?: Difficulty.FOUNDATION
            "Focus mainly on ${preferredSubject.label} (at least 3 of $count concepts in ${preferredSubject.name}) at adaptive difficulty ${diff.name}."
        } else {
            val ladderNote = Subject.entries.joinToString(", ") { s ->
                "${s.name}=${(subjectDifficulties[s] ?: Difficulty.FOUNDATION).name}"
            }
            "Mix ALL subjects seamlessly: Physics, Chemistry, Mathematics, and Biology — covering both JEE and NEET. Match each concept's difficulty to the learner's adaptive ladder: $ladderNote."
        }
        val prompt = buildString {
            appendLine("Generate $count brand-new, high-yield JEE & NEET micro-concepts for a YouTube-style study feed.")
            appendLine(subjectDirective)
            appendLine("Include a lively mix of standalone MICRO concepts and SERIES_PART concepts (e.g. Part 1 of 3 or Part 1 of 4 of a major chapter).")
            appendLine("ONLY pick topics from these OFFICIAL NTA JEE Main / NMC NEET UG units and return the exact unit ID in syllabusUnitId:")
            appendLine(OfficialSyllabusCatalog.compactSyllabusPromptBlock(preferredSubject))
            if (avoidList.isNotBlank()) {
                appendLine("DO NOT repeat or closely paraphrase any already-covered/generated titles: $avoidList")
            }
            appendLine("Each concept MUST have exactly 5 chapters with engaging spoken narration, a clean Unicode formula/relationship, and a punchy keyBullet.")
        }
        val raw = streamJson("drop", prompt)
        if (raw.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned an empty response."))
        } else {
            val root = JSONObject(raw)
            val arr = root.getJSONArray("concepts")
            val drafts = (0 until arr.length()).map { idx ->
                parseConceptDraft(arr.getJSONObject(idx), sourcePrompt = null)
            }
            if (drafts.isEmpty()) {
                Result.failure(IllegalStateException("No concepts were generated. Please try again."))
            } else {
                Result.success(drafts)
            }
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Concept drop timed out", e)
        Result.failure(IllegalStateException("Concept generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Concept drop generation failed", e)
        Result.failure(e)
    }

    suspend fun generateSingleConcept(
        topicRequest: String,
        existingTitles: List<String>,
        seriesParent: ConceptLesson? = null,
        targetDifficulty: Difficulty? = null,
    ): Result<GeneratedConceptDraft> = try {
        val prompt = if (seriesParent != null) {
            val nextPart = (seriesParent.partNumber + 1L).coerceAtMost(seriesParent.totalParts.coerceAtLeast(2L))
            val unit = seriesParent.resolvedSyllabusUnit
            buildString {
                appendLine("Create Part $nextPart of ${seriesParent.totalParts} in the series '${seriesParent.seriesName.ifBlank { seriesParent.title }}'.")
                appendLine("Official syllabus unit: ${unit.id} — ${unit.title} (${unit.subtopics.joinToString(", ")}).")
                appendLine("Previous part was '${seriesParent.title}': ${seriesParent.subtitle}")
                appendLine("Subject MUST be ${seriesParent.parsedSubject.name}, examTag ${seriesParent.parsedExamTag.name}, and syllabusUnitId '${unit.id}'.")
                if (targetDifficulty != null) appendLine("Target adaptive difficulty: ${targetDifficulty.name}.")
                appendLine("Advance naturally to the next deeper subtopic within this unit without repeating the previous part.")
                appendLine("Set conceptType to SERIES_PART, seriesName to '${seriesParent.seriesName.ifBlank { seriesParent.title }}', partNumber to $nextPart, totalParts to ${seriesParent.totalParts}.")
            }
        } else {
            buildString {
                appendLine("Create ONE engaging, high-yield JEE/NEET concept lesson about: \"$topicRequest\".")
                appendLine("Map it strictly to the closest official NTA/NMC syllabus unit from this list and set syllabusUnitId accurately:")
                appendLine(OfficialSyllabusCatalog.compactSyllabusPromptBlock())
                if (targetDifficulty != null) appendLine("Target adaptive difficulty: ${targetDifficulty.name}.")
                if (existingTitles.isNotEmpty()) {
                    appendLine("Avoid duplicating: ${existingTitles.take(25).joinToString("; ")}")
                }
                appendLine("Include 5 crisp chapters: Hook, Core Idea, Visual Breakdown, Exam Trap, Quick Recall.")
            }
        }
        val raw = streamJson("single", prompt)
        if (raw.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned an empty lesson."))
        } else {
            val draft = parseConceptDraft(
                JSONObject(raw),
                sourcePrompt = if (seriesParent == null) topicRequest.take(200) else null,
                forcedUnitId = seriesParent?.resolvedSyllabusUnit?.id,
            )
            Result.success(draft)
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Single concept generation timed out", e)
        Result.failure(IllegalStateException("Lesson generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Single concept generation failed", e)
        Result.failure(e)
    }

    suspend fun generateUnitConcept(
        unit: SyllabusUnit,
        targetDifficulty: Difficulty,
        coveredTopicsInUnit: List<String>,
        existingTitles: List<String>,
    ): Result<GeneratedConceptDraft> = try {
        val prompt = buildString {
            appendLine("Create ONE crisp, exam-winning micro-lesson strictly for official unit:")
            appendLine("Unit ID: ${unit.id} | Title: ${unit.title} | Subject: ${unit.subject.name} | Exam: ${unit.examTag.name}")
            appendLine("Official subtopics/NCERT chapters in this unit: ${unit.subtopics.joinToString(", ")}.")
            appendLine("Adaptive target difficulty: ${targetDifficulty.name}.")
            if (targetDifficulty == Difficulty.ADVANCED) {
                appendLine("Because the student is excelling, teach a higher-order multi-concept nuance, trap, or JEE Adv / tough NEET application.")
            } else if (targetDifficulty == Difficulty.MODERATE) {
                appendLine("Focus on standard problem-solving patterns, formula application, and common exam variations.")
            } else {
                appendLine("Start from rock-solid first principles, intuition, and the most essential core formula.")
            }
            if (coveredTopicsInUnit.isNotEmpty()) {
                appendLine("Already covered in this unit (DO NOT repeat, build on top of them): ${coveredTopicsInUnit.joinToString("; ")}")
            }
            if (existingTitles.isNotEmpty()) {
                appendLine("Avoid repeating these titles: ${existingTitles.take(25).joinToString("; ")}")
            }
            appendLine("Set syllabusUnitId to '${unit.id}', subject to '${unit.subject.name}', and examTag to '${unit.examTag.name}'.")
            appendLine("Include 5 crisp chapters: Hook, Core Idea, Visual Breakdown, Exam Trap, Quick Recall.")
        }
        val raw = streamJson("single", prompt)
        if (raw.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned an empty lesson."))
        } else {
            val draft = parseConceptDraft(
                JSONObject(raw),
                sourcePrompt = unit.title,
                forcedUnitId = unit.id,
            )
            Result.success(draft.copy(subject = unit.subject, examTag = unit.examTag, difficulty = targetDifficulty))
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Unit concept generation timed out", e)
        Result.failure(IllegalStateException("Lesson generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Unit concept generation failed", e)
        Result.failure(e)
    }

    suspend fun generateQuizQuestions(
        coveredConcepts: List<ConceptLesson>,
        questionCount: Int,
        difficulty: Difficulty?,
    ): Result<List<QuizQuestion>> = try {
        val conceptSummary = coveredConcepts.take(12).joinToString("\n") { c ->
            val unit = c.resolvedSyllabusUnit
            "- Title: ${c.title} | Unit: ${unit.title} | Subject: ${c.parsedSubject.name} | Exam: ${c.parsedExamTag.name} | Mastery: ${c.masteryScore}% | Core: ${c.keyTakeaway}"
        }
        val difficultyLine = difficulty?.let {
            "Target adaptive difficulty: ${it.name}. Scale toughness appropriately without leaving the official NTA JEE Main / NMC NEET UG syllabus."
        } ?: "Match each question's toughness to the concept's mastery (stronger mastery -> MODERATE/ADVANCED)."
        val prompt = buildString {
            appendLine("Create exactly $questionCount authentic, conceptual JEE/NEET multiple-choice questions STRICTLY testing ONLY the covered topics listed below.")
            appendLine(difficultyLine)
            appendLine("Covered topics:")
            appendLine(conceptSummary)
            appendLine("Rules:")
            appendLine("- Every question must map to one of the listed topic titles in conceptTitle.")
            appendLine("- Stay 100% inside official NTA JEE Main / NMC NEET UG syllabus.")
            appendLine("- Provide exactly 4 clear, distinct options and correctIndex in 0..3.")
            appendLine("- Use plain Unicode math/chem symbols (no LaTeX backslashes).")
            appendLine("- Include a concise step-by-step explanation and a snappy shortcutTip.")
        }
        val raw = streamJson("quiz", prompt)
        if (raw.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned empty quiz data."))
        } else {
            parseQuizQuestions(raw, coveredConcepts)
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Quiz generation timed out", e)
        Result.failure(IllegalStateException("Quiz generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Quiz generation failed", e)
        Result.failure(e)
    }

    suspend fun generateDailyChallenge(
        coveredConcepts: List<ConceptLesson>,
        targetDifficulty: Difficulty,
    ): Result<List<QuizQuestion>> = try {
        val prompt = buildString {
            appendLine("Create a Daily Timed JEE & NEET Micro-Challenge with EXACTLY 5 high-yield MCQs.")
            appendLine("Mix Physics, Chemistry, Mathematics, and Biology (at least 1 question from each of the 4 subjects).")
            appendLine("Adaptive target difficulty: ${targetDifficulty.name} (mix 1 warm-up, 3 core ${targetDifficulty.name}, 1 boss question).")
            if (coveredConcepts.isNotEmpty()) {
                appendLine("Prioritize these covered concepts where possible (never go outside official NTA/NMC syllabus):")
                coveredConcepts.take(10).forEach { c ->
                    appendLine("- ${c.title} (${c.parsedSubject.name}, mastery ${c.masteryScore}%)")
                }
            } else {
                appendLine("Choose 5 classic high-yield questions strictly from official NTA JEE Main / NMC NEET UG syllabus:")
                appendLine(OfficialSyllabusCatalog.compactSyllabusPromptBlock())
            }
            appendLine("Each question needs 4 distinct options, correctIndex 0..3, concise step-by-step explanation, shortcutTip, and plain Unicode symbols only.")
        }
        val raw = streamJson("quiz", prompt)
        if (raw.isBlank()) {
            Result.failure(IllegalStateException("Daily challenge could not be generated."))
        } else {
            parseQuizQuestions(raw, coveredConcepts)
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Daily challenge timed out", e)
        Result.failure(IllegalStateException("Daily challenge timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Daily challenge failed", e)
        Result.failure(e)
    }

    suspend fun generateRecapBundle(
        blueprint: RecapBlueprint,
        activePlan: NextLessonPlan,
        allConcepts: List<ConceptLesson>,
    ): Result<Pair<AiRecapSummary, List<QuizQuestion>>> = try {
        val prompt = buildString {
            appendLine("Create a 2-minute '${blueprint.label}' bundle for a JEE & NEET student.")
            appendLine("Return: headline, exactly 3 crisp recall bullets, 1 focusTip, and exactly 5 targeted MCQs.")
            appendLine("STRICT SYLLABUS RULE: Stay 100% inside the official NTA JEE Main / NMC NEET UG syllabus.")
            if (blueprint.yesterdayConcepts.isNotEmpty()) {
                appendLine("Studied on ${blueprint.targetDateKey ?: "recent session"}:")
                blueprint.yesterdayConcepts.take(6).forEach { c ->
                    appendLine("- ${c.title} (${c.parsedSubject.name}, mastery ${c.masteryScore}%) | Core: ${c.keyTakeaway}")
                }
            }
            if (blueprint.weakConcepts.isNotEmpty()) {
                appendLine("Weak spots / missed topics (PRIORITIZE ~50% of questions here):")
                blueprint.weakConcepts.take(5).forEach { c ->
                    appendLine("- ${c.title} (${c.parsedSubject.name}, mastery ${c.masteryScore}%) | Trap: ${c.examTrap}")
                }
            }
            if (blueprint.missedPrompts.isNotEmpty()) {
                appendLine("Recent question prompts the student got WRONG (create fresh variations testing the SAME concept):")
                blueprint.missedPrompts.take(4).forEach { p -> appendLine("- $p") }
            }
            appendLine("Current sequential lineup unit: ${activePlan.unit.id} (${activePlan.unit.title}, ${activePlan.unit.subject.name}, target difficulty ${activePlan.difficulty.name}).")
            if (activePlan.isPreviewTeaser) {
                appendLine("Include 1 easy FOUNDATION preview question introducing ${activePlan.unit.title}.")
            }
            appendLine("Include 5 MCQs with 4 options each, correctIndex 0..3, concise explanation, shortcutTip, plain Unicode math symbols.")
        }
        val raw = streamJson("recap", prompt)
        if (raw.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned an empty recap."))
        } else {
            val obj = JSONObject(raw)
            val bulletsArr = obj.optJSONArray("bullets")
            val bullets = buildList {
                if (bulletsArr != null) {
                    for (i in 0 until bulletsArr.length().coerceAtMost(4)) {
                        val b = bulletsArr.optString(i).trim()
                        if (b.isNotEmpty()) add(b)
                    }
                }
            }.ifEmpty {
                listOf("Review your key formulas from ${activePlan.unit.title} before diving into new problems.")
            }
            val summary = AiRecapSummary(
                headline = obj.optString("headline", blueprint.label).take(90),
                bullets = bullets,
                focusTip = obj.optString("focusTip", "Slow down on signs, units, and boundary conditions.").take(220),
            )
            val questionsResult = parseQuizQuestions(raw, allConcepts)
            questionsResult.map { summary to it }
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Recap generation timed out", e)
        Result.failure(IllegalStateException("Recap generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Recap generation failed", e)
        Result.failure(e)
    }

    private fun parseQuizQuestions(
        raw: String,
        coveredConcepts: List<ConceptLesson>,
    ): Result<List<QuizQuestion>> {
        val arr = JSONObject(raw).getJSONArray("questions")
        val byTitle = coveredConcepts.associateBy { it.title.lowercase() }
        val fallbackConcept = coveredConcepts.firstOrNull()
        val questions = (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.getJSONObject(idx)
            val optArr = obj.getJSONArray("options")
            val options = (0 until optArr.length()).map { optArr.getString(it) }
            if (options.size < 4) return@mapNotNull null
            val rawConceptTitle = obj.optString("conceptTitle", fallbackConcept?.title ?: "Official Syllabus")
            val matched = byTitle[rawConceptTitle.lowercase()]
                ?: coveredConcepts.firstOrNull {
                    it.title.contains(rawConceptTitle, ignoreCase = true) ||
                        rawConceptTitle.contains(it.title, ignoreCase = true)
                }
            QuizQuestion(
                id = UUID.randomUUID().toString(),
                conceptId = matched?.id ?: "",
                conceptTitle = matched?.title ?: rawConceptTitle.take(100),
                subject = Subject.safeValueOf(obj.optString("subject", matched?.subject ?: Subject.PHYSICS.name)),
                examTag = ExamTag.safeValueOf(obj.optString("examTag", matched?.examTag ?: ExamTag.BOTH.name)),
                difficulty = Difficulty.safeValueOf(obj.optString("difficulty", Difficulty.MODERATE.name)),
                prompt = obj.getString("prompt"),
                options = options.take(4),
                correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, 3),
                explanation = obj.optString("explanation", ""),
                shortcutTip = obj.optString("shortcutTip", ""),
            )
        }
        return if (questions.isEmpty()) {
            Result.failure(IllegalStateException("Could not parse quiz questions. Please retry."))
        } else {
            Result.success(questions)
        }
    }

    fun streamDoubtReply(
        concept: ConceptLesson,
        history: List<DoubtMessage>,
        userQuestion: String,
    ): Flow<String> = flow {
        val unit = concept.resolvedSyllabusUnit
        val seedHistory = mutableListOf(
            content("user") {
                text(
                    "I am watching the Quanta lesson '${concept.title}' (${concept.parsedSubject.label}, ${concept.parsedExamTag.label}, Unit: ${unit.title}). " +
                        "Key takeaway: ${concept.keyTakeaway}. Exam trap: ${concept.examTrap}. Formulas: ${concept.formulas.joinToString(", ")}."
                )
            },
            content("model") {
                text("Got it! I'm locked into '${concept.title}' (${unit.title}). Ask any doubt and I'll break it down fast.")
            },
        )
        history.takeLast(8).forEach { msg ->
            seedHistory.add(content(if (msg.fromUser) "user" else "model") { text(msg.text) })
        }

        val chosen = _activeModel.value
        val accumulated = StringBuilder()
        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = getModel(chosen, "chat").startChat(history = seedHistory)
                chat.sendMessageStream(userQuestion).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emittedAny = true
                        emit(accumulated.toString())
                    }
                }
            }
            _lastFallbackNotice.value = null
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny || chosen == AiModelOption.LITE) throw e
            _lastFallbackNotice.value = "${chosen.label} busy → used Flash Lite"
            Log.w(TAG, "${chosen.label} doubt chat timed out; falling back to Flash Lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = getModel(AiModelOption.LITE, "chat").startChat(history = seedHistory)
                chat.sendMessageStream(userQuestion).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny || chosen == AiModelOption.LITE || !isTransientAiFailure(e)) throw e
            _lastFallbackNotice.value = "${chosen.label} busy → used Flash Lite"
            Log.w(TAG, "${chosen.label} doubt chat transient error; falling back to Flash Lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = getModel(AiModelOption.LITE, "chat").startChat(history = seedHistory)
                chat.sendMessageStream(userQuestion).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        }
    }

    private fun parseConceptDraft(
        obj: JSONObject,
        sourcePrompt: String?,
        forcedUnitId: String? = null,
    ): GeneratedConceptDraft {
        val formulasArr = obj.optJSONArray("formulas")
        val formulas = buildList {
            if (formulasArr != null) {
                for (i in 0 until formulasArr.length().coerceAtMost(10)) {
                    val value = formulasArr.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }
        val chaptersArr = obj.optJSONArray("chapters")
        val chapters = buildList {
            if (chaptersArr != null) {
                for (i in 0 until chaptersArr.length().coerceAtMost(8)) {
                    val ch = chaptersArr.optJSONObject(i) ?: continue
                    add(
                        ConceptChapter(
                            title = ch.optString("title", "Chapter ${i + 1}").take(80),
                            visualCue = VisualCue.safeValueOf(ch.optString("visualCue")).name,
                            narration = ch.optString("narration", "").take(900),
                            highlightFormula = ch.optString("highlightFormula", "").take(120),
                            keyBullet = ch.optString("keyBullet", "").take(220),
                        )
                    )
                }
            }
        }
        val rawType = ConceptType.safeValueOf(obj.optString("conceptType"))
        val totalParts = obj.optInt("totalParts", if (rawType == ConceptType.SERIES_PART) 3 else 1).coerceIn(1, 20)
        val partNumber = obj.optInt("partNumber", 1).coerceIn(1, totalParts)
        val subject = Subject.safeValueOf(obj.optString("subject"))
        val title = obj.optString("title", "Untitled Concept").take(130)
        val subtitle = obj.optString("subtitle", "").take(260)
        val seriesName = obj.optString("seriesName", "").take(110)
        val rawUnitId = forcedUnitId ?: obj.optString("syllabusUnitId", "").ifBlank { null }
        val resolvedUnit = OfficialSyllabusCatalog.matchUnitForConcept(
            subject = subject,
            title = title,
            subtitle = subtitle,
            seriesName = seriesName,
            explicitUnitId = rawUnitId,
        )
        return GeneratedConceptDraft(
            title = title,
            subtitle = subtitle,
            subject = subject,
            examTag = ExamTag.safeValueOf(obj.optString("examTag")),
            conceptType = rawType,
            seriesName = seriesName,
            partNumber = partNumber,
            totalParts = totalParts,
            difficulty = Difficulty.safeValueOf(obj.optString("difficulty")),
            estimatedMinutes = obj.optInt("estimatedMinutes", 4).coerceIn(1, 30),
            xpReward = obj.optInt("xpReward", 60).coerceIn(20, 200),
            keyTakeaway = obj.optString("keyTakeaway", "").take(550),
            examTrap = obj.optString("examTrap", "").take(550),
            memoryHook = obj.optString("memoryHook", "").take(380),
            formulas = formulas,
            chapters = chapters.ifEmpty {
                listOf(
                    ConceptChapter(
                        title = "Core Idea",
                        visualCue = VisualCue.WAVE.name,
                        narration = obj.optString("keyTakeaway", ""),
                        highlightFormula = formulas.firstOrNull().orEmpty(),
                        keyBullet = subtitle,
                    )
                )
            },
            sourcePrompt = sourcePrompt,
            syllabusUnitId = resolvedUnit.id,
        )
    }
}
