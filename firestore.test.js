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

test("Unauthenticated context is denied on all user-scoped collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create and update user profile, project, file, session, and message", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const nowish = new Date(Date.now() - 1000);

  // User profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      email: "alice@example.com",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Project create (NO @DocumentId id field)
  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_1");

  await assertSucceeds(
    projRef.set({
      userId: ALICE_UID,
      name: "Web Portfolio",
      stack: "WEB",
      preferredBridge: "INTERNAL_SANDBOX",
      workspaceDirName: "web_portfolio_1",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject @DocumentId 'id' inside write body
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_bad")
      .set({
        id: "proj_bad",
        userId: ALICE_UID,
        name: "Invalid",
        stack: "WEB",
        preferredBridge: "AUTO",
        workspaceDirName: "bad_1",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Partial update on project
  await assertSucceeds(
    projRef.update({
      name: "Web Portfolio v2",
      preferredBridge: "TERMUX",
      updatedAt: nowish,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    projRef.update({
      createdAt: nowish,
      updatedAt: nowish,
    })
  );

  // File meta create & partial update
  const fileRef = projRef.collection("files").doc("file_index_html");
  await assertSucceeds(
    fileRef.set({
      userId: ALICE_UID,
      projectId: "proj_1",
      relativePath: "index.html",
      mimeType: "text/html",
      sizeBytes: 128,
      previewSnippet: "<h1>Hello</h1>",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    fileRef.update({
      sizeBytes: 256,
      previewSnippet: "<h1>Hello Gemi s3</h1>",
      updatedAt: nowish,
    })
  );

  // Session create & list on empty/populated subcollections
  const sessionRef = projRef.collection("sessions").doc("sess_1");
  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      projectId: "proj_1",
      title: "Build landing page",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(projRef.collection("sessions").get());
  await assertSucceeds(projRef.collection("files").get());

  // Message create (with optional attachmentSummary omitted)
  await assertSucceeds(
    sessionRef.collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      sessionId: "sess_1",
      role: "user",
      text: "Create index.html",
      thinkEnabled: true,
      searchEnabled: false,
      createdAt: nowish,
    })
  );

  // Messages are immutable on update
  await assertFails(
    sessionRef.collection("messages").doc("msg_1").update({
      text: "Tampered",
    })
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's resources", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const past = new Date(Date.now() - 5000);
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set({
        userId: ALICE_UID,
        name: "Secret Rust CLI",
        stack: "RUST",
        preferredBridge: "TERMUX",
        workspaceDirName: "secret_rust",
        createdAt: past,
        updatedAt: past,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .delete()
  );
});

test("Validation bounds reject future timestamps, invalid enum stack, and orphan files", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const future = new Date(Date.now() + 60_000);
  const past = new Date(Date.now() - 5000);

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_future")
      .set({
        userId: ALICE_UID,
        name: "Future",
        stack: "PYTHON",
        preferredBridge: "AUTO",
        workspaceDirName: "future_1",
        createdAt: future,
        updatedAt: future,
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_bad_stack")
      .set({
        userId: ALICE_UID,
        name: "Bad Stack",
        stack: "INVALID_STACK",
        preferredBridge: "AUTO",
        workspaceDirName: "bad_stack",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Orphan file without existing parent project must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("missing_proj")
      .collection("files")
      .doc("orphan_1")
      .set({
        userId: ALICE_UID,
        projectId: "missing_proj",
        relativePath: "main.py",
        mimeType: "text/x-python",
        sizeBytes: 10,
        previewSnippet: "print(1)",
        createdAt: past,
        updatedAt: past,
      })
  );
});
