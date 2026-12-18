const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_foodie_01";
const BOB_UID = "bob_foodie_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validFlavorMap() {
  return { umami: 8.5, heat: 6.0, acid: 7.0, sweet: 4.5, crunch: 9.0 };
}

function validAxisMap() {
  return { taste: 9.5, freshness: 8.0, doneness: 9.0, presentation: 8.5 };
}

function validUserProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Chef Alice",
    avatarHandle: "@yuzu_slayer",
    activeMode: "REAL",
    bio: "Chasing crispy edges and umami bombs.",
    homeCity: "Los Angeles",
    favoriteCuisines: ["Japanese", "Korean"],
    realPhotoUrl: "",
    mascotAvatarPath: "",
    mascotPrompt: "",
    unlockedBadges: ["First Bite"],
    flavorDna: validFlavorMap(),
    calibrated: true,
    reviewCount: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPublicProfile(uid, ts) {
  return {
    userId: uid,
    publicScope: "PUBLIC",
    displayName: "Chef Alice",
    avatarHandle: "@yuzu_slayer",
    activeMode: "REAL",
    bio: "Chasing crispy edges and umami bombs.",
    homeCity: "Los Angeles",
    favoriteCuisines: ["Japanese", "Korean"],
    realPhotoUrl: "",
    mascotAvatarPath: "",
    unlockedBadges: ["First Bite"],
    flavorDna: validFlavorMap(),
    reviewCount: 2,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validViralDish(uid, ts) {
  return {
    createdBy: uid,
    feedScope: "PUBLIC",
    dishName: "Seared Hokkaido Scallops",
    placeId: "place_scallops_01",
    restaurantName: "Kuro Night Kitchen",
    address: "412 Arts District Way, Los Angeles, CA",
    neighborhood: "Arts District",
    mapsUrl: "https://www.google.com/maps/search/?api=1&query=Kuro+Night+Kitchen",
    cuisineTag: "Japanese Fusion",
    coverPhotoRef: "drawable:scallops",
    crackCount: 18,
    wackCount: 2,
    reviewCount: 20,
    crackRatio: 0.9,
    averageCompositeScore: 8.8,
    axisAverages: validAxisMap(),
    flavorAverages: validFlavorMap(),
    aiConsensusSummary: "Why It's Crack: Deep brown-butter sear and sweet scallop interior.",
    trendingVelocity: 94.0,
    primaryTags: ["#UmamiBomb", "#WorthTheLine"],
    latitude: 34.0407,
    longitude: -118.2351,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDishReview(uid, dishId, visibility, ts) {
  return {
    dishId,
    dishName: "Seared Hokkaido Scallops",
    restaurantName: "Kuro Night Kitchen",
    userId: uid,
    authorDisplayName: "Chef Alice",
    authorAvatarRef: "",
    authorMode: "REAL",
    verdict: "CRACK",
    manualOverride: false,
    compositeScore: 8.9,
    granularScores: validAxisMap(),
    flavorRadar: validFlavorMap(),
    notes: "Incredible caramelization and bright snap peas.",
    spatialPins: [{ x: 0.45, y: 0.52, label: "Golden sear = Crack", verdict: "CRACK" }],
    photoUrls: ["drawable:scallops"],
    scanFrameUrls: [],
    trendingTags: ["#UmamiBomb"],
    visibility,
    locationMode: "EXACT_VENUE",
    cosignCount: 0,
    callWackCount: 0,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("viralDishes").where("feedScope", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("dishReviews").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("viralDishes").doc("dish_1").set(validViralDish(ALICE_UID, ts)));
});

test("User profile enforces strict owner isolation, immutability, and shadow-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Alice creates her own profile
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, ts)));

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeMode: "AVATAR",
      avatarHandle: "@crispy_king",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read or modify Alice's private profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ bio: "Hacked", updatedAt: new Date(Date.now() - 500) }));

  // Future timestamp fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validUserProfile(BOB_UID, new Date(Date.now() + 60000)))
  );
});

