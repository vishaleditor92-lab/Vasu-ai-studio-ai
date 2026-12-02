const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_123";
const BOB_UID = "bob_creator_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Aarav Creates",
    email: "aarav@example.com",
    photoUrl: "https://example.com/avatar.png",
    defaultLanguage: "Hinglish",
    themeMode: "dark",
    aiModel: "gemini-3.8-flash",
    creativityLevel: "balanced",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Black Thar Night Cinematic Reel",
    toolType: "full_video_pack",
    category: "Car Story",
    language: "Hinglish",
    platform: "Instagram Reels",
    topic: "Modified Black Mahindra Thar night rain drive",
    summary: "Hook, cinematic 5-scene breakdown, voiceover script, and viral hashtags.",
    sections: [
      { heading: "Video Hook", body: "Jab raat ko baarish mein Black Thar nikalti hai..." },
      { heading: "Original Story", body: "Full cinematic story body here." },
    ],
    createdAt: now,
    updatedAt: now,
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

// --- USER PROFILE TESTS ---

test("Unauthenticated user: cannot read or write user profiles or projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("User profile: owner create, read, partial settings update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Create without optional fields (matching Kotlin null-filtered map)
  const minimalProfile = validProfilePayload(ALICE_UID);
  delete minimalProfile.email;
  delete minimalProfile.photoUrl;
  await assertSucceeds(profileRef.set(minimalProfile));
  await assertSucceeds(profileRef.get());

  // Partial update of settings preserving createdAt & userId
  await assertSucceeds(
    profileRef.update({
      defaultLanguage: "Hindi",
      themeMode: "amoled",
      aiModel: "gemini-3.5-flash-lite",
      creativityLevel: "creative",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile: cross-user access, shadow fields, future timestamps, and immutable mutation fail", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({ displayName: "Hacked" })
  );

  // Ghost / shadow field injection fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, { isAdmin: true }))
  );

  // Tampered future timestamp fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Immutable createdAt mutation fails on update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- SAVED PROJECTS TESTS ---

test("Saved projects: owner create, list (empty & populated), get, update, delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsCol = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Unfiltered list on empty user-scoped subcollection must succeed
  await assertSucceeds(projectsCol.get());

  // Create valid Kotlin-mirrored project (NO @DocumentId `id` key)
  await assertSucceeds(projectsCol.doc("proj_1").set(validProjectPayload(ALICE_UID)));

  // List populated subcollection & get single doc
  await assertSucceeds(projectsCol.get());
  await assertSucceeds(projectsCol.doc("proj_1").get());

  // Partial update (rename title)
  await assertSucceeds(
    projectsCol.doc("proj_1").update({
      title: "Black Thar Rain Edit v2",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete
  await assertSucceeds(projectsCol.doc("proj_1").delete());
});

test("Saved projects: rejects cross-user access, extra id field, invalid toolType, empty sections, and spoofing", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("bob_proj")
      .set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceProjects = aliceDb.collection("users").doc(ALICE_UID).collection("projects");
  const bobProjects = aliceDb.collection("users").doc(BOB_UID).collection("projects");

  // Cross-user isolation
  await assertFails(bobProjects.get());
  await assertFails(bobProjects.doc("bob_proj").get());
  await assertFails(bobProjects.doc("bob_proj").delete());

  // @DocumentId `id` field must be rejected in write payload
  await assertFails(
    aliceProjects.doc("proj_bad_id").set(validProjectPayload(ALICE_UID, { id: "proj_bad_id" }))
  );

  // Identity spoofing
  await assertFails(
    aliceProjects.doc("proj_spoof").set(validProjectPayload(BOB_UID))
  );

  // Invalid enum toolType
  await assertFails(
    aliceProjects.doc("proj_bad_tool").set(validProjectPayload(ALICE_UID, { toolType: "hacked_tool" }))
  );

  // Empty sections array rejected
  await assertFails(
    aliceProjects.doc("proj_empty_sec").set(validProjectPayload(ALICE_UID, { sections: [] }))
  );

  // Invalid doc ID poisoning rejected
  await assertFails(
    aliceProjects.doc("bad id!@#").set(validProjectPayload(ALICE_UID))
  );

  // Valid AI 3D Video Studio and AI Video Generator projects must succeed for owner
  await assertSucceeds(
    aliceProjects
      .doc("proj_3d_valid")
      .set(validProjectPayload(ALICE_UID, { toolType: "ai_3d_video_studio" }))
  );
  await assertSucceeds(
    aliceProjects
      .doc("proj_video_gen_valid")
      .set(validProjectPayload(ALICE_UID, { toolType: "ai_video_generator" }))
  );
});

// --- SAVED 3D CHARACTERS TESTS ---

function validCharacterPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Kael the Sky Mechanic",
    appearance: "Athletic 20-year-old stylized 3D character with expressive amber eyes and tousled dark hair.",
    clothing: "Cobalt flight jacket with glowing cyan seam accents, utility belt, and weathered boots.",
    personality: "Inventive, fearless, quick-witted, and fiercely loyal to friends.",
    voiceDescription: "Warm energetic tenor with crisp pacing and playful inflection.",
    consistencyPrompt: "Stylized 3D character Kael, 20yo sky mechanic, tousled dark hair, amber eyes, cobalt jacket with cyan seams, brass goggles on forehead.",
    imagePrompt: "3D character turnaround sheet, stylized feature animation quality, studio rim lighting, neutral dark backdrop.",
    styleMode: "3D Pixar-Inspired Animation",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Saved 3D characters: owner CRUD succeeds and cross-user / unauthenticated / spoofed writes fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("characters").get()
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceChars = aliceDb.collection("users").doc(ALICE_UID).collection("characters");
  const bobChars = aliceDb.collection("users").doc(BOB_UID).collection("characters");

  // Empty list & create & get & update & delete
  await assertSucceeds(aliceChars.get());
  await assertSucceeds(aliceChars.doc("char_1").set(validCharacterPayload(ALICE_UID)));
  await assertSucceeds(aliceChars.doc("char_1").get());
  await assertSucceeds(
    aliceChars.doc("char_1").update({
      name: "Kael Prime",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user isolation & spoofing & extra field rejection
  await assertFails(bobChars.get());
  await assertFails(
    aliceChars.doc("char_spoof").set(validCharacterPayload(BOB_UID))
  );
  await assertFails(
    aliceChars.doc("char_extra").set(validCharacterPayload(ALICE_UID, { id: "char_extra" }))
  );

  await assertSucceeds(aliceChars.doc("char_1").delete());
});

// --- ADMIN PANEL SECURITY & RBAC TESTS ---

const ADMIN_UID = "owner_admin_001";
const ADMIN_EMAIL = "vishaleditor92@gmail.com";

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function validAppConfigPayload(uid, overrides = {}) {
  return {
    maintenanceMode: false,
    maintenanceMessage: "Scheduled studio maintenance in progress.",
    appStatusLabel: "Operational",
    dailyGenerationLimit: 50,
    maxScenesPerRequest: 8,
    defaultModel: "gemini-3.8-flash",
    allowFastModelFallback: true,
    supportedModels: ["gemini-3.8-flash", "gemini-3.5-flash-lite"],
    disabledTools: [],
    video3DMaxDurationSec: 60,
    video3DAllowedRatios: ["9:16", "16:9", "1:1"],
    video3DProviderConnected: false,
    updatedBy: uid,
    updatedAt: new Date(Date.now() - 1000),
    ...overrides,
  };
}

function validAnnouncementPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1500);
  return {
    title: "AI 3D Video Studio Live",
    message: "Explore 7 new 3D animation styles and reusable character sheets.",
    severity: "promo",
    active: true,
    createdBy: uid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Admin security: regular user cannot self-elevate, read admin data, modify config/announcements, or tamper with accountStatus", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, { accountStatus: "active" }));
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { accountStatus: "active" }));
    await db.collection("app_config").doc("global").set(validAppConfigPayload(ADMIN_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // Cannot add self to /admins
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      role: "super_admin",
      grantedBy: ALICE_UID,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot list all users or read analytics / audit logs
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("analytics_daily").get());
  await assertFails(aliceDb.collection("admin_audit_logs").get());

  // Cannot modify own accountStatus or restrict another user
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "restricted",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      accountStatus: "restricted",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Can read global app_config, CANNOT write app_config or announcements
  await assertSucceeds(aliceDb.collection("app_config").doc("global").get());
  await assertFails(
    aliceDb.collection("app_config").doc("global").set(validAppConfigPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("announcements").doc("ann_1").set(validAnnouncementPayload(ALICE_UID))
  );

  // Unverified email spoofing admin address MUST fail
  const unverifiedSpoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(unverifiedSpoofDb.collection("users").get());
  await assertFails(
    unverifiedSpoofDb.collection("app_config").doc("global").set(validAppConfigPayload("spoof_uid"))
  );
});

test("Authorized Admin: can manage config, announcements, users status, queued 3D jobs, analytics & audit logs — while private user projects stay isolated", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, { accountStatus: "active" }));
    await db.collection("users").doc(ALICE_UID).collection("projects").doc("priv_1").set(validProjectPayload(ALICE_UID));
    await db.collection("video_3d_jobs").doc("job_q1").set({
      userId: ALICE_UID,
      workflowType: "text_to_3d",
      styleMode: "3D Cartoon Animation",
      aspectRatio: "9:16",
      duration: "30 seconds",
      modelUsed: "gemini-3.8-flash",
      status: "queued",
      executionMode: "prompt_only",
      createdAt: now,
      updatedAt: now,
    });
  });

  const adminDb = adminContext().firestore();

  // Admin can list users, restrict/restore accountStatus, and adjust user AI credits
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "restricted",
      restrictedReason: "Rate limit abuse review",
      aiCredits: 120,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "active",
      restrictedReason: null,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Regular user cannot self-grant AI credits (can only spend 1)
  const aliceSelfDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceSelfDb.collection("users").doc(ALICE_UID).update({
      aiCredits: 9999,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    aliceSelfDb.collection("users").doc(ALICE_UID).update({
      aiCredits: 119,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Admin CANNOT browse users' private saved projects
  await assertFails(
    adminDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Admin can manage app_config/global
  await assertSucceeds(
    adminDb.collection("app_config").doc("global").set(
      validAppConfigPayload(ADMIN_UID, { disabledTools: ["story", "ai_3d_video_studio"] })
    )
  );

  // Admin can create, update, and delete announcements
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").set(validAnnouncementPayload(ADMIN_UID))
  );
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").update({
      active: false,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(adminDb.collection("announcements").doc("ann_1").delete());

  // Admin can view and cancel eligible queued 3D video jobs
  await assertSucceeds(adminDb.collection("video_3d_jobs").get());
  await assertSucceeds(
    adminDb.collection("video_3d_jobs").doc("job_q1").update({
      status: "cancelled",
      errorMessage: "Cancelled by admin",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Regular user can record bounded +1 daily telemetry, Admin can read analytics
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("analytics_daily").doc("2026-11-30").set({
      dateKey: "2026-11-30",
      totalGenerations: 1,
      failedGenerations: 0,
      video3DRequests: 1,
      video3DFailures: 0,
      toolCounts: { ai_3d_video_studio: 1 },
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("analytics_daily").get());

  // Admin audit log is append-only (create ok, update/delete denied)
  await assertSucceeds(
    adminDb.collection("admin_audit_logs").doc("log_1").set({
      adminUid: ADMIN_UID,
      action: "UPDATE_CONFIG",
      target: "app_config/global",
      details: "Updated disabled tools",
      createdAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(adminDb.collection("admin_audit_logs").doc("log_1").delete());

  // Mixed-case verified admin email must also be authorized
  const mixedCaseAdminDb = testEnv.authenticatedContext("admin_mixed_uid", {
    email: "VishalEditor92@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(mixedCaseAdminDb.collection("admin_audit_logs").limit(1).get());

  // Super admin can register another UID in /admins, and that UID gains server-verified admin access even without email claim
  await assertSucceeds(
    adminDb.collection("admins").doc("second_admin_uid").set({
      userId: "second_admin_uid",
      email: "co-admin@example.com",
      role: "admin",
      grantedBy: ADMIN_UID,
      createdAt: new Date(Date.now() - 200),
    })
  );
  const secondAdminDb = testEnv.authenticatedContext("second_admin_uid").firestore();
  await assertSucceeds(secondAdminDb.collection("admin_audit_logs").limit(1).get());
});


