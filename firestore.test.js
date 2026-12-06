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

function buildValidCarpoolRide(userId, overrides = {}) {
  const validTimestamp = new Date(Date.now() - 2000);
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
    createdAt: validTimestamp,
    updatedAt: validTimestamp,
    ...overrides,
  };
}

function buildValidPassportStamp(userId, stampId = "stamp_chandipur", overrides = {}) {
  const validTimestamp = new Date(Date.now() - 2000);
  return {
    userId,
    stampId,
    siteTitle: "Chandipur Vanishing Sea & Horseshoe Crab Coast",
    stampBadge: "Vanishing Sea Explorer",
    notes: "Walked 3km during low tide at 7 AM.",
    earnedAt: validTimestamp,
    updatedAt: validTimestamp,
    ...overrides,
  };
}

function buildValidCloudJournalEntry(userId, overrides = {}) {
  const validTimestamp = new Date(Date.now() - 2000);
  return {
    userId,
    title: "Sunrise at Chandipur",
    locationName: "Chandipur Beach",
    category: "Beach",
    notes: "Witnessed receding sea and red ghost crabs along the coast.",
    moodTag: "Serene",
    rating: 5,
    createdAt: validTimestamp,
    updatedAt: validTimestamp,
    ...overrides,
  };
}

function buildValidFeedbackReport(feedbackId = "fb_balasore_1", overrides = {}) {
  const now = Date.now();
  return {
    id: feedbackId,
    type: "SUGGESTION",
    category: "Tourism & Maps",
    title: "Add Chandipur tide timings widget",
    description: "Would love quick access to low tide hours at Chandipur beach.",
    userName: "Alice Mohanty",
    locality: "OT Road, Balasore",
    rating: 5,
    timestamp: now,
    status: "RECEIVED",
    devicePlatform: "ANDROID",
    ...overrides,
  };
}

