const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_driver_101";
const BOB_UID = "bob_mechanic_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const futureDate = () => new Date(Date.now() + 60000);

function validWorkshopPayload(ownerId, overrides = {}) {
  const ts = pastDate(8000);
  return {
    workshopCode: "UST-UZ-998811",
    ownerId,
    name: "Qamchiq Mobil Servis",
    region: "Qamchiq dovoni (A-373)",
    address: "A-373 trassa 224-km",
    phone: "+998 90 412 24 07",
    latitude: 41.0912,
    longitude: 70.5265,
    services: ["Dvigatel ta'miri", "Evakuator 24/7"],
    mechanics: ["Rustam Karimov (Dvigatel · 14 yil)"],
    description: "24/7 tezkor yordam",
    available24h: true,
    verifiedDoc: true,
    docNumber: "UZ-LIC-2026-0998",
    docAuthority: "Davlat Xizmatlari Markazi",
    docHash: "abcdef1234567890abcdef1234567890",
    averageRating: 4.9,
    ratingSum: 49,
    reviewCount: 10,
    published: true,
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

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("workshops").where("published", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("workshops").doc("ws_1").set(validWorkshopPayload(ALICE_UID))
  );
});

test("User profile: owner create/update succeeds; cross-user PII read & ghost field rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Azizbek",
      email: "aziz@example.com",
      encryptedPhone: "ENCv1:abc123encrypted",
      phoneMasked: "+99••••••••67",
      role: "driver",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "workshop_owner",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user PII isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Encrypted vehicle garage: owner CRUD succeeds; cross-user & bad cipher rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_1").set({
      userId: ALICE_UID,
      make: "Chevrolet",
      model: "Cobalt",
      year: 2023,
      fuelType: "Benzin",
      color: "Oq",
      encryptedPlate: "ENCv1:cipherPlate",
      encryptedVin: "ENCv1:cipherVin",
      encryptedNote: "ENCv1:cipherNote",
      encryptionAlgo: "AES-256-GCM",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );

  // Cross-user blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );

  // Plaintext / wrong algorithm rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_2").set({
      userId: ALICE_UID,
      make: "Chevrolet",
      model: "Gentra",
      year: 2022,
      fuelType: "Metan",
      color: "Qora",
      encryptedPlate: "01A777AA",
      encryptedVin: "",
      encryptedNote: "",
      encryptionAlgo: "NONE",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Binding contract: dual obligations & terminal state locking after COMPLETED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate();

  const contractRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("contracts")
    .doc("cnt_1");

  await assertSucceeds(
    contractRef.set({
      userId: ALICE_UID,
      contractCode: "SHART-1234AB",
      workshopId: "ws_1",
      workshopCode: "UST-UZ-998811",
      workshopName: "Qamchiq Mobil Servis",
      mechanicName: "Rustam Karimov",
      vehicleSummary: "Chevrolet Cobalt (2023)",
      issueSummary: "G'ildirak yorildi, zaxira kerak",
      agreedFeeUzs: 250000,
      workshopObligationAccepted: true,
      userObligationAccepted: true,
      signatureHash: "0123456789abcdef0123456789abcdef",
      status: "SIGNED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Transition to COMPLETED succeeds
  await assertSucceeds(
    contractRef.update({
      status: "COMPLETED",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: subsequent update after COMPLETED must fail
  await assertFails(
    contractRef.update({
      status: "DISPUTED",
      updatedAt: pastDate(500),
    })
  );

  // Reject unaccepted obligation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("contracts").doc("cnt_bad").set({
      userId: ALICE_UID,
      contractCode: "SHART-BAD",
      workshopId: "ws_1",
      workshopCode: "UST-UZ-998811",
      workshopName: "Qamchiq Mobil Servis",
      mechanicName: "Rustam Karimov",
      vehicleSummary: "Cobalt",
      issueSummary: "Nosozlik",
      agreedFeeUzs: 100000,
      workshopObligationAccepted: false,
      userObligationAccepted: true,
      signatureHash: "0123456789abcdef0123456789abcdef",
      status: "SIGNED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("5-box complaints & chat messages: valid creates succeed; invalid category & updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("complaints").doc("cmp_1").set({
      userId: ALICE_UID,
      categoryIndex: 1,
      categoryCode: "CONTRACT_BREACH",
      workshopCode: "UST-QMQ-101",
      workshopName: "Qamchiq Avto",
      contractCode: "SHART-1234AB",
      urgency: "CRITICAL",
      details: "Usta belgilangan vaqtda kelmadi va aloqaga chiqmadi.",
      status: "SUBMITTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Category index 6 out of 1..5 range must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("complaints").doc("cmp_bad").set({
      userId: ALICE_UID,
      categoryIndex: 6,
      categoryCode: "CONTRACT_BREACH",
      workshopCode: "",
      workshopName: "",
      contractCode: "",
      urgency: "HIGH",
      details: "Invalid category index test",
      status: "SUBMITTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Chat message create succeeds; update rejected (immutable log)
  const msgRef = aliceDb.collection("users").doc(ALICE_UID).collection("chat_messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      workshopId: "ws_1",
      workshopName: "Qamchiq Mobil Servis",
      senderRole: "USER",
      senderName: "Azizbek",
      text: "GPS koordinatamni yubordim, tezroq keling.",
      attachedCoords: "41.09120, 70.52650",
      createdAt: ts,
    })
  );
  await assertFails(msgRef.update({ text: "Tampered" }));
});

test("Workshops & reviews: Kotlin-aligned queries, tiered updates, and parent existence guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  // Alice registers verified workshop
  await assertSucceeds(
    aliceDb.collection("workshops").doc("ws_1").set(validWorkshopPayload(ALICE_UID))
  );

  // Filtered Kotlin query succeeds; unfiltered list fails
  await assertSucceeds(bobDb.collection("workshops").where("published", "==", true).get());
  await assertFails(bobDb.collection("workshops").get());

  // Non-owner cannot modify workshop core details
  await assertFails(
    bobDb.collection("workshops").doc("ws_1").update({
      name: "Hijacked Workshop",
      updatedAt: pastDate(1000),
    })
  );

  // Non-owner can submit review on existing workshop & update aggregate rating
  await assertSucceeds(
    bobDb.collection("workshops").doc("ws_1").collection("reviews").doc("rev_1").set({
      workshopId: "ws_1",
      userId: BOB_UID,
      authorName: "Bobur",
      rating: 5,
      comment: "Qorli kechada 20 daqiqada yetib kelishdi, rahmat!",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("workshops").doc("ws_1").update({
      ratingSum: 54,
      reviewCount: 11,
      averageRating: 4.9,
      updatedAt: pastDate(1000),
    })
  );

  // Orphan review for non-existent workshop fails
  await assertFails(
    bobDb.collection("workshops").doc("ws_missing").collection("reviews").doc("rev_orphan").set({
      workshopId: "ws_missing",
      userId: BOB_UID,
      authorName: "Bobur",
      rating: 4,
      comment: "Orphan review",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp tampered payload fails
  await assertFails(
    aliceDb.collection("workshops").doc("ws_future").set(
      validWorkshopPayload(ALICE_UID, { createdAt: futureDate(), updatedAt: futureDate() })
    )
  );
});
