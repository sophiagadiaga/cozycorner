const fs = require("node:fs");
const { describe, it, before, after, beforeEach } = require("node:test");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const EMULATOR_HOST = "127.0.0.1";
const EMULATOR_PORT = 8085;

let testEnv;

function pastDate(offsetMs = 1000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate() {
  return new Date(Date.now() + 3600 * 1000);
}

function validUserProfile(uid, overrides = {}) {
  const now = pastDate();
  return {
    uid,
    handle: "@cozyreader",
    displayName: "Cozy Reader",
    email: "reader@example.com",
    photoUrl: "https://example.com/avatar.jpg",
    bio: "Warm tea and rainy pages.",
    verifiedFounder: false,
    activePalette: "peony_matcha",
    language: "EN",
    moodLabel: "Matcha Hour",
    publicProfile: true,
    spotifyUrl: "",
    spotifyConnected: false,
    appleMusicConnected: false,
    youtubeMusicConnected: false,
    hardcoverUsername: "",
    streakDays: 12,
    weeklyBookGoal: 24,
    showTulipsDecor: true,
    showCactusDecor: true,
    showCandleDecor: true,
    showFlowerDecor: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validBook(userId, overrides = {}) {
  const now = pastDate();
  return {
    userId,
    title: "The Secret History",
    author: "Donna Tartt",
    coverUrl: "https://covers.openlibrary.org/b/id/1-L.jpg",
    divisionKey: "currently_reading",
    favorite: true,
    wishlist: false,
    rating: 4.5,
    review: "Atmospheric and unforgettable.",
    pages: 559,
    releaseYear: 1992,
    tags: "Dark Academia,Literary",
    spineColorArgb: 4284316248,
    source: "hardcover",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMusicItem(userId, overrides = {}) {
  const now = pastDate();
  return {
    userId,
    title: "Lover",
    artist: "Taylor Swift",
    album: "Lover",
    coverUrl: "https://example.com/lover.jpg",
    previewUrl: "https://example.com/preview.m4a",
    formatKey: "vinyl",
    platformKey: "spotify",
    externalUrl: "https://open.spotify.com/track/123",
    durationMs: 221000,
    rating: 5,
    review: "Dreamy pastel vinyl.",
    accentColorArgb: 4293904594,
    pinnedToHome: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validThoughtNote(authorUid, overrides = {}) {
  const now = pastDate();
  return {
    authorUid,
    authorName: "Cozy Reader",
    authorHandle: "@cozyreader",
    anonymous: false,
    verifiedFounder: false,
    message: "Reading with iced matcha by the window today.",
    colorIndex: 1,
    likes: 1,
    visible: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validPublicCorner(ownerUid, overrides = {}) {
  const now = pastDate();
  return {
    ownerUid,
    displayName: "Cozy Reader",
    handle: "@cozyreader",
    verifiedFounder: false,
    mood: "Matcha Hour",
    favoriteBook: "The Secret History",
    spinningAlbum: "Lover",
    bookCoverUrl: "https://example.com/book.jpg",
    albumCoverUrl: "https://example.com/album.jpg",
    themePreviewIndex: 0,
    publicProfile: true,
    bookCount: 12,
    musicCount: 8,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: EMULATOR_HOST,
      port: EMULATOR_PORT,
      rules: fs.readFileSync("firestore.rules", "utf8"),
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

describe("Cozy Corner Firestore Security Rules", () => {
  it("denies unauthenticated access to all collections", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();

    await assertFails(anonDb.collection("users").doc("alice").get());
    await assertFails(anonDb.collection("users").doc("alice").set(validUserProfile("alice")));
    await assertFails(anonDb.collection("users").doc("alice").collection("books").get());
    await assertFails(anonDb.collection("users").doc("alice").collection("music").get());
    await assertFails(
      anonDb.collection("wall_of_thoughts").where("visible", "==", true).get()
    );
    await assertFails(
      anonDb.collection("public_corners").where("publicProfile", "==", true).get()
    );
    await assertFails(anonDb.collection("unknown_collection").doc("doc1").get());
  });

  it("enforces owner-only isolation and founder badge gate on /users/{userId}", async () => {
    const aliceDb = testEnv
      .authenticatedContext("alice", { email: "alice@example.com", email_verified: true })
      .firestore();
    const bobDb = testEnv
      .authenticatedContext("bob", { email: "bob@example.com", email_verified: true })
      .firestore();
    const spoofedFounderDb = testEnv
      .authenticatedContext("spoof", {
        email: "gadiagasophia8@gmail.com",
        email_verified: false,
      })
      .firestore();
    const realFounderDb = testEnv
      .authenticatedContext("founder_uid", {
        email: "gadiagasophia8@gmail.com",
        email_verified: true,
      })
      .firestore();

    // Owner creates valid profile
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").set(validUserProfile("alice"))
    );
    await assertSucceeds(aliceDb.collection("users").doc("alice").get());

    // Cannot list all users (PII protection)
    await assertFails(aliceDb.collection("users").get());

    // Cross-user read/write denied
    await assertFails(bobDb.collection("users").doc("alice").get());
    await assertFails(
      bobDb.collection("users").doc("alice").update({ bio: "hacked", updatedAt: pastDate(500) })
    );

    // Non-founder or unverified founder email cannot claim verifiedFounder=true
    await assertFails(
      bobDb
        .collection("users")
        .doc("bob")
        .set(validUserProfile("bob", { verifiedFounder: true }))
    );
    await assertFails(
      spoofedFounderDb
        .collection("users")
        .doc("spoof")
        .set(validUserProfile("spoof", { verifiedFounder: true }))
    );

    // Verified founder email CAN claim verifiedFounder=true
    await assertSucceeds(
      realFounderDb
        .collection("users")
        .doc("founder_uid")
        .set(
          validUserProfile("founder_uid", {
            handle: "@soooophhhhhhhh",
            displayName: "sthar reid",
            email: "gadiagasophia8@gmail.com",
            verifiedFounder: true,
          })
        )
    );

    // Partial update preserving createdAt succeeds
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").update({
        activePalette: "spritz_lilac",
        moodLabel: "Rainy Tea",
        updatedAt: pastDate(200),
      })
    );

    // Rejects immutable createdAt modification, extra field injection, and future timestamp
    await assertFails(
      aliceDb.collection("users").doc("alice").update({
        createdAt: pastDate(50),
        updatedAt: pastDate(50),
      })
    );
    await assertFails(
      aliceDb.collection("users").doc("alice").update({
        id: "alice",
        updatedAt: pastDate(50),
      })
    );
    await assertFails(
      aliceDb.collection("users").doc("alice").update({
        moodLabel: "Future",
        updatedAt: futureDate(),
      })
    );
  });

  it("enforces owner CRUD, schema bounds, and cross-user isolation on books & music subcollections", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();

    // Books CRUD
    const bookRef = aliceDb.collection("users").doc("alice").collection("books").doc("book_1");
    await assertSucceeds(bookRef.set(validBook("alice")));
    await assertSucceeds(aliceDb.collection("users").doc("alice").collection("books").get());
    await assertSucceeds(
      bookRef.update({
        divisionKey: "read",
        rating: 5,
        review: "Finished!",
        spineColorArgb: 4291234567,
        spineTextColorArgb: 4294965486,
        hasCustomSpineStyle: true,
        updatedAt: pastDate(200),
      })
    );

    // Invalid custom spine field types fail
    await assertFails(
      bookRef.update({
        spineTextColorArgb: "#FFF8EE",
        updatedAt: pastDate(150),
      })
    );

    // Invalid book payloads fail (extra 'id' field, out-of-range rating, wrong userId)
    await assertFails(
      aliceDb
        .collection("users")
        .doc("alice")
        .collection("books")
        .doc("book_bad_id")
        .set({ ...validBook("alice"), id: "book_bad_id" })
    );
    await assertFails(
      aliceDb
        .collection("users")
        .doc("alice")
        .collection("books")
        .doc("book_bad_rating")
        .set(validBook("alice", { rating: 6 }))
    );
    await assertFails(
      bobDb.collection("users").doc("alice").collection("books").doc("book_1").get()
    );
    await assertFails(bobDb.collection("users").doc("alice").collection("books").get());

    // Music CRUD
    const musicRef = aliceDb.collection("users").doc("alice").collection("music").doc("music_1");
    await assertSucceeds(musicRef.set(validMusicItem("alice")));
    await assertSucceeds(aliceDb.collection("users").doc("alice").collection("music").get());
    await assertSucceeds(
      musicRef.update({
        formatKey: "cd",
        pinnedToHome: false,
        updatedAt: pastDate(200),
      })
    );
    await assertFails(
      bobDb.collection("users").doc("alice").collection("music").doc("music_1").delete()
    );
    await assertSucceeds(bookRef.delete());
    await assertSucceeds(musicRef.delete());
  });

  it("enforces Wall of Thoughts query filter, 280-char bound, atomic +1 likes, and founder note liking", async () => {
    const founderDb = testEnv
      .authenticatedContext("founder_uid", {
        email: "gadiagasophia8@gmail.com",
        email_verified: true,
      })
      .firestore();
    const aliceDb = testEnv
      .authenticatedContext("alice", { email: "alice@example.com", email_verified: true })
      .firestore();

    // Founder pins a verified note
    const founderNoteRef = founderDb.collection("wall_of_thoughts").doc("note_founder");
    await assertSucceeds(
      founderNoteRef.set(
        validThoughtNote("founder_uid", {
          authorName: "sthar reid",
          authorHandle: "@soooophhhhhhhh",
          verifiedFounder: true,
          anonymous: false,
        })
      )
    );

    // Unfiltered list query fails because allow list requires visible == true
    await assertFails(aliceDb.collection("wall_of_thoughts").get());

    // Filtered list query succeeds
    await assertSucceeds(
      aliceDb.collection("wall_of_thoughts").where("visible", "==", true).get()
    );

    // Another user (alice) CAN increment likes by +1 on founder's verified note
    await assertSucceeds(
      aliceDb.collection("wall_of_thoughts").doc("note_founder").update({
        likes: 2,
        updatedAt: pastDate(100),
      })
    );

    // Rejects arbitrary +5 like jump or message tampering by non-author
    await assertFails(
      aliceDb.collection("wall_of_thoughts").doc("note_founder").update({
        likes: 7,
        updatedAt: pastDate(50),
      })
    );
    await assertFails(
      aliceDb.collection("wall_of_thoughts").doc("note_founder").update({
        message: "Tampered!",
        updatedAt: pastDate(50),
      })
    );

    // Rejects > 280 char note or forged verifiedFounder by regular user
    await assertFails(
      aliceDb
        .collection("wall_of_thoughts")
        .doc("note_too_long")
        .set(validThoughtNote("alice", { message: "a".repeat(281) }))
    );
    await assertFails(
      aliceDb
        .collection("wall_of_thoughts")
        .doc("note_forged")
        .set(validThoughtNote("alice", { verifiedFounder: true }))
    );

    // Non-author cannot delete founder note; founder can delete own note
    await assertFails(aliceDb.collection("wall_of_thoughts").doc("note_founder").delete());
    await assertSucceeds(founderNoteRef.delete());
  });

  it("enforces Public Cozy Corners visibility query filter and owner-only writes", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();

    // Owner can check existence via get() BEFORE public_corners/{uid} is created; non-owner cannot
    await assertSucceeds(aliceDb.collection("public_corners").doc("alice").get());
    await assertFails(bobDb.collection("public_corners").doc("alice").get());

    await assertSucceeds(
      aliceDb
        .collection("public_corners")
        .doc("alice")
        .set(validPublicCorner("alice", { publicProfile: true }))
    );

    // Unfiltered query denied; filtered publicProfile == true succeeds
    await assertFails(bobDb.collection("public_corners").get());
    await assertSucceeds(
      bobDb.collection("public_corners").where("publicProfile", "==", true).get()
    );

    // Bob cannot write to Alice's public corner
    await assertFails(
      bobDb.collection("public_corners").doc("alice").update({
        mood: "Hacked",
        updatedAt: pastDate(100),
      })
    );

    // Alice can toggle publicProfile to false; then Bob cannot get it directly
    await assertSucceeds(
      aliceDb.collection("public_corners").doc("alice").update({
        publicProfile: false,
        updatedAt: pastDate(100),
      })
    );
    await assertFails(bobDb.collection("public_corners").doc("alice").get());
    await assertSucceeds(aliceDb.collection("public_corners").doc("alice").get());
  });
});
