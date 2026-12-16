package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    STUDENT,
    PENDING_TEACHER,
    TEACHER,
    ADMIN;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class AttendanceStatus {
    PRESENT,
    ABSENT;

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: ABSENT
    }
}

enum class AttendanceMarkMode {
    MANUAL,
    QR;

    companion object {
        fun fromRaw(raw: String?): AttendanceMarkMode =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class NotificationType {
    ATTENDANCE_MARKED,
    ATTENDANCE_UPDATED,
    LOW_ATTENDANCE,
    REPORT_READY;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: ATTENDANCE_MARKED
    }
}

enum class ReportType(val label: String) {
    DAILY("Daily"),
    MONTHLY("Monthly"),
    SUBJECT_WISE("Subject-wise"),
    STUDENT_WISE("Student-wise"),
    CLASS_WISE("Class-wise")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val role: String = UserRole.STUDENT.name,
    val teacherApproved: Boolean = false,
    val branch: String = "Electrical Engineering",
    val semester: Long = 5L,
    val division: String = "A",
    val enrollmentNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedRole(): UserRole = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val enrollmentNumber: String = "",
    val branch: String = "Electrical Engineering",
    val semester: Long = 5L,
    val division: String = "A",
    val email: String? = null,
    val photoUrl: String? = null,
    val assignedTeacherIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeacherProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val department: String = "Electrical Engineering",
    val employeeCode: String = "",
    val approved: Boolean = false,
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CollegeClass(
    @DocumentId val id: String = "",
    val name: String = "",
    val branch: String = "Electrical Engineering",
    val semester: Long = 5L,
    val division: String = "A",
    val teacherId: String = "",
    val teacherName: String = "",
    val studentIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val code: String = "",
    val name: String = "",
    val semester: Long = 5L,
    val branch: String = "Electrical Engineering",
    val division: String = "A",
    val classId: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val studentIds: List<String> = emptyList(),
    val totalConductedLectures: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceSession(
    @DocumentId val id: String = "",
    val classId: String = "",
    val subjectId: String = "",
    val subjectCode: String = "",
    val subjectName: String = "",
    val branch: String = "Electrical Engineering",
    val semester: Long = 5L,
    val division: String = "A",
    val teacherId: String = "",
    val teacherName: String = "",
    val lectureDate: String = "",
    val topic: String = "",
    val mode: String = AttendanceMarkMode.MANUAL.name,
    val totalStudents: Long = 0L,
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val studentIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val subjectId: String = "",
    val subjectCode: String = "",
    val subjectName: String = "",
    val classId: String = "",
    val branch: String = "Electrical Engineering",
    val semester: Long = 5L,
    val division: String = "A",
    val studentId: String = "",
    val studentName: String = "",
    val enrollmentNumber: String = "",
    val teacherId: String = "",
    val lectureDate: String = "",
    val status: String = AttendanceStatus.ABSENT.name,
    val markedVia: String = AttendanceMarkMode.MANUAL.name,
    val qrSessionId: String? = null,
    val editedByTeacher: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): AttendanceStatus = AttendanceStatus.fromRaw(status)
    fun parsedMode(): AttendanceMarkMode = AttendanceMarkMode.fromRaw(markedVia)
}

@Keep
@IgnoreExtraProperties
data class QrSession(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val subjectId: String = "",
    val subjectCode: String = "",
    val subjectName: String = "",
    val classId: String = "",
    val branch: String = "Electrical Engineering",
    val semester: Long = 5L,
    val division: String = "A",
    val teacherId: String = "",
    val studentIds: List<String> = emptyList(),
    val token: String = "",
    val lectureDate: String = "",
    val active: Boolean = true,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val recordId: String = "",
    val sessionId: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val enrollmentNumber: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val previousStatus: String = AttendanceStatus.ABSENT.name,
    val newStatus: String = AttendanceStatus.PRESENT.name,
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CollegeConfig(
    @DocumentId val id: String = "settings",
    val attendanceThresholdPercent: Long = 75L,
    val collegeName: String = "CampusTrack Institute of Engineering",
    val academicYear: String = "2026-2027",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = NotificationType.ATTENDANCE_MARKED.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun parsedType(): NotificationType = NotificationType.fromRaw(type)
}

// Computed domain summaries
data class SubjectAttendanceSummary(
    val subject: Subject,
    val totalConducted: Int,
    val presentCount: Int,
    val absentCount: Int,
    val percentage: Double,
    val belowThreshold: Boolean,
    val lecturesNeededForThreshold: Int
)

data class MonthlyAttendancePoint(
    val monthKey: String,
    val monthLabel: String,
    val presentCount: Int,
    val totalCount: Int,
    val percentage: Double
)

data class StudentOverallStats(
    val totalLectures: Int,
    val presentLectures: Int,
    val absentLectures: Int,
    val percentage: Double,
    val belowThreshold: Boolean,
    val lecturesNeeded: Int
)

data class ReportRow(
    val col1: String,
    val col2: String,
    val col3: String,
    val col4: String,
    val col5: String
)

data class GeneratedReport(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<ReportRow>,
    val summaryText: String,
    val isDemo: Boolean
)
