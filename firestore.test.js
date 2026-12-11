const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_000";
const OWNER_EMAIL = "admin@example.com";
const ALICE_UID = "alice_uid_001";
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_uid_002";
const BOB_EMAIL = "bob@example.com";
const CHARLIE_UID = "charlie_uid_003";
const CHARLIE_EMAIL = "charlie@example.com";
const STRANGER_UID = "stranger_uid_999";
const STRANGER_EMAIL = "stranger@example.com";
const REVOKED_UID = "revoked_uid_888";
const REVOKED_EMAIL = "revoked@example.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function authedDb(uid, email, emailVerified = true) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: emailVerified })
    .firestore();
}

async function seedAllowlist(entries) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const [email, payload] of Object.entries(entries)) {
      await db.collection("allowedEmails").doc(email.toLowerCase()).set(payload);
    }
  });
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

test("Unauthenticated users are denied across private/social collections but can read appConfig/client", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("appConfig").doc("client").set({
      minVersionCode: 12,
      latestVersionCode: 13,
      latestVersionName: "1.3.5",
      githubReleaseUrl: "https://github.com/example/ScienceLift/releases/latest",
    });
  });

  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauth.collection("appConfig").doc("client").get());
  await assertFails(unauth.collection("appConfig").get());
  await assertFails(unauth.collection("appConfig").doc("client").set({ minVersionCode: 1 }));
  await assertFails(unauth.collection("allowedEmails").doc(ALICE_EMAIL).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("publicProfiles").doc(ALICE_UID).get());
  await assertFails(unauth.collection("friendCodes").doc("SL-ALICE").get());
  await assertFails(unauth.collection("socialPosts").where("visibility", "==", "COMMUNITY").get());
});

