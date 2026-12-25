const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProfile(uid) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    email: "aarav@example.com",
    themeMode: "AMOLED_VOID",
    dynamicAccent: false,
    narrationEnabled: true,
    totalXp: 120,
    currentStreak: 3,
    longestStreak: 5,
    totalStudySeconds: 900,
    totalQuestionsSolved: 10,
    totalQuestionsCorrect: 8,
    conceptsCoveredCount: 2,
    lastActiveDate: "2026-12-24",
    unlockedBadges: ["first_spark"],
    createdAt: past,
    updatedAt: past,
  };
}

function validConcept(uid) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Gauss's Law & Spherical Shells",
    subtitle: "Why electric field inside a hollow charged sphere is zero.",
    subject: "PHYSICS",
    examTag: "BOTH",
    conceptType: "SERIES_PART",
    seriesName: "Electrostatics Mastery",
    partNumber: 1,
    totalParts: 4,
    difficulty: "MODERATE",
    estimatedMinutes: 4,
    xpReward: 50,
    keyTakeaway: "Electric flux depends solely on enclosed charge.",
    examTrap: "Do not confuse zero field inside with zero potential inside.",
    memoryHook: "Shell shields inside, acts like a point outside.",
    formulas: ["E * A = q_in / epsilon_0"],
    chapters: [
      {
        title: "The Hook",
        visualCue: "WAVE",
        narration: "Imagine stepping inside a charged metal cage.",
        highlightFormula: "q_in = 0",
        keyBullet: "Net flux vanishes.",
      },
    ],
    watchedProgress: 25,
    lastChapterIndex: 0,
    covered: false,
    liked: false,
    bookmarked: false,
    masteryScore: 0,
    quizAttemptsCount: 0,
    createdAt: past,
    updatedAt: past,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any Quanta path", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("concepts").get());
});

