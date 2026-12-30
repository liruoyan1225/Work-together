const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sha256(code) {
  return crypto.createHash("sha256").update(code.trim().toUpperCase()).digest("hex");
}

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function makeUserProfile(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    displayName: "StudyBuddy",
    avatarPreset: "tomato_cream",
    dailyGoalMinutes: 90,
    subjects: ["英语", "数学"],
    privacyLevel: "SUBJECT_ONLY",
    reminderEnabled: true,
    reminderHour: 20,
    reminderMinute: 0,
    onboardingCompleted: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeTask(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    title: "精读经济学人 2 篇",
    subject: "英语",
    dateKey: "2026-12-30",
    estimatedMinutes: 45,
    completed: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeSession(uid, overrides = {}) {
  const ts = pastDate(10000);
  const start = Date.now() - 1800000;
  const end = Date.now() - 300000;
  return {
    userId: uid,
    mode: "POMODORO",
    subject: "英语",
    dateKey: "2026-12-30",
    startedAtEpochMs: start,
    endedAtEpochMs: end,
    durationSeconds: 1500,
    durationMinutes: 25,
    completedRounds: 1,
    status: "COMPLETED",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeDeskMember(uid, deskId, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    deskId,
    displayName: uid === ALICE_UID ? "小满" : "阿梨",
    avatarPreset: "tomato_cream",
    status: "FOCUSING",
    currentActivityLabel: "正在学习 · 英语",
    privacyLevel: "SUBJECT_ONLY",
    todayMinutes: 45,
    dailyGoalMinutes: 90,
    todayDateKey: "2026-12-30",
    streakDays: 3,
    totalFocusMinutes: 120,
    lastPokedAtEpochMs: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(makeUserProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("desks").get());
  await assertFails(unauthDb.collection("desk_invites").doc(sha256("WT7K9P")).get());
});

test("User profile & private tasks: strict owner-only isolation and anti-shadow-field checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Owner create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      makeUserProfile(ALICE_UID, { boundPhone: "13800138000", boundEmail: "alice@example.com" })
    )
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      privacyLevel: "HIDDEN",
      dailyGoalMinutes: 120,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field ("isAdmin") and immutable createdAt overwrite and future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 60,
      updatedAt: futureDate(),
    })
  );

  // Owner creates private task (NO @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set(makeTask(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  // Reject @DocumentId `id` leakage into payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set(
      makeTask(ALICE_UID, { id: "task_2" })
    )
  );

  // Cross-user PII & private task title isolation: Bob cannot read or touch Alice's profile or tasks
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("Focus sessions are owner-only and immutable after creation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set(makeSession(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get());

  // Terminal locking: update rejected even for owner
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").update({
      durationMinutes: 999,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").get());
});

