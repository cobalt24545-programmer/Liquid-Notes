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

function validNotePayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    folderId: "notes",
    title: "Grocery List",
    body: "- [ ] Milk\n- [x] Coffee beans\n- [ ] Sourdough",
    tags: ["errands", "home"],
    pinned: false,
    locked: false,
    deleted: false,
    paperStyle: "plain",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validFolderPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    name: "Personal",
    iconKey: "personal",
    colorHex: "#E5A00D",
    sortOrder: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write notes or folders", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("folders").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set(validNotePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("folders").doc("folder_1").set(validFolderPayload(ALICE_UID))
  );
});

test("Owner can list, create, update, soft-delete, and permanently delete notes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesRef = aliceDb.collection("users").doc(ALICE_UID).collection("notes");

  // Empty list allowed
  await assertSucceeds(notesRef.get());

  // Create valid note (no @DocumentId `id` field)
  await assertSucceeds(notesRef.doc("note_1").set(validNotePayload(ALICE_UID)));

  // Partial update: pin & edit body
  await assertSucceeds(
    notesRef.doc("note_1").update({
      title: "Weekend Grocery List",
      pinned: true,
      paperStyle: "ruled_medium",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Soft delete to Recently Deleted
  await assertSucceeds(
    notesRef.doc("note_1").update({
      deleted: true,
      pinned: false,
      deletedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete forever
  await assertSucceeds(notesRef.doc("note_1").delete());
});

test("Rejects spoofed, oversized, future-dated, or ghost-field note payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesRef = aliceDb.collection("users").doc(ALICE_UID).collection("notes");

  // Extra @DocumentId `id` field rejected
  await assertFails(notesRef.doc("note_id").set(validNotePayload(ALICE_UID, { id: "note_id" })));

  // Ghost field rejected
  await assertFails(notesRef.doc("note_ghost").set(validNotePayload(ALICE_UID, { isAdmin: true })));

  // Future timestamp rejected
  await assertFails(
    notesRef.doc("note_future").set(validNotePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Invalid paper style rejected
  await assertFails(notesRef.doc("note_style").set(validNotePayload(ALICE_UID, { paperStyle: "neon" })));

  // Spoofed userId rejected
  await assertFails(notesRef.doc("note_spoof").set(validNotePayload(BOB_UID)));

  // Oversized title rejected
  await assertFails(notesRef.doc("note_big").set(validNotePayload(ALICE_UID, { title: "a".repeat(301) })));

  // Create valid note, then reject immutable createdAt mutation
  await assertSucceeds(notesRef.doc("note_ok").set(validNotePayload(ALICE_UID)));
  await assertFails(
    notesRef.doc("note_ok").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation enforced for notes and folders", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("notes").doc("bob_note").set(validNotePayload(BOB_UID));
    await ctx.firestore().collection("users").doc(BOB_UID).collection("folders").doc("bob_folder").set(validFolderPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").update({ title: "Hijacked" }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("folders").doc("bob_folder").get());
});

test("Folder CRUD and validation rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const foldersRef = aliceDb.collection("users").doc(ALICE_UID).collection("folders");

  await assertSucceeds(foldersRef.doc("work_1").set(validFolderPayload(ALICE_UID, { name: "Work", iconKey: "work" })));
  await assertSucceeds(foldersRef.doc("work_1").update({ name: "Projects", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(foldersRef.doc("bad_icon").set(validFolderPayload(ALICE_UID, { iconKey: "invalid" })));
  await assertFails(foldersRef.doc("empty_name").set(validFolderPayload(ALICE_UID, { name: "" })));
  await assertSucceeds(foldersRef.doc("work_1").delete());
});
