const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_gm_123";
const BOB_UID = "bob_gm_456";
const CHARLIE_UID = "charlie_intruder_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function futureDate() {
  return new Date(Date.now() + 120000);
}

function validUserProfile(uid, ts = pastDate()) {
  return {
    uid,
    username: "GrandmasterAlice",
    countryCode: "IN",
    bio: "Tactical strategist",
    avatarColorIndex: 2,
    xp: 350,
    dailyLoginStreak: 3,
    lastDailyClaimEpochDay: 20400,
    totalPlayTimeSeconds: 1800,
    currentWinStreak: 2,
    longestWinStreak: 5,
    bulletRating: 1220,
    bulletPeak: 1250,
    bulletWins: 3,
    bulletLosses: 1,
    bulletDraws: 0,
    blitzRating: 1310,
    blitzPeak: 1320,
    blitzWins: 5,
    blitzLosses: 2,
    blitzDraws: 1,
    rapidRating: 1450,
    rapidPeak: 1480,
    rapidWins: 8,
    rapidLosses: 3,
    rapidDraws: 2,
    classicalRating: 1400,
    classicalPeak: 1410,
    classicalWins: 2,
    classicalLosses: 1,
    classicalDraws: 0,
    fischerRating: 1360,
    fischerPeak: 1390,
    fischerWins: 4,
    fischerLosses: 2,
    fischerDraws: 0,
    puzzleRating: 1520,
    puzzlePeak: 1550,
    puzzlesSolved: 24,
    puzzlesAttempted: 28,
    puzzleStreak: 4,
    bestPuzzleStreak: 9,
    tournamentsPlayed: 2,
    tournamentWins: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMatchRecord(uid, ts = pastDate()) {
  return {
    userId: uid,
    localMatchId: 101,
    whiteName: "GrandmasterAlice",
    blackName: "Engine Lv.4",
    whiteRatingBefore: 1450,
    whiteRatingAfter: 1468,
    blackRatingBefore: 1400,
    blackRatingAfter: 1382,
    playerSide: "WHITE",
    variant: "STANDARD",
    category: "RAPID",
    timeControlLabel: "10+0",
    chess960Position: 518,
    result: "WHITE_WIN",
    termination: "Checkmate",
    openingEco: "C50",
    openingName: "Italian Game",
    movesSanCsv: "e4|e5|Nf3|Nc6|Bc4",
    startFen: "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
    finalFen: "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3",
    moveCount: 3,
    durationSeconds: 185,
    accuracyPercent: 92.4,
    pgnText: "[Event \"Grandmaster\"]\n1. e4 e5 2. Nf3 Nc6 3. Bc4 1-0",
    timestampMs: Date.now() - 5000,
    favourite: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboardEntry(uid, ts = pastDate()) {
  return {
    uid,
    username: "GrandmasterAlice",
    countryCode: "IN",
    bulletRating: 1220,
    blitzRating: 1310,
    rapidRating: 1450,
    classicalRating: 1400,
    fischerRating: 1360,
    puzzleRating: 1520,
    totalWins: 22,
    totalMatches: 33,
    listed: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validOnlineRoom(hostUid, ts = pastDate()) {
  return {
    roomCode: "GM4291",
    hostUid,
    hostName: "GrandmasterAlice",
    hostRating: 1450,
    guestUid: "",
    guestName: "",
    guestRating: 0,
    memberUids: [hostUid],
    openLobby: true,
    status: "waiting",
    variant: "STANDARD",
    chess960Position: 518,
    timeControlLabel: "10+0",
    hostColor: "WHITE",
    turnColor: "WHITE",
    startFen: "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
    currentFen: "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
    movesUciCsv: "",
    movesSanCsv: "",
    whiteTimeMs: 600000,
    blackTimeMs: 600000,
    result: "IN_PROGRESS",
    termination: "",
    winnerUid: "",
    lastMoveByUid: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCloudTournament(ownerUid, ts = pastDate()) {
  return {
    ownerUid,
    ownerName: "GrandmasterAlice",
    title: "Autumn Grandmaster Swiss",
    systemType: "SWISS",
    variant: "STANDARD",
    timeControlLabel: "10+0",
    maxRounds: 5,
    currentRound: 1,
    status: "ACTIVE",
    scoringMode: "CLASSIC",
    playerCount: 8,
    scheduleText: "8 Players - 5 Rds",
    prizeText: "Championship Trophy",
    listedPublic: true,
    topStandings: ["1. GrandmasterAlice (1.0 pts)"],
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("matches").get());
  await assertFails(unauthDb.collection("leaderboard").where("listed", "==", true).get());
  await assertFails(unauthDb.collection("online_rooms").where("openLobby", "==", true).get());
  await assertFails(unauthDb.collection("cloud_tournaments").where("listedPublic", "==", true).get());
});

test("Users profile: owner create, partial update, cross-user deny, ghost/immutable/timestamp bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      rapidRating: 1475,
      rapidPeak: 1480,
      xp: 395,
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(400),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      rapidRating: 1500,
      updatedAt: futureDate(),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Cross-user read/write denied, root /users list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ xp: 9999, updatedAt: pastDate(200) }));
  await assertFails(aliceDb.collection("users").get());
});

test("User matches subcollection: CRUD, favourite toggle, list query, cross-user & @DocumentId id-key guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create valid match
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_101").set(validMatchRecord(ALICE_UID))
  );

  // List own subcollection matches succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );

  // Toggle favourite partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_101").update({
      favourite: false,
      updatedAt: pastDate(300),
    })
  );

  // Reject `@DocumentId` `"id"` written into body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_102").set({
      ...validMatchRecord(ALICE_UID),
      id: "match_102",
    })
  );

  // Bob cannot list/read/write Alice's matches
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("matches").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_101").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_101").delete());
});

