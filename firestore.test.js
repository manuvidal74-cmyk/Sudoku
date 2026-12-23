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
    unauthDb.collection("users").doc(ALICE_UID).collection("activeGames").doc("easy").set({
      userId: ALICE_UID,
      difficulty: "EASY",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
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

test("Owner can create, update, list, and delete activeGame matching Kotlin schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const gameRef = aliceDb.collection("users").doc(ALICE_UID).collection("activeGames").doc("easy");

  await assertSucceeds(
    gameRef.set({
      userId: ALICE_UID,
      difficulty: "EASY",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
      notes: EMPTY_NOTES,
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

  // Reject immutable field mutation (createdAt)
  await assertFails(
    gameRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activeGames").doc("medium").set({
      id: "medium",
      userId: ALICE_UID,
      difficulty: "MEDIUM",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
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

test("Owner can create, list, and delete gameRecords; updates rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);
  const recRef = aliceDb.collection("users").doc(ALICE_UID).collection("gameRecords").doc("rec_1");

  await assertSucceeds(
    recRef.set({
      userId: ALICE_UID,
      difficulty: "HARD",
      elapsedSeconds: 315,
      mistakes: 1,
      hintsUsed: 2,
      score: 1450,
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
    await bobDb.collection("users").doc(BOB_UID).collection("activeGames").doc("easy").set({
      userId: BOB_UID,
      difficulty: "EASY",
      puzzle: SAMPLE_PUZZLE,
      solution: SAMPLE_SOLUTION,
      board: SAMPLE_PUZZLE,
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
      difficulty: "EXPERT",
      elapsedSeconds: 400,
      mistakes: 0,
      hintsUsed: 0,
      score: 2500,
      won: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("activeGames").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("activeGames").doc("easy").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("activeGames").doc("easy").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("gameRecords").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("gameRecords").doc("rec_bob").get());
});
