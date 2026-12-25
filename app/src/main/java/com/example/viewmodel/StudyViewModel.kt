package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConceptLesson
import com.example.data.DailyStat
import com.example.data.DoubtMessage
import com.example.data.GeminiAiRepository
import com.example.data.QuantaRepository
import com.example.data.QuizAttempt
import com.example.data.Subject
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class FeedFilter(val label: String) {
    ALL("All"),
    PHYSICS("Physics"),
    CHEMISTRY("Chemistry"),
    MATHS("Maths"),
    BIOLOGY("Biology"),
    SERIES("Series Parts"),
    MICRO("Quick Bites"),
}

data class StudyBanner(
    val message: String,
    val isError: Boolean = false,
)

class StudyViewModel(
    private val repository: QuantaRepository,
    private val aiRepository: GeminiAiRepository,
    private val themePreferences: ThemePreferences,
    userDisplayName: String,
    userEmail: String?,
    userPhotoUrl: String?,
    initialThemeMode: ThemeMode,
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile()
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Could not load profile."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conceptsState: StateFlow<UiState<List<ConceptLesson>>> = repository.observeConcepts()
        .map<List<ConceptLesson>, UiState<List<ConceptLesson>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Could not load concepts."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val attemptsState: StateFlow<UiState<List<QuizAttempt>>> = repository.observeQuizAttempts()
        .map<List<QuizAttempt>, UiState<List<QuizAttempt>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Could not load quiz history."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val dailyStatsState: StateFlow<UiState<List<DailyStat>>> = repository.observeDailyStats()
        .map<List<DailyStat>, UiState<List<DailyStat>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Could not load daily stats."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedFilter = MutableStateFlow(FeedFilter.ALL)
    val selectedFilter: StateFlow<FeedFilter> = _selectedFilter.asStateFlow()

    private val _isGeneratingFeed = MutableStateFlow(false)
    val isGeneratingFeed: StateFlow<Boolean> = _isGeneratingFeed.asStateFlow()

    private val _isGeneratingNextPart = MutableStateFlow(false)
    val isGeneratingNextPart: StateFlow<Boolean> = _isGeneratingNextPart.asStateFlow()

    private val _banner = MutableStateFlow<StudyBanner?>(null)
    val banner: StateFlow<StudyBanner?> = _banner.asStateFlow()

    private val _doubtMessages = MutableStateFlow<List<DoubtMessage>>(emptyList())
    val doubtMessages: StateFlow<List<DoubtMessage>> = _doubtMessages.asStateFlow()

    private val _isStreamingDoubt = MutableStateFlow(false)
    val isStreamingDoubt: StateFlow<Boolean> = _isStreamingDoubt.asStateFlow()

    private val _activeDoubtConceptId = MutableStateFlow<String?>(null)
    private var doubtJob: Job? = null
    private var autoSeeded = false

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = userDisplayName,
                email = userEmail,
                photoUrl = userPhotoUrl,
                defaultTheme = initialThemeMode,
            )
            // Observe profile theme updates once synced
            profileState.collect { state ->
                if (state is UiState.Success) {
                    state.data?.let { profile ->
                        themePreferences.setTheme(profile.parsedThemeMode)
                        themePreferences.setDynamicAccent(profile.dynamicAccent)
                        themePreferences.setNarrationEnabled(profile.narrationEnabled)
                    }
                }
            }
        }
        // Automatically generate a first fresh batch when a brand-new account opens with empty feed
        viewModelScope.launch {
            conceptsState.collect { state ->
                if (state is UiState.Success && state.data.isEmpty() && !autoSeeded && !_isGeneratingFeed.value) {
                    autoSeeded = true
                    generateFreshConceptDrop(subjectHint = null, count = 4)
                }
            }
        }
    }

    fun setFilter(filter: FeedFilter) {
        _selectedFilter.value = filter
    }

    fun dismissBanner() {
        _banner.value = null
    }

    fun showMessage(message: String, isError: Boolean = false) {
        _banner.value = StudyBanner(message, isError)
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setTheme(mode)
            repository.updatePreferences(themeMode = mode)
        }
    }

    fun setDynamicAccent(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setDynamicAccent(enabled)
            repository.updatePreferences(dynamicAccent = enabled)
        }
    }

    fun setNarrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setNarrationEnabled(enabled)
            repository.updatePreferences(narrationEnabled = enabled)
        }
    }

    fun generateFreshConceptDrop(subjectHint: Subject? = null, count: Int = 4) {
        if (_isGeneratingFeed.value) return
        val existingTitles = (conceptsState.value as? UiState.Success)?.data?.map { it.title }.orEmpty()
        val chosenSubject = subjectHint ?: when (_selectedFilter.value) {
            FeedFilter.PHYSICS -> Subject.PHYSICS
            FeedFilter.CHEMISTRY -> Subject.CHEMISTRY
            FeedFilter.MATHS -> Subject.MATHS
            FeedFilter.BIOLOGY -> Subject.BIOLOGY
            else -> null
        }
        viewModelScope.launch {
            _isGeneratingFeed.value = true
            _banner.value = null
            val aiResult = aiRepository.generateConceptDrop(
                existingTitles = existingTitles,
                preferredSubject = chosenSubject,
                count = count,
            )
            aiResult.onSuccess { drafts ->
                repository.saveGeneratedConcepts(drafts)
                    .onSuccess {
                        _banner.value = StudyBanner("${drafts.size} fresh concepts dropped into your feed")
                    }
                    .onFailure { err ->
                        _banner.value = StudyBanner(err.localizedMessage ?: "Failed to save concepts.", isError = true)
                    }
            }.onFailure { err ->
                _banner.value = StudyBanner(
                    err.localizedMessage ?: "Gemini could not generate concepts right now.",
                    isError = true,
                )
            }
            _isGeneratingFeed.value = false
        }
    }

    fun requestCustomConcept(topicQuery: String, onReady: (String) -> Unit) {
        val cleaned = topicQuery.trim()
        if (cleaned.length < 3 || _isGeneratingFeed.value) return
        val existingTitles = (conceptsState.value as? UiState.Success)?.data?.map { it.title }.orEmpty()
        viewModelScope.launch {
            _isGeneratingFeed.value = true
            val aiResult = aiRepository.generateSingleConcept(cleaned, existingTitles)
            aiResult.onSuccess { draft ->
                repository.saveGeneratedConcepts(listOf(draft))
                    .onSuccess { ids ->
                        _banner.value = StudyBanner("Ready: ${draft.title}")
                        ids.firstOrNull()?.let(onReady)
                    }
                    .onFailure { err ->
                        _banner.value = StudyBanner(err.localizedMessage ?: "Failed to save lesson.", isError = true)
                    }
            }.onFailure { err ->
                _banner.value = StudyBanner(err.localizedMessage ?: "Could not build that lesson.", isError = true)
            }
            _isGeneratingFeed.value = false
        }
    }

    fun generateNextSeriesPart(parent: ConceptLesson, onReady: (String) -> Unit) {
        if (_isGeneratingNextPart.value) return
        val existingConcepts = (conceptsState.value as? UiState.Success)?.data.orEmpty()
        val seriesKey = parent.seriesName.ifBlank { parent.title }
        val existingNext = existingConcepts.firstOrNull {
            it.id != parent.id &&
                it.seriesName.equals(seriesKey, ignoreCase = true) &&
                it.partNumber == parent.partNumber + 1L
        }
        if (existingNext != null) {
            onReady(existingNext.id)
            return
        }
        viewModelScope.launch {
            _isGeneratingNextPart.value = true
            val aiResult = aiRepository.generateSingleConcept(
                topicRequest = "",
                existingTitles = existingConcepts.map { it.title },
                seriesParent = parent,
            )
            aiResult.onSuccess { draft ->
                repository.saveGeneratedConcepts(listOf(draft))
                    .onSuccess { ids ->
                        _banner.value = StudyBanner("Unlocked Part ${draft.partNumber}: ${draft.title}")
                        ids.firstOrNull()?.let(onReady)
                    }
                    .onFailure { err ->
                        _banner.value = StudyBanner(err.localizedMessage ?: "Failed to save next part.", isError = true)
                    }
            }.onFailure { err ->
                _banner.value = StudyBanner(err.localizedMessage ?: "Could not generate next part.", isError = true)
            }
            _isGeneratingNextPart.value = false
        }
    }

    fun toggleLike(concept: ConceptLesson) {
        viewModelScope.launch {
            repository.updateConceptEngagement(conceptId = concept.id, liked = !concept.liked)
                .onFailure { err -> _banner.value = StudyBanner(err.localizedMessage ?: "Update failed", isError = true) }
        }
    }

    fun toggleBookmark(concept: ConceptLesson) {
        viewModelScope.launch {
            val next = !concept.bookmarked
            repository.updateConceptEngagement(conceptId = concept.id, bookmarked = next)
                .onSuccess {
                    _banner.value = StudyBanner(if (next) "Saved to Library" else "Removed from Library")
                }
                .onFailure { err -> _banner.value = StudyBanner(err.localizedMessage ?: "Update failed", isError = true) }
        }
    }

    fun updateWatchProgress(concept: ConceptLesson, chapterIndex: Int, totalChapters: Int) {
        if (totalChapters <= 0) return
        val pct = (((chapterIndex + 1) * 100) / totalChapters).coerceIn(0, 100)
        if (pct <= concept.watchedProgress && chapterIndex.toLong() == concept.lastChapterIndex) return
        viewModelScope.launch {
            repository.updateConceptEngagement(
                conceptId = concept.id,
                watchedProgress = maxOf(pct, concept.watchedProgress.toInt()),
                lastChapterIndex = chapterIndex,
            )
        }
    }

    fun markCovered(concept: ConceptLesson, studySeconds: Long) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val allConcepts = (conceptsState.value as? UiState.Success)?.data.orEmpty()
        val attempts = (attemptsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.markConceptCoveredAndReward(
                concept = concept,
                profile = profile,
                allConcepts = allConcepts,
                attempts = attempts,
                studySecondsAdded = studySeconds,
            ).onSuccess { xp ->
                val prefix = if (concept.covered) "Revision logged" else "Concept mastered & unlocked for Quiz!"
                _banner.value = StudyBanner("$prefix  +$xp XP")
            }.onFailure { err ->
                _banner.value = StudyBanner(err.localizedMessage ?: "Could not save progress.", isError = true)
            }
        }
    }

    fun bindDoubtConcept(conceptId: String) {
        if (_activeDoubtConceptId.value != conceptId) {
            doubtJob?.cancel()
            _activeDoubtConceptId.value = conceptId
            _doubtMessages.value = emptyList()
            _isStreamingDoubt.value = false
        }
    }

    fun askDoubt(concept: ConceptLesson, question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _isStreamingDoubt.value) return
        bindDoubtConcept(concept.id)
        val historySnapshot = _doubtMessages.value
        val userMsg = DoubtMessage(id = UUID.randomUUID().toString(), fromUser = true, text = trimmed)
        val botId = UUID.randomUUID().toString()
        _doubtMessages.value = historySnapshot + userMsg + DoubtMessage(id = botId, fromUser = false, text = "", streaming = true)
        _isStreamingDoubt.value = true

        doubtJob?.cancel()
        doubtJob = viewModelScope.launch {
            try {
                var lastText = ""
                aiRepository.streamDoubtReply(concept, historySnapshot, trimmed).collect { text ->
                    lastText = text
                    _doubtMessages.value = _doubtMessages.value.map { msg ->
                        if (msg.id == botId) msg.copy(text = text, streaming = true) else msg
                    }
                }
                _doubtMessages.value = _doubtMessages.value.map { msg ->
                    if (msg.id == botId) {
                        msg.copy(
                            text = lastText.ifBlank { "I couldn't generate an answer. Please try again." },
                            streaming = false,
                        )
                    } else msg
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _doubtMessages.value = _doubtMessages.value.map { msg ->
                    if (msg.id == botId) {
                        msg.copy(
                            text = "Error: ${e.localizedMessage ?: "Could not reach Gemini right now."}",
                            streaming = false,
                        )
                    } else msg
                }
            } finally {
                _isStreamingDoubt.value = false
            }
        }
    }

    fun recentDateKeys(days: Int): List<String> = repository.recentDateKeys(days)
    fun weekdayLabel(dateKey: String): String = repository.shortWeekdayLabel(dateKey)
}
