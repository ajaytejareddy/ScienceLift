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
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("publicProfiles").doc(ALICE_UID).get());
  await assertFails(unauth.collection("friendCodes").doc("SL-ALICE").get());
  await assertFails(unauth.collection("socialPosts").where("visibility", "==", "COMMUNITY").get());
});

test("UserProfile: owner create/update works; cross-user, future timestamp, and shadow fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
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
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(8000);

  // Program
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

  // Exercise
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

  // Workout Session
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

  // AI Insight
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

test("PublicProfile & FriendCodes: get works for signed-in users, list denied, writes owner-only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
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

  // Bob can look up Alice's friend code & public profile by exact ID
  await assertSucceeds(bob.collection("friendCodes").doc("SL-7K4M").get());
  await assertSucceeds(bob.collection("publicProfiles").doc(ALICE_UID).get());

  // Blanket list queries are blocked
  await assertFails(bob.collection("friendCodes").get());
  await assertFails(bob.collection("publicProfiles").get());
  await assertFails(bob.collection("publicProfiles").doc(ALICE_UID).update({ totalWorkouts: 999 }));
});

test("SocialPosts & Comments: audience queries succeed, unfiltered fails, self-kudos toggle works", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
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

  // Alice and Bob can query via audienceUids; unfiltered list fails
  await assertSucceeds(
    bob.collection("socialPosts").where("audienceUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bob.collection("socialPosts").get());

  // Charlie (not in audienceUids on FRIENDS post) cannot read or kudos
  await assertFails(charlie.collection("socialPosts").doc("post_1").get());
  await assertFails(
    charlie.collection("socialPosts").doc("post_1").update({
      kudosUids: [CHARLIE_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Bob (in audienceUids) can add his own kudos, cannot spoof Charlie's kudos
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

  // Charlie (not in audienceUids) cannot comment on a FRIENDS post, even with forged metadata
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

  // Bob cannot create a comment with visibility/audience that mismatches the parent post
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

  // Bob can add a comment matching the parent post and increment commentCount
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
