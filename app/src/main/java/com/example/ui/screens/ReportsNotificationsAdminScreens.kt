package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceCalculator
import com.example.data.NotificationHelper
import com.example.data.ReportExporter
import com.example.model.AppNotification
import com.example.model.AttendanceRecord
import com.example.model.AttendanceSession
import com.example.model.CollegeConfig
import com.example.model.NotificationType
import com.example.model.ReportType
import com.example.model.StudentProfile
import com.example.model.Subject
import com.example.model.TeacherProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalCampusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ReportsScreen(
    subjects: List<Subject>,
    students: List<StudentProfile>,
    sessions: List<AttendanceSession>,
    records: List<AttendanceRecord>,
    thresholdPercent: Int,
    isDemo: Boolean,
    onReportExported: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val currentMonth = remember(records, today) {
        records.firstOrNull()?.lectureDate?.take(7) ?: today.take(7)
    }

    var selectedType by remember { mutableStateOf(ReportType.SUBJECT_WISE) }
    var selectedDate by remember(records) { mutableStateOf(records.firstOrNull()?.lectureDate ?: today) }
    var selectedMonth by remember(records) { mutableStateOf(currentMonth) }
    var selectedSubject by remember(subjects) { mutableStateOf<Subject?>(null) }
    var selectedStudent by remember(students) { mutableStateOf<StudentProfile?>(null) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    val report = remember(
        selectedType, selectedDate, selectedMonth, selectedSubject, selectedStudent,
        subjects, students, sessions, records, thresholdPercent, isDemo
    ) {
        AttendanceCalculator.generateReport(
            reportType = selectedType,
            selectedDate = selectedDate,
            selectedMonth = selectedMonth,
            selectedSubject = selectedSubject,
            selectedStudent = selectedStudent,
            subjects = subjects,
            students = students,
            sessions = sessions,
            records = records,
            thresholdPercent = thresholdPercent,
            isDemo = isDemo
        )
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(ReportExporter.buildCsvContent(report).toByteArray())
                }
                exportMessage = "CSV report saved."
                onReportExported(report.title)
            }.onFailure {
                exportMessage = "CSV export failed: ${it.localizedMessage}"
            }
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ReportExporter.writePdfToStream(report, out)
                }
                exportMessage = "PDF report saved."
                onReportExported(report.title)
            }.onFailure {
                exportMessage = "PDF export failed: ${it.localizedMessage}"
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("reports_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Attendance Reports & Export", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Generate daily, monthly, subject-wise, student-wise, or class-wise reports and export to PDF or CSV.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportType.entries) { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("report_chip_${type.name}")
                    )
                }
            }
        }

        // Contextual filters
        item {
            when (selectedType) {
                ReportType.DAILY -> {
                    OutlinedTextField(
                        value = selectedDate,
                        onValueChange = { selectedDate = it.take(10) },
                        label = { Text("Lecture Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ReportType.MONTHLY -> {
                    OutlinedTextField(
                        value = selectedMonth,
                        onValueChange = { selectedMonth = it.take(7) },
                        label = { Text("Month (YYYY-MM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ReportType.SUBJECT_WISE -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSubject == null,
                                onClick = { selectedSubject = null },
                                label = { Text("All Subjects") }
                            )
                        }
                        items(subjects, key = { it.id }) { sub ->
                            FilterChip(
                                selected = selectedSubject?.id == sub.id,
                                onClick = { selectedSubject = sub },
                                label = { Text(sub.code) }
                            )
                        }
                    }
                }
                ReportType.STUDENT_WISE -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedStudent == null,
                                onClick = { selectedStudent = null },
                                label = { Text("All Students") }
                            )
                        }
                        items(students, key = { it.userId }) { st ->
                            FilterChip(
                                selected = selectedStudent?.userId == st.userId,
                                onClick = { selectedStudent = st },
                                label = { Text(st.name) }
                            )
                        }
                    }
                }
                ReportType.CLASS_WISE -> {}
            }
        }

        // Export Action Buttons
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(report.title, style = MaterialTheme.typography.titleMedium)
                    Text(report.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(report.summaryText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)

                    if (exportMessage != null) {
                        Text(exportMessage!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { createPdfLauncher.launch("CampusTrack_${selectedType.name}.pdf") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { createCsvLauncher.launch("CampusTrack_${selectedType.name}.csv") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save CSV", maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val intent = ReportExporter.saveAndSharePdf(context, report, "CampusTrack_${selectedType.name}.pdf")
                                context.startActivity(android.content.Intent.createChooser(intent, "Share PDF Report"))
                                onReportExported(report.title)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = ReportExporter.saveAndShareCsv(context, report, "CampusTrack_${selectedType.name}.csv")
                                context.startActivity(android.content.Intent.createChooser(intent, "Share CSV Report"))
                                onReportExported(report.title)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share CSV")
                        }
                    }
                }
            }
        }

        // Report Table Preview
        if (report.rows.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Report Data",
                    subtitle = "No attendance records match the selected report parameters."
                )
            }
        } else {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        report.headers.forEachIndexed { idx, h ->
                            Text(
                                text = h,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(if (idx == 1) 1.4f else 1f)
                            )
                        }
                    }
                }
            }
            items(report.rows) { row ->
                Card(
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val cols = listOf(row.col1, row.col2, row.col3, row.col4, row.col5)
                        cols.forEachIndexed { idx, cell ->
                            Text(
                                text = cell,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(if (idx == 1) 1.4f else 1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    onMarkRead: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val campusColors = LocalCampusColors.current
    var hasNotifPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotifPermission = granted }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("notifications_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Notifications", style = MaterialTheme.typography.headlineMedium)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                    OutlinedButton(onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("Enable Push")
                    }
                }
            }
        }

        if (notifications.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "All Caught Up",
                    subtitle = "Alerts for marked attendance, teacher edits, low attendance, and reports appear here."
                )
            }
        } else {
            items(notifications, key = { it.id }) { notif ->
                val icon = when (notif.parsedType()) {
                    NotificationType.ATTENDANCE_MARKED -> Icons.Default.CheckCircle
                    NotificationType.ATTENDANCE_UPDATED -> Icons.Default.Edit
                    NotificationType.LOW_ATTENDANCE -> Icons.Default.Warning
                    NotificationType.REPORT_READY -> Icons.Default.Assessment
                }
                val tint = when (notif.parsedType()) {
                    NotificationType.ATTENDANCE_MARKED -> campusColors.present
                    NotificationType.ATTENDANCE_UPDATED -> MaterialTheme.colorScheme.secondary
                    NotificationType.LOW_ATTENDANCE -> campusColors.warning
                    NotificationType.REPORT_READY -> MaterialTheme.colorScheme.primary
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (!notif.read) onMarkRead(notif.id) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (notif.read) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall)
                                if (!notif.read) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondary,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            "NEW",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                notif.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPanelScreen(
    config: CollegeConfig,
    teacherRequests: List<TeacherProfile>,
    isSubmitting: Boolean,
    onUpdateThreshold: (percent: Int, collegeName: String) -> Unit,
    onApproveTeacher: (TeacherProfile, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var thresholdFloat by remember(config.attendanceThresholdPercent) {
        mutableFloatStateOf(config.attendanceThresholdPercent.toFloat().coerceIn(50f, 95f))
    }
    var collegeName by remember(config.collegeName) { mutableStateOf(config.collegeName) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_panel_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AdminPanelSettings, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("College Governance & Roles", style = MaterialTheme.typography.headlineMedium)
            }
        }

        // Configurable Attendance Threshold Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Configurable Attendance Threshold", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = collegeName,
                        onValueChange = { collegeName = it },
                        label = { Text("College Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Minimum Required Attendance: ${thresholdFloat.roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = thresholdFloat,
                        onValueChange = { thresholdFloat = it },
                        valueRange = 50f..95f,
                        steps = 8
                    )
                    Button(
                        onClick = { onUpdateThreshold(thresholdFloat.roundToInt(), collegeName) },
                        enabled = !isSubmitting && collegeName.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_threshold_button")
                    ) {
                        Text("Save College Threshold")
                    }
                }
            }
        }

        item {
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text("Teacher Account Verification", style = MaterialTheme.typography.titleLarge)
        }

        if (teacherRequests.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Pending Teacher Requests",
                    subtitle = "Teachers who apply for faculty verification appear here for administrator approval."
                )
            }
        } else {
            items(teacherRequests, key = { it.userId }) { teacher ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(teacher.name, style = MaterialTheme.typography.titleSmall)
                                Text("${teacher.email} • ${teacher.department}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Code: ${teacher.employeeCode}", style = MaterialTheme.typography.labelSmall)
                            }
                            Surface(
                                color = if (teacher.approved) LocalCampusColors.current.presentContainer else LocalCampusColors.current.warningContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (teacher.approved) "APPROVED" else "PENDING",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!teacher.approved) {
                                Button(
                                    onClick = { onApproveTeacher(teacher, true) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Approve Teacher") }
                            } else {
                                OutlinedButton(
                                    onClick = { onApproveTeacher(teacher, false) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.weight(1f)
                                ) { Text("Revoke Teacher") }
                            }
                        }
                    }
                }
            }
        }
    }
}