function buildValidCitizenVote(userId, pollId = "poll_drainage_2026", overrides = {}) {
  return {
    pollId,
    optionId: "opt_stormwater_upgrade",
    optionLabel: "Upgrade OT Road stormwater drains",
    userId,
    votedAtTimestamp: Date.now(),
    initiativeCategory: "Infrastructure",
    source: "BALASORE_360_CITY_ESSENTIALS",
    ...overrides,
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

test("Authenticated citizen: can save Civic Eye report with camera photo & GPS coordinates", async () => {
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

  await assertFails(
    aliceDb
      .collection("user_reports")
      .doc("BLS-CIVIC-2026-9001")
      .set(buildValidUserReport(BOB_UID, "BLS-CIVIC-2026-9001"))
  );

  await assertFails(
    aliceDb
      .collection("user_reports")
      .doc("BLS-CIVIC-2026-9002")
      .set({
        ...buildValidUserReport(ALICE_UID, "BLS-CIVIC-2026-9002"),
        latitude: 125.0,
      })
  );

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

test("Carpool Rides: unauthenticated denied, future timestamps rejected, signed-in CRUD & isolation enforced", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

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

  // Tampered future timestamp rejected
  const futureDate = new Date(Date.now() + 60000);
  await assertFails(
    aliceDb
      .collection("carpool_rides")
      .doc("ride_future_ts")
      .set(buildValidCarpoolRide(ALICE_UID, { createdAt: futureDate, updatedAt: futureDate }))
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
  const created = buildValidCarpoolRide(ALICE_UID);
  await assertSucceeds(
    aliceDb.collection("carpool_rides").doc("ride_alice_1").set(created)
  );

  // Bob (signed-in) can list OPEN/FULL rides using rule-aligned query
  await assertSucceeds(
    bobDb.collection("carpool_rides").where("status", "in", ["OPEN", "FULL"]).get()
  );

  // Bob cannot update or delete Alice's ride
  await assertFails(
    bobDb.collection("carpool_rides").doc("ride_alice_1").update({
      seatsAvailable: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("carpool_rides").doc("ride_alice_1").delete());

  // Alice can update seats/status while preserving createdAt & userId
  await assertSucceeds(
    aliceDb.collection("carpool_rides").doc("ride_alice_1").update({
      seatsAvailable: 0,
      status: "FULL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can delete her own ride
  await assertSucceeds(aliceDb.collection("carpool_rides").doc("ride_alice_1").delete());
});

test("User subcollections (heritage_passport, travel_journal, grounded_queries): strict owner-only isolation", async () => {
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
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("grounded_queries").get()
  );

  // Future timestamp rejected on passport & journal
  const futureDate = new Date(Date.now() + 60000);
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("heritage_passport")
      .doc("stamp_future")
      .set(buildValidPassportStamp(ALICE_UID, "stamp_future", { earnedAt: futureDate }))
  );

  // Alice creates, reads, and updates her passport stamp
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
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("heritage_passport")
      .doc("stamp_chandipur")
      .update({
        notes: "Updated sunrise memory at Chandipur!",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Alice saves and reads grounded AI Search & Maps query history
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("grounded_queries")
      .doc("q_maps_chandipur")
      .set({
        userId: ALICE_UID,
        query: "Best hospitals and hotels near Chandipur Beach Balasore",
        groundingType: "SEARCH_AND_MAPS",
        timestamp: Date.now(),
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("grounded_queries").get()
  );

  // Bob cannot read or write Alice's private subcollections
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("heritage_passport").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("grounded_queries").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("grounded_queries")
      .doc("q_spoof")
      .set({
        userId: ALICE_UID,
        query: "Spoofed query",
        groundingType: "SEARCH",
        timestamp: Date.now(),
      })
  );

  // Alice creates, reads, and deletes her cloud travel journal entry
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
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("travel_journal").doc("entry_1").delete()
  );
});

test("Hardened community collections: feedback, citizen_votes, news_article_views, festivals_rsvp, community_forum_posts require auth & valid schema", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauthenticated writes must be denied
  await assertFails(
    unauthDb.collection("feedback").doc("fb_1").set(buildValidFeedbackReport("fb_1"))
  );
  await assertFails(
    unauthDb
      .collection("citizen_votes")
      .doc(`${ALICE_UID}_poll_1`)
      .set(buildValidCitizenVote(ALICE_UID, "poll_1"))
  );
  await assertFails(
    unauthDb.collection("news_article_views").doc("news_1").set({
      articleId: "news_1",
      title: "Balasore Smart City Update",
      category: "District",
      viewCount: 12,
      lastViewedAt: Date.now(),
    })
  );
  await assertFails(
    unauthDb.collection("festivals_rsvp").doc("fest_balasore_mahotsav").set({
      eventId: "fest_balasore_mahotsav",
      titleEn: "Balasore Mahotsav",
      attendeeCount: 45,
      updatedAt: Date.now(),
    })
  );
  await assertFails(
    unauthDb.collection("community_forum_posts").doc("post_1").set({
      postId: "post_1",
      title: "Best street food near Station Chhak",
      body: "Dahi Bara Aloo Dum near Gandhi Smruti Bhawan is great.",
      category: "Food",
      authorName: "Alice",
      createdAtMs: Date.now(),
      upvotes: 1,
      updatedAt: Date.now(),
    })
  );

  // Signed-in Alice succeeds with valid payloads
  await assertSucceeds(
    aliceDb.collection("feedback").doc("fb_1").set(buildValidFeedbackReport("fb_1"))
  );
  await assertSucceeds(
    aliceDb
      .collection("citizen_votes")
      .doc(`${ALICE_UID}_poll_1`)
      .set(buildValidCitizenVote(ALICE_UID, "poll_1"))
  );
  await assertSucceeds(
    aliceDb.collection("news_article_views").doc("news_1").set({
      articleId: "news_1",
      title: "Balasore Smart City Update",
      category: "District",
      viewCount: 12,
      lastViewedAt: Date.now(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("festivals_rsvp").doc("fest_balasore_mahotsav").set({
      eventId: "fest_balasore_mahotsav",
      titleEn: "Balasore Mahotsav",
      attendeeCount: 45,
      updatedAt: Date.now(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("community_forum_posts").doc("post_1").set({
      postId: "post_1",
      title: "Best street food near Station Chhak",
      body: "Dahi Bara Aloo Dum near Gandhi Smruti Bhawan is great.",
      category: "Food",
      authorName: "Alice",
      createdAtMs: Date.now(),
      upvotes: 1,
      updatedAt: Date.now(),
    })
  );

  // Spoofed citizen vote userId or invalid feedback rating rejected
  await assertFails(
    aliceDb
      .collection("citizen_votes")
      .doc(`${BOB_UID}_poll_1`)
      .set(buildValidCitizenVote(BOB_UID, "poll_1"))
  );
  await assertFails(
    bobDb.collection("citizen_votes").doc(`${ALICE_UID}_poll_1`).delete()
  );
  await assertFails(
    aliceDb
      .collection("feedback")
      .doc("fb_bad_rating")
      .set(buildValidFeedbackReport("fb_bad_rating", { rating: 9 }))
  );

  // Public reads still work for unauthenticated guests
  await assertSucceeds(unauthDb.collection("feedback").limit(10).get());
  await assertSucceeds(unauthDb.collection("citizen_votes").limit(10).get());
  await assertSucceeds(unauthDb.collection("news_article_views").limit(10).get());
  await assertSucceeds(unauthDb.collection("festivals_rsvp").limit(10).get());
  await assertSucceeds(unauthDb.collection("community_forum_posts").limit(10).get());
});

test("Smart Citizen Hub: blood_donors protects phone PII behind auth and local_listings enforces owner writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validDonor = {
    id: "donor_alice_1",
    userId: ALICE_UID,
    name: "Alice Mohanty",
    bloodGroup: "O+",
    hospitalPreference: "Both FMMCH & DHH",
    locality: "OT Road, Balasore",
    phone: "9437011223",
    isAvailableNow: true,
    updatedAtMs: Date.now(),
  };

  const validListing = {
    id: "listing_alice_1",
    userId: ALICE_UID,
    category: "PG_HOSTEL",
    title: "FMU Gate Student PG",
    locality: "Vyasa Vihar, Nuapadhi",
    priceOrSalary: "₹3,200 / month",
    contactName: "Alice",
    phone: "9437011223",
    details: "Furnished room near FM University.",
    createdAtMs: Date.now(),
  };

  // Unauthenticated cannot read or write blood_donors (protects phone PII)
  await assertFails(unauthDb.collection("blood_donors").limit(10).get());
  await assertFails(unauthDb.collection("blood_donors").doc("donor_alice_1").set(validDonor));

  // Unauthenticated can read local_listings, cannot write
  await assertSucceeds(unauthDb.collection("local_listings").limit(10).get());
  await assertFails(unauthDb.collection("local_listings").doc("listing_alice_1").set(validListing));

  // Invalid blood group rejected
  await assertFails(
    aliceDb.collection("blood_donors").doc("donor_bad").set({ ...validDonor, id: "donor_bad", bloodGroup: "Z+" })
  );

  // Valid signed-in donor registration & listing creation succeed
  await assertSucceeds(aliceDb.collection("blood_donors").doc("donor_alice_1").set(validDonor));
  await assertSucceeds(bobDb.collection("blood_donors").limit(10).get());
  await assertSucceeds(aliceDb.collection("local_listings").doc("listing_alice_1").set(validListing));

  // Bob cannot delete or tamper with Alice's donor profile or listing
  await assertFails(bobDb.collection("blood_donors").doc("donor_alice_1").delete());
  await assertFails(bobDb.collection("local_listings").doc("listing_alice_1").delete());
  await assertSucceeds(aliceDb.collection("blood_donors").doc("donor_alice_1").delete());
  await assertSucceeds(aliceDb.collection("local_listings").doc("listing_alice_1").delete());
});

test("Citizen Plus Hub: lost_and_found_items allows public read, validates schema, and enforces owner CRUD", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validPost = {
    id: "lf_alice_1",
    userId: ALICE_UID,
    postType: "FOUND",
    itemTitle: "Student ID Card near Station Square",
    locality: "Station Square, Balasore",
    details: "Found near auto stand, submitted at traffic booth.",
    contactName: "Alice Mohanty",
    contactHint: "Station Square Traffic Booth",
    status: "OPEN",
    createdAtMs: Date.now(),
  };

  // Public read allowed, unauthenticated write denied
  await assertSucceeds(unauthDb.collection("lost_and_found_items").limit(10).get());
  await assertFails(unauthDb.collection("lost_and_found_items").doc("lf_alice_1").set(validPost));

  // Invalid postType rejected
  await assertFails(
    aliceDb.collection("lost_and_found_items").doc("lf_bad").set({ ...validPost, id: "lf_bad", postType: "STOLEN" })
  );

  // Valid signed-in create succeeds; Bob cannot tamper or delete
  await assertSucceeds(aliceDb.collection("lost_and_found_items").doc("lf_alice_1").set(validPost));
  await assertFails(
    bobDb.collection("lost_and_found_items").doc("lf_alice_1").update({ status: "RESOLVED" })
  );
  await assertFails(bobDb.collection("lost_and_found_items").doc("lf_alice_1").delete());

  // Owner can mark resolved and delete
  await assertSucceeds(
    aliceDb.collection("lost_and_found_items").doc("lf_alice_1").update({ status: "RESOLVED" })
  );
  await assertSucceeds(aliceDb.collection("lost_and_found_items").doc("lf_alice_1").delete());
});


