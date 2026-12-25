const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SUPER_UID = "super_admin_1";
const ANALYST_UID = "analyst_1";
const OUTSIDER_UID = "outsider_1";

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

async function seedAdmin(uid, email, role, active = true) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(uid).set({
      email,
      displayName: role,
      role,
      active,
      permissions: ["ALL"],
      createdBy: SUPER_UID,
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
  });
}

test("Unauthenticated and non-admin users are denied access across collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("movies").get());
  await assertFails(unauthDb.collection("app_users").get());
  await assertFails(unauthDb.collection("audit_logs").get());

  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, {
    email: "random@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(outsiderDb.collection("movies").get());
  await assertFails(outsiderDb.collection("api_sources").get());
  await assertFails(outsiderDb.collection("admins").doc(OUTSIDER_UID).set({
    email: "random@example.com",
    displayName: "Hacker",
    role: "SUPER_ADMIN",
    active: true,
    permissions: ["ALL"],
    createdBy: OUTSIDER_UID,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));
});

test("Bootstrap Super Admin with unverified email is denied", async () => {
  const spoofDb = testEnv.authenticatedContext(SUPER_UID, {
    email: "hredoy20004@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("movies").get());

  const otherDb = testEnv.authenticatedContext("other_admin", {
    email: "hridoysrm2006@gmail.com",
    email_verified: true,
  }).firestore();
  await assertFails(otherDb.collection("movies").get());
});

test("Bootstrap Super Admin with verified email can manage movies, releases, configs, and audit logs", async () => {
  const adminDb = testEnv.authenticatedContext(SUPER_UID, {
    email: "hredoy20004@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // Valid movie create (mirrors MovieRepository payload — no `id` field)
  await assertSucceeds(
    adminDb.collection("movies").doc("movie_1").set({
      title: "Inception",
      description: "Dream heist thriller.",
      releaseYear: 2010,
      tmdbId: "27205",
      genres: ["Sci-Fi", "Thriller"],
      language: "English",
      country: "USA",
      castSummary: "Leonardo DiCaprio",
      rating: 8.8,
      runtimeMinutes: 148,
      trailerUrl: "https://example.com/trailer",
      posterUrl: "https://example.com/poster.jpg",
      backdropUrl: "https://example.com/backdrop.jpg",
      streamSources: ["https://cdn.example.com/master.m3u8"],
      subtitles: ["en"],
      featured: true,
      trending: true,
      recommended: false,
      published: true,
      scheduledPublishLabel: "",
      watchCount: 0,
      ownerId: SUPER_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Ghost field & @DocumentId `id` injection must fail
  await assertFails(
    adminDb.collection("movies").doc("movie_2").set({
      id: "movie_2",
      title: "Bad Payload",
      description: "",
      releaseYear: 2024,
      tmdbId: "",
      genres: [],
      language: "English",
      country: "USA",
      rating: 5.0,
      runtimeMinutes: 90,
      posterUrl: "",
      backdropUrl: "",
      featured: false,
      trending: false,
      recommended: false,
      published: false,
      watchCount: 0,
      ownerId: SUPER_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid partial movie update preserves createdAt
  await assertSucceeds(
    adminDb.collection("movies").doc("movie_1").update({
      published: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    adminDb.collection("movies").doc("movie_1").update({
      published: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid HTTPS + SHA-256 app release succeeds; HTTP URL or bad checksum fails
  await assertSucceeds(
    adminDb.collection("app_releases").doc("rel_100").set({
      versionName: "2.4.0",
      versionCode: 24,
      minSupportedCode: 18,
      downloadUrl: "https://releases.example.com/moviebox-2.4.0.apk",
      sha256Checksum: "a".repeat(64),
      sizeBytes: 42000000,
      changelog: "Performance improvements",
      updateType: "OPTIONAL",
      active: true,
      ownerId: SUPER_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    adminDb.collection("app_releases").doc("rel_bad").set({
      versionName: "2.4.1",
      versionCode: 25,
      minSupportedCode: 18,
      downloadUrl: "http://insecure.example.com/app.apk",
      sha256Checksum: "short",
      sizeBytes: 42000000,
      changelog: "Insecure",
      updateType: "OPTIONAL",
      active: true,
      ownerId: SUPER_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Audit log append succeeds; update/delete fail (immutable trail)
  await assertSucceeds(
    adminDb.collection("audit_logs").doc("log_1").set({
      actorUid: SUPER_UID,
      actorEmail: "hredoy20004@gmail.com",
      actorRole: "SUPER_ADMIN",
      action: "CREATE_MOVIE",
      targetCollection: "movies",
      targetId: "movie_1",
      summary: "Created movie Inception",
      createdAt: past,
    })
  );
  await assertFails(
    adminDb.collection("audit_logs").doc("log_1").update({ summary: "Tampered" })
  );
  await assertFails(
    adminDb.collection("audit_logs").doc("log_1").delete()
  );
});

test("Analyst role has read access only and cannot mutate movies or API sources", async () => {
  await seedAdmin(ANALYST_UID, "analyst@moviebox.test", "ANALYST", true);
  const analystDb = testEnv.authenticatedContext(ANALYST_UID, {
    email: "analyst@moviebox.test",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(analystDb.collection("movies").get());
  await assertSucceeds(analystDb.collection("app_users").get());
  await assertFails(
    analystDb.collection("movies").doc("movie_x").set({
      title: "Blocked",
      description: "",
      releaseYear: 2024,
      tmdbId: "",
      genres: [],
      language: "English",
      country: "USA",
      rating: 5.0,
      runtimeMinutes: 90,
      posterUrl: "",
      backdropUrl: "",
      featured: false,
      trending: false,
      recommended: false,
      published: false,
      watchCount: 0,
      ownerId: ANALYST_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Download stats counter enforces admin auth and non-negative integer counts", async () => {
  const adminDb = testEnv.authenticatedContext(SUPER_UID, {
    email: "hredoy20004@gmail.com",
    email_verified: true,
  }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, {
    email: "random@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertFails(outsiderDb.collection("download_stats").doc("summary").get());
  await assertSucceeds(
    adminDb.collection("download_stats").doc("summary").set({
      totalDownloads: 1,
      lastSource: "download_page",
      ownerId: SUPER_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    adminDb.collection("download_stats").doc("summary").update({
      totalDownloads: 2,
      lastSource: "release_v1.1.0",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    adminDb.collection("download_stats").doc("summary").update({
      totalDownloads: -5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(adminDb.collection("download_stats").doc("summary").delete());
});