test("Dual-person Desk pairing via hashed invite, max-2 cap, pokes, reactions, and unpair revocation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const deskId = "desk_abc123";
  const rawInviteCode = "WT7K9P";
  const codeHash = sha256(rawInviteCode);
  const ts = pastDate(10000);
  const expiresAt = Date.now() + 86400000;

  // 1. Alice creates Desk + own member doc + hashed invite in one atomic batch
  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("desks").doc(deskId), {
    ownerUid: ALICE_UID,
    memberUids: [ALICE_UID],
    activeInviteHash: codeHash,
    inviteExpiresAtMillis: expiresAt,
    totalSharedMinutes: 0,
    createdAt: ts,
    updatedAt: ts,
  });
  createBatch.set(
    aliceDb.collection("desks").doc(deskId).collection("members").doc(ALICE_UID),
    makeDeskMember(ALICE_UID, deskId)
  );
  createBatch.set(aliceDb.collection("desk_invites").doc(codeHash), {
    deskId,
    creatorUid: ALICE_UID,
    expiresAtMillis: expiresAt,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(createBatch.commit());

  // Plaintext invite ID (not 64-char sha256 hex) is rejected
  await assertFails(
    aliceDb.collection("desk_invites").doc("WT7K9P").set({
      deskId,
      creatorUid: ALICE_UID,
      expiresAtMillis: expiresAt,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invites cannot be listed/enumerated
  await assertFails(bobDb.collection("desk_invites").get());

  // Bob cannot read Desk or Alice's member card before joining
  await assertFails(bobDb.collection("desks").doc(deskId).get());
  await assertFails(bobDb.collection("desks").doc(deskId).collection("members").doc(ALICE_UID).get());

  // 2. Bob looks up hashed invite and atomically joins the Desk
  const inviteSnap = await assertSucceeds(bobDb.collection("desk_invites").doc(codeHash).get());
  if (!inviteSnap.exists || inviteSnap.data().deskId !== deskId) {
    throw new Error("Expected invite document to exist");
  }

  const joinTs = pastDate(2000);
  const joinBatch = bobDb.batch();
  joinBatch.update(bobDb.collection("desks").doc(deskId), {
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: joinTs,
  });
  joinBatch.update(bobDb.collection("desk_invites").doc(codeHash), {
    active: false,
    usedByUid: BOB_UID,
    updatedAt: joinTs,
  });
  joinBatch.set(
    bobDb.collection("desks").doc(deskId).collection("members").doc(BOB_UID),
    makeDeskMember(BOB_UID, deskId, { createdAt: joinTs, updatedAt: joinTs })
  );
  joinBatch.set(
    bobDb.collection("desks").doc(deskId).collection("activities").doc("act_join_1"),
    {
      deskId,
      actorUid: BOB_UID,
      actorName: "阿梨",
      actorAvatarPreset: "tomato_cream",
      memberUids: [ALICE_UID, BOB_UID],
      type: "JOINED",
      displayText: "阿梨 加入了 Desk，一起开始学习！",
      dateKey: "2026-12-30",
      reactions: [],
      createdAt: joinTs,
      updatedAt: joinTs,
    }
  );
  await assertSucceeds(joinBatch.commit());

  // 3. Max-2 cap: Charlie CANNOT join a Desk that already has 2 members
  await assertFails(
    charlieDb.collection("desks").doc(deskId).update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: pastDate(1000),
    })
  );

  // 4. Bob can query his desks with whereArrayContains, read Alice's sanitized presence, poke Alice, and react to activity
  await assertSucceeds(bobDb.collection("desks").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(bobDb.collection("desks").get()); // unfiltered list denied

  await assertSucceeds(bobDb.collection("desks").doc(deskId).collection("members").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb.collection("desks").doc(deskId).collection("members").doc(ALICE_UID).update({
      lastPokedAtEpochMs: Date.now() - 1000,
      lastPokedByUid: BOB_UID,
      updatedAt: pastDate(500),
    })
  );
  // Bob cannot overwrite Alice's displayName or todayMinutes
  await assertFails(
    bobDb.collection("desks").doc(deskId).collection("members").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(500),
    })
  );

  // Reactions on activity succeed; overwriting displayText fails
  await assertSucceeds(
    aliceDb.collection("desks").doc(deskId).collection("activities").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("desks").doc(deskId).collection("activities").doc("act_join_1").update({
      reactions: [`${ALICE_UID}:🍅`],
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("desks").doc(deskId).collection("activities").doc("act_join_1").update({
      displayText: "Tampered text",
      updatedAt: pastDate(500),
    })
  );

  // 5. Bob unpairs from Desk -> instant synchronous revocation of Alice's member card & Desk
  await assertSucceeds(
    bobDb.collection("desks").doc(deskId).update({
      memberUids: [ALICE_UID],
      updatedAt: pastDate(200),
    })
  );
  await assertFails(bobDb.collection("desks").doc(deskId).get());
  await assertFails(bobDb.collection("desks").doc(deskId).collection("members").doc(ALICE_UID).get());
});
