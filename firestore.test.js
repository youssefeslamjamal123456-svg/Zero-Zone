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
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, now) {
  return {
    userId: uid,
    displayName: "Commander Alice",
    coins: 500,
    zzc: 100,
    xp: 450,
    friendCode: "ZZALICE1",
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
      soundEnabled: 1,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));
  await assertFails(unauthDb.collection("friendCodes").doc("ZZALICE1").get());
  await assertFails(unauthDb.collection("rooms").where("publicRoom", "==", true).get());
});

test("Owner can create and update profile with XP, ZZC, and friendCode while rejecting shadow fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 1200,
      zzc: 425,
      xp: 900,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      zzc: -50,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("FriendCodes support get by code only, presence/lastSeenAt updates, disallow listing, and protect ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("friendCodes").doc("ZZALICE1").set({
      userId: ALICE_UID,
      friendCode: "ZZALICE1",
      displayName: "Commander Alice",
      level: 3,
      equippedChar: "c0",
      totalWins: 2,
      totalKills: 15,
      online: true,
      activityStatus: "lobby",
      currentRoomCode: "",
      lastSeenAt: now,
      updatedAt: now,
    })
  );

  // Alice can transition presence to playing inside a room
  await assertSucceeds(
    aliceDb.collection("friendCodes").doc("ZZALICE1").update({
      online: true,
      activityStatus: "playing",
      currentRoomCode: "ZZ4821",
      lastSeenAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid activityStatus, oversized roomCode, or future timestamp fail
  await assertFails(
    aliceDb.collection("friendCodes").doc("ZZALICE1").update({
      activityStatus: "hacking",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("friendCodes").doc("ZZALICE1").update({
      currentRoomCode: "TOO_LONG_ROOM_CODE_123456",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("friendCodes").doc("ZZALICE1").update({
      lastSeenAt: new Date(Date.now() + 600000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(bobDb.collection("friendCodes").doc("ZZALICE1").get());
  await assertFails(bobDb.collection("friendCodes").get());
  await assertFails(
    bobDb.collection("friendCodes").doc("ZZALICE1").update({
      online: false,
      activityStatus: "offline",
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("friendCodes").doc("ZZALICE1").update({
      userId: BOB_UID,
      friendCode: "ZZALICE1",
      displayName: "Hijack",
      level: 99,
      equippedChar: "c0",
      totalWins: 0,
      totalKills: 0,
      updatedAt: now,
    })
  );
});

test("Friendships allow request, target-only accept, room invite, and block third-party reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 4000);
  const pairId = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("friendships").doc(pairId).set({
      users: [ALICE_UID, BOB_UID],
      requesterUid: ALICE_UID,
      targetUid: BOB_UID,
      requesterName: "Alice",
      targetName: "Bob",
      requesterCode: "ZZALICE1",
      targetCode: "ZZBOB222",
      status: "pending",
      roomInviteCode: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Requester cannot self-accept
  await assertFails(
    aliceDb.collection("friendships").doc(pairId).update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Target Bob can accept
  await assertSucceeds(
    bobDb.collection("friendships").doc(pairId).update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can invite Bob to a room
  await assertSucceeds(
    aliceDb.collection("friendships").doc(pairId).update({
      roomInviteCode: "ZZ9090",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Scoped list works for Alice; unfiltered or Charlie read fails
  await assertSucceeds(aliceDb.collection("friendships").where("users", "array-contains", ALICE_UID).get());
  await assertFails(charlieDb.collection("friendships").doc(pairId).get());
  await assertFails(charlieDb.collection("friendships").get());
});

test("Multiplayer rooms allow host create/start, public browser query, member join, player position sync, and PvP hits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("ZZ4821").set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      roomName: "ساحة الأبطال",
      mode: "arena",
      mapIndex: 0,
      fillBots: true,
      publicRoom: true,
      maxPlayers: 16,
      playerCount: 1,
      memberUids: [ALICE_UID],
      status: "waiting",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public room browser query succeeds
  await assertSucceeds(
    bobDb.collection("rooms").where("publicRoom", "==", true).where("status", "==", "waiting").get()
  );

  // Bob joins room
  await assertSucceeds(
    bobDb.collection("rooms").doc("ZZ4821").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerCount: 2,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Players write ONLY their own player doc
  await assertSucceeds(
    bobDb.collection("rooms").doc("ZZ4821").collection("players").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      charSkinId: "c1",
      weaponId: 6,
      level: 4,
      ready: true,
      alive: true,
      kills: 0,
      x: 150.0,
      y: 0.0,
      z: 145.0,
      yaw: 0.5,
      hp: 100.0,
      crouching: false,
      prone: false,
      firing: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("rooms").doc("ZZ4821").collection("players").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Spoof",
      charSkinId: "c0",
      weaponId: 0,
      level: 1,
      ready: true,
      alive: false,
      kills: 0,
      x: 10.0,
      y: 0.0,
      z: 10.0,
      yaw: 0.0,
      hp: 0.0,
      crouching: false,
      prone: false,
      firing: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Host starts room
  await assertSucceeds(
    aliceDb.collection("rooms").doc("ZZ4821").update({
      status: "playing",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Alice sends PvP hit to Bob; Bob queries his incoming hits
  await assertSucceeds(
    aliceDb.collection("rooms").doc("ZZ4821").collection("hits").doc("hit_1").set({
      attackerUid: ALICE_UID,
      attackerName: "Alice",
      targetUid: BOB_UID,
      damage: 34,
      headshot: true,
      weaponName: "M416",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("ZZ4821").collection("hits").where("targetUid", "==", BOB_UID).get()
  );
});
