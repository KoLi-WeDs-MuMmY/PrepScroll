package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val label: String, val tagline: String) {
    AMOLED_VOID("AMOLED Void", "Pure OLED • Dot-Matrix • Signal Red"),
    WARM_PAPER("Warm Paper", "Editorial Parchment • Serif • Soft Shadows"),
    PLAYFUL_BENTO("Playful Bento", "Vibrant Tiles • Bold Geometry • Joyful");

    companion object {
        fun safeValueOf(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: AMOLED_VOID
    }
}

enum class Subject(val label: String, val shortLabel: String) {
    PHYSICS("Physics", "PHY"),
    CHEMISTRY("Chemistry", "CHEM"),
    MATHS("Mathematics", "MATH"),
    BIOLOGY("Biology", "BIO");

    companion object {
        fun safeValueOf(raw: String?): Subject =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PHYSICS
    }
}

enum class ExamTag(val label: String) {
    JEE("JEE"),
    NEET("NEET"),
    BOTH("JEE · NEET");

    companion object {
        fun safeValueOf(raw: String?): ExamTag =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: BOTH
    }
}

enum class ConceptType(val label: String) {
    MICRO("Micro Bite"),
    SERIES_PART("Series Part");

    companion object {
        fun safeValueOf(raw: String?): ConceptType =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: MICRO
    }
}

enum class Difficulty(val label: String) {
    FOUNDATION("Foundation"),
    MODERATE("Moderate"),
    ADVANCED("Advanced");

    companion object {
        fun safeValueOf(raw: String?): Difficulty =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: MODERATE
    }
}

enum class AiModelOption(
    val modelId: String,
    val label: String,
    val shortLabel: String,
    val tagline: String,
    val badge: String,
) {
    HYDROGEN(
        modelId = "gemini-4-hydrogen",
        label = "Hydrogen",
        shortLabel = "4H",
        tagline = "Balanced reasoning • Best for deep JEE/NEET concepts & MCQs",
        badge = "Default",
    ),
    FLASH(
        modelId = "gemini-3.8-flash",
        label = "Flash 3.8",
        shortLabel = "3.8F",
        tagline = "Rich step-by-step explanations & crisp derivations",
        badge = "Deep",
    ),
    LITE(
        modelId = "gemini-3.5-flash-lite",
        label = "Flash Lite",
        shortLabel = "Lite",
        tagline = "Ultra-fast responses • Ideal for rapid drills & revision",
        badge = "Fast",
    );

    companion object {
        fun safeValueOf(raw: String?): AiModelOption =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: HYDROGEN
    }
}

enum class FlashcardRating(val label: String, val quality: Int, val hint: String) {
    AGAIN("Again", 1, "10m"),
    HARD("Hard", 3, "Soon"),
    GOOD("Good", 4, "Next"),
    EASY("Easy", 5, "Boost"),
}

data class SyllabusUnit(
    val id: String,
    val subject: Subject,
    val examTag: ExamTag,
    val unitNumber: Int,
    val title: String,
    val subtopics: List<String>,
)

enum class VisualCue {
    WAVE,
    ORBIT,
    VECTOR,
    HELIX,
    GRAPH,
    BALANCE,
    CIRCUIT,
    MOLECULE;

    companion object {
        fun safeValueOf(raw: String?): VisualCue =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: WAVE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "Learner",
    val email: String? = null,
    val photoUrl: String? = null,
    val themeMode: String = ThemeMode.AMOLED_VOID.name,
    val dynamicAccent: Boolean = false,
    val narrationEnabled: Boolean = true,
    val totalXp: Long = 0L,
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val totalStudySeconds: Long = 0L,
    val totalQuestionsSolved: Long = 0L,
    val totalQuestionsCorrect: Long = 0L,
    val conceptsCoveredCount: Long = 0L,
    val lastActiveDate: String = "",
    val unlockedBadges: List<String> = emptyList(),
    val preferredAiModel: String? = null,
    val lastDailyChallengeDate: String? = null,
    val dailyChallengeStreak: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedThemeMode: ThemeMode get() = ThemeMode.safeValueOf(themeMode)
    val parsedAiModel: AiModelOption get() = AiModelOption.safeValueOf(preferredAiModel)
    val safeDailyChallengeStreak: Long get() = (dailyChallengeStreak ?: 0L).coerceAtLeast(0L)
    val accuracyPercent: Int
        get() = if (totalQuestionsSolved <= 0L) 0 else ((totalQuestionsCorrect * 100L) / totalQuestionsSolved).toInt()
}

@Keep
@IgnoreExtraProperties
data class ConceptChapter(
    val title: String = "",
    val visualCue: String = VisualCue.WAVE.name,
    val narration: String = "",
    val highlightFormula: String = "",
    val keyBullet: String = "",
)

@Keep
@IgnoreExtraProperties
data class ConceptLesson(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val subject: String = Subject.PHYSICS.name,
    val examTag: String = ExamTag.BOTH.name,
    val conceptType: String = ConceptType.MICRO.name,
    val seriesName: String = "",
    val partNumber: Long = 1L,
    val totalParts: Long = 1L,
    val difficulty: String = Difficulty.MODERATE.name,
    val estimatedMinutes: Long = 4L,
    val xpReward: Long = 50L,
    val keyTakeaway: String = "",
    val examTrap: String = "",
    val memoryHook: String = "",
    val formulas: List<String> = emptyList(),
    val chapters: List<Map<String, Any>> = emptyList(),
    val watchedProgress: Long = 0L,
    val lastChapterIndex: Long = 0L,
    val covered: Boolean = false,
    val liked: Boolean = false,
    val bookmarked: Boolean = false,
    val masteryScore: Long = 0L,
    val quizAttemptsCount: Long = 0L,
    val sourcePrompt: String? = null,
    val syllabusUnitId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedSubject: Subject get() = Subject.safeValueOf(subject)
    val parsedExamTag: ExamTag get() = ExamTag.safeValueOf(examTag)
    val parsedConceptType: ConceptType get() = ConceptType.safeValueOf(conceptType)
    val parsedDifficulty: Difficulty get() = Difficulty.safeValueOf(difficulty)

    val resolvedSyllabusUnit: SyllabusUnit
        get() = OfficialSyllabusCatalog.matchUnitForConcept(
            subject = parsedSubject,
            title = title,
            subtitle = subtitle,
            seriesName = seriesName,
            explicitUnitId = syllabusUnitId,
        )

    val parsedChapters: List<ConceptChapter>
        get() = chapters.map { map ->
            ConceptChapter(
                title = (map["title"] as? String).orEmpty(),
                visualCue = (map["visualCue"] as? String).orEmpty().ifBlank { VisualCue.WAVE.name },
                narration = (map["narration"] as? String).orEmpty(),
                highlightFormula = (map["highlightFormula"] as? String).orEmpty(),
                keyBullet = (map["keyBullet"] as? String).orEmpty(),
            )
        }
}

@Keep
@IgnoreExtraProperties
data class ChapterProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitId: String = "",
    val subject: String = Subject.PHYSICS.name,
    val currentDifficulty: String = Difficulty.FOUNDATION.name,
    val masteryScore: Long = 0L,
    val coveredTopicTitles: List<String> = emptyList(),
    val quizzesTaken: Long = 0L,
    val recentAccuracy: Long = 0L,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedSubject: Subject get() = Subject.safeValueOf(subject)
    val parsedDifficulty: Difficulty get() = Difficulty.safeValueOf(currentDifficulty)
}

@Keep
@IgnoreExtraProperties
data class Flashcard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conceptId: String = "",
    val unitId: String = "",
    val subject: String = Subject.PHYSICS.name,
    val frontPrompt: String = "",
    val formula: String = "",
    val backAnswer: String = "",
    val examTrap: String = "",
    val intervalDays: Long = 0L,
    val easeFactor: Double = 2.5,
    val repetitions: Long = 0L,
    val dueAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedSubject: Subject get() = Subject.safeValueOf(subject)
    fun isDue(nowMillis: Long = System.currentTimeMillis()): Boolean = dueAtMillis <= nowMillis
}

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val mode: String = "TOPIC",
    val subjects: List<String> = emptyList(),
    val conceptIds: List<String> = emptyList(),
    val difficulty: String = "MODERATE",
    val score: Long = 0L,
    val totalQuestions: Long = 1L,
    val xpEarned: Long = 0L,
    val timeSpentSeconds: Long = 0L,
    val questionSummaries: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DailyStat(
    val userId: String = "",
    val dateKey: String = "",
    val studySeconds: Long = 0L,
    val conceptsCovered: Long = 0L,
    val questionsSolved: Long = 0L,
    val questionsCorrect: Long = 0L,
    val xpEarned: Long = 0L,
    val studiedConceptIds: List<String>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val safeStudiedConceptIds: List<String> get() = studiedConceptIds.orEmpty()
}

