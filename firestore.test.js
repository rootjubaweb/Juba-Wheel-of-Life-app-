const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_juba_123";
const BOB_UID = "bob_juba_456";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot read or write any JUBA OS collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Unauthorized task",
      domain: "CAREER",
      quadrant: "INBOX",
      coreToday: false,
      completed: false,
      highImpact8020: false,
      estimatedMinutes: 25,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create & partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد جوبا",
      focusDomains: ["SPIRITUAL", "HEALTH", "FINANCE", "CAREER"],
      weeklyCapacityHours: 40,
      bufferMinutes: 45,
      dailyJoy: "مشي 20 دقيقة",
      permaP: 7,
      permaE: 7,
      permaR: 7,
      permaM: 8,
      permaA: 7,
      hawkinsLevel: 250,
      adhkarCount: 0,
      quranPage: 1,
      energyPhysical: 75,
      energyEmotional: 72,
      energyMental: 78,
      energySpiritual: 80,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      adhkarCount: 33,
      hawkinsLevel: 310,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Shadow update with ghost field blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt change blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
});

test("Tasks: Kotlin create, toggle, AI subSteps update & list succeed; @DocumentId 'id' & future timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "مراجعة مسار كورسيرا",
      microStep: "افتح أول فيديو لمدة دقيقتين",
      domain: "CAREER",
      quadrant: "Q1_DO",
      coreToday: true,
      completed: false,
      highImpact8020: true,
      estimatedMinutes: 30,
      subSteps: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial toggle completion
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      updatedAt: pastDate(1000),
    })
  );

  // Partial AI task splitter update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      microStep: "جهز دفتر الملاحظات",
      subSteps: ["فتح الدرس", "تدوين 3 نقاط فاينمان"],
      updatedAt: pastDate(800),
    })
  );

  // User-scoped list succeeds for owner, fails for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Reject @DocumentId 'id' field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Bad id field",
      domain: "SELF",
      quadrant: "INBOX",
      coreToday: false,
      completed: false,
      highImpact8020: false,
      estimatedMinutes: 15,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_3").set({
      userId: ALICE_UID,
      title: "Future timestamp",
      domain: "SELF",
      quadrant: "INBOX",
      coreToday: false,
      completed: false,
      highImpact8020: false,
      estimatedMinutes: 15,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Transactions, Habits, Compass, and LifeLogs match Kotlin payloads and enforce isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(4000);

  // WalletEntry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      title: "كتاب إدارة الحياة",
      amount: 150.5,
      kind: "EXPENSE",
      pillar: "الإنفاق والادخار",
      placeName: "وسط البلد",
      notes: "إدخال ذكي",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());

  // HabitItem + COM-B update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("hab_1").set({
      userId: ALICE_UID,
      title: "صيام رقمي قبل النوم",
      domain: "SELF",
      kind: "RECOVERY",
      streakDays: 7,
      stage: "SEED_7",
      cue: "بعد صلاة العشاء",
      microAction: "وضع الهاتف خارج الغرفة",
      completedToday: false,
      comBDiagnosis: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("hab_1").update({
      completedToday: true,
      streakDays: 8,
      stage: "SEED_7",
      updatedAt: pastDate(1000),
    })
  );

  // CompassStrategy
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("compass").doc("active_quarter").set({
      userId: ALICE_UID,
      quarterLabel: "Q1 — 90 يوماً",
      coreValues: ["الإحسان", "الاستقلالية"],
      ikigaiSummary: "بناء أنظمة ذكية",
      swotText: "نقاط قوة هندسية",
      pestleText: "نمو الذكاء الاصطناعي",
      okrsText: "إطلاق تطبيق جوبا",
      bscText: "4 عدسات",
      woopPlanB: "تقسيم المهام",
      bomList: "هاتف واتصال",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // LifeLog
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").set({
      userId: ALICE_UID,
      kind: "GYM",
      domain: "HEALTH",
      title: "تسجيل حضور الجيم",
      detail: "تمرين كارديو 40 دقيقة",
      scoreDelta: 12,
      locationLabel: "القاهرة",
      latitude: 30.0444,
      longitude: 31.2357,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").get());
});
