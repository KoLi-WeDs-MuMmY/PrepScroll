package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConceptLesson
import com.example.data.Difficulty
import com.example.data.GeminiAiRepository
import com.example.data.QuantaRepository
import com.example.data.QuizAttempt
import com.example.data.QuizQuestion
import com.example.data.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    ) : QuizSessionState {
        val currentQuestion: QuizQuestion get() = questions[currentIndex]
        val scoreSoFar: Int
            get() = selectedAnswers.count { (idx, chosen) -> questions.getOrNull(idx)?.correctIndex == chosen }
    }

    data class Completed(
        val title: String,
        val score: Int,
        val total: Int,
        val xpEarned: Long,
        val elapsedSeconds: Int,
        val questions: List<QuizQuestion>,
        val selectedAnswers: Map<Int, Int>,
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
                startTimer()
            }.onFailure { err ->
                _sessionState.value = QuizSessionState.Error(
                    err.localizedMessage ?: "Failed to generate quiz questions."
                )
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _sessionState.value
                if (current is QuizSessionState.Active) {
                    _sessionState.value = current.copy(elapsedSeconds = current.elapsedSeconds + 1)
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
        onSavedXp: (Long) -> Unit,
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
        // Finish quiz and persist
        timerJob?.cancel()
        val score = current.scoreSoFar
        val total = current.questions.size
        val localXpEstimate = (score * 20L) + if (score == total) 35L else 15L
        _sessionState.value = QuizSessionState.Completed(
            title = current.title,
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
                ).onSuccess { savedXp ->
                    onSavedXp(savedXp)
                    val done = _sessionState.value as? QuizSessionState.Completed
                    if (done != null) {
                        _sessionState.value = done.copy(xpEarned = savedXp)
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