data class QuizQuestion(
    val id: String,
    val conceptId: String,
    val conceptTitle: String,
    val subject: Subject,
    val examTag: ExamTag,
    val difficulty: Difficulty,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val shortcutTip: String,
)

data class DoubtMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val streaming: Boolean = false,
)

data class RankInfo(
    val name: String,
    val level: Int,
    val currentLevelXp: Long,
    val nextLevelXp: Long,
    val progress: Float,
)

data class BadgeDef(
    val id: String,
    val title: String,
    val description: String,
    val symbol: String,
)

object RankCatalog {
    private val thresholds = listOf(
        0L to "Atom",
        150L to "Electron",
        400L to "Photon",
        800L to "Quanta",
        1400L to "Wavelet",
        2200L to "Tensor",
        3500L to "Relativist",
        5500L to "Grandmaster",
    )

    fun resolve(totalXp: Long): RankInfo {
        val safeXp = totalXp.coerceAtLeast(0L)
        var currentIndex = 0
        for (i in thresholds.indices) {
            if (safeXp >= thresholds[i].first) currentIndex = i
        }
        val currentFloor = thresholds[currentIndex].first
        val nextCeiling = thresholds.getOrNull(currentIndex + 1)?.first ?: (currentFloor + 2000L)
        val span = (nextCeiling - currentFloor).coerceAtLeast(1L)
        val progress = ((safeXp - currentFloor).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        return RankInfo(
            name = thresholds[currentIndex].second,
            level = currentIndex + 1,
            currentLevelXp = safeXp - currentFloor,
            nextLevelXp = nextCeiling - currentFloor,
            progress = progress,
        )
    }
}

object BadgeCatalog {
    val all = listOf(
        BadgeDef("first_spark", "First Spark", "Complete your very first concept", "bolt"),
        BadgeDef("streak_3", "Momentum", "Reach a 3-day study streak", "flame"),
        BadgeDef("streak_7", "Unstoppable", "Reach a 7-day study streak", "trophy"),
        BadgeDef("quad_explorer", "Polymath", "Cover Physics, Chemistry, Maths & Biology", "explore"),
        BadgeDef("quiz_starter", "Challenger", "Finish your first covered-topic quiz", "quiz"),
        BadgeDef("sharp_shooter", "Sharp Shooter", "Score 80%+ on a 5+ question quiz", "target"),
        BadgeDef("daily_sprinter", "Daily Sprinter", "Complete a Daily Timed Micro-Challenge", "timer"),
        BadgeDef("xp_500", "Photon Club", "Earn 500 total study XP", "stars"),
        BadgeDef("curator", "Collector", "Bookmark 5 concepts to revise later", "bookmark"),
    )

