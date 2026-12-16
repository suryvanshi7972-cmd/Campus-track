package com.example.data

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
import com.example.model.UserRole
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Strictly isolated in-memory DEMO MODE dataset:
 * - Branch: Electrical Engineering
 * - Semester: 5
 * - 3 Sample Subjects (EE501, EE502, EE503)
 * - 10 Fictional Students (EE2024001 - EE2024010)
 * - 2 Fictional Teachers (Prof. Rajesh Deshmukh, Prof. Meera Nair)
 * Never reads from or writes to production Cloud Firestore.
 */
class DemoDataStore {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    val demoTeachers = listOf(
        TeacherProfile(
            id = "demo_teacher_1",
            userId = "demo_teacher_1",
            name = "Prof. Rajesh Deshmukh",
            email = "r.deshmukh@demo.campustrack.edu",
            department = "Electrical Engineering",
            employeeCode = "DEMO-FAC-EE01",
            approved = true
        ),
        TeacherProfile(
            id = "demo_teacher_2",
            userId = "demo_teacher_2",
            name = "Prof. Meera Nair",
            email = "m.nair@demo.campustrack.edu",
            department = "Electrical Engineering",
            employeeCode = "DEMO-FAC-EE02",
            approved = true
        )
    )

    val demoStudents = listOf(
        StudentProfile("demo_stu_1", "demo_stu_1", "Aarav Kulkarni", "EE2024001", "Electrical Engineering", 5, "A", "aarav@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_2", "demo_stu_2", "Diya Deshpande", "EE2024002", "Electrical Engineering", 5, "A", "diya@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_3", "demo_stu_3", "Vivaan Joshi", "EE2024003", "Electrical Engineering", 5, "A", "vivaan@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_4", "demo_stu_4", "Ananya Iyer", "EE2024004", "Electrical Engineering", 5, "A", "ananya@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_5", "demo_stu_5", "Kabir Verma", "EE2024005", "Electrical Engineering", 5, "A", "kabir@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_6", "demo_stu_6", "Sneha Patil", "EE2024006", "Electrical Engineering", 5, "A", "sneha@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_7", "demo_stu_7", "Rohan Mehta", "EE2024007", "Electrical Engineering", 5, "A", "rohan@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_8", "demo_stu_8", "Ishita Rao", "EE2024008", "Electrical Engineering", 5, "A", "ishita@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_9", "demo_stu_9", "Aditya Nair", "EE2024009", "Electrical Engineering", 5, "A", "aditya@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2")),
        StudentProfile("demo_stu_10", "demo_stu_10", "Kavya Menon", "EE2024010", "Electrical Engineering", 5, "A", "kavya@demo.edu", null, listOf("demo_teacher_1", "demo_teacher_2"))
    )

    val demoClasses = listOf(
        CollegeClass(
            id = "demo_class_ee5a",
            name = "DEMO • EE Sem 5 Div A",
            branch = "Electrical Engineering",
            semester = 5,
            division = "A",
            teacherId = "demo_teacher_1",
            teacherName = "Prof. Rajesh Deshmukh",
            studentIds = demoStudents.map { it.userId }
        )
    )

    private val initialSubjects = listOf(
        Subject(
            id = "demo_subj_ee501",
            code = "EE501",
            name = "Power Systems I",
            semester = 5,
            branch = "Electrical Engineering",
            division = "A",
            classId = "demo_class_ee5a",
            teacherId = "demo_teacher_1",
            teacherName = "Prof. Rajesh Deshmukh",
            studentIds = demoStudents.map { it.userId },
            totalConductedLectures = 4L
        ),
        Subject(
            id = "demo_subj_ee502",
            code = "EE502",
            name = "Control Systems Engineering",
            semester = 5,
            branch = "Electrical Engineering",
            division = "A",
            classId = "demo_class_ee5a",
            teacherId = "demo_teacher_1",
            teacherName = "Prof. Rajesh Deshmukh",
            studentIds = demoStudents.map { it.userId },
            totalConductedLectures = 4L
        ),
        Subject(
            id = "demo_subj_ee503",
            code = "EE503",
            name = "Microprocessors & Drives",
            semester = 5,
            branch = "Electrical Engineering",
            division = "A",
            classId = "demo_class_ee5a",
            teacherId = "demo_teacher_2",
            teacherName = "Prof. Meera Nair",
            studentIds = demoStudents.map { it.userId },
            totalConductedLectures = 4L
        )
    )

    private val _demoRole = MutableStateFlow(UserRole.STUDENT)
    val demoRole: StateFlow<UserRole> = _demoRole.asStateFlow()

    private val _selectedStudentId = MutableStateFlow("demo_stu_5") // Kabir (66.7% to showcase low attendance alert!)
    val selectedStudentId: StateFlow<String> = _selectedStudentId.asStateFlow()

    private val _selectedTeacherId = MutableStateFlow("demo_teacher_1")
    val selectedTeacherId: StateFlow<String> = _selectedTeacherId.asStateFlow()

    private val _config = MutableStateFlow(
        CollegeConfig(
            id = "demo_settings",
            attendanceThresholdPercent = 75L,
            collegeName = "DEMO Engineering College",
            academicYear = "2026-2027",
            updatedBy = "demo_admin"
        )
    )
    val config: StateFlow<CollegeConfig> = _config.asStateFlow()

    private val _subjects = MutableStateFlow(initialSubjects)
    val subjects: StateFlow<List<Subject>> = _subjects.asStateFlow()

    private val _sessions = MutableStateFlow<List<AttendanceSession>>(emptyList())
    val sessions: StateFlow<List<AttendanceSession>> = _sessions.asStateFlow()

    private val _records = MutableStateFlow<List<AttendanceRecord>>(emptyList())
    val records: StateFlow<List<AttendanceRecord>> = _records.asStateFlow()

    private val _qrSessions = MutableStateFlow<List<QrSession>>(emptyList())
    val qrSessions: StateFlow<List<QrSession>> = _qrSessions.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLog>>(emptyList())
    val auditLogs: StateFlow<List<AuditLog>> = _auditLogs.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    init {
        seedInitialDemoRecords()
    }

    private fun seedInitialDemoRecords() {
        val datesBySub = mapOf(
            "demo_subj_ee501" to listOf("2026-10-12", "2026-11-04", "2026-11-25", "2026-12-10"),
            "demo_subj_ee502" to listOf("2026-10-18", "2026-11-09", "2026-11-28", "2026-12-12"),
            "demo_subj_ee503" to listOf("2026-10-22", "2026-11-15", "2026-12-03", "2026-12-14")
        )
        val topics = mapOf(
            "demo_subj_ee501" to listOf("Per-Unit Impedance", "Load Flow Analysis", "Symmetrical Faults", "Circuit Breakers"),
            "demo_subj_ee502" to listOf("Transfer Functions", "Root Locus Plot", "Bode Stability", "PID Tuning"),
            "demo_subj_ee503" to listOf("8086 Addressing", "Interrupt Vector Table", "PWM Motor Control", "ADC Interfacing")
        )

        val generatedSessions = mutableListOf<AttendanceSession>()
        val generatedRecords = mutableListOf<AttendanceRecord>()

        initialSubjects.forEach { subject ->
            val dates = datesBySub[subject.id].orEmpty()
            val topicList = topics[subject.id].orEmpty()
            dates.forEachIndexed { lectureIdx, dateStr ->
                val sessionId = "${subject.id}_lec_${lectureIdx + 1}"
                var present = 0
                demoStudents.forEachIndexed { sIdx, student ->
                    // Kabir (idx 4) and Rohan (idx 6) have ~66.7% & 58.3% attendance to trigger low-attendance warning
                    val isPresent = when (sIdx) {
                        4 -> (lectureIdx % 3 != 1) && !(subject.id == "demo_subj_ee503" && lectureIdx == 3)
                        6 -> (lectureIdx % 2 == 0)
                        1 -> (lectureIdx != 2 || subject.id != "demo_subj_ee502")
                        else -> ((sIdx + lectureIdx) % 5 != 0)
                    }
                    if (isPresent) present++
                    generatedRecords.add(
                        AttendanceRecord(
                            id = "${sessionId}_${student.userId}",
                            sessionId = sessionId,
                            subjectId = subject.id,
                            subjectCode = subject.code,
                            subjectName = subject.name,
                            classId = subject.classId,
                            branch = subject.branch,
                            semester = subject.semester,
                            division = subject.division,
                            studentId = student.userId,
                            studentName = student.name,
                            enrollmentNumber = student.enrollmentNumber,
                            teacherId = subject.teacherId,
                            lectureDate = dateStr,
                            status = if (isPresent) AttendanceStatus.PRESENT.name else AttendanceStatus.ABSENT.name,
                            markedVia = if (lectureIdx == 3) AttendanceMarkMode.QR.name else AttendanceMarkMode.MANUAL.name,
                            editedByTeacher = false,
                            createdAt = Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                    )
                }
                generatedSessions.add(
                    AttendanceSession(
                        id = sessionId,
                        classId = subject.classId,
                        subjectId = subject.id,
                        subjectCode = subject.code,
                        subjectName = subject.name,
                        branch = subject.branch,
                        semester = subject.semester,
                        division = subject.division,
                        teacherId = subject.teacherId,
                        teacherName = subject.teacherName,
                        lectureDate = dateStr,
                        topic = topicList.getOrElse(lectureIdx) { "Lecture ${lectureIdx + 1}" },
                        mode = if (lectureIdx == 3) AttendanceMarkMode.QR.name else AttendanceMarkMode.MANUAL.name,
                        totalStudents = demoStudents.size.toLong(),
                        presentCount = present.toLong(),
                        absentCount = (demoStudents.size - present).toLong(),
                        studentIds = demoStudents.map { it.userId },
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                )
            }
        }

        _sessions.value = generatedSessions.sortedByDescending { it.lectureDate }
        _records.value = generatedRecords.sortedByDescending { it.lectureDate }
        _auditLogs.value = listOf(
            AuditLog(
                id = "demo_audit_1",
                recordId = "demo_subj_ee501_lec_2_demo_stu_1",
                sessionId = "demo_subj_ee501_lec_2",
                subjectId = "demo_subj_ee501",
                subjectName = "Power Systems I",
                studentId = "demo_stu_1",
                studentName = "Aarav Kulkarni",
                enrollmentNumber = "EE2024001",
                teacherId = "demo_teacher_1",
                teacherName = "Prof. Rajesh Deshmukh",
                previousStatus = AttendanceStatus.ABSENT.name,
                newStatus = AttendanceStatus.PRESENT.name,
                reason = "DEMO: Verified IEEE workshop attendance slip",
                createdAt = Timestamp.now()
            )
        )
        _notifications.value = listOf(
            AppNotification(
                id = "demo_notif_1",
                userId = "demo_stu_5",
                title = "DEMO: Low Attendance Warning",
                message = "Your attendance in EE Sem 5 is below the 75% threshold. Attend upcoming lectures to stay eligible.",
                type = NotificationType.LOW_ATTENDANCE.name,
                read = false,
                createdAt = Timestamp.now()
            ),
            AppNotification(
                id = "demo_notif_2",
                userId = "demo_stu_5",
                title = "DEMO: Attendance Marked",
                message = "EE501 Power Systems I attendance recorded for 2026-12-10.",
                type = NotificationType.ATTENDANCE_MARKED.name,
                read = false,
                createdAt = Timestamp.now()
            )
        )
    }

    fun switchDemoRole(role: UserRole) {
        _demoRole.value = role
    }

    fun selectDemoStudent(studentId: String) {
        _selectedStudentId.value = studentId
    }

    fun selectDemoTeacher(teacherId: String) {
        _selectedTeacherId.value = teacherId
    }

    fun updateDemoThreshold(percent: Int) {
        _config.value = _config.value.copy(
            attendanceThresholdPercent = percent.coerceIn(50, 95).toLong(),
            updatedAt = Timestamp.now()
        )
    }

    fun saveManualAttendance(
        subject: Subject,
        lectureDate: String,
        topic: String,
        statusByStudentId: Map<String, AttendanceStatus>
    ): String {
        val sessionId = "demo_sess_${UUID.randomUUID().toString().take(8)}"
        val present = statusByStudentId.values.count { it == AttendanceStatus.PRESENT }
        val total = demoStudents.size
        val absent = (total - present).coerceAtLeast(0)

        val newSession = AttendanceSession(
            id = sessionId,
            classId = subject.classId,
            subjectId = subject.id,
            subjectCode = subject.code,
            subjectName = subject.name,
            branch = subject.branch,
            semester = subject.semester,
            division = subject.division,
            teacherId = subject.teacherId,
            teacherName = subject.teacherName,
            lectureDate = lectureDate,
            topic = topic.ifBlank { "Lecture Session" },
            mode = AttendanceMarkMode.MANUAL.name,
            totalStudents = total.toLong(),
            presentCount = present.toLong(),
            absentCount = absent.toLong(),
            studentIds = demoStudents.map { it.userId },
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        val newRecords = demoStudents.map { student ->
            val st = statusByStudentId[student.userId] ?: AttendanceStatus.ABSENT
            AttendanceRecord(
                id = "${sessionId}_${student.userId}",
                sessionId = sessionId,
                subjectId = subject.id,
                subjectCode = subject.code,
                subjectName = subject.name,
                classId = subject.classId,
                branch = subject.branch,
                semester = subject.semester,
                division = subject.division,
                studentId = student.userId,
                studentName = student.name,
                enrollmentNumber = student.enrollmentNumber,
                teacherId = subject.teacherId,
                lectureDate = lectureDate,
                status = st.name,
                markedVia = AttendanceMarkMode.MANUAL.name,
                editedByTeacher = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }

        _sessions.value = listOf(newSession) + _sessions.value
        _records.value = newRecords + _records.value
        _subjects.value = _subjects.value.map {
            if (it.id == subject.id) it.copy(totalConductedLectures = it.totalConductedLectures + 1) else it
        }
        pushDemoNotification(
            userId = _selectedStudentId.value,
            title = "DEMO: Attendance Marked",
            message = "${subject.code} (${lectureDate}) saved: $present/$total students present.",
            type = NotificationType.ATTENDANCE_MARKED
        )
        return sessionId
    }

    fun editDemoRecord(
        record: AttendanceRecord,
        newStatus: AttendanceStatus,
        reason: String,
        teacherName: String
    ) {
        if (record.parsedStatus() == newStatus) return
        _records.value = _records.value.map {
            if (it.id == record.id) {
                it.copy(status = newStatus.name, editedByTeacher = true, updatedAt = Timestamp.now())
            } else it
        }
        _sessions.value = _sessions.value.map { sess ->
            if (sess.id == record.sessionId) {
                val delta = if (newStatus == AttendanceStatus.PRESENT) 1L else -1L
                val newPresent = (sess.presentCount + delta).coerceIn(0L, sess.totalStudents)
                sess.copy(
                    presentCount = newPresent,
                    absentCount = (sess.totalStudents - newPresent).coerceAtLeast(0L),
                    updatedAt = Timestamp.now()
                )
            } else sess
        }
        val log = AuditLog(
            id = "demo_audit_${UUID.randomUUID().toString().take(8)}",
            recordId = record.id,
            sessionId = record.sessionId,
            subjectId = record.subjectId,
            subjectName = record.subjectName,
            studentId = record.studentId,
            studentName = record.studentName,
            enrollmentNumber = record.enrollmentNumber,
            teacherId = record.teacherId,
            teacherName = teacherName,
            previousStatus = record.status,
            newStatus = newStatus.name,
            reason = reason,
            createdAt = Timestamp.now()
        )
        _auditLogs.value = listOf(log) + _auditLogs.value
        pushDemoNotification(
            userId = record.studentId,
            title = "DEMO: Attendance Updated",
            message = "${record.subjectCode} (${record.lectureDate}) updated to ${newStatus.name} by $teacherName.",
            type = NotificationType.ATTENDANCE_UPDATED
        )
    }

    fun generateDemoQrSession(subject: Subject, durationMinutes: Int): QrSession {
        val sessionId = "demo_qrsess_${UUID.randomUUID().toString().take(8)}"
        val qrId = "demo_qr_${UUID.randomUUID().toString().take(8)}"
        val today = dateFormat.format(Date())
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + durationMinutes * 60_000L))
        val token = QrUtils.generateSecureToken(12)

        val newSession = AttendanceSession(
            id = sessionId,
            classId = subject.classId,
            subjectId = subject.id,
            subjectCode = subject.code,
            subjectName = subject.name,
            branch = subject.branch,
            semester = subject.semester,
            division = subject.division,
            teacherId = subject.teacherId,
            teacherName = subject.teacherName,
            lectureDate = today,
            topic = "QR Classroom Session",
            mode = AttendanceMarkMode.QR.name,
            totalStudents = demoStudents.size.toLong(),
            presentCount = 0L,
            absentCount = demoStudents.size.toLong(),
            studentIds = demoStudents.map { it.userId },
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        val qrSession = QrSession(
            id = qrId,
            sessionId = sessionId,
            subjectId = subject.id,
            subjectCode = subject.code,
            subjectName = subject.name,
            classId = subject.classId,
            branch = subject.branch,
            semester = subject.semester,
            division = subject.division,
            teacherId = subject.teacherId,
            studentIds = demoStudents.map { it.userId },
            token = token,
            lectureDate = today,
            active = true,
            expiresAt = expiresAt,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        _sessions.value = listOf(newSession) + _sessions.value
        _qrSessions.value = listOf(qrSession) + _qrSessions.value
        _subjects.value = _subjects.value.map {
            if (it.id == subject.id) it.copy(totalConductedLectures = it.totalConductedLectures + 1) else it
        }
        return qrSession
    }

    fun deactivateDemoQr(qrId: String) {
        _qrSessions.value = _qrSessions.value.map {
            if (it.id == qrId) it.copy(active = false, updatedAt = Timestamp.now()) else it
        }
    }

    fun submitDemoQrScan(rawPayloadOrToken: String, student: StudentProfile): Result<String> {
        val parsed = QrUtils.parsePayload(rawPayloadOrToken)
        val qr = if (parsed != null) {
            _qrSessions.value.firstOrNull { it.id == parsed.qrSessionId && it.token == parsed.token }
        } else {
            _qrSessions.value.firstOrNull { it.token.equals(rawPayloadOrToken.trim(), ignoreCase = true) }
        } ?: return Result.failure(IllegalArgumentException("Invalid QR code. No matching lecture session found."))

        if (!qr.active) {
            return Result.failure(IllegalStateException("This QR session has been closed by the teacher."))
        }
        val exp = qr.expiresAt?.toDate()?.time ?: 0L
        if (System.currentTimeMillis() > exp) {
            return Result.failure(IllegalStateException("QR code has expired. Ask your teacher to generate a new code."))
        }
        if (!qr.studentIds.contains(student.userId)) {
            return Result.failure(SecurityException("You are not enrolled in ${qr.subjectCode} (${qr.branch} Sem ${qr.semester})."))
        }
        val recordId = "${qr.sessionId}_${student.userId}"
        if (_records.value.any { it.id == recordId }) {
            return Result.failure(IllegalStateException("Duplicate submission blocked: Attendance already marked for this lecture."))
        }

        val record = AttendanceRecord(
            id = recordId,
            sessionId = qr.sessionId,
            subjectId = qr.subjectId,
            subjectCode = qr.subjectCode,
            subjectName = qr.subjectName,
            classId = qr.classId,
            branch = qr.branch,
            semester = qr.semester,
            division = qr.division,
            studentId = student.userId,
            studentName = student.name,
            enrollmentNumber = student.enrollmentNumber,
            teacherId = qr.teacherId,
            lectureDate = qr.lectureDate,
            status = AttendanceStatus.PRESENT.name,
            markedVia = AttendanceMarkMode.QR.name,
            qrSessionId = qr.id,
            editedByTeacher = false,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        _records.value = listOf(record) + _records.value
        _sessions.value = _sessions.value.map { sess ->
            if (sess.id == qr.sessionId) {
                val p = (sess.presentCount + 1L).coerceAtMost(sess.totalStudents)
                sess.copy(presentCount = p, absentCount = (sess.totalStudents - p).coerceAtLeast(0L))
            } else sess
        }
        pushDemoNotification(
            userId = student.userId,
            title = "DEMO: QR Attendance Verified",
            message = "Marked PRESENT for ${qr.subjectCode} (${qr.lectureDate}).",
            type = NotificationType.ATTENDANCE_MARKED
        )
        return Result.success("Verified PRESENT for ${qr.subjectCode} – ${qr.subjectName}")
    }

    fun addDemoSubject(code: String, name: String, teacher: TeacherProfile) {
        val newSub = Subject(
            id = "demo_subj_${UUID.randomUUID().toString().take(6)}",
            code = code.uppercase(Locale.US),
            name = name,
            semester = 5L,
            branch = "Electrical Engineering",
            division = "A",
            classId = "demo_class_ee5a",
            teacherId = teacher.userId,
            teacherName = teacher.name,
            studentIds = demoStudents.map { it.userId },
            totalConductedLectures = 0L
        )
        _subjects.value = _subjects.value + newSub
    }

    fun pushDemoNotification(
        userId: String,
        title: String,
        message: String,
        type: NotificationType
    ) {
        val n = AppNotification(
            id = "demo_notif_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            title = title,
            message = message,
            type = type.name,
            read = false,
            createdAt = Timestamp.now()
        )
        _notifications.value = listOf(n) + _notifications.value
    }

    fun markDemoNotificationRead(notificationId: String) {
        _notifications.value = _notifications.value.map {
            if (it.id == notificationId) it.copy(read = true) else it
        }
    }
}