test("ViralDishes supports filtered PUBLIC queries, rejects unfiltered queries, and validates action updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("viralDishes").doc("dish_scallops").set(validViralDish(ALICE_UID, ts)));

  // Filtered PUBLIC query succeeds
  await assertSucceeds(bobDb.collection("viralDishes").where("feedScope", "==", "PUBLIC").get());

  // Unfiltered scraping query fails
  await assertFails(bobDb.collection("viralDishes").get());

  // Bob can sync community aggregate stats
  await assertSucceeds(
    bobDb.collection("viralDishes").doc("dish_scallops").update({
      crackCount: 19,
      reviewCount: 21,
      crackRatio: 0.904,
      averageCompositeScore: 8.85,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can update Gemini AI consensus banner
  await assertSucceeds(
    bobDb.collection("viralDishes").doc("dish_scallops").update({
      aiConsensusSummary: "Why It's Crack: Dialed-in sear and bright acidity.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot hijack restaurantName or delete Alice's dish
  await assertFails(
    bobDb.collection("viralDishes").doc("dish_scallops").update({
      restaurantName: "Hijacked Bistro",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("viralDishes").doc("dish_scallops").delete());

  // Score out of bounds fails
  await assertFails(
    bobDb.collection("viralDishes").doc("dish_scallops").update({
      averageCompositeScore: 15.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("DishReviews enforces parent dish existence, privacy visibility isolation, and Co-Sign reactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Orphaned review without existing viralDish fails
  await assertFails(
    aliceDb.collection("dishReviews").doc("rev_orphan").set(validDishReview(ALICE_UID, "missing_dish", "PUBLIC", ts))
  );

  // Seed parent dish
  await assertSucceeds(aliceDb.collection("viralDishes").doc("dish_scallops").set(validViralDish(ALICE_UID, ts)));

  // Public and Private reviews succeed
  await assertSucceeds(
    aliceDb.collection("dishReviews").doc("rev_public").set(validDishReview(ALICE_UID, "dish_scallops", "PUBLIC", ts))
  );
  await assertSucceeds(
    aliceDb.collection("dishReviews").doc("rev_private").set(validDishReview(ALICE_UID, "dish_scallops", "PRIVATE", ts))
  );

  // Bob can query PUBLIC reviews and read rev_public, but CANNOT read Alice's PRIVATE journal review
  await assertSucceeds(bobDb.collection("dishReviews").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(bobDb.collection("dishReviews").doc("rev_public").get());
  await assertFails(bobDb.collection("dishReviews").doc("rev_private").get());
  await assertFails(bobDb.collection("dishReviews").get());

  // Alice can query all her own reviews including PRIVATE
  await assertSucceeds(aliceDb.collection("dishReviews").where("userId", "==", ALICE_UID).get());

  // Bob can Co-Sign Crack on a public review & write his own reaction doc
  await assertSucceeds(
    bobDb.collection("dishReviews").doc("rev_public").update({
      cosignCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("dishReviews").doc("rev_public").collection("reactions").doc(BOB_UID).set({
      userId: BOB_UID,
      reviewId: "rev_public",
      reaction: "COSIGN_CRACK",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot forge a reaction under Alice's UID or edit Alice's review notes
  await assertFails(
    bobDb.collection("dishReviews").doc("rev_public").collection("reactions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      reviewId: "rev_public",
      reaction: "CALL_WACK",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("dishReviews").doc("rev_public").update({
      notes: "Tampered note",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("PublicProfiles allows filtered discovery by signed-in users while restricting writes to owner", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Alice publishes her own public profile
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile(ALICE_UID, ts))
  );

  // Bob can view Alice's public profile and list PUBLIC profiles
  await assertSucceeds(bobDb.collection("publicProfiles").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("publicProfiles").where("publicScope", "==", "PUBLIC").get());

  // Unauthenticated access and unfiltered scraping fail
  await assertFails(unauthDb.collection("publicProfiles").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("publicProfiles").get());

  // Bob cannot edit or delete Alice's public profile or forge Alice's UID
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      bio: "Hijacked bio",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("publicProfiles").doc(ALICE_UID).delete());

  // Alice can update her own public profile
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      homeCity: "Tokyo",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Follows allows directional follow/unfollow, mutual friend queries, and blocks spoofing or self-follow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  // Alice follows Bob
  const aliceFollowsBobId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("follows").doc(aliceFollowsBobId).set({
      followerId: ALICE_UID,
      targetUserId: BOB_UID,
      createdAt: ts,
    })
  );

  // Self-follow is rejected
  await assertFails(
    aliceDb.collection("follows").doc(`${ALICE_UID}_${ALICE_UID}`).set({
      followerId: ALICE_UID,
      targetUserId: ALICE_UID,
      createdAt: ts,
    })
  );

  // Bob cannot forge a follow as Alice or delete Alice's follow
  await assertFails(
    bobDb.collection("follows").doc(`${ALICE_UID}_charlie`).set({
      followerId: ALICE_UID,
      targetUserId: "charlie",
      createdAt: ts,
    })
  );
  await assertFails(bobDb.collection("follows").doc(aliceFollowsBobId).delete());

  // Both Alice (following) and Bob (followers) can query their own edges; unfiltered scraping fails
  await assertSucceeds(aliceDb.collection("follows").where("followerId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("follows").where("targetUserId", "==", BOB_UID).get());
  await assertFails(bobDb.collection("follows").get());

  // Alice can unfollow Bob
  await assertSucceeds(aliceDb.collection("follows").doc(aliceFollowsBobId).delete());
});

test("Verified Admin can award custom badges on any profile while non-admins cannot escalate privileges", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_01", {
    email: "wadie914@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = new Date(Date.now() - 5000);

  // Alice creates her normal public profile
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile(ALICE_UID, ts))
  );

  // Alice cannot self-escalate to admin or self-grant adminBadges
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      adminBadges: ["Badge of Honor"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob (non-admin) cannot award admin badges to Alice
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      adminBadges: ["Fat Minded"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified Admin CAN award official badges to Alice's profile
  await assertSucceeds(
    adminDb.collection("publicProfiles").doc(ALICE_UID).update({
      adminBadges: ["Badge of Honor", "Fat Minded", "Dangerous to Restaurants"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can mark their own profile isAdmin: true
  await assertSucceeds(
    adminDb.collection("publicProfiles").doc("admin_uid_01").set({
      ...validPublicProfile("admin_uid_01", ts),
      isAdmin: true,
      adminBadges: ["Badge of Honor"],
    })
  );
});



