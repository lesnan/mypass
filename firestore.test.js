const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_vault_123";
const BOB_UID = "bob_vault_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read, list, create, or delete passwords", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const col = unauthDb.collection("users").doc(ALICE_UID).collection("passwords");

  await assertFails(col.get());
  await assertFails(col.doc("pw_1").get());
  await assertFails(
    col.doc("pw_1").set({
      userId: ALICE_UID,
      title: "Gmail",
      username: "alice@gmail.com",
      password: "StrongPassword!23",
      category: "Sosial",
      favorite: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: Kotlin create, partial update, favorite toggle, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceCol = aliceDb.collection("users").doc(ALICE_UID).collection("passwords");
  const created = new Date(Date.now() - 10000);

  // Create without optional fields (website/notes omitted)
  await assertSucceeds(
    aliceCol.doc("pw_1").set({
      userId: ALICE_UID,
      title: "Gmail",
      username: "alice@gmail.com",
      password: "MySecretPassword#99",
      category: "Kerja",
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create with optional fields present
  await assertSucceeds(
    aliceCol.doc("pw_2").set({
      userId: ALICE_UID,
      title: "BCA Mobile",
      username: "081234567890",
      password: "BankPin$Strong88",
      category: "Perbankan",
      website: "https://klikbca.com",
      notes: "Akun tabungan utama",
      favorite: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List subcollection succeeds (empty or populated)
  await assertSucceeds(aliceCol.get());

  // Partial update: toggle favorite only
  await assertSucceeds(
    aliceCol.doc("pw_1").update({
      favorite: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: edit details preserving createdAt and userId
  await assertSucceeds(
    aliceCol.doc("pw_1").update({
      title: "Gmail Kerja",
      username: "alice.work@gmail.com",
      password: "UpdatedPassword!456",
      category: "Kerja",
      website: "https://mail.google.com",
      notes: "2FA aktif",
      favorite: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete succeeds
  await assertSucceeds(aliceCol.doc("pw_2").delete());
});

test("Cross-user isolation: Alice cannot read, list, write, or delete Bob's passwords", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("passwords")
      .doc("bob_pw_1")
      .set({
        userId: BOB_UID,
        title: "GitHub",
        username: "bobdev",
        password: "BobSecret!123",
        category: "Kerja",
        favorite: false,
        createdAt: new Date(Date.now() - 10000),
        updatedAt: new Date(Date.now() - 10000),
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("passwords");

  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_pw_1").get());
  await assertFails(
    bobCol.doc("bob_pw_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobCol.doc("bob_pw_1").delete());
});

test("Schema & Red Team rejections: ghost fields, @DocumentId 'id', bad category, immutable createdAt, future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceCol = aliceDb.collection("users").doc(ALICE_UID).collection("passwords");
  const validTime = new Date(Date.now() - 5000);

  // Reject 'id' field in document body
  await assertFails(
    aliceCol.doc("pw_bad_id").set({
      id: "pw_bad_id",
      userId: ALICE_UID,
      title: "Test",
      username: "u",
      password: "p",
      category: "Lainnya",
      favorite: false,
      createdAt: validTime,
      updatedAt: validTime,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceCol.doc("pw_ghost").set({
      userId: ALICE_UID,
      title: "Test",
      username: "u",
      password: "p",
      category: "Lainnya",
      favorite: false,
      isAdmin: true,
      createdAt: validTime,
      updatedAt: validTime,
    })
  );

  // Reject invalid category enum
  await assertFails(
    aliceCol.doc("pw_bad_cat").set({
      userId: ALICE_UID,
      title: "Test",
      username: "u",
      password: "p",
      category: "InvalidCategory",
      favorite: false,
      createdAt: validTime,
      updatedAt: validTime,
    })
  );

  // Reject oversized title (> 80 chars)
  await assertFails(
    aliceCol.doc("pw_long_title").set({
      userId: ALICE_UID,
      title: "A".repeat(81),
      username: "u",
      password: "p",
      category: "Lainnya",
      favorite: false,
      createdAt: validTime,
      updatedAt: validTime,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceCol.doc("pw_future").set({
      userId: ALICE_UID,
      title: "Future",
      username: "u",
      password: "p",
      category: "Lainnya",
      favorite: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Seed valid doc and verify immutable createdAt & userId cannot be changed
  await assertSucceeds(
    aliceCol.doc("pw_valid").set({
      userId: ALICE_UID,
      title: "Valid",
      username: "u",
      password: "p",
      category: "Lainnya",
      favorite: false,
      createdAt: validTime,
      updatedAt: validTime,
    })
  );

  await assertFails(
    aliceCol.doc("pw_valid").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceCol.doc("pw_valid").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