    fun evaluateNewUnlocks(
        profile: UserProfile,
        concepts: List<ConceptLesson>,
        attempts: List<QuizAttempt>,
    ): List<String> {
        val unlocked = profile.unlockedBadges.toMutableSet()
        val coveredConcepts = concepts.filter { it.covered }
        val coveredSubjects = coveredConcepts.map { it.parsedSubject }.toSet()
        if (coveredConcepts.isNotEmpty()) unlocked.add("first_spark")
        if (profile.currentStreak >= 3L || profile.longestStreak >= 3L) unlocked.add("streak_3")
        if (profile.currentStreak >= 7L || profile.longestStreak >= 7L) unlocked.add("streak_7")
        if (coveredSubjects.size == 4) unlocked.add("quad_explorer")
        if (attempts.isNotEmpty()) unlocked.add("quiz_starter")
        if (attempts.any { it.mode == "DAILY" } || profile.safeDailyChallengeStreak >= 1L) {
            unlocked.add("daily_sprinter")
        }
        if (attempts.any { it.totalQuestions >= 5L && (it.score * 100L) / it.totalQuestions >= 80L }) {
            unlocked.add("sharp_shooter")
        }
        if (profile.totalXp >= 500L) unlocked.add("xp_500")
        if (concepts.count { it.bookmarked } >= 5) unlocked.add("curator")
        return unlocked.take(40)
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