test("Leaderboard: filtered public list succeeds, unfiltered list fails, cross-user write fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).set(validLeaderboardEntry(ALICE_UID)));

  // Filtered query matches rule constraint (listed == true)
  await assertSucceeds(bobDb.collection("leaderboard").where("listed", "==", true).get());

  // Unfiltered query rejected
  await assertFails(bobDb.collection("leaderboard").get());

  // Bob cannot tamper Alice's leaderboard entry
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      rapidRating: 2800,
      updatedAt: pastDate(200),
    })
  );
});

test("Online 1v1 rooms: full lifecycle (create, filtered lobby query, guest join, moves, finish, terminal lock)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const roomRefAlice = aliceDb.collection("online_rooms").doc("GM4291");
  const roomRefBob = bobDb.collection("online_rooms").doc("GM4291");
  const roomRefCharlie = charlieDb.collection("online_rooms").doc("GM4291");

  // Host creates waiting lobby room
  await assertSucceeds(roomRefAlice.set(validOnlineRoom(ALICE_UID)));

  // Open lobby query succeeds, unfiltered query fails
  await assertSucceeds(bobDb.collection("online_rooms").where("openLobby", "==", true).get());
  await assertFails(bobDb.collection("online_rooms").get());

  // Host cannot join own room
  await assertFails(
    roomRefAlice.update({
      guestUid: ALICE_UID,
      guestName: "Self",
      guestRating: 1450,
      memberUids: [ALICE_UID, ALICE_UID],
      status: "active",
      openLobby: false,
      updatedAt: pastDate(900),
    })
  );

  // Guest Bob joins waiting room
  await assertSucceeds(
    roomRefBob.update({
      guestUid: BOB_UID,
      guestName: "MasterBob",
      guestRating: 1480,
      memberUids: [ALICE_UID, BOB_UID],
      status: "active",
      openLobby: false,
      updatedAt: pastDate(800),
    })
  );

  // Charlie (non-member) cannot read or interfere in active private room
  await assertFails(roomRefCharlie.get());
  await assertFails(
    roomRefCharlie.update({
      currentFen: "8/8/8/8/8/8/8/8 w - - 0 1",
      movesUciCsv: "e2e4",
      movesSanCsv: "e4",
      turnColor: "BLACK",
      lastMoveByUid: CHARLIE_UID,
      updatedAt: pastDate(700),
    })
  );

  // Alice and Bob query own rooms via memberUids
  await assertSucceeds(aliceDb.collection("online_rooms").where("memberUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("online_rooms").where("memberUids", "array-contains", BOB_UID).get());

  // Alice makes move 1. e4
  await assertSucceeds(
    roomRefAlice.update({
      currentFen: "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
      movesUciCsv: "e2e4",
      movesSanCsv: "e4",
      turnColor: "BLACK",
      whiteTimeMs: 598000,
      blackTimeMs: 600000,
      lastMoveByUid: ALICE_UID,
      status: "active",
      result: "IN_PROGRESS",
      termination: "",
      winnerUid: "",
      updatedAt: pastDate(600),
    })
  );

  // Bob resigns -> terminal status 'finished'
  await assertSucceeds(
    roomRefBob.update({
      status: "finished",
      openLobby: false,
      result: "WHITE_WIN",
      termination: "Resignation",
      winnerUid: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );

  // Terminal state lock: no further edits allowed after status == 'finished'
  await assertFails(
    roomRefAlice.update({
      status: "active",
      openLobby: false,
      result: "IN_PROGRESS",
      termination: "",
      winnerUid: "",
      updatedAt: pastDate(400),
    })
  );
});

test("Cloud tournaments: create, filtered public list, owner advance, terminal COMPLETED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const tRefAlice = aliceDb.collection("cloud_tournaments").doc("tourn_1");
  await assertSucceeds(tRefAlice.set(validCloudTournament(ALICE_UID)));

  // Public filtered list succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("cloud_tournaments").where("listedPublic", "==", true).get());
  await assertFails(bobDb.collection("cloud_tournaments").get());

  // Non-owner cannot mutate tournament
  await assertFails(
    bobDb.collection("cloud_tournaments").doc("tourn_1").update({
      currentRound: 2,
      updatedAt: pastDate(300),
    })
  );

  // Owner updates round and completes tournament
  await assertSucceeds(
    tRefAlice.update({
      currentRound: 5,
      status: "COMPLETED",
      topStandings: ["1. GrandmasterAlice (4.5 pts)", "2. MasterBob (3.5 pts)"],
      updatedAt: pastDate(200),
    })
  );

  // Terminal state lock: COMPLETED tournament cannot be modified
  await assertFails(
    tRefAlice.update({
      status: "ACTIVE",
      updatedAt: pastDate(100),
    })
  );
});
