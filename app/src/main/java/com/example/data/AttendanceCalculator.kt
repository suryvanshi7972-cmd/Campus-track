package com.example.data

import com.example.model.AttendanceRecord
import com.example.model.AttendanceSession
import com.example.model.AttendanceStatus
import com.example.model.GeneratedReport
import com.example.model.MonthlyAttendancePoint
import com.example.model.ReportRow
import com.example.model.ReportType
import com.example.model.StudentOverallStats
import com.example.model.StudentProfile
import com.example.model.Subject
import com.example.model.SubjectAttendanceSummary
import java.util.Locale
import kotlin.math.ceil

object AttendanceCalculator {

    /**
     * Attendance Percentage = (Present Lectures / Total Conducted Lectures) * 100
     */
    fun calculatePercentage(presentLectures: Int, totalConductedLectures: Int): Double {
        if (totalConductedLectures <= 0) return 0.0
        val clampedPresent = presentLectures.coerceIn(0, totalConductedLectures)
        return (clampedPresent.toDouble() / totalConductedLectures.toDouble()) * 100.0
    }

    fun isBelowThreshold(percentage: Double, thresholdPercent: Int, totalLectures: Int): Boolean {
        return totalLectures > 0 && percentage < thresholdPercent.toDouble()
    }

    /**
     * Calculates consecutive future lectures a student must attend to reach the threshold:
     * (present + x) / (total + x) >= threshold / 100
     * x >= (threshold * total - 100 * present) / (100 - threshold)
     */
    fun lecturesNeededForThreshold(present: Int, total: Int, thresholdPercent: Int): Int {
        if (total <= 0 || thresholdPercent >= 100) return 0
        val pct = calculatePercentage(present, total)
        if (pct >= thresholdPercent.toDouble()) return 0
        val numerator = (thresholdPercent.toDouble() * total) - (100.0 * present)
        val denominator = (100.0 - thresholdPercent.toDouble())
        if (denominator <= 0.0) return 0
        return ceil(numerator / denominator).toInt().coerceAtLeast(1)
    }

    fun computeStudentOverallStats(
        records: List<AttendanceRecord>,
        thresholdPercent: Int
    ): StudentOverallStats {
        val total = records.size
        val present = records.count { it.parsedStatus() == AttendanceStatus.PRESENT }
        val absent = (total - present).coerceAtLeast(0)
        val pct = calculatePercentage(present, total)
        return StudentOverallStats(
            totalLectures = total,
            presentLectures = present,
            absentLectures = absent,
            percentage = pct,
            belowThreshold = isBelowThreshold(pct, thresholdPercent, total),
            lecturesNeeded = lecturesNeededForThreshold(present, total, thresholdPercent)
        )
    }

    fun buildSubjectSummariesForStudent(
        subjects: List<Subject>,
        records: List<AttendanceRecord>,
        thresholdPercent: Int
    ): List<SubjectAttendanceSummary> {
        val grouped = records.groupBy { it.subjectId }
        return subjects.map { subject ->
            val subRecords = grouped[subject.id].orEmpty()
            val conducted = maxOf(subRecords.size, 0)
            val present = subRecords.count { it.parsedStatus() == AttendanceStatus.PRESENT }
            val absent = (conducted - present).coerceAtLeast(0)
            val pct = calculatePercentage(present, conducted)
            SubjectAttendanceSummary(
                subject = subject,
                totalConducted = conducted,
                presentCount = present,
                absentCount = absent,
                percentage = pct,
                belowThreshold = isBelowThreshold(pct, thresholdPercent, conducted),
                lecturesNeededForThreshold = lecturesNeededForThreshold(present, conducted, thresholdPercent)
            )
        }
    }

