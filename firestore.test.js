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

function validFavoritePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    wallpaperId: "wh_4k_alpine",
    title: "Alpine Ridge Sunset",
    sourceName: "Wallhaven",
    thumbUrl: "https://th.wallhaven.cc/lg/ab/abc123.jpg",
    fullUrl: "https://w.wallhaven.cc/full/ab/wallhaven-abc123.jpg",
    width: 3840,
    height: 2160,
    fileSizeBytes: 4200000,
    category: "Nature",
    colors: ["#102030", "#F59E0B"],
    author: "Alex Rivera",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user: cannot read, list, create, or delete favorites", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const favRef = unauthDb.collection("users").doc(ALICE_UID).collection("favorites").doc("wh_4k_alpine");

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(favRef.get());
  await assertFails(favRef.set(validFavoritePayload(ALICE_UID)));
  await assertFails(favRef.delete());
});

test("Authenticated owner: valid Kotlin favorite create, list, update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const favCol = aliceDb.collection("users").doc(ALICE_UID).collection("favorites");
  const favRef = favCol.doc("wh_4k_alpine");

  // Empty collection list must succeed (no existing() in allow list)
  await assertSucceeds(favCol.orderBy("createdAt", "desc").get());

  // Create without @DocumentId `id` field and with null author omitted or null
  await assertSucceeds(favRef.set(validFavoritePayload(ALICE_UID, { author: null })));

  // List populated collection ordered by createdAt desc
  await assertSucceeds(favCol.orderBy("createdAt", "desc").get());

  // Partial update on mutable metadata + updatedAt while preserving immutable createdAt/userId/wallpaperId
  await assertSucceeds(
    favRef.update({
      title: "Alpine Ridge Dusk 4K",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete favorite
  await assertSucceeds(favRef.delete());
});

test("Authenticated owner: rejects @DocumentId field, future timestamps, oversized fields, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const favCol = aliceDb.collection("users").doc(ALICE_UID).collection("favorites");

  // Reject unexpected `id` field
  await assertFails(
    favCol.doc("wh_with_id").set(validFavoritePayload(ALICE_UID, { id: "wh_with_id" }))
  );

  // Reject future createdAt timestamp
  await assertFails(
    favCol.doc("wh_future").set(validFavoritePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject non-http URL scheme
  await assertFails(
    favCol.doc("wh_bad_url").set(validFavoritePayload(ALICE_UID, { fullUrl: "javascript:alert(1)" }))
  );

  // Reject oversized title (> 160 chars)
  await assertFails(
    favCol.doc("wh_long_title").set(validFavoritePayload(ALICE_UID, { title: "A".repeat(161) }))
  );

  // Create valid doc then reject immutable field updates
  await assertSucceeds(favCol.doc("wh_valid").set(validFavoritePayload(ALICE_UID)));
  await assertFails(
    favCol.doc("wh_valid").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    favCol.doc("wh_valid").update({
      wallpaperId: "wh_other",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated user: cannot read, list, write, or delete another user's favorites", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("favorites")
      .doc("bob_fav_1")
      .set(validFavoritePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("favorites");

  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_fav_1").get());
  await assertFails(bobCol.doc("alice_inject").set(validFavoritePayload(ALICE_UID)));
  await assertFails(bobCol.doc("bob_fav_1").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobCol.doc("bob_fav_1").delete());
});
