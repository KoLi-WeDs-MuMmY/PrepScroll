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

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun conceptsCol(uid: String) = userDoc(uid).collection("concepts")
    private fun attemptsCol(uid: String) = userDoc(uid).collection("quizAttempts")
    private fun dailyStatsCol(uid: String) = userDoc(uid).collection("dailyStats")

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

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?,
        defaultTheme: ThemeMode,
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

    suspend fun markConceptCoveredAndReward(
        concept: ConceptLesson,
        profile: UserProfile,
        allConcepts: List<ConceptLesson>,
        attempts: List<QuizAttempt>,
        studySecondsAdded: Long,
    ): Result<Long> {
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

            conceptRef.update(
                mapOf(
                    "watchedProgress" to 100L,
                    "covered" to true,
                    "masteryScore" to concept.masteryScore.coerceAtLeast(if (alreadyCovered) concept.masteryScore else 40L),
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

            incrementDailyStats(
                uid = uid,
                dateKey = today,
                addSeconds = safeSeconds,
                addCovered = if (alreadyCovered) 0L else 1L,
                addSolved = 0L,
                addCorrect = 0L,
                addXp = xpBonus,
            )

            Result.success(xpBonus)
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
    ): Result<Long> {
        var path = "users/unknown/quizAttempts"
        return try {
            val uid = requireUserId()
            val total = questions.size.coerceAtLeast(1)
            var correct = 0
            val conceptScoreMap = mutableMapOf<String, Pair<Int, Int>>()
            val summaries = questions.mapIndexed { idx, q ->
                val chosen = selectedAnswers[idx] ?: -1
                val isRight = chosen == q.correctIndex
                if (isRight) correct++
                val prev = conceptScoreMap[q.conceptId] ?: (0 to 0)
                conceptScoreMap[q.conceptId] = (prev.first + if (isRight) 1 else 0) to (prev.second + 1)
                mapOf(
                    "prompt" to q.prompt.take(180),
                    "subject" to q.subject.name,
                    "correct" to isRight,
                )
            }
            val xpEarned = (correct * 20L) + if (correct == total) 35L else 15L
            val safeSeconds = timeSpentSeconds.coerceIn(5L, 7200L)
            val attemptRef = attemptsCol(uid).document()
            path = attemptRef.path

            val subjects = questions.map { it.subject.name }.distinct().take(10)
            val conceptIds = questions.map { it.conceptId }.filter { it.isNotBlank() }.distinct().take(25)

            attemptRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.ifBlank { "Practice Quiz" }.take(140),
                    "mode" to if (mode == "MIXED") "MIXED" else "TOPIC",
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

            // Update mastery per covered concept tested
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

            val today = todayKey()
            val (newStreak, newLongest) = computeStreak(profile.lastActiveDate, profile.currentStreak, profile.longestStreak, today)
            val fakeAttempt = QuizAttempt(
                id = attemptRef.id,
                userId = uid,
                score = correct.toLong(),
                totalQuestions = total.toLong(),
            )
            val simulatedProfile = profile.copy(
                totalXp = profile.totalXp + xpEarned,
                currentStreak = newStreak,
                longestStreak = newLongest,
            )
            val badges = BadgeCatalog.evaluateNewUnlocks(
                simulatedProfile,
                allConcepts,
                listOf(fakeAttempt) + pastAttempts,
            )

            userDoc(uid).update(
                mapOf(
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
            ).await()

            incrementDailyStats(
                uid = uid,
                dateKey = today,
                addSeconds = safeSeconds,
                addCovered = 0L,
                addSolved = total.toLong(),
                addCorrect = correct.toLong(),
                addXp = xpEarned,
            )

            Result.success(xpEarned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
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
    ) {
        val ref = dailyStatsCol(uid).document(dateKey)
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "studySeconds" to FieldValue.increment(addSeconds),
                    "conceptsCovered" to FieldValue.increment(addCovered),
                    "questionsSolved" to FieldValue.increment(addSolved),
                    "questionsCorrect" to FieldValue.increment(addCorrect),
                    "xpEarned" to FieldValue.increment(addXp),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            ref.set(
                mapOf(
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
            ).await()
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
