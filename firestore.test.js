const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "citizen_alice_balasore";
const BOB_UID = "citizen_bob_balasore";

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

function buildValidUserReport(userId, reportId = "BLS-CIVIC-2026-4123") {
  const now = Date.now();
  return {
    id: reportId,
    userId,
    userName: "Alice Mohanty",
    title: "Deep pothole near Phandi Chhak",
    category: "pothole",
    description: "Large water-filled pothole near Ward 14 OT Road junction.",
    wardLocation: "Ward 14 - OT Road / Phandi Chhak",
    status: "SUBMITTED",
    urgency: "HIGH",
    latitude: 21.4942,
    longitude: 86.9318,
    geoAddress: "OT Road, Phandi Chhak, Balasore, Odisha",
    photoBase64: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
    reportedTimestamp: now,
    lastUpdatedTimestamp: now,
  };
}

function buildValidCivicReport(userId, reportId = "BLS-CIVIC-2026-4123") {
  const now = Date.now();
  return {
    id: reportId,
    userId,
    title: "Clogged drainage near Cinema Chhak",
    category: "Drain Clog / Waterlogging",
    wardLocation: "Ward 12 - Cinema Chhak",
    description: "Stormwater drain overflowing onto road after rain.",
    status: "PENDING",
    urgency: "HIGH",
    assignedDepartment: "Drainage Desiltation Taskforce",
    reportedTimestamp: now,
    lastUpdatedTimestamp: now,
    hasPhotoAttached: true,
    photoUri: "content://com.niharsales.baleshwar360.fileprovider/civic_eye_saved_photos/issue.jpg",
    photoBase64: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
    latitude: 21.4911,
    longitude: 86.9295,
    geoAddress: "Cinema Chhak, Balasore, Odisha",
    resolutionNotes: "Report registered via Civic Eye.",
  };
}

test("Unauthenticated user: can read public civic feed but cannot submit incidents", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("user_reports").limit(20).get());
  await assertFails(
    unauthDb
      .collection("user_reports")
      .doc("BLS-CIVIC-2026-1001")
      .set(buildValidUserReport(ALICE_UID, "BLS-CIVIC-2026-1001"))
  );
  await assertFails(
    unauthDb
      .collection("civic_reports")
      .doc("BLS-CIVIC-2026-1001")
      .set(buildValidCivicReport(ALICE_UID, "BLS-CIVIC-2026-1001"))
  );
});

test("Authenticated citizen: can save Civic Eye report with camera photo & GPS coordinates to user_reports and civic_reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("user_reports")
      .doc("BLS-CIVIC-2026-4123")
      .set(buildValidUserReport(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb
      .collection("civic_reports")
      .doc("BLS-CIVIC-2026-4123")
      .set(buildValidCivicReport(ALICE_UID))
  );

  await assertSucceeds(aliceDb.collection("user_reports").limit(50).get());
});

test("Security bounds: rejects spoofed userId, invalid GPS coordinates, and oversized base64 photo", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Spoofed userId must fail
  await assertFails(
    aliceDb
      .collection("user_reports")
      .doc("BLS-CIVIC-2026-9001")
      .set(buildValidUserReport(BOB_UID, "BLS-CIVIC-2026-9001"))
  );

  // Out-of-range latitude must fail
  await assertFails(
    aliceDb
      .collection("user_reports")
      .doc("BLS-CIVIC-2026-9002")
      .set({
        ...buildValidUserReport(ALICE_UID, "BLS-CIVIC-2026-9002"),
        latitude: 125.0,
      })
  );

  // Oversized photoBase64 (> 120,000 chars) must fail
  await assertFails(
    aliceDb
      .collection("user_reports")
      .doc("BLS-CIVIC-2026-9003")
      .set({
        ...buildValidUserReport(ALICE_UID, "BLS-CIVIC-2026-9003"),
        photoBase64: "A".repeat(120001),
      })
  );
});

test("Cross-user isolation: another user cannot overwrite or delete Alice's Civic Eye incident", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const report = buildValidUserReport(ALICE_UID, "BLS-CIVIC-2026-5555");
  await assertSucceeds(
    aliceDb.collection("user_reports").doc("BLS-CIVIC-2026-5555").set(report)
  );

  await assertFails(
    bobDb
      .collection("user_reports")
      .doc("BLS-CIVIC-2026-5555")
      .update({ title: "Tampered by Bob" })
  );

  await assertFails(
    bobDb.collection("user_reports").doc("BLS-CIVIC-2026-5555").delete()
  );
});

const { FieldValue } = require(
  require.resolve("firebase/compat/app", {
    paths: [require.resolve("@firebase/rules-unit-testing")],
  })
).firestore;

