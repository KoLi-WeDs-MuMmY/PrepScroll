package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CachedThemePrefs
import com.example.data.CurriculumSequencer
import com.example.data.GeminiAiRepository
import com.example.data.QuantaRepository
import com.example.data.StudyRecallAlgorithm
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.configureAppCheck
import com.example.data.signOutUser
import com.example.ui.components.AiModelSwitcherSheet
import com.example.ui.components.AuthScreen
import com.example.ui.components.BannerToast
import com.example.ui.components.FloatingMiniPlayerBar
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.FlashcardsScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LocalQuantaShell
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.RoadmapScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.WatchPlayerScreen
import com.example.ui.theme.LocalQuantaStyle
import com.example.ui.theme.QuantaTheme
import com.example.viewmodel.QuizViewModel
import com.example.viewmodel.StudyViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    FEED("Feed", Icons.Filled.Home, Icons.Outlined.Home),
    PRACTICE("Practice", Icons.Filled.Quiz, Icons.Outlined.Quiz),
    ROADMAP("Roadmap", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    STATS("Stats", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    LIBRARY("Library", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE setContent, ViewModels, or Firebase ops
        runCatching { configureAppCheck(this, intent) }

        enableEdgeToEdge()

        setContent {
            val appContext = applicationContext
            val themePrefs = remember { ThemePreferences(appContext) }
            val cachedPrefs by themePrefs.prefsFlow.collectAsStateWithLifecycle(initialValue = CachedThemePrefs())
            val rootScope = rememberCoroutineScope()

            val firebaseReady = remember {
                runCatching {
                    if (FirebaseApp.getApps(appContext).isEmpty()) {
                        FirebaseApp.initializeApp(appContext)
                    }
                    FirebaseApp.getApps(appContext).isNotEmpty()
                }.getOrDefault(false)
            }

            QuantaTheme(
                themeMode = cachedPrefs.themeMode,
                dynamicAccent = cachedPrefs.dynamicAccent,
            ) {
                if (!firebaseReady) {
                    LocalQuantaShell(
                        cachedPrefs = cachedPrefs,
                        themePreferences = themePrefs,
                    )
                } else {
                    var currentUser by remember {
                        mutableStateOf<FirebaseUser?>(runCatching { Firebase.auth.currentUser }.getOrNull())
                    }
                    DisposableEffect(Unit) {
                        val listener = FirebaseAuth.AuthStateListener { auth ->
                            currentUser = auth.currentUser
                        }
                        runCatching { Firebase.auth.addAuthStateListener(listener) }
                        onDispose { runCatching { Firebase.auth.removeAuthStateListener(listener) } }
                    }

                    val user = currentUser
                    if (user == null) {
                        AuthScreen(
                            currentTheme = cachedPrefs.themeMode,
                            onSelectTheme = { mode -> rootScope.launch { themePrefs.setTheme(mode) } },
                            onAuthSuccess = {
                                currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                            },
                        )
                    } else {
                        val uid = user.uid
                        key(uid) {
                            QuantaAppShell(
                                user = user,
                                cachedPrefs = cachedPrefs,
                                themePreferences = themePrefs,
                                onSignedOut = { currentUser = null },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuantaAppShell(
    user: FirebaseUser,
    cachedPrefs: CachedThemePrefs,
    themePreferences: ThemePreferences,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val repository = remember(context) { QuantaRepository(context) }
    val aiRepository = remember { GeminiAiRepository() }

    val studyViewModel: StudyViewModel = viewModel(
        key = "study_${user.uid}",
        factory = viewModelFactory {
            initializer {
                StudyViewModel(
                    repository = repository,
                    aiRepository = aiRepository,
                    themePreferences = themePreferences,
                    userDisplayName = user.displayName ?: "Quanta Learner",
                    userEmail = user.email,
                    userPhotoUrl = user.photoUrl?.toString(),
                    initialThemeMode = cachedPrefs.themeMode,
                    initialAiModel = cachedPrefs.preferredAiModel,
                )
            }
        },
    )

    val quizViewModel: QuizViewModel = viewModel(
        key = "quiz_${user.uid}",
        factory = viewModelFactory {
            initializer {
                QuizViewModel(
                    repository = repository,
                    aiRepository = aiRepository,
                )
            }
        },
    )

    val profileState by studyViewModel.profileState.collectAsStateWithLifecycle()
    val conceptsState by studyViewModel.conceptsState.collectAsStateWithLifecycle()
    val attemptsState by studyViewModel.attemptsState.collectAsStateWithLifecycle()
    val dailyStatsState by studyViewModel.dailyStatsState.collectAsStateWithLifecycle()
    val chapterProgressState by studyViewModel.chapterProgressState.collectAsStateWithLifecycle()
    val flashcardsState by studyViewModel.flashcardsState.collectAsStateWithLifecycle()
    val preferredAiModel by studyViewModel.preferredAiModel.collectAsStateWithLifecycle()
    val fallbackNotice by studyViewModel.fallbackNotice.collectAsStateWithLifecycle()
    val isGeneratingFeed by studyViewModel.isGeneratingFeed.collectAsStateWithLifecycle()
    val isGeneratingNextPart by studyViewModel.isGeneratingNextPart.collectAsStateWithLifecycle()
    val generatingUnitId by studyViewModel.generatingUnitId.collectAsStateWithLifecycle()
    val minimizedConceptId by studyViewModel.minimizedConceptId.collectAsStateWithLifecycle()
    val banner by studyViewModel.banner.collectAsStateWithLifecycle()
    val doubtMessages by studyViewModel.doubtMessages.collectAsStateWithLifecycle()
    val isStreamingDoubt by studyViewModel.isStreamingDoubt.collectAsStateWithLifecycle()
    val quizSessionState by quizViewModel.sessionState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val allConcepts = (conceptsState as? UiState.Success)?.data.orEmpty()
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
    val dailyStats = (dailyStatsState as? UiState.Success)?.data.orEmpty()
    val chapterProgress = (chapterProgressState as? UiState.Success)?.data.orEmpty()
    val flashcards = (flashcardsState as? UiState.Success)?.data.orEmpty()

    val dueFlashcardsCount = remember(flashcards) { flashcards.count { it.isDue() } }
    val today = remember { studyViewModel.todayKey() }
    val yesterday = remember { studyViewModel.yesterdayKey() }
    val dailyChallengeDoneToday = profile?.lastDailyChallengeDate == today

    val nextLessonPlan = remember(chapterProgress, allConcepts) {
        CurriculumSequencer.nextLessonPlan(chapterProgress, allConcepts)
    }
    val recapBlueprint = remember(dailyStats, allConcepts, attempts, chapterProgress, today, yesterday) {
        StudyRecallAlgorithm.buildRecapBlueprint(
            todayKey = today,
            yesterdayKey = yesterday,
            dailyStats = dailyStats,
            concepts = allConcepts,
            attempts = attempts,
            progressList = chapterProgress,
        )
    }

    var currentTab by remember { mutableStateOf(AppTab.FEED) }
    var activeConceptId by remember { mutableStateOf<String?>(null) }
    var showFlashcards by remember { mutableStateOf(false) }
    var showAiSwitcher by remember { mutableStateOf(false) }

    val activeConcept = remember(activeConceptId, allConcepts) {
        activeConceptId?.let { id -> allConcepts.firstOrNull { it.id == id } }
    }
    val minimizedConcept = remember(minimizedConceptId, allConcepts) {
        minimizedConceptId?.let { id -> allConcepts.firstOrNull { it.id == id } }
    }

    LaunchedEffect(activeConcept?.id) {
        activeConcept?.id?.let { studyViewModel.bindDoubtConcept(it) }
    }

    LaunchedEffect(banner) {
        if (banner != null && banner?.isError == false) {
            delay(3600L)
            studyViewModel.dismissBanner()
        }
    }

    if (activeConcept == null && !showFlashcards && currentTab != AppTab.FEED) {
        BackHandler { currentTab = AppTab.FEED }
    }

    val cycleTheme: () -> Unit = {
        val entries = ThemeMode.entries
        val next = entries[(entries.indexOf(cachedPrefs.themeMode) + 1) % entries.size]
        studyViewModel.setTheme(next)
        studyViewModel.showMessage("Theme switched to ${next.label}")
    }

    val onQuizSavedNotice: (Long, List<String>) -> Unit = { xp, promoted ->
        val suffix = if (promoted.isNotEmpty()) {
            " • Level up: ${promoted.joinToString(", ")}"
        } else ""
        studyViewModel.showMessage("Quiz synced! +$xp XP$suffix")
    }

    val launchDailyChallenge: () -> Unit = {
        showFlashcards = false
        activeConceptId = null
        currentTab = AppTab.PRACTICE
        val covered = allConcepts.filter { it.covered || it.watchedProgress >= 50L }
        quizViewModel.startDailyChallenge(
            coveredConcepts = covered,
            allProgress = chapterProgress,
            profile = profile,
            allConcepts = allConcepts,
            pastAttempts = attempts,
            allFlashcards = flashcards,
            onSavedXp = onQuizSavedNotice,
        )
    }

    val launchRecapSession: () -> Unit = {
        showFlashcards = false
        activeConceptId = null
        currentTab = AppTab.PRACTICE
        quizViewModel.startRecapSession(
            blueprint = recapBlueprint,
            activePlan = nextLessonPlan,
            allConcepts = allConcepts,
        )
    }

    val showOverlay = activeConcept != null || showFlashcards
    val showMiniPlayer = !showOverlay && minimizedConcept != null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            ),
            containerColor = MaterialTheme.colorScheme.background,
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail && !showOverlay) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        when {
                            activeConcept != null -> {
                                WatchPlayerScreen(
                                    concept = activeConcept,
                                    allConcepts = allConcepts,
                                    narrationEnabled = cachedPrefs.narrationEnabled,
                                    selectedAiModel = preferredAiModel,
                                    doubtMessages = doubtMessages,
                                    isStreamingDoubt = isStreamingDoubt,
                                    isGeneratingNextPart = isGeneratingNextPart,
                                    onBack = { activeConceptId = null },
                                    onMinimize = {
                                        studyViewModel.minimizeConcept(activeConcept.id)
                                        activeConceptId = null
                                    },
                                    onOpenAiSwitcher = { showAiSwitcher = true },
                                    onToggleNarration = studyViewModel::setNarrationEnabled,
                                    onChapterChanged = { idx, total ->
                                        studyViewModel.updateWatchProgress(activeConcept, idx, total)
                                    },
                                    onToggleLike = { studyViewModel.toggleLike(activeConcept) },
                                    onToggleBookmark = { studyViewModel.toggleBookmark(activeConcept) },
                                    onCreateFlashcards = { studyViewModel.createFlashcardsForConcept(activeConcept) },
                                    onMarkCovered = { seconds ->
                                        studyViewModel.markCovered(activeConcept, seconds)
                                    },
                                    onTakeQuiz = {
                                        val conceptToQuiz = activeConcept
                                        activeConceptId = null
                                        currentTab = AppTab.PRACTICE
                                        quizViewModel.startQuizForConcepts(
                                            title = conceptToQuiz.title,
                                            mode = "TOPIC",
                                            concepts = listOf(conceptToQuiz),
                                            questionCount = 5,
                                            difficulty = null,
                                        )
                                    },
                                    onAskDoubt = { question ->
                                        studyViewModel.askDoubt(activeConcept, question)
                                    },
                                    onOpenConcept = { next -> activeConceptId = next.id },
                                    onGenerateNextPart = {
                                        studyViewModel.generateNextSeriesPart(activeConcept) { newId ->
                                            activeConceptId = newId
                                        }
                                    },
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                                )
                            }

                            showFlashcards -> {
                                FlashcardsScreen(
                                    flashcards = flashcards,
                                    concepts = allConcepts,
                                    onReviewCard = studyViewModel::reviewFlashcard,
                                    onSeedFromCovered = {
                                        val targets = allConcepts
                                            .filter { it.covered || it.formulas.isNotEmpty() }
                                            .take(6)
                                        if (targets.isEmpty()) {
                                            studyViewModel.showMessage("Watch a lesson first to build flashcards.")
                                        } else {
                                            targets.forEach { studyViewModel.createFlashcardsForConcept(it) }
                                        }
                                    },
                                    onBack = { showFlashcards = false },
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                                )
                            }

                            else -> {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "tabTransition",
                                ) { tab ->
                                    when (tab) {
                                        AppTab.FEED -> FeedScreen(
                                            conceptsState = conceptsState,
                                            profile = profile,
                                            chapterProgress = chapterProgress,
                                            nextLessonPlan = nextLessonPlan,
                                            recapBlueprint = recapBlueprint,
                                            isGenerating = isGeneratingFeed,
                                            currentTheme = cachedPrefs.themeMode,
                                            selectedAiModel = preferredAiModel,
                                            dueFlashcardsCount = dueFlashcardsCount,
                                            dailyChallengeDoneToday = dailyChallengeDoneToday,
                                            onCycleTheme = cycleTheme,
                                            onOpenAiSwitcher = { showAiSwitcher = true },
                                            onStartRecap = launchRecapSession,
                                            onStartDailyChallenge = launchDailyChallenge,
                                            onOpenFlashcards = { showFlashcards = true },
                                            onLoadNextGuidedLesson = { studyViewModel.generateNextGuidedLesson() },
                                            onOpenConcept = { concept -> activeConceptId = concept.id },
                                            onToggleBookmark = studyViewModel::toggleBookmark,
                                        )

                                        AppTab.PRACTICE -> PracticeScreen(
                                            concepts = allConcepts,
                                            attempts = attempts,
                                            sessionState = quizSessionState,
                                            dailyChallengeStreak = profile?.safeDailyChallengeStreak ?: 0L,
                                            dailyChallengeDoneToday = dailyChallengeDoneToday,
                                            dueFlashcardsCount = dueFlashcardsCount,
                                            recapBlueprint = recapBlueprint,
                                            onStartRecap = launchRecapSession,
                                            onAcknowledgeRecap = quizViewModel::acknowledgeRecapSummary,
                                            onStartDailyChallenge = launchDailyChallenge,
                                            onOpenFlashcards = { showFlashcards = true },
                                            onStartMixedQuiz = { count, diff ->
                                                val covered = recapBlueprint.suggestedQuizConcepts.ifEmpty {
                                                    allConcepts.filter { it.covered || it.watchedProgress >= 60L }
                                                        .sortedBy { it.masteryScore }
                                                }
                                                quizViewModel.startQuizForConcepts(
                                                    title = "Smart Mixed Drill",
                                                    mode = "MIXED",
                                                    concepts = covered,
                                                    questionCount = count,
                                                    difficulty = diff,
                                                )
                                            },
                                            onStartTopicQuiz = { concept, count, diff ->
                                                quizViewModel.startQuizForConcepts(
                                                    title = concept.title,
                                                    mode = "TOPIC",
                                                    concepts = listOf(concept),
                                                    questionCount = count,
                                                    difficulty = diff,
                                                )
                                            },
                                            onSelectAnswer = quizViewModel::selectAnswer,
                                            onNextOrFinish = {
                                                quizViewModel.nextQuestionOrFinish(
                                                    profile = profile,
                                                    allConcepts = allConcepts,
                                                    pastAttempts = attempts,
                                                    allFlashcards = flashcards,
                                                    onSavedXp = onQuizSavedNotice,
                                                )
                                            },
                                            onExitQuiz = quizViewModel::exitQuiz,
                                            onGoToFeed = { currentTab = AppTab.FEED },
                                        )

                                        AppTab.ROADMAP -> RoadmapScreen(
                                            chapterProgress = chapterProgress,
                                            concepts = allConcepts,
                                            generatingUnitId = generatingUnitId,
                                            onTeachUnit = { unit ->
                                                studyViewModel.teachSyllabusUnit(unit) { newId ->
                                                    activeConceptId = newId
                                                }
                                            },
                                            onQuizUnit = { unit, unitConcepts ->
                                                if (unitConcepts.isNotEmpty()) {
                                                    currentTab = AppTab.PRACTICE
                                                    quizViewModel.startQuizForConcepts(
                                                        title = unit.title,
                                                        mode = "TOPIC",
                                                        concepts = unitConcepts,
                                                        questionCount = 5,
                                                        difficulty = null,
                                                    )
                                                } else {
                                                    studyViewModel.teachSyllabusUnit(unit) { newId ->
                                                        activeConceptId = newId
                                                    }
                                                }
                                            },
                                            onToggleCompleted = studyViewModel::toggleSyllabusUnitDone,
                                        )

                                        AppTab.STATS -> StatsScreen(
                                            profile = profile,
                                            concepts = allConcepts,
                                            chapterProgress = chapterProgress,
                                            dailyStats = dailyStats,
                                            recent49Dates = remember { studyViewModel.recentDateKeys(49) },
                                            recent7Dates = remember { studyViewModel.recentDateKeys(7) },
                                            weekdayLabel = studyViewModel::weekdayLabel,
                                            onOpenConcept = { concept -> activeConceptId = concept.id },
                                        )

                                        AppTab.LIBRARY -> LibraryScreen(
                                            profile = profile,
                                            concepts = allConcepts,
                                            currentTheme = cachedPrefs.themeMode,
                                            dynamicAccent = cachedPrefs.dynamicAccent,
                                            narrationEnabled = cachedPrefs.narrationEnabled,
                                            selectedAiModel = preferredAiModel,
                                            dueFlashcardsCount = dueFlashcardsCount,
                                            totalFlashcardsCount = flashcards.size,
                                            onSelectTheme = studyViewModel::setTheme,
                                            onToggleDynamicAccent = studyViewModel::setDynamicAccent,
                                            onToggleNarration = studyViewModel::setNarrationEnabled,
                                            onOpenAiSwitcher = { showAiSwitcher = true },
                                            onOpenFlashcards = { showFlashcards = true },
                                            onOpenConcept = { concept -> activeConceptId = concept.id },
                                            onToggleBookmark = studyViewModel::toggleBookmark,
                                            onSignOut = {
                                                signOutUser(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onSignOutComplete = onSignedOut,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        // Floating Mini-Player + Floating Bottom Navigation Pill
                        if (!showOverlay) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AnimatedVisibility(
                                    visible = showMiniPlayer,
                                    enter = slideInVertically { it } + fadeIn(),
                                    exit = slideOutVertically { it } + fadeOut(),
                                ) {
                                    if (minimizedConcept != null) {
                                        FloatingMiniPlayerBar(
                                            concept = minimizedConcept,
                                            onExpand = { activeConceptId = minimizedConcept.id },
                                            onDismiss = studyViewModel::dismissMiniPlayer,
                                            modifier = Modifier.widthIn(max = 560.dp),
                                        )
                                    }
                                }

                                if (!useRail) {
                                    FloatingBottomNavPill(
                                        currentTab = currentTab,
                                        onSelectTab = { currentTab = it },
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating Banner Toast
                BannerToast(
                    message = banner?.message,
                    isError = banner?.isError ?: false,
                    onDismiss = studyViewModel::dismissBanner,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp),
                )
            }
        }

        if (showAiSwitcher) {
            AiModelSwitcherSheet(
                selectedModel = preferredAiModel,
                fallbackNotice = fallbackNotice,
                onSelect = studyViewModel::setAiModel,
                onDismiss = { showAiSwitcher = false },
            )
        }
    }
}

@Composable
private fun FloatingBottomNavPill(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalQuantaStyle.current
    val pillShape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .shadow(
                elevation = style.floatingElevation,
                shape = pillShape,
                ambientColor = style.glowColor,
                spotColor = style.glowColor,
            ),
        shape = pillShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, style.borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val itemShape = RoundedCornerShape(22.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(itemShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                        .testTag("nav_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
