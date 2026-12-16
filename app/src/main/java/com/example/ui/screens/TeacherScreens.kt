package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceCalculator
import com.example.model.AttendanceRecord
import com.example.model.AttendanceSession
import com.example.model.AttendanceStatus
import com.example.model.AuditLog
import com.example.model.QrSession
import com.example.model.StudentProfile
import com.example.model.Subject
import com.example.model.TeacherProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SubjectAttendanceCard
import com.example.ui.theme.LocalCampusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TeacherDashboardScreen(
    teacher: TeacherProfile,
    subjects: List<Subject>,
    students: List<StudentProfile>,
    sessions: List<AttendanceSession>,
    records: List<AttendanceRecord>,
    activeQr: QrSession?,
    thresholdPercent: Int,
    isDemo: Boolean,
    demoTeachers: List<TeacherProfile> = emptyList(),
    onSelectDemoTeacher: ((String) -> Unit)? = null,
    onNavigateToMarkAttendance: () -> Unit,
    onNavigateToReports: () -> Unit,
    onGenerateQr: (Subject, Int) -> Unit,
    onCloseQr: (String) -> Unit,
    onAddSubject: (code: String, name: String, branch: String, semester: Int, division: String) -> Unit,
    onEnrollStudent: (subject: Subject, name: String, enrollment: String, uidInput: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val campusColors = LocalCampusColors.current
    val subjectSummaries = remember(subjects, sessions, records, thresholdPercent) {
        AttendanceCalculator.buildSubjectSummariesForClass(subjects, sessions, records, thresholdPercent)
    }
    val totalPresent = remember(records) { records.count { it.parsedStatus() == AttendanceStatus.PRESENT } }
    val classPct = remember(records, totalPresent) { AttendanceCalculator.calculatePercentage(totalPresent, records.size) }

    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var enrollTargetSubject by remember { mutableStateOf<Subject?>(null) }
    var qrPickerSubject by remember { mutableStateOf<Subject?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("teacher_dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isDemo && demoTeachers.isNotEmpty() && onSelectDemoTeacher != null) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    demoTeachers.forEachIndexed { idx, dt ->
                        SegmentedButton(
                            selected = dt.userId == teacher.userId,
                            onClick = { onSelectDemoTeacher(dt.userId) },
                            shape = SegmentedButtonDefaults.itemShape(idx, demoTeachers.size)
                        ) {
                            Text(dt.name.removePrefix("Prof. "), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Teacher Hero Card
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(campusColors.heroStart, campusColors.heroEnd)))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProfileAvatar(name = teacher.name, photoUrl = teacher.photoUrl, size = 52.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(teacher.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                Text(
                                    "${teacher.department} • ${teacher.employeeCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricTile("Subjects", "${subjects.size}", Color.White, Modifier.weight(1f))
                            MetricTile("Students", "${students.size}", Color.White, Modifier.weight(1f))
                            MetricTile("Class Avg", AttendanceCalculator.formatPercent(classPct), campusColors.cyanGlow, Modifier.weight(1f))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onNavigateToMarkAttendance,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("teacher_mark_attendance_cta"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = campusColors.cyanGlow,
                                    contentColor = campusColors.heroStart
                                )
                            ) {
                                Text("Mark Attendance", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val first = subjects.firstOrNull()
                                    if (first != null) qrPickerSubject = first
                                },
                                enabled = subjects.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("teacher_generate_qr_cta"),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.QrCode2, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Live QR", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (activeQr != null && activeQr.active) {
            item {
                LiveQrGeneratorCard(
                    qrSession = activeQr,
                    onCloseQr = onCloseQr
                )
            }
        }

        // Assigned Subjects Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Assigned Subjects", style = MaterialTheme.typography.titleLarge)
                Row {
                    TextButton(onClick = onNavigateToReports) { Text("Reports") }
                    TextButton(
                        onClick = { showAddSubjectDialog = true },
                        modifier = Modifier.testTag("teacher_add_subject_button")
                    ) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Subject")
                    }
                }
            }
        }

        if (subjectSummaries.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Subjects Assigned Yet",
                    subtitle = "Create a class subject to enroll students, mark attendance, and generate QR codes.",
                    actionLabel = "Create First Subject",
                    onAction = { showAddSubjectDialog = true }
                )
            }
        } else {
            items(subjectSummaries, key = { it.subject.id }) { summary ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SubjectAttendanceCard(summary = summary, thresholdPercent = thresholdPercent)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { qrPickerSubject = summary.subject }) {
                            Icon(Icons.Default.QrCode2, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Generate QR")
                        }
                        if (!isDemo) {
                            TextButton(onClick = { enrollTargetSubject = summary.subject }) {
                                Icon(Icons.Default.PersonAdd, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Enroll Student")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSubjectDialog) {
        AddSubjectDialog(
            defaultBranch = teacher.department,
            onConfirm = { code, name, branch, sem, div ->
                onAddSubject(code, name, branch, sem, div)
                showAddSubjectDialog = false
            },
            onDismiss = { showAddSubjectDialog = false }
        )
    }

    if (enrollTargetSubject != null) {
        EnrollStudentDialog(
            subject = enrollTargetSubject!!,
            onConfirm = { sName, enrollment, uid ->
                onEnrollStudent(enrollTargetSubject!!, sName, enrollment, uid)
                enrollTargetSubject = null
            },
            onDismiss = { enrollTargetSubject = null }
        )
    }

    if (qrPickerSubject != null) {
        QrDurationDialog(
            subject = qrPickerSubject!!,
            onGenerate = { mins ->
                onGenerateQr(qrPickerSubject!!, mins)
                qrPickerSubject = null
            },
            onDismiss = { qrPickerSubject = null }
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
    }
}

@Composable
fun MarkAttendanceScreen(
    subjects: List<Subject>,
    students: List<StudentProfile>,
    isSubmitting: Boolean,
    onConfirmSave: (subject: Subject, enrolledStudents: List<StudentProfile>, date: String, topic: String, statusMap: Map<String, AttendanceStatus>) -> Unit,
    modifier: Modifier = Modifier
) {
    val campusColors = LocalCampusColors.current
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedSemester by remember { mutableIntStateOf(5) }
    var selectedDivision by remember { mutableStateOf("A") }
    var selectedSubjectId by remember(subjects) { mutableStateOf(subjects.firstOrNull()?.id ?: "") }
    var lectureDate by remember { mutableStateOf(today) }
    var topic by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val filteredSubjects = remember(subjects, selectedSemester, selectedDivision) {
        subjects.filter { it.semester.toInt() == selectedSemester && it.division.equals(selectedDivision, true) }
            .ifEmpty { subjects }
    }
    val activeSubject = filteredSubjects.firstOrNull { it.id == selectedSubjectId } ?: filteredSubjects.firstOrNull()

    val enrolledStudents = remember(students, activeSubject, searchQuery) {
        val base = if (activeSubject != null && activeSubject.studentIds.isNotEmpty()) {
            students.filter { it.userId in activeSubject.studentIds }
        } else students
        if (searchQuery.isBlank()) base
        else base.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.enrollmentNumber.contains(searchQuery, ignoreCase = true)
        }
    }

    val statusMap = remember(activeSubject?.id, students) {
        mutableStateMapOf<String, AttendanceStatus>().apply {
            students.forEach { put(it.userId, AttendanceStatus.PRESENT) }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("mark_attendance_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Mark Lecture Attendance", style = MaterialTheme.typography.headlineMedium)
        }

        if (subjects.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Assigned Subjects",
                    subtitle = "Create a subject on your Teacher Dashboard before taking attendance."
                )
            }
            return@LazyColumn
        }

        // Semester & Division Filters
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Select Semester, Division & Subject", style = MaterialTheme.typography.titleSmall)
                    val availableSems = subjects.map { it.semester.toInt() }.distinct().sorted()
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableSems) { sem ->
                            FilterChip(
                                selected = selectedSemester == sem,
                                onClick = { selectedSemester = sem },
                                label = { Text("Sem $sem") }
                            )
                        }
                        items(listOf("A", "B", "C")) { div ->
                            FilterChip(
                                selected = selectedDivision == div,
                                onClick = { selectedDivision = div },
                                label = { Text("Div $div") }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredSubjects, key = { it.id }) { sub ->
                            FilterChip(
                                selected = activeSubject?.id == sub.id,
                                onClick = { selectedSubjectId = sub.id },
                                label = { Text("${sub.code} • ${sub.name}") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = lectureDate,
                            onValueChange = { lectureDate = it.take(10) },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text("Lecture Topic") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
            }
        }

        // Search & Bulk Actions
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search student by name or enrollment") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_student_search_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { enrolledStudents.forEach { statusMap[it.userId] = AttendanceStatus.PRESENT } },
                    modifier = Modifier.weight(1f)
                ) { Text("Mark All Present") }
                OutlinedButton(
                    onClick = { enrolledStudents.forEach { statusMap[it.userId] = AttendanceStatus.ABSENT } },
                    modifier = Modifier.weight(1f)
                ) { Text("Mark All Absent") }
            }
        }

        if (enrolledStudents.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Enrolled Students Found",
                    subtitle = "Enroll students in ${activeSubject?.code ?: "this subject"} or clear your search filter."
                )
            }
        } else {
            items(enrolledStudents, key = { it.userId }) { student ->
                val currentStatus = statusMap[student.userId] ?: AttendanceStatus.PRESENT
                val isPresent = currentStatus == AttendanceStatus.PRESENT
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(student.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${student.enrollmentNumber} • Sem ${student.semester} ${student.division}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = isPresent,
                                onClick = { statusMap[student.userId] = AttendanceStatus.PRESENT },
                                label = { Text("P") },
                                leadingIcon = if (isPresent) {
                                    { Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = campusColors.present) }
                                } else null
                            )
                            FilterChip(
                                selected = !isPresent,
                                onClick = { statusMap[student.userId] = AttendanceStatus.ABSENT },
                                label = { Text("A") },
                                leadingIcon = if (!isPresent) {
                                    { Icon(Icons.Default.Close, null, Modifier.size(16.dp), tint = campusColors.absent) }
                                } else null
                            )
                        }
                    }
                }
            }

            item {
                val presentCount = enrolledStudents.count { (statusMap[it.userId] ?: AttendanceStatus.PRESENT) == AttendanceStatus.PRESENT }
                Button(
                    onClick = { showConfirmDialog = true },
                    enabled = activeSubject != null && lectureDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) && !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("teacher_review_submit_button")
                ) {
                    Text("Review & Save ($presentCount/${enrolledStudents.size} Present)")
                }
            }
        }
    }

    if (showConfirmDialog && activeSubject != null) {
        val presentCount = enrolledStudents.count { (statusMap[it.userId] ?: AttendanceStatus.PRESENT) == AttendanceStatus.PRESENT }
        val absentCount = enrolledStudents.size - presentCount
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Confirm Attendance Submission") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${activeSubject.code} — ${activeSubject.name}", style = MaterialTheme.typography.titleSmall)
                    Text("Date: $lectureDate • Sem ${activeSubject.semester} Div ${activeSubject.division}")
                    Text("Topic: ${topic.ifBlank { "Lecture Session" }}")
                    Spacer(Modifier.height(4.dp))
                    Text("Present: $presentCount student(s)", color = campusColors.present, fontWeight = FontWeight.Bold)
                    Text("Absent: $absentCount student(s)", color = campusColors.absent, fontWeight = FontWeight.Bold)
                    Text("Total: ${enrolledStudents.size} student(s)")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onConfirmSave(activeSubject, enrolledStudents, lectureDate, topic, statusMap.toMap())
                    },
                    modifier = Modifier.testTag("confirm_save_attendance_button")
                ) {
                    Text("Confirm & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Back") }
            }
        )
    }
}

