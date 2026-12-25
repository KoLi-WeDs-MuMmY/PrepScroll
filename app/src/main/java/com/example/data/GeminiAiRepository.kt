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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "GeminiAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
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
)

class GeminiAiRepository {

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
                        "conceptTitle" to Schema.string(description = "Exact title of the covered concept tested"),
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
                    "Keep science strictly accurate for Indian JEE Main/Advanced and NEET UG syllabi."
            )
        }
    }

    private val primaryDropModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = jsonConfig(conceptDropSchema, maxTokens = 8192, level = ThinkingLevel.LOW),
            systemInstruction = conceptDropSystemInstruction,
        )
    }

    private val fallbackDropModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonConfig(conceptDropSchema, maxTokens = 8192, level = ThinkingLevel.MINIMAL),
            systemInstruction = conceptDropSystemInstruction,
        )
    }

    private val primarySingleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = jsonConfig(conceptItemSchema, maxTokens = 4096, level = ThinkingLevel.LOW),
            systemInstruction = conceptDropSystemInstruction,
        )
    }

    private val fallbackSingleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonConfig(conceptItemSchema, maxTokens = 4096, level = ThinkingLevel.MINIMAL),
            systemInstruction = conceptDropSystemInstruction,
        )
    }

    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = jsonConfig(quizSchema, maxTokens = 8192, level = ThinkingLevel.LOW),
            systemInstruction = conceptDropSystemInstruction,
        )
    }

    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = jsonConfig(quizSchema, maxTokens = 8192, level = ThinkingLevel.MINIMAL),
            systemInstruction = conceptDropSystemInstruction,
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are Quanta's instant JEE/NEET doubt tutor embedded inside a video lesson player. " +
                        "Answer clearly, concisely, and warmly in under 150 words using plain Unicode math/chem symbols. " +
                        "Give an intuitive step, highlight any exam trap, and end with one quick check-in hint."
                )
            },
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are Quanta's instant JEE/NEET doubt tutor embedded inside a video lesson player. " +
                        "Answer clearly, concisely, and warmly in under 150 words using plain Unicode math/chem symbols. " +
                        "Give an intuitive step, highlight any exam trap, and end with one quick check-in hint."
                )
            },
        )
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
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String,
    ): String = runWithFallback(primary, fallback) { model ->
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
    ): Result<List<GeneratedConceptDraft>> = try {
        val avoidList = existingTitles.take(35).joinToString("; ")
        val subjectDirective = if (preferredSubject != null) {
            "Focus mainly on ${preferredSubject.label} (with at least 3 of the $count concepts in ${preferredSubject.name})."
        } else {
            "Mix ALL subjects seamlessly: Physics, Chemistry, Mathematics, and Biology — covering both JEE and NEET without favoring only one exam."
        }
        val prompt = buildString {
            appendLine("Generate $count brand-new, high-yield JEE & NEET micro-concepts for a YouTube-style study feed.")
            appendLine(subjectDirective)
            appendLine("Include a lively mix of standalone MICRO concepts and SERIES_PART concepts (e.g. Part 1 of 3 or Part 1 of 4 of a major chapter).")
            if (avoidList.isNotBlank()) {
                appendLine("DO NOT repeat or closely paraphrase any of these already-generated titles: $avoidList")
            }
            appendLine("Each concept MUST have exactly 5 chapters with engaging spoken narration, a clean Unicode formula/relationship, and a punchy keyBullet.")
        }
        val raw = streamJson(primaryDropModel, fallbackDropModel, prompt)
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
    ): Result<GeneratedConceptDraft> = try {
        val prompt = if (seriesParent != null) {
            val nextPart = (seriesParent.partNumber + 1L).coerceAtMost(seriesParent.totalParts.coerceAtLeast(2L))
            buildString {
                appendLine("Create Part $nextPart of ${seriesParent.totalParts} in the series '${seriesParent.seriesName.ifBlank { seriesParent.title }}'.")
                appendLine("Previous part was '${seriesParent.title}': ${seriesParent.subtitle}")
                appendLine("Subject MUST be ${seriesParent.parsedSubject.name} and examTag ${seriesParent.parsedExamTag.name}.")
                appendLine("Advance naturally to the next deeper concept within this series without repeating the previous part.")
                appendLine("Set conceptType to SERIES_PART, seriesName to '${seriesParent.seriesName.ifBlank { seriesParent.title }}', partNumber to $nextPart, totalParts to ${seriesParent.totalParts}.")
            }
        } else {
            buildString {
                appendLine("Create ONE engaging, high-yield JEE/NEET concept lesson about: \"$topicRequest\".")
                appendLine("Automatically pick the right subject (PHYSICS, CHEMISTRY, MATHS, or BIOLOGY) and examTag (JEE, NEET, or BOTH).")
                if (existingTitles.isNotEmpty()) {
                    appendLine("Avoid duplicating: ${existingTitles.take(20).joinToString("; ")}")
                }
                appendLine("Include 5 crisp chapters: Hook, Core Idea, Visual Breakdown, Exam Trap, Quick Recall.")
            }
        }
        val raw = streamJson(primarySingleModel, fallbackSingleModel, prompt)
        if (raw.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned an empty lesson."))
        } else {
            val draft = parseConceptDraft(
                JSONObject(raw),
                sourcePrompt = if (seriesParent == null) topicRequest.take(200) else null,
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

    suspend fun generateQuizQuestions(
        coveredConcepts: List<ConceptLesson>,
        questionCount: Int,
        difficulty: Difficulty?,
    ): Result<List<QuizQuestion>> = try {
        val conceptSummary = coveredConcepts.take(12).joinToString("\n") { c ->
            "- Title: ${c.title} | Subject: ${c.parsedSubject.name} | Exam: ${c.parsedExamTag.name} | Core: ${c.keyTakeaway}"
        }
        val difficultyLine = difficulty?.let { "Target difficulty: ${it.name}." }
            ?: "Mix difficulty across FOUNDATION, MODERATE, and ADVANCED."
        val prompt = buildString {
            appendLine("Create exactly $questionCount authentic, conceptual JEE/NEET multiple-choice questions STRICTLY testing ONLY the covered topics listed below.")
            appendLine(difficultyLine)
            appendLine("Covered topics:")
            appendLine(conceptSummary)
            appendLine("Rules:")
            appendLine("- Every question must map to one of the listed topic titles in conceptTitle.")
            appendLine("- Provide exactly 4 clear, distinct options and correctIndex in 0..3.")
            appendLine("- Use plain Unicode math/chem symbols (no LaTeX backslashes).")
            appendLine("- Include a concise step-by-step explanation and a snappy shortcutTip.")
        }
        val raw = streamJson(primaryQuizModel, fallbackQuizModel, prompt)
        if (raw.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned empty quiz data."))
        } else {
            val arr = JSONObject(raw).getJSONArray("questions")
            val byTitle = coveredConcepts.associateBy { it.title.lowercase() }
            val fallbackConcept = coveredConcepts.first()
            val questions = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.getJSONObject(idx)
                val optArr = obj.getJSONArray("options")
                val options = (0 until optArr.length()).map { optArr.getString(it) }
                if (options.size < 4) return@mapNotNull null
                val rawConceptTitle = obj.optString("conceptTitle", fallbackConcept.title)
                val matched = byTitle[rawConceptTitle.lowercase()]
                    ?: coveredConcepts.firstOrNull {
                        it.title.contains(rawConceptTitle, ignoreCase = true) ||
                            rawConceptTitle.contains(it.title, ignoreCase = true)
                    }
                    ?: fallbackConcept
                QuizQuestion(
                    id = UUID.randomUUID().toString(),
                    conceptId = matched.id,
                    conceptTitle = matched.title,
                    subject = Subject.safeValueOf(obj.optString("subject", matched.subject)),
                    examTag = ExamTag.safeValueOf(obj.optString("examTag", matched.examTag)),
                    difficulty = Difficulty.safeValueOf(obj.optString("difficulty", Difficulty.MODERATE.name)),
                    prompt = obj.getString("prompt"),
                    options = options.take(4),
                    correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, 3),
                    explanation = obj.optString("explanation", ""),
                    shortcutTip = obj.optString("shortcutTip", ""),
                )
            }
            if (questions.isEmpty()) {
                Result.failure(IllegalStateException("Could not parse quiz questions. Please retry."))
            } else {
                Result.success(questions)
            }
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

    fun streamDoubtReply(
        concept: ConceptLesson,
        history: List<DoubtMessage>,
        userQuestion: String,
    ): Flow<String> = flow {
        val seedHistory = mutableListOf(
            content("user") {
                text(
                    "I am watching the Quanta lesson '${concept.title}' (${concept.parsedSubject.label}, ${concept.parsedExamTag.label}). " +
                        "Key takeaway: ${concept.keyTakeaway}. Exam trap: ${concept.examTrap}. Formulas: ${concept.formulas.joinToString(", ")}."
                )
            },
            content("model") {
                text("Got it! I'm locked into '${concept.title}'. Ask any doubt and I'll break it down fast.")
            },
        )
        history.takeLast(8).forEach { msg ->
            seedHistory.add(content(if (msg.fromUser) "user" else "model") { text(msg.text) })
        }

        val accumulated = StringBuilder()
        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primaryChatModel.startChat(history = seedHistory)
                chat.sendMessageStream(userQuestion).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emittedAny = true
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) throw e
            Log.w(TAG, "Primary doubt chat timed out; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = seedHistory)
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
            if (emittedAny || !isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary doubt chat hit transient error; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = seedHistory)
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

    private fun parseConceptDraft(obj: JSONObject, sourcePrompt: String?): GeneratedConceptDraft {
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
        return GeneratedConceptDraft(
            title = obj.optString("title", "Untitled Concept").take(130),
            subtitle = obj.optString("subtitle", "").take(260),
            subject = Subject.safeValueOf(obj.optString("subject")),
            examTag = ExamTag.safeValueOf(obj.optString("examTag")),
            conceptType = rawType,
            seriesName = obj.optString("seriesName", "").take(110),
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
                        keyBullet = obj.optString("subtitle", ""),
                    )
                )
            },
            sourcePrompt = sourcePrompt,
        )
    }
}