    fun buildSubjectSummariesForClass(
        subjects: List<Subject>,
        sessions: List<AttendanceSession>,
        records: List<AttendanceRecord>,
        thresholdPercent: Int
    ): List<SubjectAttendanceSummary> {
        val recordsBySub = records.groupBy { it.subjectId }
        val sessionsBySub = sessions.groupBy { it.subjectId }
        return subjects.map { subject ->
            val subRecords = recordsBySub[subject.id].orEmpty()
            val subSessions = sessionsBySub[subject.id].orEmpty()
            val conducted = maxOf(subject.totalConductedLectures.toInt(), subSessions.size)
            val totalMarks = subRecords.size
            val present = subRecords.count { it.parsedStatus() == AttendanceStatus.PRESENT }
            val absent = (totalMarks - present).coerceAtLeast(0)
            val pct = calculatePercentage(present, totalMarks)
            SubjectAttendanceSummary(
                subject = subject,
                totalConducted = conducted,
                presentCount = present,
                absentCount = absent,
                percentage = pct,
                belowThreshold = isBelowThreshold(pct, thresholdPercent, totalMarks),
                lecturesNeededForThreshold = 0
            )
        }
    }

    fun buildMonthlyTrend(records: List<AttendanceRecord>): List<MonthlyAttendancePoint> {
        val grouped = records
            .filter { it.lectureDate.length >= 7 }
            .groupBy { it.lectureDate.substring(0, 7) } // YYYY-MM
            .toSortedMap()

        return grouped.entries.map { (monthKey, monthRecords) ->
            val total = monthRecords.size
            val present = monthRecords.count { it.parsedStatus() == AttendanceStatus.PRESENT }
            MonthlyAttendancePoint(
                monthKey = monthKey,
                monthLabel = formatMonthLabel(monthKey),
                presentCount = present,
                totalCount = total,
                percentage = calculatePercentage(present, total)
            )
        }
    }

