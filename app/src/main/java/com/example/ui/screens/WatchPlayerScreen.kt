package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiModelOption
import com.example.data.ConceptChapter
import com.example.data.ConceptLesson
import com.example.data.ConceptType
import com.example.data.DoubtMessage
import com.example.ui.components.AiModelBadgeChip
import com.example.ui.components.DifficultyPill
import com.example.ui.components.ExamTagPill
import com.example.ui.components.QuantaCard
import com.example.ui.components.SubjectPill
import com.example.ui.components.SubjectThumbnailImage
import com.example.ui.components.dotMatrixBackground
import com.example.ui.theme.LocalQuantaStyle
import kotlinx.coroutines.delay
import java.util.Locale

private enum class PlayerPanelTab(val label: String) {
    NOTES("Notes"),
    CHAPTERS("Chapters"),
    DOUBT_AI("Doubt AI"),
}

@Composable
fun WatchPlayerScreen(
    concept: ConceptLesson,
    allConcepts: List<ConceptLesson>,
    narrationEnabled: Boolean,
    selectedAiModel: AiModelOption,
    doubtMessages: List<DoubtMessage>,
    isStreamingDoubt: Boolean,
    isGeneratingNextPart: Boolean,
    onBack: () -> Unit,
    onMinimize: () -> Unit,
    onOpenAiSwitcher: () -> Unit,
    onToggleNarration: (Boolean) -> Unit,
    onChapterChanged: (Int, Int) -> Unit,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onCreateFlashcards: () -> Unit,
    onMarkCovered: (Long) -> Unit,
    onTakeQuiz: () -> Unit,
    onAskDoubt: (String) -> Unit,
    onOpenConcept: (ConceptLesson) -> Unit,
    onGenerateNextPart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val style = LocalQuantaStyle.current
    val chapters = remember(concept.id, concept.chapters) { concept.parsedChapters }
    val safeTotal = chapters.size.coerceAtLeast(1)

    var currentChapterIndex by remember(concept.id) {
        mutableIntStateOf(concept.lastChapterIndex.toInt().coerceIn(0, safeTotal - 1))
    }
    var isPlaying by remember(concept.id) { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var activeTab by remember(concept.id) { mutableStateOf(PlayerPanelTab.NOTES) }
    var doubtInput by remember { mutableStateOf("") }
    var sessionStartMs by remember(concept.id) { mutableLongStateOf(System.currentTimeMillis()) }

    // On-device TextToSpeech narration engine (safely wrapped for devices lacking TTS)
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        runCatching {
            var instance: TextToSpeech? = null
            instance = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching { instance?.language = Locale.US }
                    ttsReady = true
                }
            }
            instance
        }.getOrNull()
    }
    DisposableEffect(tts) {
        onDispose {
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
        }
    }

    LaunchedEffect(currentChapterIndex, isPlaying, narrationEnabled, playbackSpeed, ttsReady) {
        onChapterChanged(currentChapterIndex, safeTotal)
        val chapter = chapters.getOrNull(currentChapterIndex)
        if (isPlaying && chapter != null) {
            if (narrationEnabled && ttsReady) {
                runCatching {
                    tts?.setSpeechRate(playbackSpeed)
                    tts?.speak(
                        "${chapter.title}. ${chapter.narration}",
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "ch_$currentChapterIndex",
                    )
                }
            }
            val baseDelay = ((chapter.narration.length * 52L).coerceIn(5000L, 16000L) / playbackSpeed).toLong()
            delay(baseDelay)
            if (currentChapterIndex < safeTotal - 1) {
                currentChapterIndex += 1
            } else {
                isPlaying = false
            }
        } else {
            runCatching { tts?.stop() }
        }
    }

    val upNext = remember(concept.id, allConcepts) {
        allConcepts.filter { it.id != concept.id }.sortedWith(
            compareByDescending<ConceptLesson> {
                it.seriesName.isNotBlank() && it.seriesName == concept.seriesName
            }.thenByDescending { it.subject == concept.subject }.thenBy { it.covered }
        ).take(8)
    }

    val hasNextSeriesPart = concept.parsedConceptType == ConceptType.SERIES_PART &&
        concept.partNumber < concept.totalParts

    val playerStage: @Composable () -> Unit = {
        InteractiveLectureStage(
            concept = concept,
            chapter = chapters.getOrElse(currentChapterIndex) {
                ConceptChapter(title = concept.title, narration = concept.keyTakeaway)
            },
            chapterIndex = currentChapterIndex,
            totalChapters = safeTotal,
            isPlaying = isPlaying,
            playbackSpeed = playbackSpeed,
            narrationEnabled = narrationEnabled,
            onTogglePlay = { isPlaying = !isPlaying },
            onPrev = { currentChapterIndex = (currentChapterIndex - 1).coerceAtLeast(0) },
            onNext = { currentChapterIndex = (currentChapterIndex + 1).coerceAtMost(safeTotal - 1) },
            onSeek = { idx -> currentChapterIndex = idx.coerceIn(0, safeTotal - 1) },
            onCycleSpeed = {
                playbackSpeed = when (playbackSpeed) {
                    1f -> 1.25f
                    1.25f -> 1.5f
                    1.5f -> 2f
                    else -> 1f
                }
            },
            onToggleNarration = {
                if (narrationEnabled) runCatching { tts?.stop() }
                onToggleNarration(!narrationEnabled)
            },
        )
    }

    val syllabusUnit = remember(concept.id, concept.syllabusUnitId) { concept.resolvedSyllabusUnit }

    val mainDetails: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Title & Badges
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SubjectPill(concept.parsedSubject)
                    ExamTagPill(concept.parsedExamTag)
                    DifficultyPill(concept.parsedDifficulty)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = "Unit ${syllabusUnit.unitNumber}: ${syllabusUnit.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    if (concept.parsedConceptType == ConceptType.SERIES_PART && concept.totalParts > 1L) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "PART ${concept.partNumber} OF ${concept.totalParts}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (concept.covered) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = style.positiveColor.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = "MASTERED ${concept.masteryScore}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = style.positiveColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Text(
                    text = concept.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = concept.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Action strip (YouTube style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        val elapsedSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(30L)
                        onMarkCovered(elapsedSec)
                        sessionStartMs = System.currentTimeMillis()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mark_covered_btn"),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (concept.covered) "Log Revision" else "Mark Covered +${concept.xpReward} XP")
                }

                OutlinedButton(
                    onClick = onTakeQuiz,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("watch_take_quiz_btn"),
                ) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Topic Quiz")
                }

                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.testTag("watch_like_btn"),
                ) {
                    Icon(
                        imageVector = if (concept.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (concept.liked) "Unlike" else "Like",
                        tint = if (concept.liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    )
                }

                IconButton(
                    onClick = onCreateFlashcards,
                    modifier = Modifier.testTag("watch_cards_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Style,
                        contentDescription = "Save formula flashcards",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }

                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("watch_bookmark_btn"),
                ) {
                    Icon(
                        imageVector = if (concept.bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (concept.bookmarked) "Remove bookmark" else "Save",
                        tint = if (concept.bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // Panel Tabs: Notes / Chapters / Doubt AI
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayerPanelTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { activeTab = tab }
                            .testTag("player_tab_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else style.borderColor),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Active Tab Content
            when (activeTab) {
                PlayerPanelTab.NOTES -> NotesPanel(concept)
                PlayerPanelTab.CHAPTERS -> ChaptersTimelinePanel(
                    chapters = chapters,
                    currentIndex = currentChapterIndex,
                    onSelect = { idx -> currentChapterIndex = idx },
                )
                PlayerPanelTab.DOUBT_AI -> DoubtTutorPanel(
                    messages = doubtMessages,
                    isStreaming = isStreamingDoubt,
                    input = doubtInput,
                    onInputChange = { doubtInput = it },
                    onSend = {
                        if (doubtInput.trim().isNotEmpty()) {
                            onAskDoubt(doubtInput.trim())
                            doubtInput = ""
                        }
                    },
                )
            }
        }
    }

    val upNextColumn: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (hasNextSeriesPart) {
                QuantaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_next_part_card"),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    onClick = { if (!isGeneratingNextPart) onGenerateNextPart() },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isGeneratingNextPart) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Continue Series • Part ${concept.partNumber + 1}/${concept.totalParts}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = concept.seriesName.ifBlank { "Next concept in this chapter" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }

            Text(
                text = "Up Next",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )

            upNext.forEach { item ->
                UpNextCompactCard(
                    concept = item,
                    onClick = { onOpenConcept(item) },
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .dotMatrixBackground(),
    ) {
        // Slim top bar with Minimize to Mini-Player & AI model chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("watch_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to feed",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = concept.seriesName.ifBlank { syllabusUnit.title },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            AiModelBadgeChip(
                selectedModel = selectedAiModel,
                onClick = onOpenAiSwitcher,
            )
            IconButton(
                onClick = onMinimize,
                modifier = Modifier.testTag("watch_minimize_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize to mini player",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(1.65f),
                        contentPadding = PaddingValues(bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item { playerStage() }
                        item { mainDetails() }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 40.dp),
                    ) {
                        item { upNextColumn() }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item { playerStage() }
                    item { mainDetails() }
                    item { upNextColumn() }
                }
            }
        }
    }
}

@Composable
private fun InteractiveLectureStage(
    concept: ConceptLesson,
    chapter: ConceptChapter,
    chapterIndex: Int,
    totalChapters: Int,
    isPlaying: Boolean,
    playbackSpeed: Float,
    narrationEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleNarration: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    val subjectAccent = style.subjectColor(concept.parsedSubject)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(style.cardCornerRadius),
            border = BorderStroke(1.dp, subjectAccent.copy(alpha = 0.45f)),
            color = Color(0xFF0A0A0E),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                SubjectThumbnailImage(
                    subject = concept.parsedSubject,
                    contentDescription = "Stage backdrop",
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.68f),
                                0.5f to Color.Black.copy(alpha = 0.78f),
                                1.0f to Color.Black.copy(alpha = 0.92f),
                            )
                        )
                )

                // Top status strip
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = subjectAccent.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, subjectAccent.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = "CH ${chapterIndex + 1}/$totalChapters • ${chapter.visualCue}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onCycleSpeed),
                        ) {
                            Text(
                                text = "${playbackSpeed}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                        IconButton(onClick = onToggleNarration) {
                            Icon(
                                imageVector = if (narrationEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = "Toggle voice narration",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Animated Chapter Slide Content
                AnimatedContent(
                    targetState = chapterIndex to chapter,
                    transitionSpec = {
                        (slideInHorizontally { it / 5 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 5 } + fadeOut())
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 42.dp),
                    label = "chapterSlide",
                ) { (_, activeChapter) ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = activeChapter.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = subjectAccent,
                            fontWeight = FontWeight.Bold,
                        )
                        if (activeChapter.highlightFormula.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, subjectAccent.copy(alpha = 0.5f)),
                            ) {
                                Text(
                                    text = activeChapter.highlightFormula,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                        Text(
                            text = activeChapter.narration,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Bottom playback transport bar
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    IconButton(onClick = onPrev, enabled = chapterIndex > 0) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous chapter",
                            tint = if (chapterIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = subjectAccent,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlay)
                            .testTag("stage_play_pause_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause lesson" else "Play lesson",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    IconButton(onClick = onNext, enabled = chapterIndex < totalChapters - 1) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next chapter",
                            tint = if (chapterIndex < totalChapters - 1) Color.White else Color.White.copy(alpha = 0.35f),
                        )
                    }
                }
            }
        }

        // Chapter scrubber slider
        Slider(
            value = chapterIndex.toFloat(),
            onValueChange = { onSeek(it.toInt()) },
            valueRange = 0f..(totalChapters - 1).coerceAtLeast(1).toFloat(),
            steps = (totalChapters - 2).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = subjectAccent,
                activeTrackColor = subjectAccent,
                inactiveTrackColor = style.borderColor,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
        )
    }
}

@Composable
private fun NotesPanel(concept: ConceptLesson) {
    val style = LocalQuantaStyle.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NoteBox(
            icon = Icons.Rounded.Lightbulb,
            accent = style.positiveColor,
            title = "Core Takeaway",
            body = concept.keyTakeaway,
        )
        NoteBox(
            icon = Icons.Rounded.WarningAmber,
            accent = style.warningColor,
            title = "Exam Trap Examiners Love",
            body = concept.examTrap,
        )
        NoteBox(
            icon = Icons.Rounded.Psychology,
            accent = MaterialTheme.colorScheme.primary,
            title = "Memory Hook",
            body = concept.memoryHook,
        )
        if (concept.formulas.isNotEmpty()) {
            QuantaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Formula Sheet",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                    concept.formulas.forEach { formula ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = formula,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    body: String,
) {
    QuantaCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = accent.copy(alpha = 0.35f),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun ChaptersTimelinePanel(
    chapters: List<ConceptChapter>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chapters.forEachIndexed { idx, ch ->
            val active = idx == currentIndex
            QuantaCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                borderColor = if (active) MaterialTheme.colorScheme.primary else LocalQuantaStyle.current.borderColor,
                onClick = { onSelect(idx) },
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = ch.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = ch.keyBullet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DoubtTutorPanel(
    messages: List<DoubtMessage>,
    isStreaming: Boolean,
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    val style = LocalQuantaStyle.current
    QuantaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Gemini Instant Doubt Tutor",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (messages.isEmpty()) {
                Text(
                    text = "Stuck on a formula or exam trap in this concept? Ask anything and Gemini will reply right here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                messages.forEach { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (msg.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.88f),
                        ) {
                            Text(
                                text = msg.text.ifBlank { if (msg.streaming) "Thinking..." else "" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = { Text("Ask a doubt...", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = style.borderColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("doubt_input"),
                )
                IconButton(
                    onClick = onSend,
                    enabled = !isStreaming && input.trim().isNotEmpty(),
                    modifier = Modifier.testTag("doubt_send_btn"),
                ) {
                    if (isStreaming) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send doubt",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpNextCompactCard(
    concept: ConceptLesson,
    onClick: () -> Unit,
) {
    QuantaCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                SubjectThumbnailImage(
                    subject = concept.parsedSubject,
                    contentDescription = concept.title,
                    modifier = Modifier.fillMaxSize(),
                )
                if (concept.covered) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Covered",
                        tint = LocalQuantaStyle.current.positiveColor,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = concept.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SubjectPill(concept.parsedSubject)
                    Text(
                        text = "${concept.estimatedMinutes}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
