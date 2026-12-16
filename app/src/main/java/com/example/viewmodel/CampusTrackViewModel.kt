package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceCalculator
import com.example.data.CampusTrackRepository
import com.example.data.friendlyFirestoreMessage
import com.example.model.AppNotification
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
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActionFeedback(
    val isSubmitting: Boolean = false,
    val successMessage: String? = null,
    val errorMessage: String? = null,
    val activeQrSession: QrSession? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class CampusTrackViewModel(
    private val repository: CampusTrackRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    val userPhotoUrl: String?
) : ViewModel() {

    companion object {
        private const val TAG = "CampusTrackVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
        const val BOOTSTRAPPED_ADMIN_EMAIL = "suryvanshi7972@gmail.com"
    }

    val isAdminUser: Boolean = userEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("userProfile")

    val studentProfileState: StateFlow<UiState<StudentProfile?>> =
        repository.observeStudentProfile(currentUserId).toUiStateFlow("studentProfile")

    val teacherProfileState: StateFlow<UiState<TeacherProfile?>> =
        repository.observeTeacherProfile(currentUserId).toUiStateFlow("teacherProfile")

    val collegeConfig: StateFlow<CollegeConfig> =
        repository.observeCollegeConfig(currentUserId)
            .catch { error ->
                if (error is CancellationException) {
                    val ffe = generateSequence<Throwable>(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (ffe == null) throw error
                }
                emit(CollegeConfig())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), CollegeConfig())

    private val effectiveRoleFlow: Flow<UserRole> = combine(
        repository.observeUserProfile(currentUserId).catch { emit(null) },
        repository.observeTeacherProfile(currentUserId).catch { emit(null) }
    ) { profile, teacher ->
        when {
            teacher?.approved == true || profile?.teacherApproved == true -> UserRole.TEACHER
            profile?.parsedRole() == UserRole.PENDING_TEACHER -> UserRole.PENDING_TEACHER
            profile?.parsedRole() == UserRole.ADMIN -> UserRole.ADMIN
            else -> UserRole.STUDENT
        }
    }

    val studentSubjects: StateFlow<List<Subject>> =
        repository.observeStudentSubjects(currentUserId)
            .catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val studentRecords: StateFlow<List<AttendanceRecord>> =
        repository.observeStudentRecords(currentUserId)
            .catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val teacherClasses: StateFlow<List<CollegeClass>> =
        effectiveRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || isAdminUser) repository.observeTeacherClasses(currentUserId)
            else flowOf(emptyList())
        }.catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val teacherSubjects: StateFlow<List<Subject>> =
        effectiveRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || isAdminUser) repository.observeTeacherSubjects(currentUserId)
            else flowOf(emptyList())
        }.catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val teacherStudents: StateFlow<List<StudentProfile>> =
        effectiveRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || isAdminUser) repository.observeTeacherStudents(currentUserId)
            else flowOf(emptyList())
        }.catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val teacherSessions: StateFlow<List<AttendanceSession>> =
        effectiveRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || isAdminUser) repository.observeTeacherSessions(currentUserId)
            else flowOf(emptyList())
        }.catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val teacherRecords: StateFlow<List<AttendanceRecord>> =
        effectiveRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || isAdminUser) repository.observeTeacherRecords(currentUserId)
            else flowOf(emptyList())
        }.catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val teacherQrSessions: StateFlow<List<QrSession>> =
        effectiveRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || isAdminUser) repository.observeTeacherQrSessions(currentUserId)
            else flowOf(emptyList())
        }.catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> =
        effectiveRoleFlow.flatMapLatest { role ->
            repository.observeAuditLogs(currentUserId, isTeacher = (role == UserRole.TEACHER))
        }.catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val notifications: StateFlow<List<AppNotification>> =
        repository.observeNotifications(currentUserId)
            .catch { error -> unwrapOrThrow(error); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val adminTeacherRequests: StateFlow<List<TeacherProfile>> =
        if (isAdminUser) {
            repository.observePendingTeachers(currentUserId)
                .catch { error -> unwrapOrThrow(error); emit(emptyList()) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    private val _feedback = MutableStateFlow(ActionFeedback())
    val feedback: StateFlow<ActionFeedback> = _feedback.asStateFlow()

    private fun unwrapOrThrow(error: Throwable) {
        val ffe = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (ffe == null && error is CancellationException) throw error
        Log.w(TAG, "Stream warning: ${(ffe ?: error).message}")
    }

    fun clearMessages() {
        _feedback.value = _feedback.value.copy(successMessage = null, errorMessage = null)
    }

    fun clearActiveQr() {
        _feedback.value = _feedback.value.copy(activeQrSession = null)
    }

    fun registerAsStudent(
        name: String,
        enrollmentNumber: String,
        branch: String,
        semester: Int,
        division: String
    ) {
        executeAction("Student profile saved.") {
            repository.registerStudentProfile(
                displayName = name,
                email = userEmail,
                photoUrl = userPhotoUrl,
                enrollmentNumber = enrollmentNumber,
                branch = branch,
                semester = semester,
                division = division
            )
        }
    }

    fun requestTeacherRole(
        name: String,
        department: String,
        employeeCode: String
    ) {
        executeAction("Teacher verification request submitted for admin approval.") {
            repository.requestTeacherAccount(
                displayName = name,
                email = userEmail,
                photoUrl = userPhotoUrl,
                department = department,
                employeeCode = employeeCode
            )
        }
    }

    fun approveTeacher(teacher: TeacherProfile, approve: Boolean) {
        val msg = if (approve) "${teacher.name} approved as Teacher." else "${teacher.name} request declined."
        executeAction(msg) { repository.approveTeacherAccount(teacher, approve) }
    }

    fun updateCollegeThreshold(percent: Int, collegeName: String) {
        executeAction("College threshold updated to $percent%.") {
            repository.updateCollegeThreshold(percent, collegeName)
        }
    }

    fun createClassAndSubject(
        className: String,
        branch: String,
        semester: Int,
        division: String,
        subjectCode: String,
        subjectName: String,
        teacherName: String
    ) {
        executeAction("Subject $subjectCode created.") {
            repository.createClassAndSubject(
                className, branch, semester, division, subjectCode, subjectName, teacherName
            )
        }
    }

    fun enrollStudent(subject: Subject, name: String, enrollment: String, uidInput: String) {
        executeAction("Enrolled $name in ${subject.code}.") {
            repository.addStudentToSubject(subject, name, enrollment, uidInput)
        }
    }

    fun saveAttendanceSession(
        subject: Subject,
        students: List<StudentProfile>,
        lectureDate: String,
        topic: String,
        statusByStudentId: Map<String, AttendanceStatus>,
        teacherName: String,
        onSavedNotify: (String, String) -> Unit
    ) {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            val result = repository.saveManualAttendanceSession(
                subject, students, lectureDate, topic, statusByStudentId, teacherName
            )
            result.fold(
                onSuccess = {
                    val present = students.count { statusByStudentId[it.userId] == AttendanceStatus.PRESENT }
                    val msg = "Saved ${subject.code} attendance ($present/${students.size} present)."
                    _feedback.value = _feedback.value.copy(isSubmitting = false, successMessage = msg)
                    onSavedNotify("Attendance Marked", msg)
                    repository.createSelfNotification("Attendance Saved", msg, NotificationType.ATTENDANCE_MARKED)
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isSubmitting = false,
                        errorMessage = friendlyFirestoreMessage(e)
                    )
                }
            )
        }
    }

    fun editAttendanceRecord(
        record: AttendanceRecord,
        newStatus: AttendanceStatus,
        reason: String,
        teacherName: String,
        onNotify: (String, String) -> Unit
    ) {
        executeAction("Attendance updated and logged to audit trail.") {
            val res = repository.editAttendanceRecordWithAudit(record, newStatus, reason, teacherName)
            if (res.isSuccess) {
                onNotify("Attendance Updated", "${record.studentName} marked ${newStatus.name} (${record.subjectCode}).")
            }
            res
        }
    }

    fun generateQrSession(subject: Subject, durationMinutes: Int, teacherName: String) {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null)
            val res = repository.createQrSession(subject, durationMinutes, teacherName)
            res.fold(
                onSuccess = { qr ->
                    _feedback.value = _feedback.value.copy(
                        isSubmitting = false,
                        activeQrSession = qr,
                        successMessage = "Live QR active for ${subject.code} ($durationMinutes min)."
                    )
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isSubmitting = false,
                        errorMessage = friendlyFirestoreMessage(e)
                    )
                }
            )
        }
    }

    fun deactivateQrSession(qrId: String) {
        executeAction("QR session closed.") {
            val res = repository.deactivateQrSession(qrId)
            if (res.isSuccess) {
                _feedback.value = _feedback.value.copy(activeQrSession = null)
            }
            res
        }
    }

    fun submitQrScan(rawPayload: String, student: StudentProfile, onNotify: (String, String) -> Unit) {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            val res = repository.submitStudentQrCheckIn(rawPayload, student)
            res.fold(
                onSuccess = { msg ->
                    _feedback.value = _feedback.value.copy(isSubmitting = false, successMessage = msg)
                    onNotify("QR Attendance Verified", msg)
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: friendlyFirestoreMessage(e)
                    )
                }
            )
        }
    }

    fun checkAndNotifyLowAttendance(
        records: List<AttendanceRecord>,
        threshold: Int,
        onNotify: (String, String) -> Unit
    ) {
        val stats = AttendanceCalculator.computeStudentOverallStats(records, threshold)
        if (stats.belowThreshold) {
            val msg = "Your overall attendance is ${AttendanceCalculator.formatPercent(stats.percentage)}, below the $threshold% college requirement."
            onNotify("Low Attendance Warning", msg)
        }
    }

    fun notifyReportGenerated(title: String, onNotify: (String, String) -> Unit) {
        viewModelScope.launch {
            val msg = "$title is ready for export."
            onNotify("Report Available", msg)
            repository.createSelfNotification("New Report Available", msg, NotificationType.REPORT_READY)
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    private fun executeAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            val res = block()
            res.fold(
                onSuccess = {
                    _feedback.value = _feedback.value.copy(isSubmitting = false, successMessage = successMessage)
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isSubmitting = false,
                        errorMessage = friendlyFirestoreMessage(e)
                    )
                }
            )
        }
    }
}