test("Email allowlist: Firestore admin role works, non-allowlisted & revoked users are denied, anti-enumeration enforced", async () => {
  await seedAllowlist({
    [OWNER_EMAIL]: { enabled: true, role: "admin", note: "Owner" },
    [ALICE_EMAIL]: {}, // Empty doc defaults to enabled = true, role = member
    [REVOKED_EMAIL]: { enabled: false, role: "member", note: "Revoked beta tester" },
  });

  const owner = authedDb(OWNER_UID, OWNER_EMAIL);
  const alice = authedDb(ALICE_UID, ALICE_EMAIL);
  const stranger = authedDb(STRANGER_UID, STRANGER_EMAIL);
  const revoked = authedDb(REVOKED_UID, REVOKED_EMAIL);
  const now = pastDate(10000);

  // Admin can manage allowedEmails and appConfig/client
  await assertSucceeds(owner.collection("allowedEmails").doc(BOB_EMAIL).set({ enabled: true, role: "member", note: "Gym buddy" }));
  await assertSucceeds(owner.collection("allowedEmails").get());
  await assertSucceeds(
    owner.collection("appConfig").doc("client").set({
      minVersionCode: 12,
      latestVersionCode: 12,
      latestVersionName: "1.3.4",
      githubReleaseUrl: "https://github.com/example/ScienceLift/releases/latest",
    })
  );

  // Admin can write own profile
  await assertSucceeds(
    owner.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Admin Lifter",
      friendCode: "SL-OWN1",
      goal: "BUILD_MUSCLE",
      activeProgramId: "prog_ulppl",
      unitSystem: "LBS",
      friendUids: [],
      reminderEnabled: true,
      reminderHour: 18,
      reminderMinute: 0,
      reminderDays: ["MON"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Stranger can check ONLY their own email doc (non-existent), cannot read Alice's or list allowedEmails
  await assertSucceeds(stranger.collection("allowedEmails").doc(STRANGER_EMAIL).get());
  await assertFails(stranger.collection("allowedEmails").doc(ALICE_EMAIL).get());
  await assertFails(stranger.collection("allowedEmails").get());
  await assertFails(stranger.collection("allowedEmails").doc(STRANGER_EMAIL).set({ enabled: true }));

  // Stranger and revoked users are denied across all cloud collections
  const blockedProfile = {
    userId: STRANGER_UID,
    displayName: "Stranger",
    friendCode: "SL-STR1",
    goal: "LOSE_FAT",
    activeProgramId: "prog_ulppl",
    unitSystem: "LBS",
    friendUids: [],
    reminderEnabled: false,
    reminderHour: 18,
    reminderMinute: 0,
    reminderDays: [],
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(stranger.collection("users").doc(STRANGER_UID).set(blockedProfile));
  await assertFails(stranger.collection("publicProfiles").doc(OWNER_UID).get());
  await assertFails(stranger.collection("friendCodes").doc("SL-OWN1").get());
  await assertFails(stranger.collection("socialPosts").where("visibility", "==", "COMMUNITY").get());

  await assertFails(
    revoked.collection("users").doc(REVOKED_UID).set({ ...blockedProfile, userId: REVOKED_UID })
  );

  // Allowlisted non-admin (Alice) cannot enumerate allowedEmails, escalate role, or modify appConfig
  await assertSucceeds(alice.collection("allowedEmails").doc(ALICE_EMAIL).get());
  await assertFails(alice.collection("allowedEmails").doc(BOB_EMAIL).get());
  await assertFails(alice.collection("allowedEmails").get());
  await assertFails(alice.collection("allowedEmails").doc(ALICE_EMAIL).set({ enabled: true, role: "admin" }));
  await assertFails(alice.collection("appConfig").doc("client").set({ minVersionCode: 1 }));
});

test("UserProfile: allowlisted owner create/update works; cross-user, future timestamp, and shadow fields fail", async () => {
  await seedAllowlist({
    [ALICE_EMAIL]: { enabled: true },
    [BOB_EMAIL]: {},
  });

  const alice = authedDb(ALICE_UID, ALICE_EMAIL);
  const bob = authedDb(BOB_UID, BOB_EMAIL);
  const now = pastDate(10000);

  const validProfile = {
    userId: ALICE_UID,
    displayName: "Alice Lifter",
    friendCode: "SL-7K4M",
    goal: "LOSE_FAT",
    activeProgramId: "prog_ulppl",
    unitSystem: "LBS",
    friendUids: [],
    reminderEnabled: true,
    reminderHour: 18,
    reminderMinute: 0,
    reminderDays: ["MON", "TUE", "THU", "FRI", "SAT"],
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validProfile));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());

  // Cross-user read & write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      goal: "BUILD_MUSCLE",
      friendUids: [BOB_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Optional training & gym equipment preferences update succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      experienceLevel: "INTERMEDIATE",
      equipmentPreset: "DUMBBELLS_BENCH",
      availableEquipment: ["DUMBBELLS", "BENCH", "BODYWEIGHT"],
      preferredDurationMinutes: 60,
      injuryAreas: ["SHOULDERS"],
      updatedAt: pastDate(900),
    })
  );

  // Invalid equipment preset, out-of-range duration, or oversized lists are rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      equipmentPreset: "INVALID_PRESET",
      updatedAt: pastDate(800),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      preferredDurationMinutes: 500,
      updatedAt: pastDate(800),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      injuryAreas: ["A", "B", "C", "D", "E", "F", "G"],
      updatedAt: pastDate(800),
    })
  );

  // Shadow/ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      goal: "STRENGTH",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("User subcollections (programs, exercises, workouts, insights): owner CRUD & list work; cross-user denied", async () => {
  await seedAllowlist({
    [ALICE_EMAIL]: { enabled: true },
    [BOB_EMAIL]: { enabled: true },
  });

  const alice = authedDb(ALICE_UID, ALICE_EMAIL);
  const bob = authedDb(BOB_UID, BOB_EMAIL);
  const now = pastDate(8000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("programs").doc("prog_ulppl").set({
      userId: ALICE_UID,
      name: "5-Day ULPPL",
      phaseLabel: "Phase 2 • Lose Fat",
      goal: "LOSE_FAT",
      days: [{ dayKey: "MON", title: "Upper", restDay: false }],
      custom: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("programs").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("programs").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("exercises").doc("ex_squat").set({
      userId: ALICE_UID,
      name: "Barbell Back Squat",
      primaryMuscle: "Quadriceps",
      secondaryMuscles: ["Glutes", "Abs"],
      equipment: "Barbell",
      unilateral: false,
      defaultRestSeconds: 120,
      thumbnailKey: "lower",
      custom: false,
      notes: "Brace core before descent",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("exercises").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("workouts").doc("sess_01").set({
      userId: ALICE_UID,
      programId: "prog_ulppl",
      dayKey: "TUE",
      weekKey: "2026-W48",
      title: "Lower 1",
      focusSubtitle: "Quad Focused",
      durationSeconds: 3120,
      totalVolumeLbs: 14250,
      prCount: 2,
      activityType: "STRENGTH",
      exercises: [{ exerciseId: "ex_squat", name: "Barbell Back Squat", sets: [] }],
      notes: "Felt explosive on top sets",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("workouts").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("workouts").doc("sess_01").get());

  // Owner can reschedule a workout session to an earlier date (dayKey, weekKey, createdAt <= request.time)
  const twoWeeksAgo = pastDate(14 * 24 * 60 * 60 * 1000);
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("workouts").doc("sess_01").update({
      dayKey: "MON",
      weekKey: "2026-W46",
      createdAt: twoWeeksAgo,
      updatedAt: pastDate(1000),
    })
  );
  // Reject future createdAt when rescheduling
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("workouts").doc("sess_01").update({
      dayKey: "WED",
      weekKey: "2026-W50",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: pastDate(1000),
    })
  );
  // Reject cross-user reschedule & immutable userId tampering
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("workouts").doc("sess_01").update({
      dayKey: "FRI",
      weekKey: "2026-W46",
      createdAt: twoWeeksAgo,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("workouts").doc("sess_01").update({
      userId: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("insights").doc("rev_01").set({
      userId: ALICE_UID,
      headline: "Strong Lower Body Momentum",
      summary: "Quad volume and top-set 1RM increased smoothly.",
      readinessScore: 88,
      recommendations: [{ exerciseName: "Barbell Back Squat", actionType: "INCREASE_LOAD", applied: false }],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("insights").get());
});

test("PublicProfile & FriendCodes: get works for allowlisted users, list denied, writes owner-only", async () => {
  await seedAllowlist({
    [ALICE_EMAIL]: { enabled: true },
    [BOB_EMAIL]: { enabled: true },
  });

  const alice = authedDb(ALICE_UID, ALICE_EMAIL);
  const bob = authedDb(BOB_UID, BOB_EMAIL);
  const now = pastDate(5000);

  await assertSucceeds(
    alice.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Lifter",
      friendCode: "SL-7K4M",
      goal: "LOSE_FAT",
      totalWorkouts: 12,
      totalVolumeLbs: 124000,
      currentStreakDays: 4,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("friendCodes").doc("SL-7K4M").set({
      userId: ALICE_UID,
      displayName: "Alice Lifter",
      friendCode: "SL-7K4M",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bob.collection("friendCodes").doc("SL-7K4M").get());
  await assertSucceeds(bob.collection("publicProfiles").doc(ALICE_UID).get());
  await assertFails(bob.collection("friendCodes").get());
  await assertFails(bob.collection("publicProfiles").get());
  await assertFails(bob.collection("publicProfiles").doc(ALICE_UID).update({ totalWorkouts: 999 }));
});

test("SocialPosts & Comments: audience queries succeed, unfiltered fails, self-kudos toggle works", async () => {
  await seedAllowlist({
    [ALICE_EMAIL]: { enabled: true },
    [BOB_EMAIL]: { enabled: true },
    [CHARLIE_EMAIL]: { enabled: true },
  });

  const alice = authedDb(ALICE_UID, ALICE_EMAIL);
  const bob = authedDb(BOB_UID, BOB_EMAIL);
  const charlie = authedDb(CHARLIE_UID, CHARLIE_EMAIL);
  const now = pastDate(8000);

  const friendsPost = {
    authorId: ALICE_UID,
    authorName: "Alice Lifter",
    postType: "WORKOUT_SUMMARY",
    workoutTitle: "Lower 1 (Quad Focused)",
    caption: "Hit two new PRs on squats and leg extensions!",
    totalVolumeLbs: 15800,
    durationMinutes: 54,
    prCount: 2,
    muscleTags: ["Quadriceps", "Glutes", "Abs"],
    visibility: "FRIENDS",
    audienceUids: [ALICE_UID, BOB_UID],
    kudosUids: [],
    commentCount: 0,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(alice.collection("socialPosts").doc("post_1").set(friendsPost));

  await assertSucceeds(
    bob.collection("socialPosts").where("audienceUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bob.collection("socialPosts").get());

  await assertFails(charlie.collection("socialPosts").doc("post_1").get());
  await assertFails(
    charlie.collection("socialPosts").doc("post_1").update({
      kudosUids: [CHARLIE_UID],
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    bob.collection("socialPosts").doc("post_1").update({
      kudosUids: [BOB_UID],
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bob.collection("socialPosts").doc("post_1").update({
      kudosUids: [BOB_UID, CHARLIE_UID],
      updatedAt: pastDate(500),
    })
  );

  await assertFails(
    charlie.collection("socialPosts").doc("post_1").collection("comments").doc("c_forged").set({
      authorId: CHARLIE_UID,
      authorName: "Charlie",
      postAuthorId: ALICE_UID,
      visibility: "COMMUNITY",
      audienceUids: [CHARLIE_UID],
      text: "Unauthorized comment",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    bob.collection("socialPosts").doc("post_1").collection("comments").doc("c_mismatch").set({
      authorId: BOB_UID,
      authorName: "Bob",
      postAuthorId: ALICE_UID,
      visibility: "COMMUNITY",
      audienceUids: [ALICE_UID, BOB_UID],
      text: "Mismatched visibility",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    bob.collection("socialPosts").doc("post_1").collection("comments").doc("c_1").set({
      authorId: BOB_UID,
      authorName: "Bob",
      postAuthorId: ALICE_UID,
      visibility: "FRIENDS",
      audienceUids: [ALICE_UID, BOB_UID],
      text: "Huge squat PR!",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bob.collection("socialPosts").doc("post_1").update({
      commentCount: 1,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bob.collection("socialPosts").doc("post_1").collection("comments")
      .where("audienceUids", "array-contains", BOB_UID)
      .get()
  );
});

test("WeightLogs & targetWeightLbs: owner CRUD works; cross-user, unauth, invalid bounds/dateKey denied", async () => {
  await seedAllowlist({
    [ALICE_EMAIL]: { enabled: true },
    [BOB_EMAIL]: { enabled: true },
  });

  const alice = authedDb(ALICE_UID, ALICE_EMAIL);
  const bob = authedDb(BOB_UID, BOB_EMAIL);
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = pastDate(8000);

  // Create profile with optional targetWeightLbs
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Lifter",
      friendCode: "SL-7K4M",
      goal: "LOSE_FAT",
      activeProgramId: "prog_ulppl",
      unitSystem: "LBS",
      friendUids: [],
      reminderEnabled: true,
      reminderHour: 18,
      reminderMinute: 0,
      reminderDays: ["MON"],
      targetWeightLbs: 185.0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid targetWeightLbs update succeeds; negative or > 1500 fails
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      targetWeightLbs: 180.5,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      targetWeightLbs: -10,
      updatedAt: pastDate(900),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      targetWeightLbs: 2000,
      updatedAt: pastDate(900),
    })
  );

  const weightRef = alice.collection("users").doc(ALICE_UID).collection("weightLogs").doc("2026-12-11");

  // Owner create succeeds
  await assertSucceeds(
    weightRef.set({
      userId: ALICE_UID,
      dateKey: "2026-12-11",
      weightLbs: 198.2,
      notes: "Morning fasted",
      source: "MANUAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner get & list succeed
  await assertSucceeds(weightRef.get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("weightLogs").get());

  // Owner update succeeds
  await assertSucceeds(
    weightRef.update({
      weightLbs: 197.8,
      notes: "Updated morning weight",
      updatedAt: pastDate(500),
    })
  );

  // Unauthenticated and cross-user reads/writes denied
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("weightLogs").doc("2026-12-11").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("weightLogs").doc("2026-12-11").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("weightLogs").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("weightLogs").doc("2026-12-11").update({
      weightLbs: 150.0,
      updatedAt: pastDate(400),
    })
  );

  // Invalid dateKey mismatch or out-of-range weight rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("weightLogs").doc("2026-12-10").set({
      userId: ALICE_UID,
      dateKey: "2026-12-09",
      weightLbs: 198.0,
      notes: "",
      source: "MANUAL",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("weightLogs").doc("2026-12-10").set({
      userId: ALICE_UID,
      dateKey: "2026-12-10",
      weightLbs: 20.0,
      notes: "",
      source: "MANUAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner delete succeeds
  await assertSucceeds(weightRef.delete());
});

