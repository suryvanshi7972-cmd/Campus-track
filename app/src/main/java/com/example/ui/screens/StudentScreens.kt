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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceCalculator
import com.example.model.AttendanceMarkMode
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.StudentProfile
import com.example.model.Subject
import com.example.ui.components.AttendanceGaugeRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthlyAttendanceChart
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SubjectAttendanceCard
import com.example.ui.theme.LocalCampusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDashboardScreen(
    student: StudentProfile,
    subjects: List<Subject>,
    records: List<AttendanceRecord>,
    thresholdPercent: Int,
    isDemo: Boolean,
    demoStudents: List<StudentProfile> = emptyList(),
    onSelectDemoStudent: ((String) -> Unit)? = null,
    onOpenQrScanner: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val campusColors = LocalCampusColors.current
    val overallStats = remember(records, thresholdPercent) {
        AttendanceCalculator.computeStudentOverallStats(records, thresholdPercent)
    }
    val subjectSummaries = remember(subjects, records, thresholdPercent) {
        AttendanceCalculator.buildSubjectSummariesForStudent(subjects, records, thresholdPercent)
    }
    val monthlyPoints = remember(records) {
        AttendanceCalculator.buildMonthlyTrend(records)
    }
    val recentRecords = remember(records) { records.take(5) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("student_dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isDemo && demoStudents.isNotEmpty() && onSelectDemoStudent != null) {
            item {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = "${student.name} (${student.enrollmentNumber})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("DEMO Student Profile") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        demoStudents.forEach { ds ->
                            DropdownMenuItem(
                                text = { Text("${ds.name} • ${ds.enrollmentNumber}") },
                                onClick = {
                                    onSelectDemoStudent(ds.userId)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Student Profile & Hero Attendance Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(campusColors.heroStart, campusColors.heroEnd)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                ProfileAvatar(
                                    name = student.name,
                                    photoUrl = student.photoUrl,
                                    size = 52.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${student.enrollmentNumber} • ${student.branch}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Semester ${student.semester} • Division ${student.division}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = campusColors.cyanGlow
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AttendanceGaugeRing(
                                percentage = overallStats.percentage,
                                threshold = thresholdPercent,
                                hasLectures = overallStats.totalLectures > 0,
                                size = 114.dp
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HeroStatRow("Total Lectures", "${overallStats.totalLectures}")
                                HeroStatRow("Present", "${overallStats.presentLectures}", campusColors.cyanGlow)
                                HeroStatRow("Absent", "${overallStats.absentLectures}", Color.White.copy(alpha = 0.85f))
                                HeroStatRow("Required Min", "$thresholdPercent%", Color.White.copy(alpha = 0.75f))
                            }
                        }

                        Button(
                            onClick = onOpenQrScanner,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("student_scan_qr_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = campusColors.cyanGlow,
                                contentColor = campusColors.heroStart
                            ),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Scan Lecture QR Code", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Low Attendance Warning Banner
        if (overallStats.belowThreshold) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("low_attendance_warning_card"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = campusColors.warningContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Low attendance warning",
                            tint = campusColors.warning,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Low Attendance Warning (< $thresholdPercent%)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Your attendance is ${AttendanceCalculator.formatPercent(overallStats.percentage)}. Attend the next ${overallStats.lecturesNeeded} lecture(s) consecutively to recover above $thresholdPercent%.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Monthly Attendance Graph
        item {
            MonthlyAttendanceChart(
                points = monthlyPoints,
                thresholdPercent = thresholdPercent
            )
        }

        // Subject-wise Attendance Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Subject-wise Attendance", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${subjectSummaries.size} subject(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (subjectSummaries.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Subjects Enrolled Yet",
                    subtitle = "Once your teacher adds you to a class subject, your subject-wise breakdown will appear here."
                )
            }
        } else {
            items(subjectSummaries, key = { it.subject.id }) { summary ->
                SubjectAttendanceCard(
                    summary = summary,
                    thresholdPercent = thresholdPercent
                )
            }
        }

        // Recent Attendance History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Attendance History", style = MaterialTheme.typography.titleLarge)
                if (records.size > 5) {
                    androidx.compose.material3.TextButton(onClick = onOpenHistory) {
                        Text("View All")
                    }
                }
            }
        }

        if (recentRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Lectures Recorded",
                    subtitle = "Your recent lecture check-ins (manual or QR) will appear here."
                )
            }
        } else {
            items(recentRecords, key = { it.id }) { record ->
                AttendanceRecordRowCard(record = record)
            }
        }
    }
}

@Composable
private fun HeroStatRow(label: String, value: String, valueColor: Color = Color.White) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StudentHistoryScreen(
    records: List<AttendanceRecord>,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf("ALL") }
    val filtered = remember(records, filter) {
        when (filter) {
            "PRESENT" -> records.filter { it.parsedStatus() == AttendanceStatus.PRESENT }
            "ABSENT" -> records.filter { it.parsedStatus() == AttendanceStatus.ABSENT }
            "QR" -> records.filter { it.parsedMode() == AttendanceMarkMode.QR }
            else -> records
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf("ALL" to "All (${records.size})", "PRESENT" to "Present", "ABSENT" to "Absent", "QR" to "QR Verified")
            items(chips) { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateCard(
                    title = "No Matching History",
                    subtitle = "No attendance records match the selected filter."
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { rec ->
                    AttendanceRecordRowCard(record = rec)
                }
            }
        }
    }
}

@Composable
fun AttendanceRecordRowCard(
    record: AttendanceRecord,
    modifier: Modifier = Modifier
) {
    val campusColors = LocalCampusColors.current
    val isPresent = record.parsedStatus() == AttendanceStatus.PRESENT
    val statusBg = if (isPresent) campusColors.presentContainer else campusColors.absentContainer
    val statusFg = if (isPresent) campusColors.present else campusColors.absent

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPresent) Icons.Default.CheckCircle else Icons.Default.Close,
                            contentDescription = record.status,
                            tint = statusFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "${record.subjectCode} • ${record.subjectName}",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = record.lectureDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (record.parsedMode() == AttendanceMarkMode.QR) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.QrCode2, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(2.dp))
                                Text("QR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        if (record.editedByTeacher) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Edit, null, Modifier.size(12.dp), tint = campusColors.warning)
                                Spacer(Modifier.width(2.dp))
                                Text("Edited", style = MaterialTheme.typography.labelSmall, color = campusColors.warning)
                            }
                        }
                    }
                }
            }
            Surface(
                color = statusBg,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = record.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusFg,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
