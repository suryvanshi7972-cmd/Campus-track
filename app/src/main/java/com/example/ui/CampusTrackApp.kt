package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.CampusTrackRepository
import com.example.data.NetworkMonitor
import com.example.data.NotificationHelper
import com.example.data.PreferencesManager
import com.example.data.attemptAutoSignIn
import com.example.data.signOutUser
import com.example.model.StudentProfile
import com.example.model.TeacherProfile
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.SettingsAndProfileDialog
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MarkAttendanceScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PendingTeacherScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.RoleOnboardingScreen
import com.example.ui.screens.StudentDashboardScreen
import com.example.ui.screens.StudentHistoryScreen
import com.example.ui.screens.TeacherDashboardScreen
import com.example.ui.screens.TeacherSessionsAndAuditScreen
import com.example.ui.theme.CampusTrackTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class CampusTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Home", Icons.Default.Dashboard),
    SCAN_QR("Scan QR", Icons.Default.QrCodeScanner),
    HISTORY("History", Icons.Default.History),
    MARK("Mark", Icons.Default.Checklist),
    AUDIT("Audit", Icons.Default.History),
    REPORTS("Reports", Icons.Default.Assessment),
    ALERTS("Alerts", Icons.Default.Notifications),
    ADMIN("Admin", Icons.Default.AdminPanelSettings)
}