@Composable
fun TeacherSessionsAndAuditScreen(
    sessions: List<AttendanceSession>,
    records: List<AttendanceRecord>,
    auditLogs: List<AuditLog>,
    onEditRecord: (record: AttendanceRecord, newStatus: AttendanceStatus, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val campusColors = LocalCampusColors.current
    var tab by remember { mutableIntStateOf(0) } // 0 = Edit Records, 1 = Audit Logs
    var selectedSessionId by remember(sessions) { mutableStateOf(sessions.firstOrNull()?.id ?: "") }
    var editTarget by remember { mutableStateOf<AttendanceRecord?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = tab == 0,
                onClick = { tab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2)
            ) { Text("Sessions & Edit") }
            SegmentedButton(
                selected = tab == 1,
                onClick = { tab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2)
            ) { Text("Audit Logs (${auditLogs.size})") }
        }

        if (tab == 0) {
            if (sessions.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard("No Sessions Saved", "Save a lecture attendance session to inspect or edit records.")
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessions, key = { it.id }) { sess ->
                        FilterChip(
                            selected = selectedSessionId == sess.id,
                            onClick = { selectedSessionId = sess.id },
                            label = { Text("${sess.subjectCode} • ${sess.lectureDate} (${sess.presentCount}/${sess.totalStudents})") }
                        )
                    }
                }
                val sessionRecords = remember(records, selectedSessionId) {
                    records.filter { it.sessionId == selectedSessionId }
                }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessionRecords, key = { it.id }) { rec ->
                        val isPresent = rec.parsedStatus() == AttendanceStatus.PRESENT
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.studentName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${rec.enrollmentNumber} • ${rec.status} (${rec.markedVia})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isPresent) campusColors.present else campusColors.absent
                                    )
                                }
                                IconButton(
                                    onClick = { editTarget = rec },
                                    modifier = Modifier.testTag("edit_record_${rec.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit attendance with audit log")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (auditLogs.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard("No Audit Logs", "Any teacher edit to saved attendance creates an immutable audit log here.")
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(auditLogs, key = { it.id }) { log ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${log.studentName} (${log.enrollmentNumber})", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${log.subjectName}: ${log.previousStatus} → ${log.newStatus}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text("Reason: ${log.reason}", style = MaterialTheme.typography.bodySmall)
                                    Text("Edited by ${log.teacherName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editTarget != null) {
        val target = editTarget!!
        val nextStatus = if (target.parsedStatus() == AttendanceStatus.PRESENT) AttendanceStatus.ABSENT else AttendanceStatus.PRESENT
        var reason by remember { mutableStateOf("") }
        var reasonError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text("Edit Attendance (Audit Required)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${target.studentName} (${target.enrollmentNumber})")
                    Text("Change ${target.subjectCode} (${target.lectureDate}) from ${target.status} to ${nextStatus.name}.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; reasonError = false },
                        label = { Text("Audit Reason (required)") },
                        isError = reasonError,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (reasonError) {
                        Text("Please enter a reason for this change.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (reason.isBlank()) {
                        reasonError = true
                    } else {
                        onEditRecord(target, nextStatus, reason.trim())
                        editTarget = null
                    }
                }) { Text("Update & Log") }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AddSubjectDialog(
    defaultBranch: String,
    onConfirm: (code: String, name: String, branch: String, semester: Int, division: String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf(defaultBranch.ifBlank { "Electrical Engineering" }) }
    var sem by remember { mutableStateOf("5") }
    var div by remember { mutableStateOf("A") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Subject") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase() }, label = { Text("Subject Code (e.g., EE504)") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Subject Name") }, singleLine = true)
                OutlinedTextField(value = branch, onValueChange = { branch = it }, label = { Text("Branch") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sem, onValueChange = { sem = it.filter(Char::isDigit).take(2) }, label = { Text("Sem") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = div, onValueChange = { div = it.uppercase().take(4) }, label = { Text("Div") }, modifier = Modifier.weight(1f), singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(code, name, branch, sem.toIntOrNull()?.coerceIn(1, 12) ?: 5, div.ifBlank { "A" }) },
                enabled = code.isNotBlank() && name.isNotBlank()
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EnrollStudentDialog(
    subject: Subject,
    onConfirm: (name: String, enrollment: String, uidInput: String) -> Unit,
    onDismiss: () -> Unit
) {
    var sName by remember { mutableStateOf("") }
    var enrollment by remember { mutableStateOf("") }
    var uid by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enroll Student in ${subject.code}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("Student Full Name") }, singleLine = true)
                OutlinedTextField(value = enrollment, onValueChange = { enrollment = it }, label = { Text("Enrollment Number") }, singleLine = true)
                OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("Student Account UID (optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(sName, enrollment, uid) },
                enabled = sName.isNotBlank() && enrollment.isNotBlank()
            ) { Text("Enroll") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun QrDurationDialog(
    subject: Subject,
    onGenerate: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var minutes by remember { mutableIntStateOf(5) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate Live QR (${subject.code})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select how long this QR code stays valid for student scanning:")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 5, 10).forEach { m ->
                        FilterChip(
                            selected = minutes == m,
                            onClick = { minutes = m },
                            label = { Text("$m min") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onGenerate(minutes) }) { Text("Start QR Session") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
