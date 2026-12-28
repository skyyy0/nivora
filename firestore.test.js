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

test("Unauthenticated user cannot read or write any Nivora collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("cookies").doc("c1").set({ name: "sid", value: "x" })
  );
});

test("Cookies collection is strictly denied even for authenticated owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("cookies").doc("c1").set({
      domain: "example.com",
      name: "session",
      value: "secret",
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("cookies").get()
  );
});

test("User profile create/update succeeds with valid schema and delete is denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      displayName: "Rani",
      themeMode: "DARK",
      fontScale: 100,
      desktopMode: false,
      defaultEngineId: "google",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      fontScale: 115,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject deleting user profile
  await assertFails(alice.collection("users").doc(ALICE_UID).delete());

  // Reject invalid fontScale & ghost field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      fontScale: 150,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Bookmarks, folders, history, and blocklist follow owner isolation and strict schema", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Valid bookmark create (no @DocumentId `id` field)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
      url: "https://developer.android.com",
      title: "Android Developers",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject bookmark with extra `id` field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_2").set({
      id: "bm_2",
      url: "https://example.com",
      title: "Bad",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid list query on empty and populated user subcollections
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("history").get()
  );

  // Cross-user access denied
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );

  // Partial update preserves createdAt
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").update({
      title: "Android Docs",
      deletedAt: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Mutating createdAt denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("folders").doc("f_future").set({
      name: "Future",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid folder, history, and blocklist rules
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("folders").doc("f_work").set({
      name: "Kerja",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("history").doc("h_1").set({
      url: "https://kompas.com",
      title: "Kompas",
      visitCount: 3,
      visitedAt: Date.now() - 2000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("blocklist").doc("r_1").set({
      pattern: "doubleclick.net",
      category: "IKLAN",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Ads and partner_content enforce verified Developer and Partner roles", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const regular = testEnv.authenticatedContext("user_1", { email: "random@gmail.com", email_verified: true }).firestore();
  const unverifiedDev = testEnv.authenticatedContext("fake_dev", { email: "sekay77771@gmail.com", email_verified: false }).firestore();
  const partner = testEnv.authenticatedContext("partner_1", { email: "ap8607345@gmail.com", email_verified: true }).firestore();
  const dev = testEnv.authenticatedContext("dev_1", { email: "sekay77771@gmail.com", email_verified: true }).firestore();
  const ts = new Date(Date.now() - 5000);

  // Public read on ads allowed
  await assertSucceeds(unauth.collection("ads").get());

  // Regular and unverified developer cannot create ads
  await assertFails(
    regular.collection("ads").doc("ad_reg").set({
      title: "Spam", targetUrl: "https://example.com", size: "SMALL",
      enabled: true, ownerUid: "user_1", ownerRole: "PARTNER", createdAt: ts, updatedAt: ts,
    })
  );
  await assertFails(
    unverifiedDev.collection("ads").doc("ad_unv").set({
      title: "Fake", targetUrl: "https://example.com", size: "LARGE",
      enabled: true, ownerUid: "fake_dev", ownerRole: "DEVELOPER", createdAt: ts, updatedAt: ts,
    })
  );

  // Partner can create SMALL ad only, rejected on MEDIUM/LARGE
  await assertSucceeds(
    partner.collection("ads").doc("ad_partner_small").set({
      title: "Promo Partner", description: "Banner kecil", targetUrl: "https://skydev.cyou",
      size: "SMALL", enabled: true, ownerUid: "partner_1", ownerRole: "PARTNER", createdAt: ts, updatedAt: ts,
    })
  );
  await assertFails(
    partner.collection("ads").doc("ad_partner_big").set({
      title: "Promo Besar", targetUrl: "https://skydev.cyou",
      size: "LARGE", enabled: true, ownerUid: "partner_1", ownerRole: "PARTNER", createdAt: ts, updatedAt: ts,
    })
  );

  // Developer can create any size ad and partner content
  await assertSucceeds(
    dev.collection("ads").doc("ad_dev_full").set({
      title: "Skydev Official", description: "Situs resmi pengembang",
      targetUrl: "https://skydev.cyou", imageUrl: "https://skydev.cyou/banner.png",
      size: "FULL", enabled: true, ownerUid: "dev_1", ownerRole: "DEVELOPER", createdAt: ts, updatedAt: ts,
    })
  );
  await assertSucceeds(
    dev.collection("partner_content").doc("pc_1").set({
      title: "Akses Beta Partner", body: "Catatan rilis Nivora.", category: "Rilis",
      tier: "PARTNER", authorName: "skydev", createdAt: ts, updatedAt: ts,
    })
  );
  await assertSucceeds(
    dev.collection("partner_content").doc("pc_dev").set({
      title: "Internal Dev", body: "Konfigurasi rahasia dev.", category: "Internal",
      tier: "DEVELOPER", authorName: "skydev", createdAt: ts, updatedAt: ts,
    })
  );

  // Partner reads only tier == PARTNER; regular user denied
  await assertSucceeds(partner.collection("partner_content").where("tier", "==", "PARTNER").get());
  await assertFails(partner.collection("partner_content").doc("pc_dev").get());
  await assertFails(regular.collection("partner_content").where("tier", "==", "PARTNER").get());
});

