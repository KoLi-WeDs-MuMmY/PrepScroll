package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdaptiveDifficultyEngine
import com.example.data.AiRecapSummary
import com.example.data.ChapterProgress
import com.example.data.ConceptLesson
import com.example.data.Difficulty
import com.example.data.Flashcard
import com.example.data.GeminiAiRepository
import com.example.data.NextLessonPlan
import com.example.data.QuantaRepository
import com.example.data.QuizAttempt
import com.example.data.QuizQuestion
import com.example.data.RecapBlueprint
import com.example.data.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val DAILY_CHALLENGE_SECONDS = 180

sealed interface QuizSessionState {
    data object Idle : QuizSessionState
    data class Generating(val title: String) : QuizSessionState
    data class Active(
        val title: String,
        val mode: String,
        val difficultyLabel: String,
        val questions: List<QuizQuestion>,
        val currentIndex: Int = 0,
        val selectedAnswers: Map<Int, Int> = emptyMap(),
        val revealedCurrent: Boolean = false,
        val comboStreak: Int = 0,
        val elapsedSeconds: Int = 0,
        val countdownSeconds: Int? = null,
        val recapSummary: AiRecapSummary? = null,
        val recapAcknowledged: Boolean = true,
    ) : QuizSessionState {
        val currentQuestion: QuizQuestion get() = questions[currentIndex]
        val scoreSoFar: Int
            get() = selectedAnswers.count { (idx, chosen) -> questions.getOrNull(idx)?.correctIndex == chosen }
    }

    data class Completed(
        val title: String,
        val mode: String,
        val score: Int,
        val total: Int,
        val xpEarned: Long,
        val elapsedSeconds: Int,
        val questions: List<QuizQuestion>,
        val selectedAnswers: Map<Int, Int>,
        val promotedUnits: List<String> = emptyList(),
        val saveError: String? = null,
    ) : QuizSessionState

    data class Error(val message: String) : QuizSessionState
}

