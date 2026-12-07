const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, now) {
  return {
    userId: uid,
    displayName: "Commander Alice",
    coins: 500,
    materials: 0,
    ownedSkins: ["c0", "w0", "a0"],
    equippedChar: "c0",
    equippedWeapon: "w0",
    equippedPlane: "a0",
    equippedGrenade: "",
    selectedMap: 0,
    selectedDifficulty: 1,
    selectedStartWeapon: 0,
    selectedPerk: 0,
    suitCoins: { y: 0, h: 0 },
    suitPity: { y: 0, h: 0 },
    weaponUpgrades: { y: 0, h: 0 },
    settings: {
      aimAssist: 1,
      autoFire: 0,
      sensitivity: 1,
      fpsCap: 60,
      showFps: 1,
      graphicsQuality: 2,
    },
    hudPositions: {},
    totalKills: 0,
    totalWins: 0,
    totalMatches: 0,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write user profiles or matches", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("matches").get());
});

test("Owner can create, read, and partially update their own PlayerProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 1200,
      ownedSkins: ["c0", "w0", "a0", "c3"],
      equippedChar: "c3",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Profile rejects shadow fields, immutable createdAt changes, future timestamps, and negative coins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  // Ghost / shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Negative coins rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: -10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 600,
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Cross-user access to profile and matches is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now))
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      coins: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("matches").doc("m1").set({
      mapIndex: 0,
      difficulty: 1,
      kills: 5,
      rank: 1,
      won: true,
      coinsEarned: 350,
      weaponUsed: "M416",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("matches").get());
});

test("Owner can create and list match records, and cannot mutate/delete them or inject @DocumentId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").set({
      mapIndex: 1,
      difficulty: 2,
      kills: 14,
      rank: 1,
      won: true,
      coinsEarned: 587,
      weaponUsed: "AWM",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );

  // @DocumentId `id` field must be rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_2").set({
      id: "match_2",
      mapIndex: 0,
      difficulty: 1,
      kills: 3,
      rank: 5,
      won: false,
      coinsEarned: 180,
      weaponUsed: "AKM",
      createdAt: now,
    })
  );

  // Immutable match records cannot be updated or deleted
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").update({
      kills: 99,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").delete()
  );
});
