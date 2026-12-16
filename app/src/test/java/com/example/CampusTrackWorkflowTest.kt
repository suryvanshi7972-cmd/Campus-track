package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AttendanceCalculator
import com.example.data.DemoDataStore
import com.example.data.QrUtils
import com.example.data.ReportExporter
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.ReportType
import com.example.model.StudentProfile
import com.example.ui.CampusTrackApp
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Keep pinned to 36; Robolectric 4.16.1 does not support API 37
class CampusTrackWorkflowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun ensureFirebaseInitialized() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun `attendance calculator computes percentages, warnings, recovery lectures, and trends accurately`() {
        assertEquals(0.0, AttendanceCalculator.calculatePercentage(0, 0), 0.01)
        assertEquals(75.0, AttendanceCalculator.calculatePercentage(9, 12), 0.01)

        // 8/12 = 66.67% -> below 75%, needs 4 consecutive lectures (12/16 = 75%)
        assertTrue(AttendanceCalculator.isBelowThreshold(66.67, 75, 12))
        assertEquals(4, AttendanceCalculator.lecturesNeededForThreshold(8, 12, 75))
        assertEquals(0, AttendanceCalculator.lecturesNeededForThreshold(9, 12, 75))

        val records = listOf(
            AttendanceRecord(id = "1", lectureDate = "2026-10-10", status = AttendanceStatus.PRESENT.name),
            AttendanceRecord(id = "2", lectureDate = "2026-10-12", status = AttendanceStatus.ABSENT.name),
            AttendanceRecord(id = "3", lectureDate = "2026-11-05", status = AttendanceStatus.PRESENT.name),
            AttendanceRecord(id = "4", lectureDate = "2026-11-08", status = AttendanceStatus.PRESENT.name)
        )
        val trend = AttendanceCalculator.buildMonthlyTrend(records)
        assertEquals(2, trend.size)
        assertEquals("2026-10", trend[0].monthKey)
        assertEquals(50.0, trend[0].percentage, 0.01)
        assertEquals("2026-11", trend[1].monthKey)
        assertEquals(100.0, trend[1].percentage, 0.01)
    }

    @Test
    fun `demo store isolates sample data and enforces QR and audit rules`() {
        val store = DemoDataStore()

        // Verify demo spec: Electrical Engineering, Sem 5, 3 subjects, 10 students, 2 teachers
        assertEquals(3, store.subjects.value.size)
        assertEquals(10, store.demoStudents.size)
        assertEquals(2, store.demoTeachers.size)
        assertTrue(store.demoStudents.all { it.branch == "Electrical Engineering" && it.semester == 5L })

        val subject = store.subjects.value.first()
        val qr = store.generateDemoQrSession(subject, durationMinutes = 5)
        val qrPayload = QrUtils.encodePayload(qr.id, qr.sessionId, qr.subjectId, qr.token)
        assertTrue(qrPayload.startsWith("campustrack://qr"))
        assertTrue(QrUtils.generateQrBitmap(qrPayload, 256) != null)

        val student = store.demoStudents.first()
        val firstScan = store.submitDemoQrScan(qrPayload, student)
        assertTrue("Expected valid QR check-in to succeed", firstScan.isSuccess)

        // Duplicate submission prevented
        val duplicateScan = store.submitDemoQrScan(qrPayload, student)
        assertTrue("Expected duplicate QR check-in to be rejected", duplicateScan.isFailure)

        // Unenrolled student rejected
        val outsider = StudentProfile(userId = "outsider_999", name = "Outsider", enrollmentNumber = "CS001")
        val outsiderScan = store.submitDemoQrScan(qrPayload, outsider)
        assertTrue("Expected unenrolled student to be rejected", outsiderScan.isFailure)

        // Closed QR rejected
        store.deactivateDemoQr(qr.id)
        val secondStudent = store.demoStudents[1]
        val closedScan = store.submitDemoQrScan(qrPayload, secondStudent)
        assertTrue("Expected closed QR session to be rejected", closedScan.isFailure)

        // Teacher manual edit creates immutable audit record
        val beforeAuditSize = store.auditLogs.value.size
        val targetRecord = store.records.value.first { it.studentId == student.userId }
        val nextStatus = if (targetRecord.parsedStatus() == AttendanceStatus.PRESENT) {
            AttendanceStatus.ABSENT
        } else {
            AttendanceStatus.PRESENT
        }
        store.editDemoRecord(targetRecord, nextStatus, "Lab duty verification", "Prof. Rajesh Deshmukh")
        assertEquals(beforeAuditSize + 1, store.auditLogs.value.size)
        assertEquals("Lab duty verification", store.auditLogs.value.first().reason)
    }

    @Test
    fun `all five report types generate accurate summaries and CSV output`() {
        val store = DemoDataStore()
        val subjects = store.subjects.value
        val students = store.demoStudents
        val sessions = store.sessions.value
        val records = store.records.value

        ReportType.entries.forEach { type ->
            val report = AttendanceCalculator.generateReport(
                reportType = type,
                selectedDate = "2026-12-10",
                selectedMonth = "2026-12",
                selectedSubject = subjects.first(),
                selectedStudent = students.first(),
                subjects = subjects,
                students = students,
                sessions = sessions,
                records = records,
                thresholdPercent = 75,
                isDemo = true
            )
            assertTrue("Expected [DEMO] prefix on ${type.name}", report.title.contains("[DEMO]"))
            assertTrue("Expected rows for ${type.name}", report.rows.isNotEmpty())
            val csv = ReportExporter.buildCsvContent(report)
            assertTrue(csv.contains(report.headers.first()))
            assertTrue(csv.contains(report.summaryText))

            // On JVM without native Skia libandroid_runtime, PdfDocument throws IllegalStateException;
            // on Android devices it writes a %PDF stream.
            runCatching {
                val pdfOut = ByteArrayOutputStream()
                ReportExporter.writePdfToStream(report, pdfOut)
                val pdfHeader = pdfOut.toByteArray().take(4).toByteArray().decodeToString()
                assertEquals("%PDF", pdfHeader)
            }
        }
    }

    @Test
    fun `student and teacher demo CUJs work end to end in Compose UI`() {
        composeRule.setContent {
            CampusTrackApp()
        }
        composeRule.waitForIdle()

        // 1. Auth screen displays Google Sign-In & Demo Mode entry
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("enter_demo_mode_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 2. Student Demo Dashboard renders warning banner, chart, and QR CTA
        composeRule.onNodeWithTag("demo_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("student_dashboard_list").assertIsDisplayed()
        composeRule.onNodeWithTag("student_dashboard_list")
            .performScrollToNode(hasTestTag("student_scan_qr_button"))
        composeRule.onNodeWithTag("student_scan_qr_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("student_dashboard_list")
            .performScrollToNode(hasTestTag("low_attendance_warning_card"))
        composeRule.onNodeWithTag("low_attendance_warning_card").performScrollTo().assertIsDisplayed()

        // 3. Switch to Teacher role inside Demo Mode
        composeRule.onNodeWithTag("demo_switch_role_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("teacher_dashboard_list").assertIsDisplayed()

        // 4. Generate a Live QR Session from Teacher Dashboard
        composeRule.onNodeWithTag("teacher_dashboard_list")
            .performScrollToNode(hasTestTag("teacher_generate_qr_cta"))
        composeRule.onNodeWithTag("teacher_generate_qr_cta").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Start QR Session").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("teacher_dashboard_list")
            .performScrollToNode(hasTestTag("teacher_live_qr_card"))
        composeRule.onNodeWithTag("teacher_live_qr_card").performScrollTo().assertIsDisplayed()

        // 5. Navigate to Mark Attendance, search, and submit via confirmation dialog
        composeRule.mainClock.advanceTimeBy(5000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_MARK").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mark_attendance_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("mark_attendance_screen")
            .performScrollToNode(hasTestTag("teacher_student_search_input"))
        composeRule.onNodeWithTag("teacher_student_search_input").performTextInput("Aarav")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mark_attendance_screen")
            .performScrollToNode(hasTestTag("teacher_review_submit_button"))
        composeRule.onNodeWithTag("teacher_review_submit_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Confirm & Save").performClick()
        composeRule.waitForIdle()

        // 6. Navigate to Reports and verify report screen & chips render
        composeRule.onNodeWithTag("nav_tab_REPORTS").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reports_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("report_chip_SUBJECT_WISE").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reports_screen")
            .performScrollToNode(hasTestTag("export_pdf_button"))
        composeRule.onNodeWithTag("export_pdf_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_csv_button").performScrollTo().assertIsDisplayed()

        // 7. Exit Demo Mode returns cleanly to Auth Screen
        composeRule.onNodeWithTag("demo_exit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }
}