@Composable
fun CampusTrackApp() {
    val context = LocalContext.current
    val sessionViewModel: com.example.viewmodel.AppSessionViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                com.example.viewmodel.AppSessionViewModel(
                    preferencesManager = PreferencesManager(app),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )

    val themeMode by sessionViewModel.themeMode.collectAsStateWithLifecycle()
    val isOnline by sessionViewModel.isOnline.collectAsStateWithLifecycle()
    val isDemoMode by sessionViewModel.isDemoMode.collectAsStateWithLifecycle()
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    CampusTrackTheme(darkTheme = darkTheme) {
        when {
            isDemoMode -> {
                val demoVm: com.example.viewmodel.DemoViewModel = viewModel()
                DemoShell(
                    demoVm = demoVm,
                    isOnline = isOnline,
                    themeMode = themeMode,
                    onThemeChange = sessionViewModel::setThemeMode,
                    onExitDemo = sessionViewModel::exitDemoMode
                )
            }
            currentUser == null -> {
                AuthScreen(
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                    onEnterDemoMode = sessionViewModel::enterDemoMode
                )
            }
            else -> {
                val user = currentUser!!
                val uid = user.uid
                key(uid) {
                    val vm: com.example.viewmodel.CampusTrackViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val databaseId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(databaseId)
                                com.example.viewmodel.CampusTrackViewModel(
                                    repository = CampusTrackRepository(db),
                                    currentUserId = uid,
                                    userEmail = user.email.orEmpty(),
                                    userDisplayName = user.displayName.orEmpty(),
                                    userPhotoUrl = user.photoUrl?.toString()
                                )
                            }
                        }
                    )
                    AuthenticatedShell(
                        viewModel = vm,
                        isOnline = isOnline,
                        themeMode = themeMode,
                        onThemeChange = sessionViewModel::setThemeMode,
                        onEnterDemoMode = sessionViewModel::enterDemoMode,
                        onSignOut = {
                            signOutUser(credentialManager, scope) {
                                currentUser = null
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    viewModel: com.example.viewmodel.CampusTrackViewModel,
    isOnline: Boolean,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onEnterDemoMode: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val userState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val studentState by viewModel.studentProfileState.collectAsStateWithLifecycle()
    val teacherState by viewModel.teacherProfileState.collectAsStateWithLifecycle()
    val config by viewModel.collegeConfig.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    val studentSubjects by viewModel.studentSubjects.collectAsStateWithLifecycle()
    val studentRecords by viewModel.studentRecords.collectAsStateWithLifecycle()
    val teacherSubjects by viewModel.teacherSubjects.collectAsStateWithLifecycle()
    val teacherStudents by viewModel.teacherStudents.collectAsStateWithLifecycle()
    val teacherSessions by viewModel.teacherSessions.collectAsStateWithLifecycle()
    val teacherRecords by viewModel.teacherRecords.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val adminTeacherRequests by viewModel.adminTeacherRequests.collectAsStateWithLifecycle()

    when (val state = userState) {
        UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = "Unable to Load Profile",
                    subtitle = state.message,
                    actionLabel = "Explore Demo Mode",
                    onAction = onEnterDemoMode
                )
            }
        }
        is UiState.Success -> {
            val profile = state.data
            val teacherProfile = (teacherState as? UiState.Success)?.data
            val studentProfile = (studentState as? UiState.Success)?.data

            if (profile == null && !viewModel.isAdminUser) {
                RoleOnboardingScreen(
                    defaultName = viewModel.userDisplayName,
                    email = viewModel.userEmail,
                    isSubmitting = feedback.isSubmitting,
                    errorMessage = feedback.errorMessage,
                    onRegisterStudent = viewModel::registerAsStudent,
                    onRequestTeacher = viewModel::requestTeacherRole,
                    onEnterDemoMode = onEnterDemoMode,
                    onSignOut = onSignOut
                )
                return
            }

            val effectiveRole = when {
                teacherProfile?.approved == true || profile?.teacherApproved == true -> UserRole.TEACHER
                profile?.parsedRole() == UserRole.PENDING_TEACHER && !viewModel.isAdminUser -> UserRole.PENDING_TEACHER
                viewModel.isAdminUser && profile == null -> UserRole.ADMIN
                else -> UserRole.STUDENT
            }

            if (effectiveRole == UserRole.PENDING_TEACHER) {
                PendingTeacherScreen(
                    name = profile?.displayName ?: viewModel.userDisplayName,
                    email = viewModel.userEmail,
                    onEnterDemoMode = onEnterDemoMode,
                    onSignOut = onSignOut
                )
                return
            }

            val isTeacherView = effectiveRole == UserRole.TEACHER
            val tabs = buildList {
                if (isTeacherView) {
                    add(CampusTab.DASHBOARD)
                    add(CampusTab.MARK)
                    add(CampusTab.AUDIT)
                    add(CampusTab.REPORTS)
                    add(CampusTab.ALERTS)
                } else if (effectiveRole == UserRole.STUDENT) {
                    add(CampusTab.DASHBOARD)
                    add(CampusTab.SCAN_QR)
                    add(CampusTab.HISTORY)
                    add(CampusTab.REPORTS)
                    add(CampusTab.ALERTS)
                } else {
                    // Admin with no student/teacher doc yet
                    add(CampusTab.ADMIN)
                    add(CampusTab.REPORTS)
                    add(CampusTab.ALERTS)
                }
                if (viewModel.isAdminUser && !contains(CampusTab.ADMIN)) {
                    add(CampusTab.ADMIN)
                }
            }

            var currentTab by rememberSaveable(effectiveRole) { mutableStateOf(tabs.first()) }
            if (currentTab !in tabs) currentTab = tabs.first()

            if (currentTab != tabs.first()) {
                BackHandler { currentTab = tabs.first() }
            }

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(feedback.successMessage, feedback.errorMessage) {
                val msg = feedback.successMessage ?: feedback.errorMessage
                if (msg != null) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearMessages()
                }
            }

            var showSettings by remember { mutableStateOf(false) }
            val unreadCount = notifications.count { !it.read }
            val threshold = config.attendanceThresholdPercent.toInt().coerceIn(50, 95)

            AdaptiveNavigationScaffold(
                title = "CampusTrack",
                tabs = tabs,
                currentTab = currentTab,
                unreadAlerts = unreadCount,
                isOnline = isOnline,
                demoBanner = null,
                snackbarHostState = snackbarHostState,
                onSelectTab = { currentTab = it },
                onOpenSettings = { showSettings = true }
            ) { innerPadding ->
                Crossfade(
                    targetState = currentTab,
                    modifier = Modifier.padding(innerPadding),
                    label = "prod_tab_fade"
                ) { tab ->
                    when (tab) {
                        CampusTab.DASHBOARD -> {
                            if (isTeacherView) {
                                val t = teacherProfile ?: TeacherProfile(
                                    userId = viewModel.currentUserId,
                                    name = profile?.displayName ?: viewModel.userDisplayName,
                                    email = viewModel.userEmail,
                                    department = profile?.branch ?: "Department",
                                    employeeCode = profile?.enrollmentNumber ?: "FACULTY",
                                    approved = true,
                                    photoUrl = viewModel.userPhotoUrl
                                )
                                TeacherDashboardScreen(
                                    teacher = t,
                                    subjects = teacherSubjects,
                                    students = teacherStudents,
                                    sessions = teacherSessions,
                                    records = teacherRecords,
                                    activeQr = feedback.activeQrSession,
                                    thresholdPercent = threshold,
                                    isDemo = false,
                                    onNavigateToMarkAttendance = { currentTab = CampusTab.MARK },
                                    onNavigateToReports = { currentTab = CampusTab.REPORTS },
                                    onGenerateQr = { sub, mins -> viewModel.generateQrSession(sub, mins, t.name) },
                                    onCloseQr = viewModel::deactivateQrSession,
                                    onAddSubject = { code, name, branch, sem, div ->
                                        viewModel.createClassAndSubject("$branch Sem $sem $div", branch, sem, div, code, name, t.name)
                                    },
                                    onEnrollStudent = { sub, sName, enr, uid -> viewModel.enrollStudent(sub, sName, enr, uid) }
                                )
                            } else {
                                val s = studentProfile ?: StudentProfile(
                                    userId = viewModel.currentUserId,
                                    name = profile?.displayName ?: viewModel.userDisplayName,
                                    enrollmentNumber = profile?.enrollmentNumber ?: "UNREGISTERED",
                                    branch = profile?.branch ?: "Engineering",
                                    semester = profile?.semester ?: 5L,
                                    division = profile?.division ?: "A",
                                    email = viewModel.userEmail,
                                    photoUrl = viewModel.userPhotoUrl
                                )
                                LaunchedEffect(studentRecords, threshold) {
                                    viewModel.checkAndNotifyLowAttendance(studentRecords, threshold) { title, msg ->
                                        NotificationHelper.postNotification(context, title, msg)
                                    }
                                }
                                StudentDashboardScreen(
                                    student = s,
                                    subjects = studentSubjects,
                                    records = studentRecords,
                                    thresholdPercent = threshold,
                                    isDemo = false,
                                    onOpenQrScanner = { currentTab = CampusTab.SCAN_QR },
                                    onOpenHistory = { currentTab = CampusTab.HISTORY }
                                )
                            }
                        }
                        CampusTab.SCAN_QR -> {
                            val s = studentProfile ?: StudentProfile(
                                userId = viewModel.currentUserId,
                                name = profile?.displayName ?: viewModel.userDisplayName,
                                enrollmentNumber = profile?.enrollmentNumber ?: "UNREGISTERED",
                                branch = profile?.branch ?: "Engineering",
                                semester = profile?.semester ?: 5L,
                                division = profile?.division ?: "A"
                            )
                            QrScannerScreen(
                                isSubmitting = feedback.isSubmitting,
                                successMessage = feedback.successMessage,
                                errorMessage = feedback.errorMessage,
                                onSubmitQrPayload = { raw ->
                                    viewModel.submitQrScan(raw, s) { title, msg ->
                                        NotificationHelper.postNotification(context, title, msg)
                                    }
                                },
                                onDismissMessages = viewModel::clearMessages
                            )
                        }
                        CampusTab.HISTORY -> StudentHistoryScreen(records = studentRecords)
                        CampusTab.MARK -> {
                            val tName = teacherProfile?.name ?: profile?.displayName ?: viewModel.userDisplayName
                            MarkAttendanceScreen(
                                subjects = teacherSubjects,
                                students = teacherStudents,
                                isSubmitting = feedback.isSubmitting,
                                onConfirmSave = { sub, enrolled, date, topic, map ->
                                    viewModel.saveAttendanceSession(sub, enrolled, date, topic, map, tName) { title, msg ->
                                        NotificationHelper.postNotification(context, title, msg)
                                    }
                                }
                            )
                        }
                        CampusTab.AUDIT -> {
                            val tName = teacherProfile?.name ?: profile?.displayName ?: viewModel.userDisplayName
                            TeacherSessionsAndAuditScreen(
                                sessions = teacherSessions,
                                records = teacherRecords,
                                auditLogs = auditLogs,
                                onEditRecord = { rec, nextStatus, reason ->
                                    viewModel.editAttendanceRecord(rec, nextStatus, reason, tName) { title, msg ->
                                        NotificationHelper.postNotification(context, title, msg)
                                    }
                                }
                            )
                        }
                        CampusTab.REPORTS -> {
                            ReportsScreen(
                                subjects = if (isTeacherView) teacherSubjects else studentSubjects,
                                students = if (isTeacherView) teacherStudents else listOfNotNull(studentProfile),
                                sessions = teacherSessions,
                                records = if (isTeacherView) teacherRecords else studentRecords,
                                thresholdPercent = threshold,
                                isDemo = false,
                                onReportExported = { title ->
                                    viewModel.notifyReportGenerated(title) { nTitle, nMsg ->
                                        NotificationHelper.postNotification(context, nTitle, nMsg)
                                    }
                                }
                            )
                        }
                        CampusTab.ALERTS -> {
                            NotificationsScreen(
                                notifications = notifications,
                                onMarkRead = viewModel::markNotificationRead
                            )
                        }
                        CampusTab.ADMIN -> {
                            AdminPanelScreen(
                                config = config,
                                teacherRequests = adminTeacherRequests,
                                isSubmitting = feedback.isSubmitting,
                                onUpdateThreshold = viewModel::updateCollegeThreshold,
                                onApproveTeacher = viewModel::approveTeacher
                            )
                        }
                    }
                }
            }

            if (showSettings) {
                SettingsAndProfileDialog(
                    name = profile?.displayName ?: viewModel.userDisplayName,
                    email = viewModel.userEmail,
                    roleLabel = effectiveRole.name,
                    themeMode = themeMode,
                    thresholdPercent = threshold,
                    isDemo = false,
                    onThemeChange = onThemeChange,
                    onSignOut = {
                        showSettings = false
                        onSignOut()
                    },
                    onDismiss = { showSettings = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DemoShell(
    demoVm: com.example.viewmodel.DemoViewModel,
    isOnline: Boolean,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onExitDemo: () -> Unit
) {
    val context = LocalContext.current
    val demoRole by demoVm.demoRole.collectAsStateWithLifecycle()
    val selectedStudentId by demoVm.selectedStudentId.collectAsStateWithLifecycle()
    val selectedTeacherId by demoVm.selectedTeacherId.collectAsStateWithLifecycle()
    val config by demoVm.config.collectAsStateWithLifecycle()
    val subjects by demoVm.subjects.collectAsStateWithLifecycle()
    val sessions by demoVm.sessions.collectAsStateWithLifecycle()
    val records by demoVm.records.collectAsStateWithLifecycle()
    val auditLogs by demoVm.auditLogs.collectAsStateWithLifecycle()
    val notifications by demoVm.notifications.collectAsStateWithLifecycle()
    val activeQr by demoVm.activeQr.collectAsStateWithLifecycle()
    val message by demoVm.message.collectAsStateWithLifecycle()
    val error by demoVm.error.collectAsStateWithLifecycle()

    val isTeacher = demoRole == UserRole.TEACHER
    val currentStudent = demoVm.students.firstOrNull { it.userId == selectedStudentId } ?: demoVm.students.first()
    val currentTeacher = demoVm.teachers.firstOrNull { it.userId == selectedTeacherId } ?: demoVm.teachers.first()
    val studentRecords = remember(records, currentStudent.userId) {
        records.filter { it.studentId == currentStudent.userId }
    }
    val teacherSubjects = remember(subjects, currentTeacher.userId) {
        subjects.filter { it.teacherId == currentTeacher.userId }
    }
    val teacherSessions = remember(sessions, currentTeacher.userId) {
        sessions.filter { it.teacherId == currentTeacher.userId }
    }
    val teacherRecords = remember(records, currentTeacher.userId) {
        records.filter { it.teacherId == currentTeacher.userId }
    }

    val tabs = if (isTeacher) {
        listOf(CampusTab.DASHBOARD, CampusTab.MARK, CampusTab.AUDIT, CampusTab.REPORTS, CampusTab.ALERTS)
    } else {
        listOf(CampusTab.DASHBOARD, CampusTab.SCAN_QR, CampusTab.HISTORY, CampusTab.REPORTS, CampusTab.ALERTS)
    }

    var currentTab by rememberSaveable(isTeacher) { mutableStateOf(CampusTab.DASHBOARD) }
    if (currentTab !in tabs) currentTab = CampusTab.DASHBOARD
    if (currentTab != CampusTab.DASHBOARD) {
        BackHandler { currentTab = CampusTab.DASHBOARD }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message, error) {
        val txt = message ?: error
        if (txt != null) {
            snackbarHostState.showSnackbar(txt)
            demoVm.clearFeedback()
        }
    }

    var showSettings by remember { mutableStateOf(false) }
    val threshold = config.attendanceThresholdPercent.toInt()
    val unreadCount = notifications.count { !it.read }

    AdaptiveNavigationScaffold(
        title = "CampusTrack DEMO",
        tabs = tabs,
        currentTab = currentTab,
        unreadAlerts = unreadCount,
        isOnline = isOnline,
        demoBanner = {
            DemoModeBanner(
                currentRole = demoRole,
                onSwitchRole = { newRole ->
                    demoVm.switchRole(newRole)
                    currentTab = CampusTab.DASHBOARD
                },
                onExitDemo = onExitDemo
            )
        },
        snackbarHostState = snackbarHostState,
        onSelectTab = { currentTab = it },
        onOpenSettings = { showSettings = true }
    ) { innerPadding ->
        Crossfade(
            targetState = currentTab,
            modifier = Modifier.padding(innerPadding),
            label = "demo_tab_fade"
        ) { tab ->
            when (tab) {
                CampusTab.DASHBOARD -> {
                    if (isTeacher) {
                        TeacherDashboardScreen(
                            teacher = currentTeacher,
                            subjects = teacherSubjects,
                            students = demoVm.students,
                            sessions = teacherSessions,
                            records = teacherRecords,
                            activeQr = activeQr,
                            thresholdPercent = threshold,
                            isDemo = true,
                            demoTeachers = demoVm.teachers,
                            onSelectDemoTeacher = demoVm::selectTeacher,
                            onNavigateToMarkAttendance = { currentTab = CampusTab.MARK },
                            onNavigateToReports = { currentTab = CampusTab.REPORTS },
                            onGenerateQr = { sub, mins -> demoVm.generateQr(sub, mins) },
                            onCloseQr = demoVm::deactivateQr,
                            onAddSubject = { code, name, _, _, _ -> demoVm.addSubject(code, name, currentTeacher) },
                            onEnrollStudent = { _, _, _, _ -> }
                        )
                    } else {
                        StudentDashboardScreen(
                            student = currentStudent,
                            subjects = subjects,
                            records = studentRecords,
                            thresholdPercent = threshold,
                            isDemo = true,
                            demoStudents = demoVm.students,
                            onSelectDemoStudent = demoVm::selectStudent,
                            onOpenQrScanner = { currentTab = CampusTab.SCAN_QR },
                            onOpenHistory = { currentTab = CampusTab.HISTORY }
                        )
                    }
                }
                CampusTab.SCAN_QR -> QrScannerScreen(
                    isSubmitting = false,
                    successMessage = message,
                    errorMessage = error,
                    activeDemoQr = activeQr,
                    onSubmitQrPayload = { raw ->
                        demoVm.scanDemoQr(raw, currentStudent) { t, m ->
                            NotificationHelper.postNotification(context, t, m)
                        }
                    },
                    onDismissMessages = demoVm::clearFeedback
                )
                CampusTab.HISTORY -> StudentHistoryScreen(records = studentRecords)
                CampusTab.MARK -> MarkAttendanceScreen(
                    subjects = teacherSubjects,
                    students = demoVm.students,
                    isSubmitting = false,
                    onConfirmSave = { sub, _, date, topic, map ->
                        demoVm.saveManualAttendance(sub, date, topic, map) { t, m ->
                            NotificationHelper.postNotification(context, t, m)
                        }
                    }
                )
                CampusTab.AUDIT -> TeacherSessionsAndAuditScreen(
                    sessions = teacherSessions,
                    records = teacherRecords,
                    auditLogs = auditLogs,
                    onEditRecord = { rec, next, reason ->
                        demoVm.editRecord(rec, next, reason, currentTeacher.name) { t, m ->
                            NotificationHelper.postNotification(context, t, m)
                        }
                    }
                )
                CampusTab.REPORTS -> ReportsScreen(
                    subjects = subjects,
                    students = demoVm.students,
                    sessions = sessions,
                    records = records,
                    thresholdPercent = threshold,
                    isDemo = true,
                    onReportExported = { title ->
                        demoVm.notifyReportReady(title) { t, m ->
                            NotificationHelper.postNotification(context, t, m)
                        }
                    }
                )
                CampusTab.ALERTS -> NotificationsScreen(
                    notifications = notifications,
                    onMarkRead = demoVm::markNotificationRead
                )
                CampusTab.ADMIN -> {}
            }
        }
    }

    if (showSettings) {
        SettingsAndProfileDialog(
            name = if (isTeacher) currentTeacher.name else currentStudent.name,
            email = if (isTeacher) currentTeacher.email else (currentStudent.email ?: "demo@campustrack.edu"),
            roleLabel = if (isTeacher) "Teacher" else "Student",
            themeMode = themeMode,
            thresholdPercent = threshold,
            isDemo = true,
            onThemeChange = onThemeChange,
            onSignOut = {
                showSettings = false
                onExitDemo()
            },
            onDismiss = { showSettings = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdaptiveNavigationScaffold(
    title: String,
    tabs: List<CampusTab>,
    currentTab: CampusTab,
    unreadAlerts: Int,
    isOnline: Boolean,
    demoBanner: (@Composable () -> Unit)?,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (CampusTab) -> Unit,
    onOpenSettings: () -> Unit,
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(Modifier.weight(0.2f))
                    tabs.forEach { tab ->
                        NavigationRailItem(
                            selected = currentTab == tab,
                            onClick = { onSelectTab(tab) },
                            icon = { TabIconWithBadge(tab, unreadAlerts) },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                        TopAppBar(
                            title = {
                                Text(
                                    text = title,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                titleContentColor = MaterialTheme.colorScheme.onPrimary,
                                actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            actions = {
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.testTag("settings_button")
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings and Account")
                                }
                            }
                        )
                        demoBanner?.invoke()
                        OfflineBanner(isOnline = isOnline)
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { onSelectTab(tab) },
                                    icon = { TabIconWithBadge(tab, unreadAlerts) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name}")
                                )
                            }
                        }
                    }
                },
                content = { innerPadding ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 900.dp)) {
                            content(innerPadding)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun TabIconWithBadge(tab: CampusTab, unreadAlerts: Int) {
    if (tab == CampusTab.ALERTS && unreadAlerts > 0) {
        BadgedBox(badge = { Badge { Text("$unreadAlerts") } }) {
            Icon(tab.icon, contentDescription = tab.label)
        }
    } else {
        Icon(tab.icon, contentDescription = tab.label)
    }
}
