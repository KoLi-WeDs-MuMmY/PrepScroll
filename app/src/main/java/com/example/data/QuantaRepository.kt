package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class QuizSaveResult(
    val xpEarned: Long,
    val promotedUnits: List<String> = emptyList(),
)

data class ConceptCoveredResult(
    val xpBonus: Long,
    val flashcardsAdded: Int,
    val promotedUnitTitle: String? = null,
    val nextDifficulty: Difficulty? = null,
)

class QuantaRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your study data.")
    }

    private fun dateKey(daysAgo: Int = 0): String {
        val cal = Calendar.getInstance()
        if (daysAgo != 0) cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(cal.time)
    }

    fun todayKey(): String = dateKey(0)
    fun yesterdayKey(): String = dateKey(1)

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun conceptsCol(uid: String) = userDoc(uid).collection("concepts")
    private fun attemptsCol(uid: String) = userDoc(uid).collection("quizAttempts")
    private fun dailyStatsCol(uid: String) = userDoc(uid).collection("dailyStats")
    private fun chapterProgressCol(uid: String) = userDoc(uid).collection("chapterProgress")
    private fun flashcardsCol(uid: String) = userDoc(uid).collection("flashcards")

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeConcepts(): Flow<List<ConceptLesson>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/concepts"
        emitAll(
            conceptsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConceptLesson::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeQuizAttempts(): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/quizAttempts"
        emitAll(
            attemptsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(QuizAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDailyStats(): Flow<List<DailyStat>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/dailyStats"
        emitAll(
            dailyStatsCol(uid)
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DailyStat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChapterProgress(): Flow<List<ChapterProgress>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chapterProgress"
        emitAll(
            chapterProgressCol(uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChapterProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFlashcards(): Flow<List<Flashcard>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/flashcards"
        emitAll(
            flashcardsCol(uid)
                .orderBy("dueAtMillis", Query.Direction.ASCENDING)
                .limit(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Flashcard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?,
        defaultTheme: ThemeMode,
        defaultAiModel: AiModelOption = AiModelOption.HYDROGEN,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.ifBlank { "Learner" }.take(80),
                    "email" to email?.take(160),
                    "photoUrl" to photoUrl?.take(500),
                    "themeMode" to defaultTheme.name,
                    "dynamicAccent" to false,
                    "narrationEnabled" to true,
                    "totalXp" to 0L,
                    "currentStreak" to 0L,
                    "longestStreak" to 0L,
                    "totalStudySeconds" to 0L,
                    "totalQuestionsSolved" to 0L,
                    "totalQuestionsCorrect" to 0L,
                    "conceptsCoveredCount" to 0L,
                    "lastActiveDate" to "",
                    "unlockedBadges" to emptyList<String>(),
                    "preferredAiModel" to defaultAiModel.name,
                    "lastDailyChallengeDate" to "",
                    "dailyChallengeStreak" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        themeMode: ThemeMode? = null,
        dynamicAccent: Boolean? = null,
        narrationEnabled: Boolean? = null,
        preferredAiModel: AiModelOption? = null,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (themeMode != null) updates["themeMode"] = themeMode.name
            if (dynamicAccent != null) updates["dynamicAccent"] = dynamicAccent
            if (narrationEnabled != null) updates["narrationEnabled"] = narrationEnabled
            if (preferredAiModel != null) updates["preferredAiModel"] = preferredAiModel.name
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveGeneratedConcepts(drafts: List<GeneratedConceptDraft>): Result<List<String>> {
        var path = "users/unknown/concepts"
        return try {
            val uid = requireUserId()
            path = "users/$uid/concepts"
            val batch = db.batch()
            val createdIds = mutableListOf<String>()
            drafts.forEach { draft ->
                val ref = conceptsCol(uid).document()
                createdIds.add(ref.id)
                val chapterMaps = draft.chapters.take(12).map { ch ->
                    mapOf(
                        "title" to ch.title.take(80),
                        "visualCue" to ch.visualCue,
                        "narration" to ch.narration.take(900),
                        "highlightFormula" to ch.highlightFormula.take(120),
                        "keyBullet" to ch.keyBullet.take(220),
                    )
                }
                val unitId = draft.syllabusUnitId?.take(64)
                    ?: OfficialSyllabusCatalog.matchUnitForConcept(
                        subject = draft.subject,
                        title = draft.title,
                        subtitle = draft.subtitle,
                        seriesName = draft.seriesName,
                    ).id
                val payload = mapOf(
                    "userId" to uid,
                    "title" to draft.title.ifBlank { "Concept Lesson" }.take(140),
                    "subtitle" to draft.subtitle.take(280),
                    "subject" to draft.subject.name,
                    "examTag" to draft.examTag.name,
                    "conceptType" to draft.conceptType.name,
                    "seriesName" to draft.seriesName.take(120),
                    "partNumber" to draft.partNumber.coerceIn(1, 50).toLong(),
                    "totalParts" to draft.totalParts.coerceIn(1, 50).toLong(),
                    "difficulty" to draft.difficulty.name,
                    "estimatedMinutes" to draft.estimatedMinutes.coerceIn(1, 60).toLong(),
                    "xpReward" to draft.xpReward.coerceIn(10, 500).toLong(),
                    "keyTakeaway" to draft.keyTakeaway.take(600),
                    "examTrap" to draft.examTrap.take(600),
                    "memoryHook" to draft.memoryHook.take(400),
                    "formulas" to draft.formulas.take(15),
                    "chapters" to chapterMaps,
                    "watchedProgress" to 0L,
                    "lastChapterIndex" to 0L,
                    "covered" to false,
                    "liked" to false,
                    "bookmarked" to false,
                    "masteryScore" to 0L,
                    "quizAttemptsCount" to 0L,
                    "sourcePrompt" to draft.sourcePrompt?.take(200),
                    "syllabusUnitId" to unitId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                batch.set(ref, payload)
            }
            batch.commit().await()
            Result.success(createdIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConceptEngagement(
        conceptId: String,
        liked: Boolean? = null,
        bookmarked: Boolean? = null,
        watchedProgress: Int? = null,
        lastChapterIndex: Int? = null,
        covered: Boolean? = null,
    ): Result<Unit> {
        var path = "users/unknown/concepts/$conceptId"
        return try {
            val uid = requireUserId()
            require(conceptId.isNotBlank())
            val ref = conceptsCol(uid).document(conceptId)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (liked != null) updates["liked"] = liked
            if (bookmarked != null) updates["bookmarked"] = bookmarked
            if (watchedProgress != null) updates["watchedProgress"] = watchedProgress.coerceIn(0, 100).toLong()
            if (lastChapterIndex != null) updates["lastChapterIndex"] = lastChapterIndex.coerceIn(0, 20).toLong()
            if (covered != null) updates["covered"] = covered
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleUnitCompleted(
        unit: SyllabusUnit,
        completed: Boolean,
        existing: ChapterProgress?,
    ): Result<Unit> {
        var path = "users/unknown/chapterProgress/${unit.id}"
        return try {
            val uid = requireUserId()
            val ref = chapterProgressCol(uid).document(unit.id)
            path = ref.path
            if (existing != null) {
                ref.update(
                    mapOf(
                        "completed" to completed,
                        "masteryScore" to if (completed) maxOf(existing.masteryScore, 80L) else existing.masteryScore,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "unitId" to unit.id,
                        "subject" to unit.subject.name,
                        "currentDifficulty" to Difficulty.FOUNDATION.name,
                        "masteryScore" to if (completed) 80L else 0L,
                        "coveredTopicTitles" to emptyList<String>(),
                        "quizzesTaken" to 0L,
                        "recentAccuracy" to 0L,
                        "completed" to completed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun upsertChapterProgressInternal(
        uid: String,
        unit: SyllabusUnit,
        addTopicTitle: String?,
        sessionAccuracyPercent: Int?,
        allFlashcards: List<Flashcard>,
    ): AdaptiveLadderOutcome {
        val ref = chapterProgressCol(uid).document(unit.id)
        val snap = ref.get().await()
        val existing = snap.toObject(ChapterProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val prevTopics = existing?.coveredTopicTitles.orEmpty()
        val mergedTopics = if (!addTopicTitle.isNullOrBlank()) {
            (prevTopics + addTopicTitle.take(120)).distinct().take(50)
        } else prevTopics

        val unitCards = allFlashcards.filter { it.unitId == unit.id }
        val avgEase = if (unitCards.isEmpty()) 2.5 else unitCards.map { it.easeFactor }.average()

        val outcome = AdaptiveDifficultyEngine.evaluateUnitUpdate(
            previousDifficulty = existing?.parsedDifficulty ?: Difficulty.FOUNDATION,
            previousMastery = (existing?.masteryScore ?: 0L).toInt(),
            previousQuizzesTaken = (existing?.quizzesTaken ?: 0L).toInt(),
            sessionAccuracyPercent = sessionAccuracyPercent,
            coveredTopicCount = mergedTopics.size,
            averageFlashcardEase = avgEase,
        )

        val quizzesTaken = (existing?.quizzesTaken ?: 0L) + if (sessionAccuracyPercent != null) 1L else 0L
        val recentAccuracy = (sessionAccuracyPercent?.toLong() ?: existing?.recentAccuracy ?: 0L).coerceIn(0L, 100L)
        val isCompleted = (existing?.completed == true) ||
            (outcome.masteryScore >= CurriculumSequencer.UNLOCK_THRESHOLD && quizzesTaken >= 1L)

        if (snap.exists()) {
            ref.update(
                mapOf(
                    "currentDifficulty" to outcome.nextDifficulty.name,
                    "masteryScore" to outcome.masteryScore.toLong(),
                    "coveredTopicTitles" to mergedTopics,
                    "quizzesTaken" to quizzesTaken,
                    "recentAccuracy" to recentAccuracy,
                    "completed" to isCompleted,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "unitId" to unit.id,
                    "subject" to unit.subject.name,
                    "currentDifficulty" to outcome.nextDifficulty.name,
                    "masteryScore" to outcome.masteryScore.toLong(),
                    "coveredTopicTitles" to mergedTopics,
                    "quizzesTaken" to quizzesTaken,
                    "recentAccuracy" to recentAccuracy,
                    "completed" to isCompleted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        return outcome
    }

    suspend fun seedFlashcardsForConcept(
        concept: ConceptLesson,
        existingCards: List<Flashcard>,
    ): Result<Int> {
        var path = "users/unknown/flashcards"
        return try {
            val uid = requireUserId()
            val unit = concept.resolvedSyllabusUnit
            val existingIds = existingCards.map { it.id }.toSet()
            val now = System.currentTimeMillis()
            val candidates = buildList {
                val mainFormula = concept.formulas.firstOrNull().orEmpty()
                if (mainFormula.isNotBlank()) {
                    add(
                        Triple(
                            "${concept.id}_f1",
                            "Recall the key formula for ${concept.title}",
                            mainFormula to (concept.keyTakeaway.ifBlank { concept.subtitle }),
                        )
                    )
                }
                add(
                    Triple(
                        "${concept.id}_c1",
                        "Core idea: ${concept.title}",
                        mainFormula to (concept.keyTakeaway.ifBlank { concept.subtitle }).plus(
                            if (concept.memoryHook.isNotBlank()) "\nHook: ${concept.memoryHook}" else ""
                        ),
                    )
                )
                if (concept.examTrap.isNotBlank()) {
                    add(
                        Triple(
                            "${concept.id}_t1",
                            "Avoid this JEE/NEET trap in ${concept.title}",
                            concept.formulas.getOrNull(1).orEmpty() to concept.examTrap,
                        )
                    )
                }
            }.filter { it.first !in existingIds }.take(3)

            if (candidates.isEmpty()) return Result.success(0)

            val batch = db.batch()
            candidates.forEachIndexed { index, (docId, prompt, formulaAndBack) ->
                val ref = flashcardsCol(uid).document(docId)
                path = ref.path
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "conceptId" to concept.id,
                        "unitId" to unit.id,
                        "subject" to concept.parsedSubject.name,
                        "frontPrompt" to prompt.take(280),
                        "formula" to formulaAndBack.first.take(240),
                        "backAnswer" to formulaAndBack.second.ifBlank { concept.subtitle }.take(600),
                        "examTrap" to concept.examTrap.take(400),
                        "intervalDays" to 0L,
                        "easeFactor" to 2.5,
                        "repetitions" to 0L,
                        "dueAtMillis" to (now + index * 1000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(candidates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewFlashcard(
        card: Flashcard,
        rating: FlashcardRating,
    ): Result<FlashcardScheduleResult> {
        var path = "users/unknown/flashcards/${card.id}"
        return try {
            val uid = requireUserId()
            val ref = flashcardsCol(uid).document(card.id)
            path = ref.path
            val scheduled = AdaptiveDifficultyEngine.sm2Schedule(card, rating)
            ref.update(
                mapOf(
                    "intervalDays" to scheduled.intervalDays.toLong(),
                    "easeFactor" to scheduled.easeFactor,
                    "repetitions" to scheduled.repetitions.toLong(),
                    "dueAtMillis" to scheduled.dueAtMillis,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(scheduled)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markConceptCoveredAndReward(
        concept: ConceptLesson,
        profile: UserProfile,
        allConcepts: List<ConceptLesson>,
        attempts: List<QuizAttempt>,
        allFlashcards: List<Flashcard>,
        studySecondsAdded: Long,
    ): Result<ConceptCoveredResult> {
        var path = "users/unknown/concepts/${concept.id}"
        return try {
            val uid = requireUserId()
            val conceptRef = conceptsCol(uid).document(concept.id)
            path = conceptRef.path
            val alreadyCovered = concept.covered
            val xpBonus = if (alreadyCovered) 10L else concept.xpReward.coerceIn(10L, 500L)
            val safeSeconds = studySecondsAdded.coerceIn(15L, 3600L)

            val today = todayKey()
            val (newStreak, newLongest) = computeStreak(profile.lastActiveDate, profile.currentStreak, profile.longestStreak, today)

            val updatedConcepts = allConcepts.map { if (it.id == concept.id) it.copy(covered = true) else it }
            val newCoveredCount = updatedConcepts.count { it.covered }.toLong()
            val simulatedProfile = profile.copy(
                totalXp = profile.totalXp + xpBonus,
                currentStreak = newStreak,
                longestStreak = newLongest,
                conceptsCoveredCount = newCoveredCount,
            )
            val badges = BadgeCatalog.evaluateNewUnlocks(simulatedProfile, updatedConcepts, attempts)
            val unit = concept.resolvedSyllabusUnit

            conceptRef.update(
                mapOf(
                    "watchedProgress" to 100L,
                    "covered" to true,
                    "masteryScore" to concept.masteryScore.coerceAtLeast(if (alreadyCovered) concept.masteryScore else 40L),
                    "syllabusUnitId" to unit.id,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            userDoc(uid).update(
                mapOf(
                    "totalXp" to FieldValue.increment(xpBonus),
                    "totalStudySeconds" to FieldValue.increment(safeSeconds),
                    "conceptsCoveredCount" to newCoveredCount,
                    "currentStreak" to newStreak,
                    "longestStreak" to newLongest,
                    "lastActiveDate" to today,
                    "unlockedBadges" to badges,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val ladderOutcome = upsertChapterProgressInternal(
                uid = uid,
                unit = unit,
                addTopicTitle = concept.title,
                sessionAccuracyPercent = null,
                allFlashcards = allFlashcards,
            )

            val cardsAdded = seedFlashcardsForConcept(concept, allFlashcards).getOrDefault(0)

            incrementDailyStats(
                uid = uid,
                dateKey = today,
                addSeconds = safeSeconds,
                addCovered = if (alreadyCovered) 0L else 1L,
                addSolved = 0L,
                addCorrect = 0L,
                addXp = xpBonus,
                addStudiedConceptIds = listOf(concept.id),
            )

            Result.success(
                ConceptCoveredResult(
                    xpBonus = xpBonus,
                    flashcardsAdded = cardsAdded,
                    promotedUnitTitle = if (ladderOutcome.promoted) unit.title else null,
                    nextDifficulty = if (ladderOutcome.promoted) ladderOutcome.nextDifficulty else null,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordQuizAttempt(
        title: String,
        mode: String,
        difficulty: String,
        questions: List<QuizQuestion>,
        selectedAnswers: Map<Int, Int>,
        timeSpentSeconds: Long,
        profile: UserProfile,
        allConcepts: List<ConceptLesson>,
        pastAttempts: List<QuizAttempt>,
        allFlashcards: List<Flashcard>,
    ): Result<QuizSaveResult> {
        var path = "users/unknown/quizAttempts"
        return try {
            val uid = requireUserId()
            val normalizedMode = when (mode.uppercase()) {
                "MIXED" -> "MIXED"
                "DAILY" -> "DAILY"
                "RECAP" -> "RECAP"
                else -> "TOPIC"
            }
            val total = questions.size.coerceAtLeast(1)
            var correct = 0
            val conceptScoreMap = mutableMapOf<String, Pair<Int, Int>>()
            val unitScoreMap = mutableMapOf<String, Pair<SyllabusUnit, Pair<Int, Int>>>()
            val summaries = questions.mapIndexed { idx, q ->
                val chosen = selectedAnswers[idx] ?: -1
                val isRight = chosen == q.correctIndex
                if (isRight) correct++
                if (q.conceptId.isNotBlank()) {
                    val prev = conceptScoreMap[q.conceptId] ?: (0 to 0)
                    conceptScoreMap[q.conceptId] = (prev.first + if (isRight) 1 else 0) to (prev.second + 1)
                }
                val unit = allConcepts.firstOrNull { it.id == q.conceptId }?.resolvedSyllabusUnit
                    ?: OfficialSyllabusCatalog.matchUnitForConcept(q.subject, q.conceptTitle)
                val prevUnit = unitScoreMap[unit.id]?.second ?: (0 to 0)
                unitScoreMap[unit.id] = unit to ((prevUnit.first + if (isRight) 1 else 0) to (prevUnit.second + 1))

                mapOf(
                    "prompt" to q.prompt.take(180),
                    "subject" to q.subject.name,
                    "correct" to isRight,
                    "conceptId" to q.conceptId.take(128),
                    "conceptTitle" to q.conceptTitle.take(120),
                )
            }
            val dailyBonus = if (normalizedMode == "DAILY") 40L else 0L
            val xpEarned = (correct * 20L) + (if (correct == total) 35L else 15L) + dailyBonus
            val safeSeconds = timeSpentSeconds.coerceIn(5L, 7200L)
            val attemptRef = attemptsCol(uid).document()
            path = attemptRef.path

            val subjects = questions.map { it.subject.name }.distinct().take(10)
            val conceptIds = questions.map { it.conceptId }.filter { it.isNotBlank() }.distinct().take(25)

            attemptRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.ifBlank { "Practice Quiz" }.take(140),
                    "mode" to normalizedMode,
                    "subjects" to subjects,
                    "conceptIds" to conceptIds,
                    "difficulty" to difficulty,
                    "score" to correct.toLong(),
                    "totalQuestions" to total.toLong(),
                    "xpEarned" to xpEarned,
                    "timeSpentSeconds" to safeSeconds,
                    "questionSummaries" to summaries.take(25),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            conceptScoreMap.forEach { (cId, pair) ->
                val existing = allConcepts.firstOrNull { it.id == cId } ?: return@forEach
                val sessionPct = (pair.first * 100) / pair.second.coerceAtLeast(1)
                val blended = if (existing.quizAttemptsCount == 0L) {
                    sessionPct.toLong()
                } else {
                    ((existing.masteryScore * 0.55) + (sessionPct * 0.45)).toLong()
                }.coerceIn(0L, 100L)
                conceptsCol(uid).document(cId).update(
                    mapOf(
                        "masteryScore" to blended,
                        "quizAttemptsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val promotedUnits = mutableListOf<String>()
            unitScoreMap.values.forEach { (unit, pair) ->
                val pct = (pair.first * 100) / pair.second.coerceAtLeast(1)
                val outcome = upsertChapterProgressInternal(
                    uid = uid,
                    unit = unit,
                    addTopicTitle = null,
                    sessionAccuracyPercent = pct,
                    allFlashcards = allFlashcards,
                )
                if (outcome.promoted) {
                    promotedUnits.add("${unit.title} → ${outcome.nextDifficulty.label}")
                }
            }

            val today = todayKey()
            val (newStreak, newLongest) = computeStreak(profile.lastActiveDate, profile.currentStreak, profile.longestStreak, today)
            val newDailyStreak = if (normalizedMode == "DAILY") {
                val prevDate = profile.lastDailyChallengeDate.orEmpty()
                val prevCount = profile.safeDailyChallengeStreak
                when {
                    prevDate == today -> prevCount.coerceAtLeast(1L)
                    prevDate == dateKey(1) -> prevCount + 1L
                    else -> 1L
                }
            } else profile.safeDailyChallengeStreak

            val fakeAttempt = QuizAttempt(
                id = attemptRef.id,
                userId = uid,
                mode = normalizedMode,
                score = correct.toLong(),
                totalQuestions = total.toLong(),
            )
            val simulatedProfile = profile.copy(
                totalXp = profile.totalXp + xpEarned,
                currentStreak = newStreak,
                longestStreak = newLongest,
                dailyChallengeStreak = newDailyStreak,
            )
            val badges = BadgeCatalog.evaluateNewUnlocks(
                simulatedProfile,
                allConcepts,
                listOf(fakeAttempt) + pastAttempts,
            )

            val userUpdates = mutableMapOf<String, Any>(
                "totalXp" to FieldValue.increment(xpEarned),
                "totalStudySeconds" to FieldValue.increment(safeSeconds),
                "totalQuestionsSolved" to FieldValue.increment(total.toLong()),
                "totalQuestionsCorrect" to FieldValue.increment(correct.toLong()),
                "currentStreak" to newStreak,
                "longestStreak" to newLongest,
                "lastActiveDate" to today,
                "unlockedBadges" to badges,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (normalizedMode == "DAILY") {
                userUpdates["lastDailyChallengeDate"] = today
                userUpdates["dailyChallengeStreak"] = newDailyStreak
            }
            userDoc(uid).update(userUpdates).await()

            incrementDailyStats(
                uid = uid,
                dateKey = today,
                addSeconds = safeSeconds,
                addCovered = 0L,
                addSolved = total.toLong(),
                addCorrect = correct.toLong(),
                addXp = xpEarned,
                addStudiedConceptIds = conceptIds,
            )

            Result.success(QuizSaveResult(xpEarned = xpEarned, promotedUnits = promotedUnits))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordStudiedConceptToday(conceptId: String): Result<Unit> {
        var path = "users/unknown/dailyStats"
        return try {
            val uid = requireUserId()
            if (conceptId.isBlank()) return Result.success(Unit)
            val today = todayKey()
            path = dailyStatsCol(uid).document(today).path
            incrementDailyStats(
                uid = uid,
                dateKey = today,
                addSeconds = 0L,
                addCovered = 0L,
                addSolved = 0L,
                addCorrect = 0L,
                addXp = 0L,
                addStudiedConceptIds = listOf(conceptId),
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    private suspend fun incrementDailyStats(
        uid: String,
        dateKey: String,
        addSeconds: Long,
        addCovered: Long,
        addSolved: Long,
        addCorrect: Long,
        addXp: Long,
        addStudiedConceptIds: List<String> = emptyList(),
    ) {
        val ref = dailyStatsCol(uid).document(dateKey)
        val snap = ref.get().await()
        if (snap.exists()) {
            val existingIds = (snap.get("studiedConceptIds") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            val mergedIds = (existingIds + addStudiedConceptIds.filter { it.isNotBlank() })
                .distinct()
                .take(50)
            val updates = mutableMapOf<String, Any>(
                "studySeconds" to FieldValue.increment(addSeconds),
                "conceptsCovered" to FieldValue.increment(addCovered),
                "questionsSolved" to FieldValue.increment(addSolved),
                "questionsCorrect" to FieldValue.increment(addCorrect),
                "xpEarned" to FieldValue.increment(addXp),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (addStudiedConceptIds.isNotEmpty() || existingIds.isNotEmpty()) {
                updates["studiedConceptIds"] = mergedIds
            }
            ref.update(updates).await()
        } else {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "dateKey" to dateKey,
                "studySeconds" to addSeconds,
                "conceptsCovered" to addCovered,
                "questionsSolved" to addSolved,
                "questionsCorrect" to addCorrect,
                "xpEarned" to addXp,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (addStudiedConceptIds.isNotEmpty()) {
                payload["studiedConceptIds"] = addStudiedConceptIds.filter { it.isNotBlank() }.distinct().take(50)
            }
            ref.set(payload).await()
        }
    }

    private fun computeStreak(
        lastActiveDate: String,
        currentStreak: Long,
        longestStreak: Long,
        today: String,
    ): Pair<Long, Long> {
        if (lastActiveDate == today) return currentStreak.coerceAtLeast(1L) to longestStreak.coerceAtLeast(currentStreak.coerceAtLeast(1L))
        val yesterday = dateKey(1)
        val next = if (lastActiveDate == yesterday) currentStreak + 1L else 1L
        val nextLongest = maxOf(longestStreak, next)
        return next to nextLongest
    }

    fun recentDateKeys(days: Int): List<String> =
        (days - 1 downTo 0).map { dateKey(it) }

    fun shortWeekdayLabel(dateKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: Date()
            SimpleDateFormat("EE", Locale.US).format(parsed).take(2)
        } catch (_: Exception) {
            dateKey.takeLast(2)
        }
    }
}