class QuizViewModel(
    private val repository: QuantaRepository,
    private val aiRepository: GeminiAiRepository,
) : ViewModel() {

    private val _sessionState = MutableStateFlow<QuizSessionState>(QuizSessionState.Idle)
    val sessionState: StateFlow<QuizSessionState> = _sessionState.asStateFlow()

    private var timerJob: Job? = null

    fun startQuizForConcepts(
        title: String,
        mode: String,
        concepts: List<ConceptLesson>,
        questionCount: Int,
        difficulty: Difficulty?,
    ) {
        if (concepts.isEmpty()) {
            _sessionState.value = QuizSessionState.Error(
                "Watch and mark at least one concept as covered before starting a quiz."
            )
            return
        }
        timerJob?.cancel()
        viewModelScope.launch {
            _sessionState.value = QuizSessionState.Generating(title)
            val result = aiRepository.generateQuizQuestions(
                coveredConcepts = concepts,
                questionCount = questionCount.coerceIn(3, 10),
                difficulty = difficulty,
            )
            result.onSuccess { questions ->
                _sessionState.value = QuizSessionState.Active(
                    title = title,
                    mode = mode,
                    difficultyLabel = difficulty?.name ?: "MIXED",
                    questions = questions,
                )
                startTimer(onTimeExpired = null)
            }.onFailure { err ->
                _sessionState.value = QuizSessionState.Error(
                    err.localizedMessage ?: "Failed to generate quiz questions."
                )
            }
        }
    }

    fun startDailyChallenge(
        coveredConcepts: List<ConceptLesson>,
        allProgress: List<ChapterProgress>,
        profile: UserProfile?,
        allConcepts: List<ConceptLesson>,
        pastAttempts: List<QuizAttempt>,
        allFlashcards: List<Flashcard>,
        onSavedXp: (Long, List<String>) -> Unit,
    ) {
        val avgMastery = if (allProgress.isEmpty()) 0 else allProgress.map { it.masteryScore }.average().toInt()
        val targetDiff = when {
            avgMastery >= 80 -> Difficulty.ADVANCED
            avgMastery >= 55 -> Difficulty.MODERATE
            else -> Difficulty.FOUNDATION
        }
        timerJob?.cancel()
        viewModelScope.launch {
            _sessionState.value = QuizSessionState.Generating("Daily Timed Micro-Challenge")
            val result = aiRepository.generateDailyChallenge(
                coveredConcepts = coveredConcepts,
                targetDifficulty = targetDiff,
            )
            result.onSuccess { questions ->
                _sessionState.value = QuizSessionState.Active(
                    title = "Daily JEE & NEET Sprint",
                    mode = "DAILY",
                    difficultyLabel = targetDiff.name,
                    questions = questions,
                    countdownSeconds = DAILY_CHALLENGE_SECONDS,
                )
                startTimer(
                    onTimeExpired = {
                        completeActiveSession(
                            profile = profile,
                            allConcepts = allConcepts,
                            pastAttempts = pastAttempts,
                            allFlashcards = allFlashcards,
                            onSavedXp = onSavedXp,
                        )
                    }
                )
            }.onFailure { err ->
                _sessionState.value = QuizSessionState.Error(
                    err.localizedMessage ?: "Could not launch Daily Challenge."
                )
            }
        }
    }

    fun startRecapSession(
        blueprint: RecapBlueprint,
        activePlan: NextLessonPlan,
        allConcepts: List<ConceptLesson>,
    ) {
        timerJob?.cancel()
        viewModelScope.launch {
            _sessionState.value = QuizSessionState.Generating(blueprint.label)
            val result = aiRepository.generateRecapBundle(
                blueprint = blueprint,
                activePlan = activePlan,
                allConcepts = allConcepts,
            )
            result.onSuccess { (summary, questions) ->
                _sessionState.value = QuizSessionState.Active(
                    title = blueprint.label,
                    mode = "RECAP",
                    difficultyLabel = activePlan.difficulty.name,
                    questions = questions,
                    recapSummary = summary,
                    recapAcknowledged = false,
                )
                startTimer(onTimeExpired = null)
            }.onFailure { err ->
                _sessionState.value = QuizSessionState.Error(
                    err.localizedMessage ?: "Could not generate recap right now."
                )
            }
        }
    }

    fun acknowledgeRecapSummary() {
        val current = _sessionState.value as? QuizSessionState.Active ?: return
        _sessionState.value = current.copy(recapAcknowledged = true)
    }

    private fun startTimer(onTimeExpired: (() -> Unit)?) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _sessionState.value
                if (current is QuizSessionState.Active) {
                    val nextCountdown = current.countdownSeconds?.let { (it - 1).coerceAtLeast(0) }
                    _sessionState.value = current.copy(
                        elapsedSeconds = current.elapsedSeconds + 1,
                        countdownSeconds = nextCountdown,
                    )
                    if (nextCountdown != null && nextCountdown <= 0) {
                        onTimeExpired?.invoke()
                        break
                    }
                } else {
                    break
                }
            }
        }
    }

    fun selectAnswer(optionIndex: Int) {
        val current = _sessionState.value as? QuizSessionState.Active ?: return
        if (current.revealedCurrent) return
        val isCorrect = optionIndex == current.currentQuestion.correctIndex
        val nextCombo = if (isCorrect) current.comboStreak + 1 else 0
        _sessionState.value = current.copy(
            selectedAnswers = current.selectedAnswers + (current.currentIndex to optionIndex),
            revealedCurrent = true,
            comboStreak = nextCombo,
        )
    }

    fun nextQuestionOrFinish(
        profile: UserProfile?,
        allConcepts: List<ConceptLesson>,
        pastAttempts: List<QuizAttempt>,
        allFlashcards: List<Flashcard>,
        onSavedXp: (Long, List<String>) -> Unit,
    ) {
        val current = _sessionState.value as? QuizSessionState.Active ?: return
        if (!current.revealedCurrent) return
        if (current.currentIndex < current.questions.lastIndex) {
            _sessionState.value = current.copy(
                currentIndex = current.currentIndex + 1,
                revealedCurrent = false,
            )
            return
        }
        completeActiveSession(
            profile = profile,
            allConcepts = allConcepts,
            pastAttempts = pastAttempts,
            allFlashcards = allFlashcards,
            onSavedXp = onSavedXp,
        )
    }

    private fun completeActiveSession(
        profile: UserProfile?,
        allConcepts: List<ConceptLesson>,
        pastAttempts: List<QuizAttempt>,
        allFlashcards: List<Flashcard>,
        onSavedXp: (Long, List<String>) -> Unit,
    ) {
        val current = _sessionState.value as? QuizSessionState.Active ?: return
        timerJob?.cancel()
        val score = current.scoreSoFar
        val total = current.questions.size
        val dailyBonus = if (current.mode == "DAILY") 40L else 0L
        val localXpEstimate = (score * 20L) + (if (score == total) 35L else 15L) + dailyBonus
        _sessionState.value = QuizSessionState.Completed(
            title = current.title,
            mode = current.mode,
            score = score,
            total = total,
            xpEarned = localXpEstimate,
            elapsedSeconds = current.elapsedSeconds,
            questions = current.questions,
            selectedAnswers = current.selectedAnswers,
        )

        if (profile != null) {
            viewModelScope.launch {
                repository.recordQuizAttempt(
                    title = current.title,
                    mode = current.mode,
                    difficulty = current.difficultyLabel,
                    questions = current.questions,
                    selectedAnswers = current.selectedAnswers,
                    timeSpentSeconds = current.elapsedSeconds.toLong(),
                    profile = profile,
                    allConcepts = allConcepts,
                    pastAttempts = pastAttempts,
                    allFlashcards = allFlashcards,
                ).onSuccess { saved ->
                    onSavedXp(saved.xpEarned, saved.promotedUnits)
                    val done = _sessionState.value as? QuizSessionState.Completed
                    if (done != null) {
                        _sessionState.value = done.copy(
                            xpEarned = saved.xpEarned,
                            promotedUnits = saved.promotedUnits,
                        )
                    }
                }.onFailure { err ->
                    val done = _sessionState.value as? QuizSessionState.Completed
                    if (done != null) {
                        _sessionState.value = done.copy(
                            saveError = err.localizedMessage ?: "Could not sync quiz score."
                        )
                    }
                }
            }
        }
    }

    fun exitQuiz() {
        timerJob?.cancel()
        _sessionState.value = QuizSessionState.Idle
    }
}
