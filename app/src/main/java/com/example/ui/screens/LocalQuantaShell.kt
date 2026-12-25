package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AiModelOption
import com.example.data.CachedThemePrefs
import com.example.data.Flashcard
import com.example.data.FlashcardRating
import com.example.data.LocalStudyStore
import com.example.data.OfficialSyllabusCatalog
import com.example.data.Subject
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.components.AiModelBadgeChip
import com.example.ui.components.AiModelSwitcherSheet
import com.example.ui.components.BannerToast
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuantaCard
import com.example.ui.components.SubjectPill
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.LocalQuantaStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LocalTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    ROADMAP("Roadmap", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    CARDS("Cards", Icons.Filled.Style, Icons.Outlined.Style),
    SETUP("Setup", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@Composable
fun LocalQuantaShell(
    cachedPrefs: CachedThemePrefs,
    themePreferences: ThemePreferences,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { LocalStudyStore(context.applicationContext) }
    val chapterProgress by store.chapterProgress.collectAsStateWithLifecycle()
    val flashcards by store.flashcards.collectAsStateWithLifecycle()

    LaunchedEffect(store) {
        store.load()
    }

    var currentTab by remember { mutableStateOf(LocalTab.ROADMAP) }
    var showCloudSheet by remember { mutableStateOf(false) }
    var showAiSwitcher by remember { mutableStateOf(false) }
    var showAddCardDialog by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3200L)
            toastMessage = null
        }
    }

    if (currentTab != LocalTab.ROADMAP) {
        BackHandler { currentTab = LocalTab.ROADMAP }
    }

    val cycleTheme: () -> Unit = {
        val entries = ThemeMode.entries
        val next = entries[(entries.indexOf(cachedPrefs.themeMode) + 1) % entries.size]
        scope.launch { themePreferences.setTheme(next) }
        toastMessage = "Theme switched to ${next.label}"
    }

    val completedCount = remember(chapterProgress) { chapterProgress.count { it.completed } }
    val totalUnits = OfficialSyllabusCatalog.allUnits.size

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
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            LocalTab.entries.forEach { tab ->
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
                                    modifier = Modifier.testTag("local_rail_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "localTabTransition",
                        ) { tab ->
                            when (tab) {
                                LocalTab.ROADMAP -> Column(modifier = Modifier.fillMaxSize()) {
                                    LocalModeHeaderBar(
                                        currentTheme = cachedPrefs.themeMode,
                                        selectedAiModel = cachedPrefs.preferredAiModel,
                                        onCycleTheme = cycleTheme,
                                        onOpenAiSwitcher = { showAiSwitcher = true },
                                        onOpenCloudSetup = { showCloudSheet = true },
                                    )
                                    RoadmapScreen(
                                        chapterProgress = chapterProgress,
                                        concepts = emptyList(),
                                        generatingUnitId = null,
                                        onTeachUnit = { showCloudSheet = true },
                                        onQuizUnit = { _, _ -> showCloudSheet = true },
                                        onToggleCompleted = { unit, done ->
                                            scope.launch {
                                                store.toggleUnitCompleted(unit, done)
                                                toastMessage = if (done) {
                                                    "Saved locally: ${unit.title}"
                                                } else {
                                                    "Reopened: ${unit.title}"
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                LocalTab.CARDS -> LocalFlashcardsTab(
                                    flashcards = flashcards,
                                    onAddCard = { showAddCardDialog = true },
                                    onReviewCard = { card, rating ->
                                        scope.launch {
                                            val result = store.reviewFlashcard(card, rating)
                                            val label = if (result.intervalDays == 0) "due in 10m" else "next in ${result.intervalDays}d"
                                            toastMessage = "${rating.label} • $label"
                                        }
                                    },
                                )

                                LocalTab.SETUP -> LocalSetupTab(
                                    currentTheme = cachedPrefs.themeMode,
                                    dynamicAccent = cachedPrefs.dynamicAccent,
                                    narrationEnabled = cachedPrefs.narrationEnabled,
                                    selectedAiModel = cachedPrefs.preferredAiModel,
                                    completedUnits = completedCount,
                                    totalUnits = totalUnits,
                                    flashcardsCount = flashcards.size,
                                    onSelectTheme = { mode ->
                                        scope.launch { themePreferences.setTheme(mode) }
                                    },
                                    onToggleDynamicAccent = { enabled ->
                                        scope.launch { themePreferences.setDynamicAccent(enabled) }
                                    },
                                    onToggleNarration = { enabled ->
                                        scope.launch { themePreferences.setNarrationEnabled(enabled) }
                                    },
                                    onOpenAiSwitcher = { showAiSwitcher = true },
                                    onCopied = { label -> toastMessage = "Copied $label" },
                                )
                            }
                        }

                        if (!useRail) {
                            LocalFloatingNavPill(
                                currentTab = currentTab,
                                onSelectTab = { currentTab = it },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                }

                BannerToast(
                    message = toastMessage,
                    isError = false,
                    onDismiss = { toastMessage = null },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp),
                )
            }
        }
    }

    if (showAiSwitcher) {
        AiModelSwitcherSheet(
            selectedModel = cachedPrefs.preferredAiModel,
            fallbackNotice = "Preference saved locally; Gemini activates once Firebase config is added.",
            onSelect = { option ->
                scope.launch { themePreferences.setPreferredAiModel(option) }
                toastMessage = "Preferred AI set to Gemini ${option.label}"
            },
            onDismiss = { showAiSwitcher = false },
        )
    }

    if (showCloudSheet) {
        CloudSetupSheet(
            onCopied = { label -> toastMessage = "Copied $label" },
            onDismiss = { showCloudSheet = false },
        )
    }

    if (showAddCardDialog) {
        AddFlashcardDialog(
            onSave = { subject, prompt, formula, answer, trap ->
                scope.launch {
                    store.addFlashcard(subject, prompt, formula, answer, trap)
                    toastMessage = "Formula card saved"
                }
                showAddCardDialog = false
            },
            onDismiss = { showAddCardDialog = false },
        )
    }
}

@Composable
private fun LocalModeHeaderBar(
    currentTheme: ThemeMode,
    selectedAiModel: AiModelOption,
    onCycleTheme: () -> Unit,
    onOpenAiSwitcher: () -> Unit,
    onOpenCloudSetup: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(34.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, style.borderColor),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_quanta_emblem_clean),
                    contentDescription = "Quanta logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "QUANTA",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Local Mode • ${currentTheme.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AiModelBadgeChip(
                selectedModel = selectedAiModel,
                onClick = onOpenAiSwitcher,
            )
            IconButton(
                onClick = onCycleTheme,
                modifier = Modifier.testTag("local_theme_cycle_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = "Switch visual theme",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenCloudSetup)
                .testTag("local_cloud_banner_btn"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Roadmap & Cards work offline. Tap to connect Gemini AI & Cloud Sync.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LocalFlashcardsTab(
    flashcards: List<Flashcard>,
    onAddCard: () -> Unit,
    onReviewCard: (Flashcard, FlashcardRating) -> Unit,
) {
    val style = LocalQuantaStyle.current
    val density = LocalDensity.current.density
    var selectedSubject by remember { mutableStateOf<Subject?>(null) }
    var isFlipped by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val filtered = remember(flashcards, selectedSubject) {
        if (selectedSubject == null) flashcards else flashcards.filter { it.parsedSubject == selectedSubject }
    }
    val dueCards = remember(filtered, now) { filtered.filter { it.isDue(now) } }
    val activeCard = dueCards.firstOrNull() ?: filtered.firstOrNull()

    val flipAngle by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "localCardFlip",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotMatrixBackground(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Formula Flashcards",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${dueCards.size} due now • ${filtered.size} saved locally (SM-2)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onAddCard,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("local_add_card_top_btn"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Card")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedSubject == null,
                    onClick = {
                        selectedSubject = null
                        isFlipped = false
                    },
                    label = { Text("All (${flashcards.size})") },
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
                Subject.entries.forEach { subj ->
                    val count = flashcards.count { it.parsedSubject == subj }
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = {
                            selectedSubject = subj
                            isFlipped = false
                        },
                        label = { Text("${subj.shortLabel} ($count)") },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = style.subjectColor(subj),
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 520.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStateCard(
                        title = "Start your formula deck",
                        description = "Add formulas, reactions, or NCERT definitions to review with SM-2 spaced repetition right on your device.",
                        actionLabel = "Add First Card",
                        onAction = onAddCard,
                        icon = Icons.Rounded.Add,
                    )
                }
            } else if (activeCard != null) {
                val accent = style.subjectColor(activeCard.parsedSubject)
                val cardProgress = ((filtered.size - dueCards.size).toFloat() / filtered.size.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { cardProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = style.positiveColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )

                    val shape = RoundedCornerShape(26.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .graphicsLayer {
                                rotationY = flipAngle
                                cameraDistance = 14f * density
                            }
                            .shadow(
                                elevation = style.floatingElevation,
                                shape = shape,
                                ambientColor = accent.copy(alpha = 0.3f),
                                spotColor = accent.copy(alpha = 0.3f),
                            )
                            .clip(shape)
                            .clickable { isFlipped = !isFlipped }
                            .testTag("local_flashcard_surface"),
                        shape = shape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f)),
                    ) {
                        if (flipAngle <= 90f) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                SubjectPill(activeCard.parsedSubject)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = activeCard.frontPrompt,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Tap to flip",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { rotationY = 180f }
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                SubjectPill(activeCard.parsedSubject)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (activeCard.formula.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = accent.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                        ) {
                                            Text(
                                                text = activeCard.formula,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = accent,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = activeCard.backAnswer,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (activeCard.examTrap.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = style.warningColor.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, style.warningColor.copy(alpha = 0.45f)),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.WarningAmber,
                                                    contentDescription = null,
                                                    tint = style.warningColor,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = activeCard.examTrap,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "Rate your recall",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (isFlipped) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FlashcardRating.entries.forEach { rating ->
                                val tint = when (rating) {
                                    FlashcardRating.AGAIN -> MaterialTheme.colorScheme.error
                                    FlashcardRating.HARD -> style.warningColor
                                    FlashcardRating.GOOD -> style.positiveColor
                                    FlashcardRating.EASY -> MaterialTheme.colorScheme.primary
                                }
                                QuantaCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("local_rate_${rating.name.lowercase()}"),
                                    containerColor = tint.copy(alpha = if (style.isDark) 0.18f else 0.12f),
                                    borderColor = tint.copy(alpha = 0.5f),
                                    onClick = {
                                        onReviewCard(activeCard, rating)
                                        isFlipped = false
                                    },
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(58.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = rating.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tint,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = rating.hint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = { isFlipped = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("local_reveal_btn"),
                        ) {
                            Text("Show Answer", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalSetupTab(
    currentTheme: ThemeMode,
    dynamicAccent: Boolean,
    narrationEnabled: Boolean,
    selectedAiModel: AiModelOption,
    completedUnits: Int,
    totalUnits: Int,
    flashcardsCount: Int,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDynamicAccent: (Boolean) -> Unit,
    onToggleNarration: (Boolean) -> Unit,
    onOpenAiSwitcher: () -> Unit,
    onCopied: (String) -> Unit,
) {
    val style = LocalQuantaStyle.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotMatrixBackground(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Settings & Cloud Setup",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "$completedUnits / $totalUnits units done • $flashcardsCount local cards",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            CloudSetupCardContent(onCopied = onCopied)
        }

        item {
            QuantaCard(
                modifier = Modifier.fillMaxWidth(),
                elevationOverride = style.cardElevation + 3.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Visual Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = mode == currentTheme
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectTheme(mode) }
                                    .testTag("local_theme_${mode.name.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label.split(" ").first(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dynamic Wallpaper Accent",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Blend system colors on Android 12+",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = dynamicAccent, onCheckedChange = onToggleDynamicAccent)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voice Narration Default",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Auto-read lesson chapters aloud",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = narrationEnabled, onCheckedChange = onToggleNarration)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenAiSwitcher)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preferred AI Engine",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Gemini ${selectedAiModel.label} (activates with Cloud)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Choose AI model",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudSetupCardContent(
    onCopied: (String) -> Unit,
) {
    val style = LocalQuantaStyle.current
    val clipboard = LocalClipboardManager.current
    QuantaCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        elevationOverride = style.floatingElevation,
        glowColor = style.glowColor,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enable Gemini AI & Cloud Sync",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Add GOOGLE_SERVICES_JSON_BASE64 in GitHub Secrets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "1. Export your project ZIP from AI Studio (or open Firebase Console) and grab app/google-services.json.\n2. Open GitHub → Repo → Settings → Secrets and variables → Actions → New repository secret.\n3. Name it GOOGLE_SERVICES_JSON_BASE64 and paste the file's contents (raw JSON or base64 both work).\n4. Re-run the GitHub Actions workflow and install the new APK.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            CopyRow(
                label = "Secret Name",
                value = "GOOGLE_SERVICES_JSON_BASE64",
                onCopy = {
                    clipboard.setText(AnnotatedString("GOOGLE_SERVICES_JSON_BASE64"))
                    onCopied("secret name")
                },
            )
            CopyRow(
                label = "Firebase Project ID",
                value = "gen-lang-client-0080403431",
                onCopy = {
                    clipboard.setText(AnnotatedString("gen-lang-client-0080403431"))
                    onCopied("project ID")
                },
            )
            CopyRow(
                label = "Android Package",
                value = "com.aistudio.quanta.xrmkqv",
                onCopy = {
                    clipboard.setText(AnnotatedString("com.aistudio.quanta.xrmkqv"))
                    onCopied("package name")
                },
            )
        }
    }
}

@Composable
private fun CopyRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloudSetupSheet(
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CloudSetupCardContent(onCopied = onCopied)
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Continue in Local Mode", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AddFlashcardDialog(
    onSave: (Subject, String, String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var subject by remember { mutableStateOf(Subject.PHYSICS) }
    var prompt by remember { mutableStateOf("") }
    var formula by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var trap by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Formula Card") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Subject.entries.forEach { subj ->
                        FilterChip(
                            selected = subject == subj,
                            onClick = { subject = subj },
                            label = { Text(subj.shortLabel) },
                        )
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Question / Prompt") },
                    singleLine = false,
                    maxLines = 2,
                )
                OutlinedTextField(
                    value = formula,
                    onValueChange = { formula = it },
                    label = { Text("Formula (optional)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text("Answer / Explanation") },
                    singleLine = false,
                    maxLines = 3,
                )
                OutlinedTextField(
                    value = trap,
                    onValueChange = { trap = it },
                    label = { Text("Exam Trap (optional)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = prompt.isNotBlank() && (answer.isNotBlank() || formula.isNotBlank()),
                onClick = { onSave(subject, prompt, formula, answer, trap) },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun LocalFloatingNavPill(
    currentTab: LocalTab,
    onSelectTab: (LocalTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalQuantaStyle.current
    val pillShape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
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
            LocalTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp)
                        .testTag("local_nav_${tab.name.lowercase()}"),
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
