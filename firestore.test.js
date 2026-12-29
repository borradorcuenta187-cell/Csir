const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_csir";
const BOB_UID = "bob_rival";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validStadiumPayload(uid) {
  const ts = new Date(Date.now() - 1000);
  return {
    userId: uid,
    stadiumName: "Estadio Bautista Gargantini",
    clubName: "CSIR 1913",
    budget: 120000,
    ticketPrice: 22,
    fanHappiness: 74,
    leagueTier: 1,
    standsLevel: 1,
    pitchLevel: 1,
    lightsLevel: 1,
    trainingLevel: 1,
    commercialLevel: 1,
    sponsorTier: 0,
    matchesPlayed: 0,
    matchesWon: 0,
    goalsFor: 0,
    goalsAgainst: 0,
    lightingMode: "DAY",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMatchPayload(uid) {
  return {
    userId: uid,
    opponentName: "Atlético Mendoza",
    homeScore: 2,
    awayScore: 1,
    attendance: 13200,
    revenue: 340000,
    expenses: 27500,
    netProfit: 312500,
    possession: 58,
    shots: 7,
    lightingMode: "NIGHT",
    createdAt: new Date(Date.now() - 1000),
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write stadium saves or matches", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("stadiums").doc("main").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("stadiums").doc("main").set(validStadiumPayload(ALICE_UID))
  );
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("matches").get());
});

test("Owner can create, read, list, and partially update stadium save", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("stadiums").doc("main");

  await assertSucceeds(docRef.set(validStadiumPayload(ALICE_UID)));
  await assertSucceeds(docRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("stadiums").get());

  // Valid partial update (preserves createdAt and userId)
  await assertSucceeds(
    docRef.update({
      budget: 35000,
      standsLevel: 2,
      fanHappiness: 79,
      lightingMode: "NIGHT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject invalid lightingMode enum
  await assertFails(
    docRef.update({
      lightingMode: "DISCO",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field
  await assertFails(
    docRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject future timestamp
  await assertFails(
    docRef.update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner cannot include @DocumentId 'id' field in create payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const payload = { ...validStadiumPayload(ALICE_UID), id: "main" };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("stadiums").doc("main").set(payload)
  );
});

test("Cross-user access is strictly denied on stadiums and matches", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("stadiums").doc("main").set(validStadiumPayload(BOB_UID));
    await ctx.firestore().collection("users").doc(BOB_UID).collection("matches").doc("m1").set(validMatchPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("stadiums").doc("main").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("stadiums").doc("main").update({ budget: 999999 })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("matches").get());
});

test("Match history records can be created and listed by owner, but not mutated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const mRef = aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1");

  await assertSucceeds(mRef.set(validMatchPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("matches").orderBy("createdAt", "desc").limit(25).get());
  await assertFails(mRef.update({ homeScore: 9 }));
  await assertSucceeds(mRef.delete());
});
