package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DemoDataStore
import com.example.data.NetworkMonitor
import com.example.data.PreferencesManager
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.NotificationType
import com.example.model.QrSession
import com.example.model.StudentProfile
import com.example.model.Subject
import com.example.model.TeacherProfile
import com.example.model.ThemeMode
import com.example.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppSessionViewModel(
    private val preferencesManager: PreferencesManager,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = preferencesManager.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.SYSTEM)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), networkMonitor.isCurrentlyConnected())

    private val _isDemoMode = MutableStateFlow(false)
    val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

    fun enterDemoMode() {
        _isDemoMode.value = true
    }

    fun exitDemoMode() {
        _isDemoMode.value = false
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(mode)
        }
    }
}

class DemoViewModel(
    private val store: DemoDataStore = DemoDataStore()
) : ViewModel() {

    val demoRole: StateFlow<UserRole> = store.demoRole
    val selectedStudentId: StateFlow<String> = store.selectedStudentId
    val selectedTeacherId: StateFlow<String> = store.selectedTeacherId
    val config = store.config
    val subjects = store.subjects
    val sessions = store.sessions
    val records = store.records
    val qrSessions = store.qrSessions
    val auditLogs = store.auditLogs
    val notifications = store.notifications
    val students: List<StudentProfile> = store.demoStudents
    val teachers: List<TeacherProfile> = store.demoTeachers
    val classes = store.demoClasses

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _activeQr = MutableStateFlow<QrSession?>(null)
    val activeQr: StateFlow<QrSession?> = _activeQr.asStateFlow()

    fun clearFeedback() {
        _message.value = null
        _error.value = null
    }

    fun switchRole(role: UserRole) = store.switchDemoRole(role)
    fun selectStudent(id: String) = store.selectDemoStudent(id)
    fun selectTeacher(id: String) = store.selectDemoTeacher(id)
    fun updateThreshold(percent: Int) {
        store.updateDemoThreshold(percent)
        _message.value = "DEMO: Threshold updated to $percent%."
    }

    fun saveManualAttendance(
        subject: Subject,
        lectureDate: String,
        topic: String,
        statusMap: Map<String, AttendanceStatus>,
        onNotify: (String, String) -> Unit
    ) {
        store.saveManualAttendance(subject, lectureDate, topic, statusMap)
        val present = statusMap.values.count { it == AttendanceStatus.PRESENT }
        val msg = "DEMO: Saved ${subject.code} ($present/${students.size} present)."
        _message.value = msg
        onNotify("DEMO Attendance Marked", msg)
    }

    fun editRecord(
        record: AttendanceRecord,
        newStatus: AttendanceStatus,
        reason: String,
        teacherName: String,
        onNotify: (String, String) -> Unit
    ) {
        if (reason.isBlank()) {
            _error.value = "Please enter an audit reason before saving."
            return
        }
        store.editDemoRecord(record, newStatus, reason, teacherName)
        val msg = "DEMO: Updated ${record.studentName} to ${newStatus.name} with audit log."
        _message.value = msg
        onNotify("DEMO Attendance Updated", msg)
    }

    fun generateQr(subject: Subject, durationMinutes: Int) {
        val qr = store.generateDemoQrSession(subject, durationMinutes)
        _activeQr.value = qr
        _message.value = "DEMO: Live QR active for ${subject.code} ($durationMinutes min)."
    }

    fun deactivateQr(qrId: String) {
        store.deactivateDemoQr(qrId)
        _activeQr.value = null
        _message.value = "DEMO: QR session ended."
    }

    fun scanDemoQr(rawPayload: String, student: StudentProfile, onNotify: (String, String) -> Unit) {
        val res = store.submitDemoQrScan(rawPayload, student)
        res.fold(
            onSuccess = { msg ->
                _message.value = "DEMO: $msg"
                onNotify("DEMO QR Verified", msg)
            },
            onFailure = { e ->
                _error.value = e.localizedMessage ?: "QR verification failed."
            }
        )
    }

    fun addSubject(code: String, name: String, teacher: TeacherProfile) {
        if (code.isBlank() || name.isBlank()) {
            _error.value = "Subject code and name are required."
            return
        }
        store.addDemoSubject(code, name, teacher)
        _message.value = "DEMO: Added subject ${code.uppercase()}."
    }

    fun notifyReportReady(title: String, onNotify: (String, String) -> Unit) {
        val msg = "$title ready for export."
        store.pushDemoNotification(
            userId = selectedStudentId.value,
            title = "DEMO: Report Available",
            message = msg,
            type = NotificationType.REPORT_READY
        )
        onNotify("DEMO Report Ready", msg)
    }

    fun markNotificationRead(id: String) = store.markDemoNotificationRead(id)
}
