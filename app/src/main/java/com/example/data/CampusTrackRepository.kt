package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AppNotification
import com.example.model.AttendanceMarkMode
import com.example.model.AttendanceRecord
import com.example.model.AttendanceSession
import com.example.model.AttendanceStatus
import com.example.model.AuditLog
import com.example.model.CollegeClass
import com.example.model.CollegeConfig
import com.example.model.NotificationType
import com.example.model.QrSession
import com.example.model.StudentProfile
import com.example.model.Subject
import com.example.model.TeacherProfile
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CampusTrackRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- REALTIME OBSERVATION STREAMS ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid).snapshots()
            .map { it.toObject(UserProfile::class.java, estimate) }
            .logAndRethrow(OperationType.GET, "users/$uid", uid)

    fun observeStudentProfile(uid: String): Flow<StudentProfile?> =
        db.collection("students").document(uid).snapshots()
            .map { it.toObject(StudentProfile::class.java, estimate) }
            .logAndRethrow(OperationType.GET, "students/$uid", uid)

    fun observeTeacherProfile(uid: String): Flow<TeacherProfile?> =
        db.collection("teachers").document(uid).snapshots()
            .map { it.toObject(TeacherProfile::class.java, estimate) }
            .logAndRethrow(OperationType.GET, "teachers/$uid", uid)

    fun observeCollegeConfig(uid: String): Flow<CollegeConfig> =
        db.collection("collegeConfig").document("settings").snapshots()
            .map { snap -> snap.toObject(CollegeConfig::class.java, estimate) ?: CollegeConfig() }
            .logAndRethrow(OperationType.GET, "collegeConfig/settings", uid)

    fun observeStudentSubjects(uid: String): Flow<List<Subject>> =
        db.collection("subjects").whereArrayContains("studentIds", uid).snapshots()
            .map { it.toObjects(Subject::class.java, estimate) }
            .logAndRethrow(OperationType.LIST, "subjects", uid)

    fun observeStudentRecords(uid: String): Flow<List<AttendanceRecord>> =
        db.collection("attendanceRecords").whereEqualTo("studentId", uid).snapshots()
            .map { snap ->
                snap.toObjects(AttendanceRecord::class.java, estimate)
                    .sortedByDescending { it.lectureDate }
            }
            .logAndRethrow(OperationType.LIST, "attendanceRecords", uid)

    fun observeTeacherClasses(uid: String): Flow<List<CollegeClass>> =
        db.collection("classes").whereEqualTo("teacherId", uid).snapshots()
            .map { it.toObjects(CollegeClass::class.java, estimate) }
            .logAndRethrow(OperationType.LIST, "classes", uid)

    fun observeTeacherSubjects(uid: String): Flow<List<Subject>> =
        db.collection("subjects").whereEqualTo("teacherId", uid).snapshots()
            .map { it.toObjects(Subject::class.java, estimate) }
            .logAndRethrow(OperationType.LIST, "subjects", uid)

    fun observeTeacherStudents(uid: String): Flow<List<StudentProfile>> =
        db.collection("students").whereArrayContains("assignedTeacherIds", uid).snapshots()
            .map { it.toObjects(StudentProfile::class.java, estimate) }
            .logAndRethrow(OperationType.LIST, "students", uid)

    fun observeTeacherSessions(uid: String): Flow<List<AttendanceSession>> =
        db.collection("attendanceSessions").whereEqualTo("teacherId", uid).snapshots()
            .map { snap ->
                snap.toObjects(AttendanceSession::class.java, estimate)
                    .sortedByDescending { it.lectureDate }
            }
            .logAndRethrow(OperationType.LIST, "attendanceSessions", uid)

    fun observeTeacherRecords(uid: String): Flow<List<AttendanceRecord>> =
        db.collection("attendanceRecords").whereEqualTo("teacherId", uid).snapshots()
            .map { snap ->
                snap.toObjects(AttendanceRecord::class.java, estimate)
                    .sortedByDescending { it.lectureDate }
            }
            .logAndRethrow(OperationType.LIST, "attendanceRecords", uid)

    fun observeTeacherQrSessions(uid: String): Flow<List<QrSession>> =
        db.collection("qrSessions").whereEqualTo("teacherId", uid).snapshots()
            .map { snap ->
                snap.toObjects(QrSession::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "qrSessions", uid)

    fun observeAuditLogs(uid: String, isTeacher: Boolean): Flow<List<AuditLog>> {
        val field = if (isTeacher) "teacherId" else "studentId"
        return db.collection("auditLogs").whereEqualTo(field, uid).snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "auditLogs", uid)
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("users").document(uid).collection("notifications").snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "users/$uid/notifications", uid)

    fun observePendingTeachers(adminUid: String): Flow<List<TeacherProfile>> =
        db.collection("teachers").snapshots()
            .map { it.toObjects(TeacherProfile::class.java, estimate) }
            .logAndRethrow(OperationType.LIST, "teachers", adminUid)

    // --- ONBOARDING & PROFILE MUTATIONS ---

    suspend fun registerStudentProfile(
        displayName: String,
        email: String,
        photoUrl: String?,
        enrollmentNumber: String,
        branch: String,
        semester: Int,
        division: String
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "users") {
        val uid = requireUserId()
        require(displayName.isNotBlank() && displayName.length <= 80) { "Enter a valid name (1-80 chars)." }
        require(enrollmentNumber.isNotBlank() && enrollmentNumber.length <= 40) { "Enrollment number is required." }
        require(branch.isNotBlank() && branch.length <= 80) { "Branch is required." }
        require(semester in 1..12) { "Semester must be between 1 and 12." }
        require(division.isNotBlank() && division.length <= 10) { "Division is required." }

        val batch = db.batch()
        val userPayload = mapOf(
            "userId" to uid,
            "email" to email.take(160),
            "displayName" to displayName.trim().take(80),
            "photoUrl" to photoUrl?.take(500),
            "role" to UserRole.STUDENT.name,
            "teacherApproved" to false,
            "branch" to branch.trim().take(80),
            "semester" to semester.toLong(),
            "division" to division.trim().take(10),
            "enrollmentNumber" to enrollmentNumber.trim().take(40),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        val studentPayload = mapOf(
            "userId" to uid,
            "name" to displayName.trim().take(80),
            "enrollmentNumber" to enrollmentNumber.trim().take(40),
            "branch" to branch.trim().take(80),
            "semester" to semester.toLong(),
            "division" to division.trim().take(10),
            "email" to email.take(160),
            "photoUrl" to photoUrl?.take(500),
            "assignedTeacherIds" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        batch.set(db.collection("users").document(uid), userPayload)
        batch.set(db.collection("students").document(uid), studentPayload)
        batch.commit().await()
    }

    suspend fun requestTeacherAccount(
        displayName: String,
        email: String,
        photoUrl: String?,
        department: String,
        employeeCode: String
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "teachers") {
        val uid = requireUserId()
        require(displayName.isNotBlank() && displayName.length <= 80) { "Enter a valid name." }
        require(department.isNotBlank() && department.length <= 80) { "Department is required." }

        val batch = db.batch()
        val userPayload = mapOf(
            "userId" to uid,
            "email" to email.take(160),
            "displayName" to displayName.trim().take(80),
            "photoUrl" to photoUrl?.take(500),
            "role" to UserRole.PENDING_TEACHER.name,
            "teacherApproved" to false,
            "branch" to department.trim().take(80),
            "semester" to 1L,
            "division" to "FAC",
            "enrollmentNumber" to employeeCode.trim().take(40),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        val teacherPayload = mapOf(
            "userId" to uid,
            "name" to displayName.trim().take(80),
            "email" to email.take(160),
            "department" to department.trim().take(80),
            "employeeCode" to employeeCode.trim().take(40),
            "approved" to false,
            "photoUrl" to photoUrl?.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        batch.set(db.collection("users").document(uid), userPayload)
        batch.set(db.collection("teachers").document(uid), teacherPayload)
        batch.commit().await()
    }

    suspend fun approveTeacherAccount(teacher: TeacherProfile, approve: Boolean): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "teachers/${teacher.userId}") {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("teachers").document(teacher.userId),
                mapOf(
                    "approved" to approve,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(teacher.userId),
                mapOf(
                    "role" to if (approve) UserRole.TEACHER.name else UserRole.STUDENT.name,
                    "teacherApproved" to approve,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }

    suspend fun updateCollegeThreshold(percent: Int, collegeName: String): Result<Unit> =
        runCatchingFirestore(OperationType.WRITE, "collegeConfig/settings") {
            val uid = requireUserId()
            require(percent in 50..95) { "Threshold must be between 50% and 95%." }
            require(collegeName.isNotBlank() && collegeName.length <= 120) { "College name required." }
            val payload = mapOf(
                "attendanceThresholdPercent" to percent.toLong(),
                "collegeName" to collegeName.trim().take(120),
                "academicYear" to "2026-2027",
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("collegeConfig").document("settings").set(payload).await()
        }

    // --- TEACHER CLASS, SUBJECT & STUDENT MANAGEMENT ---

    suspend fun createClassAndSubject(
        className: String,
        branch: String,
        semester: Int,
        division: String,
        subjectCode: String,
        subjectName: String,
        teacherName: String
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "subjects") {
        val uid = requireUserId()
        require(className.isNotBlank()) { "Class name is required." }
        require(subjectCode.isNotBlank()) { "Subject code is required." }
        require(subjectName.isNotBlank()) { "Subject name is required." }

        val classRef = db.collection("classes").document()
        val subjectRef = db.collection("subjects").document()
        val batch = db.batch()

        batch.set(
            classRef,
            mapOf(
                "name" to className.trim().take(80),
                "branch" to branch.trim().take(80),
                "semester" to semester.toLong(),
                "division" to division.trim().take(10),
                "teacherId" to uid,
                "teacherName" to teacherName.trim().take(80),
                "studentIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            subjectRef,
            mapOf(
                "code" to subjectCode.trim().uppercase(Locale.US).take(24),
                "name" to subjectName.trim().take(100),
                "semester" to semester.toLong(),
                "branch" to branch.trim().take(80),
                "division" to division.trim().take(10),
                "classId" to classRef.id,
                "teacherId" to uid,
                "teacherName" to teacherName.trim().take(80),
                "studentIds" to emptyList<String>(),
                "totalConductedLectures" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun addStudentToSubject(
        subject: Subject,
        studentName: String,
        enrollmentNumber: String,
        studentUidInput: String
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "students") {
        val teacherUid = requireUserId()
        require(studentName.isNotBlank()) { "Student name is required." }
        require(enrollmentNumber.isNotBlank()) { "Enrollment number is required." }
        val targetUid = studentUidInput.trim().ifBlank {
            "stu_${enrollmentNumber.trim().replace(Regex("[^a-zA-Z0-9_-]"), "")}"
        }
        require(targetUid.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            "Student ID must contain only letters, numbers, underscores, or hyphens."
        }

        val studentRef = db.collection("students").document(targetUid)
        val existingSnap = studentRef.get().await()
        val batch = db.batch()

        if (existingSnap.exists()) {
            batch.update(
                studentRef,
                mapOf(
                    "assignedTeacherIds" to FieldValue.arrayUnion(teacherUid),
                    "branch" to subject.branch,
                    "semester" to subject.semester,
                    "division" to subject.division,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                studentRef,
                mapOf(
                    "userId" to targetUid,
                    "name" to studentName.trim().take(80),
                    "enrollmentNumber" to enrollmentNumber.trim().take(40),
                    "branch" to subject.branch,
                    "semester" to subject.semester,
                    "division" to subject.division,
                    "assignedTeacherIds" to listOf(teacherUid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.update(
            db.collection("subjects").document(subject.id),
            mapOf(
                "studentIds" to FieldValue.arrayUnion(targetUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("classes").document(subject.classId),
            mapOf(
                "studentIds" to FieldValue.arrayUnion(targetUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    // --- ATTENDANCE MARKING & EDITING WITH AUDIT TRAIL ---

    suspend fun saveManualAttendanceSession(
        subject: Subject,
        students: List<StudentProfile>,
        lectureDate: String,
        topic: String,
        statusByStudentId: Map<String, AttendanceStatus>,
        teacherName: String
    ): Result<String> = runCatchingFirestore(OperationType.CREATE, "attendanceSessions") {
        val teacherUid = requireUserId()
        require(students.isNotEmpty()) { "Enroll at least one student before saving attendance." }
        require(lectureDate.length == 10) { "Lecture date must be YYYY-MM-DD." }

        val sessionRef = db.collection("attendanceSessions").document()
        val sessionId = sessionRef.id
        val presentCount = students.count { statusByStudentId[it.userId] == AttendanceStatus.PRESENT }
        val absentCount = students.size - presentCount
        val batch = db.batch()

        batch.set(
            sessionRef,
            mapOf(
                "classId" to subject.classId,
                "subjectId" to subject.id,
                "subjectCode" to subject.code,
                "subjectName" to subject.name,
                "branch" to subject.branch,
                "semester" to subject.semester,
                "division" to subject.division,
                "teacherId" to teacherUid,
                "teacherName" to teacherName.trim().take(80),
                "lectureDate" to lectureDate,
                "topic" to topic.trim().ifBlank { "Lecture Session" }.take(140),
                "mode" to AttendanceMarkMode.MANUAL.name,
                "totalStudents" to students.size.toLong(),
                "presentCount" to presentCount.toLong(),
                "absentCount" to absentCount.toLong(),
                "studentIds" to students.map { it.userId }.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        students.forEach { student ->
            val st = statusByStudentId[student.userId] ?: AttendanceStatus.ABSENT
            val recordRef = db.collection("attendanceRecords").document("${sessionId}_${student.userId}")
            batch.set(
                recordRef,
                mapOf(
                    "sessionId" to sessionId,
                    "subjectId" to subject.id,
                    "subjectCode" to subject.code,
                    "subjectName" to subject.name,
                    "classId" to subject.classId,
                    "branch" to subject.branch,
                    "semester" to subject.semester,
                    "division" to subject.division,
                    "studentId" to student.userId,
                    "studentName" to student.name,
                    "enrollmentNumber" to student.enrollmentNumber,
                    "teacherId" to teacherUid,
                    "lectureDate" to lectureDate,
                    "status" to st.name,
                    "markedVia" to AttendanceMarkMode.MANUAL.name,
                    "editedByTeacher" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val studentNotifRef = db.collection("users").document(student.userId)
                .collection("notifications").document()
            batch.set(
                studentNotifRef,
                mapOf(
                    "userId" to student.userId,
                    "title" to "Attendance Marked: ${subject.code}",
                    "message" to "Marked ${st.name} for ${subject.name} on $lectureDate.",
                    "type" to NotificationType.ATTENDANCE_MARKED.name,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.update(
            db.collection("subjects").document(subject.id),
            mapOf(
                "totalConductedLectures" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        sessionId
    }

    suspend fun editAttendanceRecordWithAudit(
        record: AttendanceRecord,
        newStatus: AttendanceStatus,
        reason: String,
        teacherName: String
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "attendanceRecords/${record.id}") {
        val teacherUid = requireUserId()
        require(reason.isNotBlank() && reason.length <= 240) { "An audit reason (1-240 chars) is required." }
        if (record.parsedStatus() == newStatus) return@runCatchingFirestore

        val delta = if (newStatus == AttendanceStatus.PRESENT) 1L else -1L
        val batch = db.batch()
        batch.update(
            db.collection("attendanceRecords").document(record.id),
            mapOf(
                "status" to newStatus.name,
                "editedByTeacher" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("attendanceSessions").document(record.sessionId),
            mapOf(
                "presentCount" to FieldValue.increment(delta),
                "absentCount" to FieldValue.increment(-delta),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val logRef = db.collection("auditLogs").document()
        batch.set(
            logRef,
            mapOf(
                "recordId" to record.id,
                "sessionId" to record.sessionId,
                "subjectId" to record.subjectId,
                "subjectName" to record.subjectName,
                "studentId" to record.studentId,
                "studentName" to record.studentName,
                "enrollmentNumber" to record.enrollmentNumber,
                "teacherId" to teacherUid,
                "teacherName" to teacherName.trim().take(80),
                "previousStatus" to record.status,
                "newStatus" to newStatus.name,
                "reason" to reason.trim().take(240),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        val notifRef = db.collection("users").document(record.studentId).collection("notifications").document()
        batch.set(
            notifRef,
            mapOf(
                "userId" to record.studentId,
                "title" to "Attendance Updated",
                "message" to "${record.subjectCode} (${record.lectureDate}) updated from ${record.status} to ${newStatus.name}.",
                "type" to NotificationType.ATTENDANCE_UPDATED.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    // --- QR SESSION GENERATION & STUDENT VALIDATED CHECK-IN ---

    suspend fun createQrSession(
        subject: Subject,
        durationMinutes: Int,
        teacherName: String
    ): Result<QrSession> = runCatchingFirestore(OperationType.CREATE, "qrSessions") {
        val teacherUid = requireUserId()
        val sessionRef = db.collection("attendanceSessions").document()
        val qrRef = db.collection("qrSessions").document()
        val today = dateFormat.format(Date())
        val token = QrUtils.generateSecureToken(14)
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + durationMinutes.coerceIn(1, 60) * 60_000L))

        val batch = db.batch()
        batch.set(
            sessionRef,
            mapOf(
                "classId" to subject.classId,
                "subjectId" to subject.id,
                "subjectCode" to subject.code,
                "subjectName" to subject.name,
                "branch" to subject.branch,
                "semester" to subject.semester,
                "division" to subject.division,
                "teacherId" to teacherUid,
                "teacherName" to teacherName.trim().take(80),
                "lectureDate" to today,
                "topic" to "QR Live Check-In",
                "mode" to AttendanceMarkMode.QR.name,
                "totalStudents" to subject.studentIds.size.toLong(),
                "presentCount" to 0L,
                "absentCount" to subject.studentIds.size.toLong(),
                "studentIds" to subject.studentIds.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            qrRef,
            mapOf(
                "sessionId" to sessionRef.id,
                "subjectId" to subject.id,
                "subjectCode" to subject.code,
                "subjectName" to subject.name,
                "classId" to subject.classId,
                "branch" to subject.branch,
                "semester" to subject.semester,
                "division" to subject.division,
                "teacherId" to teacherUid,
                "studentIds" to subject.studentIds.take(120),
                "token" to token,
                "lectureDate" to today,
                "active" to true,
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("subjects").document(subject.id),
            mapOf(
                "totalConductedLectures" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        QrSession(
            id = qrRef.id,
            sessionId = sessionRef.id,
            subjectId = subject.id,
            subjectCode = subject.code,
            subjectName = subject.name,
            classId = subject.classId,
            branch = subject.branch,
            semester = subject.semester,
            division = subject.division,
            teacherId = teacherUid,
            studentIds = subject.studentIds,
            token = token,
            lectureDate = today,
            active = true,
            expiresAt = expiresAt
        )
    }

    suspend fun deactivateQrSession(qrSessionId: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "qrSessions/$qrSessionId") {
            requireUserId()
            db.collection("qrSessions").document(qrSessionId)
                .update(
                    mapOf(
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun submitStudentQrCheckIn(
        rawQrContent: String,
        student: StudentProfile
    ): Result<String> = runCatchingFirestore(OperationType.WRITE, "attendanceRecords") {
        val uid = requireUserId()
        val parsed = QrUtils.parsePayload(rawQrContent)
            ?: throw IllegalArgumentException("Unrecognized QR code format. Scan a valid CampusTrack lecture QR.")

        val qrSnap = try {
            db.collection("qrSessions").document(parsed.qrSessionId).get().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                throw SecurityException("You are not enrolled in this subject or the QR session is invalid.")
            }
            throw e
        }
        val qr = qrSnap.toObject(QrSession::class.java, estimate)
            ?: throw IllegalStateException("Lecture QR session does not exist.")

        if (!qr.active) {
            throw IllegalStateException("This QR session has been closed by the teacher.")
        }
        if (qr.token != parsed.token || qr.sessionId != parsed.sessionId || qr.subjectId != parsed.subjectId) {
            throw SecurityException("QR token validation failed.")
        }
        val expMs = qr.expiresAt?.toDate()?.time ?: 0L
        if (System.currentTimeMillis() > expMs) {
            throw IllegalStateException("QR code has expired. Please ask your teacher for a new QR code.")
        }
        if (!qr.studentIds.contains(uid)) {
            throw SecurityException("You are not enrolled in ${qr.subjectCode} (${qr.branch} Sem ${qr.semester}).")
        }

        val recordId = "${qr.sessionId}_$uid"
        val existingRecord = db.collection("attendanceRecords").document(recordId).get().await()
        if (existingRecord.exists()) {
            throw IllegalStateException("Duplicate submission prevented: attendance already recorded for this lecture.")
        }

        val sessionSnap = db.collection("attendanceSessions").document(qr.sessionId).get().await()
        val currentPresent = sessionSnap.getLong("presentCount") ?: 0L
        val totalStudents = sessionSnap.getLong("totalStudents") ?: 1L
        val nextPresent = (currentPresent + 1L).coerceAtMost(totalStudents)
        val nextAbsent = (totalStudents - nextPresent).coerceAtLeast(0L)

        val batch = db.batch()
        batch.set(
            db.collection("attendanceRecords").document(recordId),
            mapOf(
                "sessionId" to qr.sessionId,
                "subjectId" to qr.subjectId,
                "subjectCode" to qr.subjectCode,
                "subjectName" to qr.subjectName,
                "classId" to qr.classId,
                "branch" to qr.branch,
                "semester" to qr.semester,
                "division" to qr.division,
                "studentId" to uid,
                "studentName" to student.name,
                "enrollmentNumber" to student.enrollmentNumber,
                "teacherId" to qr.teacherId,
                "lectureDate" to qr.lectureDate,
                "status" to AttendanceStatus.PRESENT.name,
                "markedVia" to AttendanceMarkMode.QR.name,
                "qrSessionId" to qr.id,
                "editedByTeacher" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("attendanceSessions").document(qr.sessionId),
            mapOf(
                "presentCount" to nextPresent,
                "absentCount" to nextAbsent,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val notifRef = db.collection("users").document(uid).collection("notifications").document()
        batch.set(
            notifRef,
            mapOf(
                "userId" to uid,
                "title" to "Attendance Marked via QR",
                "message" to "Verified PRESENT for ${qr.subjectCode} (${qr.lectureDate}).",
                "type" to NotificationType.ATTENDANCE_MARKED.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        "Verified PRESENT for ${qr.subjectCode} – ${qr.subjectName}"
    }

    // --- NOTIFICATIONS ---

    suspend fun createSelfNotification(
        title: String,
        message: String,
        type: NotificationType
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "notifications") {
        val uid = requireUserId()
        val ref = db.collection("users").document(uid).collection("notifications").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to title.take(100),
                "message" to message.take(300),
                "type" to type.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "notifications/$notificationId") {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
        }

    private suspend inline fun <T> runCatchingFirestore(
        op: OperationType,
        path: String,
        crossinline block: suspend () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }
}