function buildValidCarpoolRide(userId, overrides = {}) {
  return {
    userId,
    driverName: "Alice Mohanty",
    origin: "Balasore Railway Station",
    destination: "Balgopalpur Industrial Estate",
    corridor: "BALGOPALPUR_INDUSTRIAL",
    departureWindow: "Daily 08:30 AM",
    seatsAvailable: 3,
    fareContributionInr: 40,
    vehicleType: "Hatchback",
    contactHint: "Near Station Gate #2",
    status: "OPEN",
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
    ...overrides,
  };
}

function buildValidPassportStamp(userId, stampId = "stamp_chandipur", overrides = {}) {
  return {
    userId,
    stampId,
    siteTitle: "Chandipur Vanishing Sea & Horseshoe Crab Coast",
    stampBadge: "Vanishing Sea Explorer",
    notes: "Walked 3km during low tide at 7 AM.",
    earnedAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
    ...overrides,
  };
}

function buildValidCloudJournalEntry(userId, overrides = {}) {
  return {
    userId,
    title: "Sunrise at Chandipur",
    locationName: "Chandipur Beach",
    category: "Beach",
    notes: "Witnessed receding sea and red ghost crabs along the coast.",
    moodTag: "Serene",
    rating: 5,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
    ...overrides,
  };
}

test("Carpool Rides: unauthenticated access denied; signed-in driver CRUD, aligned list query & cross-user isolation enforced", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauthenticated cannot list or create carpool rides
  await assertFails(
    unauthDb.collection("carpool_rides").where("status", "in", ["OPEN", "FULL"]).get()
  );
  await assertFails(
    unauthDb.collection("carpool_rides").doc("ride_1").set(buildValidCarpoolRide(ALICE_UID))
  );

  // Spoofed userId rejected
  await assertFails(
    aliceDb.collection("carpool_rides").doc("ride_spoof").set(buildValidCarpoolRide(BOB_UID))
  );

  // Invalid corridor or seat count rejected
  await assertFails(
    aliceDb
      .collection("carpool_rides")
      .doc("ride_bad_corridor")
      .set(buildValidCarpoolRide(ALICE_UID, { corridor: "UNKNOWN_ROUTE" }))
  );
  await assertFails(
    aliceDb
      .collection("carpool_rides")
      .doc("ride_bad_seats")
      .set(buildValidCarpoolRide(ALICE_UID, { seatsAvailable: 12 }))
  );

  // Alice creates valid carpool ride
  await assertSucceeds(
    aliceDb.collection("carpool_rides").doc("ride_alice_1").set(buildValidCarpoolRide(ALICE_UID))
  );

  // Bob (signed-in) can list OPEN/FULL rides using rule-aligned query
  await assertSucceeds(
    bobDb.collection("carpool_rides").where("status", "in", ["OPEN", "FULL"]).get()
  );

  // Bob cannot update or delete Alice's ride
  await assertFails(
    bobDb.collection("carpool_rides").doc("ride_alice_1").update({
      seatsAvailable: 1,
      updatedAt: FieldValue.serverTimestamp(),
    })
  );
  await assertFails(bobDb.collection("carpool_rides").doc("ride_alice_1").delete());

  // Alice can update seats/status while preserving createdAt & userId
  await assertSucceeds(
    aliceDb.collection("carpool_rides").doc("ride_alice_1").update({
      seatsAvailable: 0,
      status: "FULL",
      updatedAt: FieldValue.serverTimestamp(),
    })
  );

  // Alice can delete her own ride
  await assertSucceeds(aliceDb.collection("carpool_rides").doc("ride_alice_1").delete());
});

test("Cloud Heritage Passport & Travel Journal: strict owner-only isolation under /users/{userId}", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauthenticated denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("heritage_passport").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("travel_journal").get()
  );

  // Alice creates and reads her own passport stamp
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("heritage_passport")
      .doc("stamp_chandipur")
      .set(buildValidPassportStamp(ALICE_UID, "stamp_chandipur"))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("heritage_passport").get()
  );

  // Alice updates note preserving earnedAt
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("heritage_passport")
      .doc("stamp_chandipur")
      .update({
        notes: "Updated sunrise memory at Chandipur!",
        updatedAt: FieldValue.serverTimestamp(),
      })
  );

  // Bob cannot read, write, or delete Alice's passport stamps
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("heritage_passport").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("heritage_passport")
      .doc("stamp_remuna")
      .set(buildValidPassportStamp(ALICE_UID, "stamp_remuna"))
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("heritage_passport")
      .doc("stamp_chandipur")
      .delete()
  );

  // Alice creates, reads, updates, and deletes her cloud travel journal entry
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("travel_journal")
      .doc("entry_1")
      .set(buildValidCloudJournalEntry(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("travel_journal").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("travel_journal").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("travel_journal").doc("entry_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("travel_journal").doc("entry_1").delete()
  );
});