    private fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size < 2) return monthKey
        val monthName = when (parts[1]) {
            "01" -> "Jan"
            "02" -> "Feb"
            "03" -> "Mar"
            "04" -> "Apr"
            "05" -> "May"
            "06" -> "Jun"
            "07" -> "Jul"
            "08" -> "Aug"
            "09" -> "Sep"
            "10" -> "Oct"
            "11" -> "Nov"
            "12" -> "Dec"
            else -> parts[1]
        }
        return "$monthName '${parts[0].takeLast(2)}"
    }

    fun formatPercent(value: Double): String =
        String.format(Locale.US, "%.1f%%", value)

    fun generateReport(
        reportType: ReportType,
        selectedDate: String,
        selectedMonth: String,
        selectedSubject: Subject?,
        selectedStudent: StudentProfile?,
        subjects: List<Subject>,
        students: List<StudentProfile>,
        sessions: List<AttendanceSession>,
        records: List<AttendanceRecord>,
        thresholdPercent: Int,
        isDemo: Boolean
    ): GeneratedReport {
        val demoTag = if (isDemo) "[DEMO] " else ""
        return when (reportType) {
            ReportType.DAILY -> {
                val dayRecords = records.filter { it.lectureDate == selectedDate }
                val present = dayRecords.count { it.parsedStatus() == AttendanceStatus.PRESENT }
                val pct = calculatePercentage(present, dayRecords.size)
                GeneratedReport(
                    title = "${demoTag}Daily Attendance Report",
                    subtitle = "Date: $selectedDate • Records: ${dayRecords.size}",
                    headers = listOf("Enrollment", "Student", "Subject", "Mode", "Status"),
                    rows = dayRecords.map {
                        ReportRow(
                            col1 = it.enrollmentNumber,
                            col2 = it.studentName,
                            col3 = it.subjectCode,
                            col4 = it.markedVia,
                            col5 = it.status
                        )
                    },
                    summaryText = "Present: $present / ${dayRecords.size} (${formatPercent(pct)})",
                    isDemo = isDemo
                )
            }
            ReportType.MONTHLY -> {
                val monthRecords = records.filter { it.lectureDate.startsWith(selectedMonth) }
                val byStudent = monthRecords.groupBy { it.studentId }
                val rows = students.map { s ->
                    val sr = byStudent[s.userId].orEmpty()
                    val p = sr.count { it.parsedStatus() == AttendanceStatus.PRESENT }
                    val a = sr.size - p
                    val pct = calculatePercentage(p, sr.size)
                    ReportRow(
                        col1 = s.enrollmentNumber,
                        col2 = s.name,
                        col3 = "$p / ${sr.size}",
                        col4 = "$a",
                        col5 = formatPercent(pct)
                    )
                }
                val totalPresent = monthRecords.count { it.parsedStatus() == AttendanceStatus.PRESENT }
                GeneratedReport(
                    title = "${demoTag}Monthly Attendance Report",
                    subtitle = "Month: ${formatMonthLabel(selectedMonth)} • Threshold: $thresholdPercent%",
                    headers = listOf("Enrollment", "Student", "Present/Total", "Absent", "Attendance %"),
                    rows = rows,
                    summaryText = "Overall Monthly: $totalPresent / ${monthRecords.size} (${formatPercent(calculatePercentage(totalPresent, monthRecords.size))})",
                    isDemo = isDemo
                )
            }
            ReportType.SUBJECT_WISE -> {
                val targetSubjects = selectedSubject?.let { listOf(it) } ?: subjects
                val summaries = buildSubjectSummariesForClass(targetSubjects, sessions, records, thresholdPercent)
                val rows = summaries.map { sum ->
                    ReportRow(
                        col1 = sum.subject.code,
                        col2 = sum.subject.name,
                        col3 = "${sum.totalConducted}",
                        col4 = "${sum.presentCount}P / ${sum.absentCount}A",
                        col5 = formatPercent(sum.percentage)
                    )
                }
                GeneratedReport(
                    title = "${demoTag}Subject-wise Attendance Report",
                    subtitle = "Subjects: ${targetSubjects.size} • Threshold: $thresholdPercent%",
                    headers = listOf("Code", "Subject", "Lectures", "P / A", "Class %"),
                    rows = rows,
                    summaryText = "Average across ${summaries.size} subject(s): ${formatPercent(if (summaries.isEmpty()) 0.0 else summaries.map { it.percentage }.average())}",
                    isDemo = isDemo
                )
            }
            ReportType.STUDENT_WISE -> {
                val targetStudents = selectedStudent?.let { listOf(it) } ?: students
                val byStudent = records.groupBy { it.studentId }
                val rows = targetStudents.map { s ->
                    val sr = byStudent[s.userId].orEmpty()
                    val p = sr.count { it.parsedStatus() == AttendanceStatus.PRESENT }
                    val a = sr.size - p
                    val pct = calculatePercentage(p, sr.size)
                    val flag = if (isBelowThreshold(pct, thresholdPercent, sr.size)) "LOW" else "OK"
                    ReportRow(
                        col1 = s.enrollmentNumber,
                        col2 = s.name,
                        col3 = "${p}P / ${a}A",
                        col4 = formatPercent(pct),
                        col5 = flag
                    )
                }
                val lowCount = rows.count { it.col5 == "LOW" }
                GeneratedReport(
                    title = "${demoTag}Student-wise Attendance Report",
                    subtitle = "Students: ${targetStudents.size} • Below $thresholdPercent%: $lowCount",
                    headers = listOf("Enrollment", "Name", "P / A", "Percent", "Standing"),
                    rows = rows,
                    summaryText = "$lowCount student(s) below the $thresholdPercent% college threshold.",
                    isDemo = isDemo
                )
            }
            ReportType.CLASS_WISE -> {
                val byClass = records.groupBy { "${it.branch} • Sem ${it.semester} Div ${it.division}" }
                val rows = byClass.entries.map { (classLabel, recs) ->
                    val p = recs.count { it.parsedStatus() == AttendanceStatus.PRESENT }
                    val a = recs.size - p
                    val pct = calculatePercentage(p, recs.size)
                    val sessionCount = recs.map { it.sessionId }.distinct().size
                    ReportRow(
                        col1 = classLabel,
                        col2 = "$sessionCount",
                        col3 = "$p",
                        col4 = "$a",
                        col5 = formatPercent(pct)
                    )
                }
                val overallPresent = records.count { it.parsedStatus() == AttendanceStatus.PRESENT }
                GeneratedReport(
                    title = "${demoTag}Class-wise Attendance Report",
                    subtitle = "Classes: ${rows.size} • Total Marks: ${records.size}",
                    headers = listOf("Class", "Sessions", "Present", "Absent", "Overall %"),
                    rows = rows,
                    summaryText = "College Class Average: ${formatPercent(calculatePercentage(overallPresent, records.size))}",
                    isDemo = isDemo
                )
            }
        }
    }
}
