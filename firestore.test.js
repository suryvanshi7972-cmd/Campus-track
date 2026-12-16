const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_1";
const TEACHER_A_UID = "teacher_a";
const TEACHER_B_UID = "teacher_b";
const STUDENT_1_UID = "student_1";
const STUDENT_2_UID = "student_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function futureDate(msOffset = 120000) {
  return new Date(Date.now() + msOffset);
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

async function seedAdminAndApprovedTeacher() {
  const ts = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "suryvanshi7972@gmail.com",
      createdAt: ts,
    });
    await db.collection("teachers").doc(TEACHER_A_UID).set({
      userId: TEACHER_A_UID,
      name: "Prof. Deshmukh",
      email: "deshmukh@college.edu",
      department: "Electrical Engineering",
      employeeCode: "FAC-EE-01",
      approved: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("teachers").doc(TEACHER_B_UID).set({
      userId: TEACHER_B_UID,
      name: "Prof. Nair",
      email: "nair@college.edu",
      department: "Electrical Engineering",
      employeeCode: "FAC-EE-02",
      approved: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("classes").doc("class_ee_5a").set({
      name: "EE Sem 5 - Div A",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      teacherId: TEACHER_A_UID,
      teacherName: "Prof. Deshmukh",
      studentIds: [STUDENT_1_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("subjects").doc("subj_ee501").set({
      code: "EE501",
      name: "Power Systems I",
      semester: 5,
      branch: "Electrical Engineering",
      division: "A",
      classId: "class_ee_5a",
      teacherId: TEACHER_A_UID,
      teacherName: "Prof. Deshmukh",
      studentIds: [STUDENT_1_UID],
      totalConductedLectures: 1,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write any CampusTrack collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(STUDENT_1_UID).get());
  await assertFails(unauthDb.collection("attendanceRecords").get());
  await assertFails(
    unauthDb.collection("subjects").doc("subj_1").set({ code: "EE501" })
  );
});

test("New user cannot self-grant TEACHER role or teacherApproved=true", async () => {
  const ts = pastDate();
  const studentDb = testEnv.authenticatedContext(STUDENT_1_UID).firestore();

  // Allowed: STUDENT registration
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_1_UID).set({
      userId: STUDENT_1_UID,
      email: "student1@college.edu",
      displayName: "Aarav Sharma",
      role: "STUDENT",
      teacherApproved: false,
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      enrollmentNumber: "EE2024001",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Blocked: privilege escalation on update
  await assertFails(
    studentDb.collection("users").doc(STUDENT_1_UID).update({
      role: "TEACHER",
      teacherApproved: true,
      updatedAt: pastDate(500),
    })
  );

  // Blocked: direct creation as TEACHER
  const hackerDb = testEnv.authenticatedContext("hacker_uid").firestore();
  await assertFails(
    hackerDb.collection("users").doc("hacker_uid").set({
      userId: "hacker_uid",
      email: "hacker@college.edu",
      displayName: "Hacker",
      role: "TEACHER",
      teacherApproved: true,
      branch: "EE",
      semester: 5,
      division: "A",
      enrollmentNumber: "HACK01",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Blocked: creating approved teacher doc without admin
  await assertFails(
    hackerDb.collection("teachers").doc("hacker_uid").set({
      userId: "hacker_uid",
      name: "Hacker",
      email: "hacker@college.edu",
      department: "EE",
      employeeCode: "HACK",
      approved: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Allowed: requesting pending teacher approval (approved=false)
  await assertSucceeds(
    hackerDb.collection("teachers").doc("hacker_uid").set({
      userId: "hacker_uid",
      name: "Pending Teacher",
      email: "pending@college.edu",
      department: "EE",
      employeeCode: "FAC-NEW",
      approved: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Admin can approve pending teacher and update college attendance threshold", async () => {
  await seedAdminAndApprovedTeacher();
  const ts = pastDate();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "suryvanshi7972@gmail.com",
      email_verified: true,
    })
    .firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc("pending_t").set({
      userId: "pending_t",
      email: "pending_t@college.edu",
      displayName: "Prof. Pending",
      role: "PENDING_TEACHER",
      teacherApproved: false,
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      enrollmentNumber: "FAC-99",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  await assertSucceeds(
    adminDb.collection("users").doc("pending_t").update({
      role: "TEACHER",
      teacherApproved: true,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    adminDb.collection("collegeConfig").doc("settings").set({
      attendanceThresholdPercent: 80,
      collegeName: "CampusTrack Institute",
      academicYear: "2026-2027",
      updatedBy: ADMIN_UID,
      updatedAt: pastDate(500),
    })
  );

  // Student cannot modify collegeConfig
  const studentDb = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  await assertFails(
    studentDb.collection("collegeConfig").doc("settings").update({
      attendanceThresholdPercent: 50,
      updatedBy: STUDENT_1_UID,
      updatedAt: pastDate(100),
    })
  );

  // Spoofed admin email with email_verified=false must be rejected
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "suryvanshi7972@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(
    spoofDb.collection("collegeConfig").doc("settings").update({
      attendanceThresholdPercent: 50,
      updatedBy: "spoof_uid",
      updatedAt: pastDate(100),
    })
  );
});

test("Student can only read their own attendance records; unfiltered queries fail", async () => {
  await seedAdminAndApprovedTeacher();
  const ts = pastDate();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("attendanceRecords").doc("sess_1_student_1").set({
      sessionId: "sess_1",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      classId: "class_ee_5a",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      studentId: STUDENT_1_UID,
      studentName: "Aarav Sharma",
      enrollmentNumber: "EE2024001",
      teacherId: TEACHER_A_UID,
      lectureDate: "2026-12-16",
      status: "PRESENT",
      markedVia: "MANUAL",
      editedByTeacher: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("attendanceRecords").doc("sess_1_student_2").set({
      sessionId: "sess_1",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      classId: "class_ee_5a",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      studentId: STUDENT_2_UID,
      studentName: "Diya Patel",
      enrollmentNumber: "EE2024002",
      teacherId: TEACHER_A_UID,
      lectureDate: "2026-12-16",
      status: "ABSENT",
      markedVia: "MANUAL",
      editedByTeacher: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const s1Db = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  // Allowed: filtered to own studentId
  await assertSucceeds(
    s1Db.collection("attendanceRecords").where("studentId", "==", STUDENT_1_UID).get()
  );
  // Blocked: reading Student 2's record
  await assertFails(
    s1Db.collection("attendanceRecords").doc("sess_1_student_2").get()
  );
  // Blocked: unfiltered list
  await assertFails(s1Db.collection("attendanceRecords").get());
  // Blocked: Student modifying own attendance status
  await assertFails(
    s1Db.collection("attendanceRecords").doc("sess_1_student_1").update({
      status: "ABSENT",
      updatedAt: pastDate(100),
    })
  );
});

test("Teacher can manage only their assigned subject and edit attendance with audit log", async () => {
  await seedAdminAndApprovedTeacher();
  const ts = pastDate();

  const teacherADb = testEnv.authenticatedContext(TEACHER_A_UID).firestore();
  const teacherBDb = testEnv.authenticatedContext(TEACHER_B_UID).firestore();

  // Teacher A creates session for their assigned subject
  await assertSucceeds(
    teacherADb.collection("attendanceSessions").doc("sess_a1").set({
      classId: "class_ee_5a",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      teacherId: TEACHER_A_UID,
      teacherName: "Prof. Deshmukh",
      lectureDate: "2026-12-16",
      topic: "Fault Analysis",
      mode: "MANUAL",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      studentIds: [STUDENT_1_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Teacher B cannot create session for Teacher A's subject
  await assertFails(
    teacherBDb.collection("attendanceSessions").doc("sess_b1").set({
      classId: "class_ee_5a",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      teacherId: TEACHER_B_UID,
      teacherName: "Prof. Nair",
      lectureDate: "2026-12-16",
      topic: "Unauthorized",
      mode: "MANUAL",
      totalStudents: 1,
      presentCount: 1,
      absentCount: 0,
      studentIds: [STUDENT_1_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Teacher A creates & edits record + immutable audit log
  await assertSucceeds(
    teacherADb.collection("attendanceRecords").doc("sess_a1_student_1").set({
      sessionId: "sess_a1",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      classId: "class_ee_5a",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      studentId: STUDENT_1_UID,
      studentName: "Aarav Sharma",
      enrollmentNumber: "EE2024001",
      teacherId: TEACHER_A_UID,
      lectureDate: "2026-12-16",
      status: "ABSENT",
      markedVia: "MANUAL",
      editedByTeacher: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    teacherADb.collection("attendanceRecords").doc("sess_a1_student_1").update({
      status: "PRESENT",
      editedByTeacher: true,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    teacherADb.collection("auditLogs").doc("log_1").set({
      recordId: "sess_a1_student_1",
      sessionId: "sess_a1",
      subjectId: "subj_ee501",
      subjectName: "Power Systems I",
      studentId: STUDENT_1_UID,
      studentName: "Aarav Sharma",
      enrollmentNumber: "EE2024001",
      teacherId: TEACHER_A_UID,
      teacherName: "Prof. Deshmukh",
      previousStatus: "ABSENT",
      newStatus: "PRESENT",
      reason: "Student arrived with late lab pass",
      createdAt: pastDate(500),
    })
  );

  // Audit logs are immutable
  await assertFails(
    teacherADb.collection("auditLogs").doc("log_1").update({
      reason: "Tampered",
    })
  );
  await assertFails(teacherADb.collection("auditLogs").doc("log_1").delete());
});

test("QR Attendance: enforces enrolled student, active/unexpired QR, and prevents duplicate submission", async () => {
  await seedAdminAndApprovedTeacher();
  const ts = pastDate(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("attendanceSessions").doc("sess_qr_1").set({
      classId: "class_ee_5a",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      teacherId: TEACHER_A_UID,
      teacherName: "Prof. Deshmukh",
      lectureDate: "2026-12-16",
      topic: "Transmission Lines",
      mode: "QR",
      totalStudents: 1,
      presentCount: 0,
      absentCount: 1,
      studentIds: [STUDENT_1_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("qrSessions").doc("qr_valid").set({
      sessionId: "sess_qr_1",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      classId: "class_ee_5a",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      teacherId: TEACHER_A_UID,
      studentIds: [STUDENT_1_UID],
      token: "TOKEN123456",
      lectureDate: "2026-12-16",
      active: true,
      expiresAt: futureDate(120000),
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("qrSessions").doc("qr_expired").set({
      sessionId: "sess_qr_1",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      classId: "class_ee_5a",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      teacherId: TEACHER_A_UID,
      studentIds: [STUDENT_1_UID],
      token: "EXPIRED1234",
      lectureDate: "2026-12-16",
      active: true,
      expiresAt: pastDate(1000),
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Unenrolled student 2 cannot check in
  const s2Db = testEnv.authenticatedContext(STUDENT_2_UID).firestore();
  await assertFails(
    s2Db.collection("attendanceRecords").doc(`sess_qr_1_${STUDENT_2_UID}`).set({
      sessionId: "sess_qr_1",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      classId: "class_ee_5a",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      studentId: STUDENT_2_UID,
      studentName: "Diya Patel",
      enrollmentNumber: "EE2024002",
      teacherId: TEACHER_A_UID,
      lectureDate: "2026-12-16",
      status: "PRESENT",
      markedVia: "QR",
      qrSessionId: "qr_valid",
      editedByTeacher: false,
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Enrolled student 1 cannot use expired QR
  const s1Db = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  await assertFails(
    s1Db.collection("attendanceRecords").doc(`sess_qr_1_${STUDENT_1_UID}`).set({
      sessionId: "sess_qr_1",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      classId: "class_ee_5a",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      studentId: STUDENT_1_UID,
      studentName: "Aarav Sharma",
      enrollmentNumber: "EE2024001",
      teacherId: TEACHER_A_UID,
      lectureDate: "2026-12-16",
      status: "PRESENT",
      markedVia: "QR",
      qrSessionId: "qr_expired",
      editedByTeacher: false,
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Enrolled student 1 atomic batch check-in succeeds
  const batch = s1Db.batch();
  const recordRef = s1Db
    .collection("attendanceRecords")
    .doc(`sess_qr_1_${STUDENT_1_UID}`);
  batch.set(recordRef, {
    sessionId: "sess_qr_1",
    subjectId: "subj_ee501",
    subjectCode: "EE501",
    subjectName: "Power Systems I",
    classId: "class_ee_5a",
    branch: "Electrical Engineering",
    semester: 5,
    division: "A",
    studentId: STUDENT_1_UID,
    studentName: "Aarav Sharma",
    enrollmentNumber: "EE2024001",
    teacherId: TEACHER_A_UID,
    lectureDate: "2026-12-16",
    status: "PRESENT",
    markedVia: "QR",
    qrSessionId: "qr_valid",
    editedByTeacher: false,
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  });
  batch.update(s1Db.collection("attendanceSessions").doc("sess_qr_1"), {
    presentCount: 1,
    absentCount: 0,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(batch.commit());

  // Duplicate QR submission for same session + student fails
  await assertFails(
    s1Db.collection("attendanceRecords").doc(`sess_qr_1_${STUDENT_1_UID}`).set({
      sessionId: "sess_qr_1",
      subjectId: "subj_ee501",
      subjectCode: "EE501",
      subjectName: "Power Systems I",
      classId: "class_ee_5a",
      branch: "Electrical Engineering",
      semester: 5,
      division: "A",
      studentId: STUDENT_1_UID,
      studentName: "Aarav Sharma",
      enrollmentNumber: "EE2024001",
      teacherId: TEACHER_A_UID,
      lectureDate: "2026-12-16",
      status: "PRESENT",
      markedVia: "QR",
      qrSessionId: "qr_valid",
      editedByTeacher: false,
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );
});

test("Notifications subcollection isolates per-user reads and updates", async () => {
  const ts = pastDate();
  const s1Db = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  const s2Db = testEnv.authenticatedContext(STUDENT_2_UID).firestore();

  await assertSucceeds(
    s1Db
      .collection("users")
      .doc(STUDENT_1_UID)
      .collection("notifications")
      .doc("notif_1")
      .set({
        userId: STUDENT_1_UID,
        title: "Attendance Marked",
        message: "You were marked present in EE501.",
        type: "ATTENDANCE_MARKED",
        read: false,
        createdAt: ts,
      })
  );

  await assertSucceeds(
    s1Db
      .collection("users")
      .doc(STUDENT_1_UID)
      .collection("notifications")
      .doc("notif_1")
      .update({ read: true })
  );

  await assertFails(
    s2Db
      .collection("users")
      .doc(STUDENT_1_UID)
      .collection("notifications")
      .get()
  );
});
