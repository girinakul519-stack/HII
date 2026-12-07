const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_ALICE = "admin_alice_123";
const OTHER_BOB = "other_bob_456";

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

test("Unauthenticated users cannot read or write any workspace collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ADMIN_ALICE).get());
  await assertFails(unauthDb.collection("users").doc(ADMIN_ALICE).collection("employees").get());
  await assertFails(
    unauthDb.collection("users").doc(ADMIN_ALICE).collection("notifications").doc("n1").set({
      userId: ADMIN_ALICE,
      type: "ANNOUNCEMENT",
      title: "Hack",
      message: "Unauth",
      readFlag: false,
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Admin workspace create and settings update succeed; privilege escalation and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ADMIN_ALICE, {
    email: "girinakul519@gmail.com",
    email_verified: true,
  }).firestore();
  const nowPast = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ADMIN_ALICE).set({
      userId: ADMIN_ALICE,
      brandName: "NAKUL",
      ownerName: "নকুল",
      adminEmail: "girinakul519@gmail.com",
      role: "ADMIN",
      nextEmployeeSeq: 101,
      longStayMinutes: 5,
      longStayRadiusMeters: 100,
      createdAt: nowPast,
      updatedAt: nowPast,
    })
  );

  // Valid settings update
  await assertSucceeds(
    aliceDb.collection("users").doc(ADMIN_ALICE).update({
      longStayMinutes: 7,
      longStayRadiusMeters: 120,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp skew
  await assertFails(
    aliceDb.collection("users").doc(ADMIN_ALICE).update({
      longStayMinutes: 10,
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    aliceDb.collection("users").doc(ADMIN_ALICE).update({
      longStayMinutes: 8,
      isSuperAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Employee lifecycle: create, selfie activation, duty location update, cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ADMIN_ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_BOB).firestore();
  const created = new Date(Date.now() - 5000);

  const empRef = aliceDb.collection("users").doc(ADMIN_ALICE).collection("employees").doc("emp_101");
  await assertSucceeds(
    empRef.set({
      userId: ADMIN_ALICE,
      employeeCode: "NKL-RP-101",
      name: "Rahim Mondal",
      mobile: "9830012345",
      workingArea: "Salt Lake Sector V",
      passwordHash: "a1b2c3d4e5f6a7b8",
      routeColorHex: "#D91E2A",
      status: "PENDING",
      onDuty: false,
      totalDutyHours: 0.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Automatic selfie activation
  await assertSucceeds(
    empRef.update({
      selfieBase64: "base64_live_selfie_payload",
      status: "ACTIVE",
      activatedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Live GPS duty update
  await assertSucceeds(
    empRef.update({
      onDuty: true,
      lastLat: 22.5726,
      lastLng: 88.3639,
      lastAccuracyMeters: 8.5,
      lastAddress: "Salt Lake, Kolkata",
      lastLocationAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ADMIN_ALICE).collection("employees").doc("emp_101").get());
  await assertFails(bobDb.collection("users").doc(ADMIN_ALICE).collection("employees").get());
  await assertFails(
    bobDb.collection("users").doc(ADMIN_ALICE).collection("employees").doc("emp_101").update({
      status: "SUSPENDED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject `@DocumentId` id field injection
  await assertFails(
    aliceDb.collection("users").doc(ADMIN_ALICE).collection("employees").doc("emp_102").set({
      id: "emp_102",
      userId: ADMIN_ALICE,
      employeeCode: "NKL-RP-102",
      name: "Karim",
      mobile: "9830099999",
      workingArea: "New Town",
      passwordHash: "a1b2c3d4e5f6a7b8",
      routeColorHex: "#1565C0",
      status: "ACTIVE",
      onDuty: false,
      totalDutyHours: 0.0,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Attendance terminal locking, route points, and notifications queries succeed for owner only", async () => {
  const aliceDb = testEnv.authenticatedContext(ADMIN_ALICE).firestore();
  const created = new Date(Date.now() - 5000);

  const attRef = aliceDb.collection("users").doc(ADMIN_ALICE).collection("attendance").doc("att_1");
  await assertSucceeds(
    attRef.set({
      userId: ADMIN_ALICE,
      employeeId: "emp_101",
      employeeCode: "NKL-RP-101",
      employeeName: "Rahim Mondal",
      dateKey: "2026-12-07",
      status: "ON_DUTY",
      startTimeMs: Date.now() - 3600000,
      startLat: 22.5726,
      startLng: 88.3639,
      startAddress: "Sector V",
      startSelfieBase64: "selfie_start",
      totalHours: 0.0,
      stopCount: 0,
      longStayCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    attRef.update({
      status: "COMPLETED",
      endTimeMs: Date.now() - 1000,
      endLat: 22.58,
      endLng: 88.37,
      endAddress: "Sector V Gate 2",
      endSelfieBase64: "selfie_end",
      totalHours: 1.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: COMPLETED attendance cannot be modified
  await assertFails(
    attRef.update({
      totalHours: 9.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ADMIN_ALICE).collection("route_points").doc("pt_1").set({
      userId: ADMIN_ALICE,
      employeeId: "emp_101",
      employeeCode: "NKL-RP-101",
      employeeName: "Rahim Mondal",
      attendanceId: "att_1",
      dateKey: "2026-12-07",
      lat: 22.5726,
      lng: 88.3639,
      accuracyMeters: 6.0,
      address: "Sector V",
      recordedAtMs: Date.now() - 1000,
      stayDurationSec: 320,
      longStayTriggered: true,
      stopId: "stop_1",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ADMIN_ALICE).collection("notifications").doc("notif_1").set({
      userId: ADMIN_ALICE,
      type: "LONG_STAY_ALERT",
      title: "Long Stay Alert",
      message: "NKL-RP-101 stayed 5m+ at Sector V",
      employeeId: "emp_101",
      employeeCode: "NKL-RP-101",
      employeeName: "Rahim Mondal",
      address: "Sector V",
      stayDurationSec: 320,
      stopId: "stop_1",
      readFlag: false,
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ADMIN_ALICE).collection("notifications").doc("notif_1").update({
      readFlag: true,
    })
  );

  // List queries succeed for owner
  await assertSucceeds(aliceDb.collection("users").doc(ADMIN_ALICE).collection("employees").get());
  await assertSucceeds(aliceDb.collection("users").doc(ADMIN_ALICE).collection("attendance").get());
  await assertSucceeds(aliceDb.collection("users").doc(ADMIN_ALICE).collection("route_points").get());
  await assertSucceeds(aliceDb.collection("users").doc(ADMIN_ALICE).collection("notifications").get());
});
