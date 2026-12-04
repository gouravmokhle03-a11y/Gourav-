const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "teacher_alice_01";
const BOB_UID = "teacher_bob_02";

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

test("Unauthenticated user cannot read or write students, queue, reports, or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/students`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/callQueue`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/dailyReports`).get());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/settings/globalCallSchedule`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/students/stu_1`).set({
      userId: ALICE_UID,
      name: "आरव शर्मा",
      className: "9",
      section: "A",
      guardianName: "राजेश शर्मा",
      phoneNumber: "+91 98000 00101",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated owner can create, list, update, and delete students; cross-user access is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create without optional gender
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_01`).set({
      userId: ALICE_UID,
      name: "आरव शर्मा",
      className: "9",
      section: "A",
      guardianName: "राजेश शर्मा",
      phoneNumber: "+91 98000 00101",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid create for Class 11 (empty section) with optional gender
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_02`).set({
      userId: ALICE_UID,
      name: "अनन्या वर्मा",
      className: "11",
      section: "",
      gender: "छात्रा",
      guardianName: "सुनीता वर्मा",
      phoneNumber: "+91 98000 00102",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid section for Class 11
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_bad_sec`).set({
      userId: ALICE_UID,
      name: "टेस्ट छात्र",
      className: "11",
      section: "A",
      guardianName: "अभिभावक",
      phoneNumber: "+91 98000 00199",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId "id" key inside payload or ghost field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_ghost`).set({
      id: "stu_ghost",
      userId: ALICE_UID,
      name: "घोस्ट छात्र",
      className: "10",
      section: "B",
      guardianName: "अभिभावक",
      phoneNumber: "+91 98000 00188",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner list & partial update succeed
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/students`).get());
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_01`).update({
      guardianName: "राजेश कुमार शर्मा",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_01`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write/delete denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/students`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/students/stu_01`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/students/stu_01`).update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/students/stu_01`).delete());
});

test("CallQueue enforces status transitions, undo delete, and rejects tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const queueDoc = aliceDb.doc(`users/${ALICE_UID}/callQueue/2026-12-04_stu_01`);

  await assertSucceeds(
    queueDoc.set({
      userId: ALICE_UID,
      dateKey: "2026-12-04",
      studentId: "stu_01",
      studentName: "आरव शर्मा",
      className: "9",
      section: "A",
      guardianName: "राजेश शर्मा",
      phoneNumber: "+91 98000 00101",
      status: "QUEUED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Undo works while QUEUED
  const undoDoc = aliceDb.doc(`users/${ALICE_UID}/callQueue/2026-12-04_stu_02`);
  await assertSucceeds(
    undoDoc.set({
      userId: ALICE_UID,
      dateKey: "2026-12-04",
      studentId: "stu_02",
      studentName: "अनन्या वर्मा",
      className: "11",
      section: "",
      guardianName: "सुनीता वर्मा",
      phoneNumber: "+91 98000 00102",
      status: "QUEUED",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(undoDoc.delete());

  // Transition QUEUED -> COMPLETED succeeds
  await assertSucceeds(
    queueDoc.update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: cannot mutate once COMPLETED
  await assertFails(
    queueDoc.update({
      status: "UNANSWERED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("DailyReports and Global CallScheduleSettings enforce schema & future-timestamp bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/dailyReports/2026-12-04_stu_01`).set({
      userId: ALICE_UID,
      dateKey: "2026-12-04",
      studentId: "stu_01",
      studentName: "आरव शर्मा",
      className: "9",
      section: "A",
      guardianName: "राजेश शर्मा",
      callStatus: "COMPLETED",
      absenceReason: "हल्का बुखार होने के कारण छात्र आज स्कूल नहीं आ सका।",
      aiSummary: "अभिभावक ने बताया कि छात्र को हल्का बुखार है और कल विद्यालय आएगा।",
      recordingConsent: "GRANTED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Schedule settings create & partial update
  const settingsRef = aliceDb.doc(`users/${ALICE_UID}/settings/globalCallSchedule`);
  await assertSucceeds(
    settingsRef.set({
      userId: ALICE_UID,
      scheduleEnabled: true,
      scheduleHour: 9,
      scheduleMinute: 30,
      scheduleDays: "सोमवार - शनिवार",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    settingsRef.update({
      scheduleEnabled: false,
      scheduleHour: 10,
      scheduleMinute: 15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject out-of-range hour and future timestamp
  await assertFails(
    settingsRef.update({
      scheduleHour: 25,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/dailyReports/2026-12-04_future`).set({
      userId: ALICE_UID,
      dateKey: "2026-12-04",
      studentId: "stu_99",
      studentName: "भविष्य छात्र",
      className: "10",
      section: "A",
      guardianName: "अभिभावक",
      callStatus: "UNANSWERED",
      absenceReason: "कॉल का उत्तर नहीं मिला।",
      aiSummary: "कॉल अनुत्तरित रहा।",
      recordingConsent: "NOT_ASKED",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user denial
  await assertFails(bobDb.doc(`users/${ALICE_UID}/settings/globalCallSchedule`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/dailyReports`).get());
});
