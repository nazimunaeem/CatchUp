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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validAlertPayload(userId, override = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    sourceAppName: "WhatsApp",
    title: "Exam Update",
    body: "Midterm postponed to tomorrow 10 AM",
    category: "EXAM",
    priority: "CRITICAL",
    status: "PENDING",
    pinned: false,
    repeatIntervalMinutes: 10,
    createdAt: now,
    updatedAt: now,
    ...override,
  };
}

test("Unauthenticated users cannot read or write any CatchUp collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/alerts`).get());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/alerts/alert_1`).set(validAlertPayload(ALICE_UID)));
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/settings/preferences`).get());
});

test("Owner can create, list, partially update, and delete alerts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.doc(`users/${ALICE_UID}/alerts/alert_1`);

  await assertSucceeds(ref.set(validAlertPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/alerts`).get());

  // Partial status update preserving immutable createdAt & userId
  await assertSucceeds(
    ref.update({
      status: "ACKNOWLEDGED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field ("Shadow Update")
  await assertFails(
    ref.update({
      extraGhost: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId "id" key inside document
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_2`).set(
      validAlertPayload(ALICE_UID, { id: "alert_2" })
    )
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_3`).set(
      validAlertPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user reads and writes are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${BOB_UID}/alerts/bob_1`).set(validAlertPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/alerts/bob_1`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/alerts`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/alerts/bob_1`).update({ status: "IGNORED" }));
  await assertFails(aliceDb.doc(`users/${BOB_UID}/alerts/bob_1`).delete());
});

test("Owner can manage rules, muted patterns, and settings with strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/rules/rule_1`).set({
      userId: ALICE_UID,
      keyword: "porikkha",
      targetCategory: "EXAM",
      priority: "CRITICAL",
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid enum
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/rules/rule_2`).set({
      userId: ALICE_UID,
      keyword: "test",
      targetCategory: "INVALID_CAT",
      priority: "HIGH",
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/muted_patterns/mute_1`).set({
      userId: ALICE_UID,
      pattern: "weather",
      groupLabel: "Weather",
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).set({
      userId: ALICE_UID,
      defaultRepeatMinutes: 10,
      quietHoursEnabled: true,
      batterySaverEnabled: true,
      adaptiveBackoffEnabled: true,
      geminiEnabled: true,
      geminiSkipSensitive: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject out-of-range repeat minutes
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).update({
      defaultRepeatMinutes: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
