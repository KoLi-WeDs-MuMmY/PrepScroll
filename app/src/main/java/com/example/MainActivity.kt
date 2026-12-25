package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CachedThemePrefs
import com.example.data.GeminiAiRepository
import com.example.data.QuantaRepository
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.configureAppCheck
import com.example.data.signOutUser
import com.example.ui.components.AuthScreen
import com.example.ui.components.BannerToast
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.WatchPlayerScreen
import com.example.ui.theme.QuantaTheme
import com.example.viewmodel.QuizViewModel
import com.example.viewmodel.StudyViewModel
import com.google.firebase.Firebase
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
    STATS("Stats", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    LIBRARY("Library", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE setContent, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val appContext = applicationContext
            val themePrefs = remember { ThemePreferences(appContext) }
            val cachedPrefs by themePrefs.prefsFlow.collectAsStateWithLifecycle(initialValue = CachedThemePrefs())
            val rootScope = rememberCoroutineScope()

            var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            QuantaTheme(
                themeMode = cachedPrefs.themeMode,
                dynamicAccent = cachedPrefs.dynamicAccent,
            ) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        currentTheme = cachedPrefs.themeMode,
                        onSelectTheme = { mode -> rootScope.launch { themePrefs.setTheme(mode) } },
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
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
    val selectedFilter by studyViewModel.selectedFilter.collectAsStateWithLifecycle()
    val isGeneratingFeed by studyViewModel.isGeneratingFeed.collectAsStateWithLifecycle()
    val isGeneratingNextPart by studyViewModel.isGeneratingNextPart.collectAsStateWithLifecycle()
    val banner by studyViewModel.banner.collectAsStateWithLifecycle()
    val doubtMessages by studyViewModel.doubtMessages.collectAsStateWithLifecycle()
    val isStreamingDoubt by studyViewModel.isStreamingDoubt.collectAsStateWithLifecycle()
    val quizSessionState by quizViewModel.sessionState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val allConcepts = (conceptsState as? UiState.Success)?.data.orEmpty()
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
    val dailyStats = (dailyStatsState as? UiState.Success)?.data.orEmpty()

    var currentTab by remember { mutableStateOf(AppTab.FEED) }
    var activeConceptId by remember { mutableStateOf<String?>(null) }

    val activeConcept = remember(activeConceptId, allConcepts) {
        activeConceptId?.let { id -> allConcepts.firstOrNull { it.id == id } }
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

    if (activeConcept == null && currentTab != AppTab.FEED) {
        BackHandler { currentTab = AppTab.FEED }
    }

    val cycleTheme: () -> Unit = {
        val entries = ThemeMode.entries
        val next = entries[(entries.indexOf(cachedPrefs.themeMode) + 1) % entries.size]
        studyViewModel.setTheme(next)
        studyViewModel.showMessage("Theme switched to ${next.label}")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail && activeConcept == null) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail && activeConcept == null) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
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

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (activeConcept != null) {
                            WatchPlayerScreen(
                                concept = activeConcept,
                                allConcepts = allConcepts,
                                narrationEnabled = cachedPrefs.narrationEnabled,
                                doubtMessages = doubtMessages,
                                isStreamingDoubt = isStreamingDoubt,
                                isGeneratingNextPart = isGeneratingNextPart,
                                onBack = { activeConceptId = null },
                                onToggleNarration = studyViewModel::setNarrationEnabled,
                                onChapterChanged = { idx, total ->
                                    studyViewModel.updateWatchProgress(activeConcept, idx, total)
                                },
                                onToggleLike = { studyViewModel.toggleLike(activeConcept) },
                                onToggleBookmark = { studyViewModel.toggleBookmark(activeConcept) },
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
                            )
                        } else {
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "tabTransition",
                            ) { tab ->
                                when (tab) {
                                    AppTab.FEED -> FeedScreen(
                                        conceptsState = conceptsState,
                                        profile = profile,
                                        selectedFilter = selectedFilter,
                                        isGenerating = isGeneratingFeed,
                                        currentTheme = cachedPrefs.themeMode,
                                        onSelectFilter = studyViewModel::setFilter,
                                        onCycleTheme = cycleTheme,
                                        onGenerateFreshDrop = { studyViewModel.generateFreshConceptDrop() },
                                        onRequestCustomTopic = { topic ->
                                            studyViewModel.requestCustomConcept(topic) { newId ->
                                                activeConceptId = newId
                                            }
                                        },
                                        onOpenConcept = { concept -> activeConceptId = concept.id },
                                        onToggleBookmark = studyViewModel::toggleBookmark,
                                    )

                                    AppTab.PRACTICE -> PracticeScreen(
                                        concepts = allConcepts,
                                        attempts = attempts,
                                        sessionState = quizSessionState,
                                        onStartMixedQuiz = { count, diff ->
                                            val covered = allConcepts.filter { it.covered || it.watchedProgress >= 60L }
                                                .sortedBy { it.masteryScore }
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
                                                onSavedXp = { xp ->
                                                    studyViewModel.showMessage("Quiz synced! +$xp XP earned")
                                                },
                                            )
                                        },
                                        onExitQuiz = quizViewModel::exitQuiz,
                                        onGoToFeed = { currentTab = AppTab.FEED },
                                    )

                                    AppTab.STATS -> StatsScreen(
                                        profile = profile,
                                        concepts = allConcepts,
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
                                        onSelectTheme = studyViewModel::setTheme,
                                        onToggleDynamicAccent = studyViewModel::setDynamicAccent,
                                        onToggleNarration = studyViewModel::setNarrationEnabled,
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
                }

                // Floating Banner Toast
                BannerToast(
                    message = banner?.message,
                    isError = banner?.isError ?: false,
                    onDismiss = studyViewModel::dismissBanner,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                )
            }
        }
    }
}
