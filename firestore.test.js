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

function validMedicinePayload(uid, created) {
  return {
    userId: uid,
    barcode: "0300450449094",
    name: "Ibuprofen 200mg",
    genericName: "Ibuprofen",
    manufacturer: "MediPharm Labs",
    dosageForm: "TABLET",
    strength: "200 mg",
    lookupSource: "OpenFDA",
    expiryDateIso: "2027-08-15",
    expiryEpochMillis: 1818288000000,
    reminderDaysBefore: 14,
    quantity: 30,
    status: "ACTIVE",
    reminderSent: false,
    createdAt: created,
    updatedAt: created,
  };
}

test("Unauthenticated user cannot read or write medicines or scan_events", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/medicines`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/medicines`).doc("med_1").set(validMedicinePayload(ALICE_UID, created))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/scan_events`).get());
});

test("Owner can create, list, partial update, and delete medicine with Kotlin-aligned payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const medRef = aliceDb.collection(`users/${ALICE_UID}/medicines`).doc("med_1");

  await assertSucceeds(medRef.set(validMedicinePayload(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/medicines`).get());

  // Partial update: expiry & reminderSent + updatedAt (preserving createdAt)
  await assertSucceeds(
    medRef.update({
      expiryDateIso: "2027-09-01",
      expiryEpochMillis: 1819756800000,
      reminderSent: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    medRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & @DocumentId 'id' inside write payload
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/medicines`).doc("med_2").set({
      ...validMedicinePayload(ALICE_UID, created),
      id: "med_2",
    })
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/medicines`).doc("med_future").set(
      validMedicinePayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  await assertSucceeds(medRef.delete());
});

test("Cross-user access to medicines and scan_events is denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection(`users/${BOB_UID}/medicines`).doc("bob_med").set(
      validMedicinePayload(BOB_UID, created)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/medicines`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/medicines`).doc("bob_med").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/medicines`).doc("bob_med").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/medicines`).doc("alice_inject").set(
      validMedicinePayload(ALICE_UID, created)
    )
  );
});

test("Owner can create and update scan_events while invalid formats fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const scanRef = aliceDb.collection(`users/${ALICE_UID}/scan_events`).doc("scan_1");

  await assertSucceeds(
    scanRef.set({
      userId: ALICE_UID,
      barcode: "0300450449094",
      barcodeFormat: "EAN_13",
      lookupStatus: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    scanRef.update({
      lookupStatus: "FOUND",
      resolvedName: "Ibuprofen 200mg",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    scanRef.update({
      barcode: "99999999",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
