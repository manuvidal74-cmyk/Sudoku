const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const SAMPLE_PUZZLE = "530070000600195000098000060800060003400803001700020006060000280000419005000080079";
const SAMPLE_SOLUTION = "534678912672195348198342567859761423426853791713924856961537284287419635345286179";
const EMPTY_NOTES = Array(81).fill(0);

const SAMURAI_PUZZLE = "0".repeat(441);
const SAMURAI_SOLUTION = "1".repeat(441);
const SAMURAI_NOTES = Array(441).fill(0);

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

test("Unauthenticated user cannot read or write activeGames or gameRecords", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("activeGames").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("activeGames").doc("classic_easy").set({
      userId: ALICE_UID,
      variant: "CLASSIC",
      difficulty: "EASY",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
      layoutData: "",
      notes: EMPTY_NOTES,
      elapsedSeconds: 0,
      mistakes: 0,
      hintsUsed: 0,
      status: "IN_PROGRESS",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("gameRecords").get());
});

test("Owner can create, update, list, and delete Classic, Killer, and Samurai activeGames", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const gameRef = aliceDb.collection("users").doc(ALICE_UID).collection("activeGames").doc("killer_medium");

  await assertSucceeds(
    gameRef.set({
      userId: ALICE_UID,
      variant: "KILLER",
      difficulty: "MEDIUM",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
      layoutData: "10:0,1|15:2,3,4",
      notes: EMPTY_NOTES,
      elapsedSeconds: 0,
      mistakes: 0,
      hintsUsed: 0,
      status: "IN_PROGRESS",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Samurai 441-cell activeGame also succeeds
  const samuraiRef = aliceDb.collection("users").doc(ALICE_UID).collection("activeGames").doc("samurai_hard");
  await assertSucceeds(
    samuraiRef.set({
      userId: ALICE_UID,
      variant: "SAMURAI",
      difficulty: "HARD",
      puzzle: SAMURAI_PUZZLE,
      solution: SAMURAI_SOLUTION,
      board: SAMURAI_PUZZLE,
      layoutData: "",
      notes: SAMURAI_NOTES,
      elapsedSeconds: 0,
      mistakes: 0,
      hintsUsed: 0,
      status: "IN_PROGRESS",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("activeGames").get());

  const updatedBoard = "534" + SAMPLE_PUZZLE.slice(3);
  await assertSucceeds(
    gameRef.update({
      board: updatedBoard,
      notes: EMPTY_NOTES,
      elapsedSeconds: 42,
      mistakes: 1,
      hintsUsed: 0,
      status: "IN_PROGRESS",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable field mutation (variant/createdAt)
  await assertFails(
    gameRef.update({
      variant: "CLASSIC",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    gameRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activeGames").doc("classic_medium").set({
      id: "classic_medium",
      userId: ALICE_UID,
      variant: "CLASSIC",
      difficulty: "MEDIUM",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
      layoutData: "",
      notes: EMPTY_NOTES,
      elapsedSeconds: 0,
      mistakes: 0,
      hintsUsed: 0,
      status: "IN_PROGRESS",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Complete game locks further updates
  await assertSucceeds(
    gameRef.update({
      board: SAMPLE_SOLUTION,
      status: "COMPLETED",
      elapsedSeconds: 120,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    gameRef.update({
      elapsedSeconds: 125,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(gameRef.delete());
});

test("Owner can create, list, and delete gameRecords with variant; updates rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);
  const recRef = aliceDb.collection("users").doc(ALICE_UID).collection("gameRecords").doc("rec_1");

  await assertSucceeds(
    recRef.set({
      userId: ALICE_UID,
      variant: "IRREGULAR",
      difficulty: "HARD",
      elapsedSeconds: 315,
      mistakes: 1,
      hintsUsed: 2,
      score: 1850,
      won: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("gameRecords").get());
  await assertFails(recRef.update({ score: 999999 }));
  await assertSucceeds(recRef.delete());
});

test("Cross-user access to activeGames and gameRecords is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobDb = ctx.firestore();
    const now = new Date(Date.now() - 5000);
    await bobDb.collection("users").doc(BOB_UID).collection("activeGames").doc("classic_easy").set({
      userId: BOB_UID,
      variant: "CLASSIC",
      difficulty: "EASY",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
      layoutData: "",
      notes: EMPTY_NOTES,
      elapsedSeconds: 10,
      mistakes: 0,
      hintsUsed: 0,
      status: "IN_PROGRESS",
      createdAt: now,
      updatedAt: now,
    });
    await bobDb.collection("users").doc(BOB_UID).collection("gameRecords").doc("rec_bob").set({
      userId: BOB_UID,
      variant: "SAMURAI",
      difficulty: "EXPERT",
      elapsedSeconds: 400,
      mistakes: 0,
      hintsUsed: 0,
      score: 4500,
      won: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("activeGames").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("activeGames").doc("classic_easy").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("activeGames").doc("classic_easy").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("gameRecords").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("gameRecords").doc("rec_bob").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("storyProgress").doc("campaign").get());
});

test("Owner can create, update, and read story_stage activeGame and storyProgress/campaign", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 4000);

  const storyGameRef = aliceDb.collection("users").doc(ALICE_UID).collection("activeGames").doc("story_stage_3");
  await assertSucceeds(
    storyGameRef.set({
      userId: ALICE_UID,
      variant: "KILLER",
      difficulty: "EASY",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
      layoutData: "10:0,1",
      notes: EMPTY_NOTES,
      elapsedSeconds: 15,
      mistakes: 0,
      hintsUsed: 0,
      status: "IN_PROGRESS",
      createdAt: created,
      updatedAt: created,
    })
  );

  const progressRef = aliceDb.collection("users").doc(ALICE_UID).collection("storyProgress").doc("campaign");
  await assertSucceeds(
    progressRef.set({
      userId: ALICE_UID,
      highestUnlockedStage: 2,
      totalXp: 195,
      currentStreak: 1,
      stageStars: [3, ...Array(19).fill(0)],
      stageBestScores: [1200, ...Array(19).fill(0)],
      stageBestTimes: [110, ...Array(19).fill(0)],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    progressRef.update({
      userId: ALICE_UID,
      highestUnlockedStage: 3,
      totalXp: 420,
      currentStreak: 2,
      stageStars: [3, 3, ...Array(18).fill(0)],
      stageBestScores: [1200, 1450, ...Array(18).fill(0)],
      stageBestTimes: [110, 130, ...Array(18).fill(0)],
      createdAt: created,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject wrong docId or unauthenticated access
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("storyProgress").doc("other").set({
      userId: ALICE_UID,
      highestUnlockedStage: 1,
      totalXp: 0,
      currentStreak: 0,
      stageStars: Array(20).fill(0),
      stageBestScores: Array(20).fill(0),
      stageBestTimes: Array(20).fill(0),
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(testEnv.unauthenticatedContext().firestore().collection("users").doc(ALICE_UID).collection("storyProgress").doc("campaign").get());
});