test("Owner can create, read, and partially update profile; rejects ghost fields & future timestamps", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(ref.set(validUserProfile(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(ref.update({
    themeMode: "WARM_PAPER",
    totalXp: 170,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Reject ghost field
  await assertFails(ref.update({
    admin: true,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Reject future timestamp
  await assertFails(ref.update({
    updatedAt: new Date(Date.now() + 60000),
  }));

  // Reject impossible accuracy (correct > solved)
  await assertFails(ref.update({
    totalQuestionsCorrect: 99,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Reject immutable createdAt modification
  await assertFails(ref.update({
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));
});

test("Cross-user access is strictly blocked across profile and subcollections", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("concepts").doc("c_1").set(validConcept(ALICE_UID))
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("concepts").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("concepts").doc("c_1").update({
    liked: true,
    updatedAt: new Date(Date.now() - 1000),
  }));
});

test("Concepts allow valid create, list, engagement update; reject @DocumentId field and invalid subject", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const concepts = alice.collection("users").doc(ALICE_UID).collection("concepts");

  await assertSucceeds(concepts.doc("gauss_1").set(validConcept(ALICE_UID)));
  await assertSucceeds(concepts.get());
  await assertSucceeds(concepts.doc("gauss_1").update({
    watchedProgress: 100,
    covered: true,
    liked: true,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Reject @DocumentId 'id' inside payload
  await assertFails(concepts.doc("gauss_2").set({ ...validConcept(ALICE_UID), id: "gauss_2" }));

  // Reject invalid subject enum
  await assertFails(concepts.doc("gauss_3").set({ ...validConcept(ALICE_UID), subject: "HISTORY" }));
});

test("QuizAttempts are append-only (no update) and enforce score <= totalQuestions", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const attempts = alice.collection("users").doc(ALICE_UID).collection("quizAttempts");
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(attempts.doc("att_1").set({
    userId: ALICE_UID,
    title: "Electrostatics Drill",
    mode: "TOPIC",
    subjects: ["PHYSICS"],
    conceptIds: ["gauss_1"],
    difficulty: "MODERATE",
    score: 4,
    totalQuestions: 5,
    xpEarned: 80,
    timeSpentSeconds: 120,
    questionSummaries: [{ prompt: "Q1", correct: true }],
    createdAt: past,
  }));

  await assertFails(attempts.doc("att_1").update({ score: 5 }));
  await assertFails(attempts.doc("att_2").set({
    userId: ALICE_UID,
    title: "Cheated Drill",
    mode: "TOPIC",
    subjects: ["PHYSICS"],
    conceptIds: ["gauss_1"],
    difficulty: "MODERATE",
    score: 6,
    totalQuestions: 5,
    xpEarned: 80,
    timeSpentSeconds: 120,
    questionSummaries: [],
    createdAt: past,
  }));
});

test("DailyStats enforce dateKey match and non-negative monotonic-safe bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const stats = alice.collection("users").doc(ALICE_UID).collection("dailyStats");
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(stats.doc("2026-12-24").set({
    userId: ALICE_UID,
    dateKey: "2026-12-24",
    studySeconds: 300,
    conceptsCovered: 1,
    questionsSolved: 5,
    questionsCorrect: 4,
    xpEarned: 110,
    createdAt: past,
    updatedAt: past,
  }));

  await assertSucceeds(stats.doc("2026-12-24").update({
    studySeconds: 600,
    xpEarned: 160,
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertFails(stats.doc("2026-12-24").delete());
  await assertFails(stats.doc("2026-12-25").set({
    userId: ALICE_UID,
    dateKey: "2026-12-24", // mismatch
    studySeconds: 100,
    conceptsCovered: 0,
    questionsSolved: 0,
    questionsCorrect: 0,
    xpEarned: 0,
    createdAt: past,
    updatedAt: past,
  }));
});

test("DAILY quiz mode, chapterProgress, and flashcards enforce ownership and schema bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set({
    ...validUserProfile(ALICE_UID),
    preferredAiModel: "HYDROGEN",
    lastDailyChallengeDate: "2026-12-25",
    dailyChallengeStreak: 2,
  }));
  await assertFails(alice.collection("users").doc(ALICE_UID).update({
    preferredAiModel: "INVALID_MODEL",
    updatedAt: past,
  }));

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("quizAttempts").doc("daily_1").set({
    userId: ALICE_UID,
    title: "Daily Micro-Challenge",
    mode: "DAILY",
    subjects: ["PHYSICS", "CHEMISTRY"],
    conceptIds: ["gauss_1"],
    difficulty: "MIXED",
    score: 5,
    totalQuestions: 5,
    xpEarned: 150,
    timeSpentSeconds: 95,
    questionSummaries: [{ prompt: "Q1", correct: true }],
    createdAt: past,
  }));

  const cpRef = alice.collection("users").doc(ALICE_UID).collection("chapterProgress").doc("phy_11");
  await assertSucceeds(cpRef.set({
    userId: ALICE_UID,
    unitId: "phy_11",
    subject: "PHYSICS",
    currentDifficulty: "MODERATE",
    masteryScore: 72,
    coveredTopicTitles: ["Gauss's Law & Spherical Shells"],
    quizzesTaken: 2,
    recentAccuracy: 80,
    completed: false,
    createdAt: past,
    updatedAt: past,
  }));
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("chapterProgress").doc("phy_11").get());
  await assertFails(cpRef.update({ masteryScore: 150, updatedAt: past }));

  const fcRef = alice.collection("users").doc(ALICE_UID).collection("flashcards").doc("fc_1");
  await assertSucceeds(fcRef.set({
    userId: ALICE_UID,
    conceptId: "gauss_1",
    unitId: "phy_11",
    subject: "PHYSICS",
    frontPrompt: "What is electric flux through a closed Gaussian surface?",
    formula: "Phi = q_in / epsilon_0",
    backAnswer: "Depends solely on enclosed net charge.",
    examTrap: "External charges affect field, not net flux.",
    intervalDays: 1,
    easeFactor: 2.5,
    repetitions: 1,
    dueAtMillis: Date.now() + 86400000,
    createdAt: past,
    updatedAt: past,
  }));
  await assertSucceeds(fcRef.update({
    intervalDays: 6,
    easeFactor: 2.6,
    repetitions: 2,
    updatedAt: past,
  }));
  await assertFails(fcRef.update({ easeFactor: 0.9, updatedAt: past }));
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("flashcards").get());
});

