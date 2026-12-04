package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.authStateFlow
import com.example.auth.performSignOut
import com.example.data.CallSummaryAiRepository
import com.example.data.SchoolFirestoreRepository
import com.example.data.UserRole
import com.example.ui.theme.IceSurface
import com.example.ui.theme.LightBlue100
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyAccent
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class TeacherTab(val titleRes: Int, val icon: ImageVector) {
    CLASSES(R.string.nav_classes, Icons.Default.Class),
    QUEUE(R.string.nav_queue, Icons.Default.Call)
}

private enum class PrincipalTab(val titleRes: Int, val icon: ImageVector) {
    DASHBOARD(R.string.nav_dashboard, Icons.Default.Dashboard),
    QUEUE(R.string.nav_queue, Icons.Default.Call),
    REPORTS(R.string.nav_reports, Icons.Default.Assessment),
    SETTINGS(R.string.nav_settings, Icons.Default.Settings)
}

@Composable
fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        androidx.compose.runtime.key(user.uid) {
            SchoolWorkspace(currentUserId = user.uid)
        }
    }
}

@Composable
fun SchoolWorkspace(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: SchoolCallViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                SchoolCallViewModel(
                    repository = SchoolFirestoreRepository(db),
                    aiRepository = CallSummaryAiRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val selectedClassOption by viewModel.selectedClassOption.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedReportDate by viewModel.selectedReportDate.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val queueState by viewModel.callQueueState.collectAsStateWithLifecycle()
    val reportsState by viewModel.dailyReportsState.collectAsStateWithLifecycle()
    val scheduleState by viewModel.scheduleSettingsState.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val isGeneratingAi by viewModel.isGeneratingAiSummary.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingUndo by viewModel.pendingUndo.collectAsStateWithLifecycle()

    var teacherTab by remember { mutableStateOf(TeacherTab.CLASSES) }
    var principalTab by remember { mutableStateOf(PrincipalTab.DASHBOARD) }

    val snackbarHostState = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.btn_undo)

    LaunchedEffect(statusBanner, pendingUndo) {
        val msg = statusBanner ?: return@LaunchedEffect
        val undo = pendingUndo
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (undo != null) undoLabel else null,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed && undo != null) {
            viewModel.undoQueuedCall(undo.queueItemId, undo.studentName)
        } else {
            viewModel.clearMessages()
        }
    }

    // System Back returns secondary tabs to primary tab of current role
    BackHandler(
        enabled = (activeRole == UserRole.TEACHER && teacherTab != TeacherTab.CLASSES) ||
            (activeRole == UserRole.PRINCIPAL && principalTab != PrincipalTab.DASHBOARD)
    ) {
        if (activeRole == UserRole.TEACHER) {
            teacherTab = TeacherTab.CLASSES
        } else {
            principalTab = PrincipalTab.DASHBOARD
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = IceSurface,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                SchoolTopAppBar(
                    activeRole = activeRole,
                    onRoleChange = { role ->
                        viewModel.switchRole(role)
                    },
                    onSignOut = {
                        performSignOut(credentialManager = credentialManager, scope = scope)
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = PureWhite,
                        tonalElevation = 4.dp
                    ) {
                        if (activeRole == UserRole.TEACHER) {
                            TeacherTab.entries.forEach { tab ->
                                val title = stringResource(tab.titleRes)
                                NavigationBarItem(
                                    selected = teacherTab == tab,
                                    onClick = { teacherTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = title) },
                                    label = { Text(title) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Navy900,
                                        selectedTextColor = Navy900,
                                        indicatorColor = LightBlue100
                                    )
                                )
                            }
                        } else {
                            PrincipalTab.entries.forEach { tab ->
                                val title = stringResource(tab.titleRes)
                                NavigationBarItem(
                                    selected = principalTab == tab,
                                    onClick = { principalTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = title) },
                                    label = { Text(title, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Navy900,
                                        selectedTextColor = Navy900,
                                        indicatorColor = LightBlue100
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = PureWhite,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        if (activeRole == UserRole.TEACHER) {
                            TeacherTab.entries.forEach { tab ->
                                val title = stringResource(tab.titleRes)
                                NavigationRailItem(
                                    selected = teacherTab == tab,
                                    onClick = { teacherTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = title) },
                                    label = { Text(title) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Navy900,
                                        selectedTextColor = Navy900,
                                        indicatorColor = LightBlue100
                                    )
                                )
                            }
                        } else {
                            PrincipalTab.entries.forEach { tab ->
                                val title = stringResource(tab.titleRes)
                                NavigationRailItem(
                                    selected = principalTab == tab,
                                    onClick = { principalTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = title) },
                                    label = { Text(title) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Navy900,
                                        selectedTextColor = Navy900,
                                        indicatorColor = LightBlue100
                                    )
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!actionError.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = actionError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.dismissError() }) {
                                    Text("बंद करें", color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        if (activeRole == UserRole.TEACHER) {
                            when (teacherTab) {
                                TeacherTab.CLASSES -> TeacherClassesScreen(
                                    studentsState = studentsState,
                                    queueState = queueState,
                                    selectedClassOption = selectedClassOption,
                                    searchQuery = searchQuery,
                                    isMutating = isMutating,
                                    onSelectClass = viewModel::selectClassOption,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onCallStudent = viewModel::addStudentToTodayCallQueue,
                                    onUndoQueueItem = { item ->
                                        viewModel.undoQueuedCall(item.id, item.studentName)
                                    },
                                    onSaveStudent = { id, name, cls, sec, gender, guardian, phone, onDone ->
                                        viewModel.saveStudent(id, name, cls, sec, gender, guardian, phone, onDone)
                                    }
                                )
                                TeacherTab.QUEUE -> SharedQueueScreen(
                                    queueState = queueState,
                                    isMutating = isMutating,
                                    isGeneratingAi = isGeneratingAi,
                                    onUndoQueueItem = { item ->
                                        viewModel.undoQueuedCall(item.id, item.studentName)
                                    },
                                    onSimulateOutcome = viewModel::simulateCallOutcome
                                )
                            }
                        } else {
                            when (principalTab) {
                                PrincipalTab.DASHBOARD -> PrincipalDashboardScreen(
                                    queueState = queueState,
                                    reportsState = reportsState,
                                    settingsState = scheduleState,
                                    onOpenQueue = { principalTab = PrincipalTab.QUEUE },
                                    onOpenReports = { principalTab = PrincipalTab.REPORTS },
                                    onOpenSettings = { principalTab = PrincipalTab.SETTINGS }
                                )
                                PrincipalTab.QUEUE -> SharedQueueScreen(
                                    queueState = queueState,
                                    isMutating = isMutating,
                                    isGeneratingAi = isGeneratingAi,
                                    onUndoQueueItem = { item ->
                                        viewModel.undoQueuedCall(item.id, item.studentName)
                                    },
                                    onSimulateOutcome = viewModel::simulateCallOutcome
                                )
                                PrincipalTab.REPORTS -> PrincipalDailyReportsScreen(
                                    reportsState = reportsState,
                                    selectedDateKey = selectedReportDate,
                                    onSelectDate = viewModel::selectReportDate
                                )
                                PrincipalTab.SETTINGS -> PrincipalSettingsScreen(
                                    settingsState = scheduleState,
                                    isMutating = isMutating,
                                    onUpdateSchedule = viewModel::updateGlobalSchedule
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolTopAppBar(
    activeRole: UserRole,
    onRoleChange: (UserRole) -> Unit,
    onSignOut: () -> Unit
) {
    Surface(
        color = Navy900,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.img_school_logo),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.app_subtitle_hindi),
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyAccent
                        )
                    }
                }

                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = stringResource(R.string.auth_sign_out),
                        tint = PureWhite
                    )
                }
            }

            Spacer(modifier = Modifier.size(10.dp))

            // Role Switcher Segmented Bar (शिक्षक / प्रधानाचार्य)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Navy800)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RoleSegmentButton(
                    label = stringResource(R.string.role_teacher),
                    icon = Icons.Default.Person,
                    selected = activeRole == UserRole.TEACHER,
                    onClick = { onRoleChange(UserRole.TEACHER) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("role_switch_teacher")
                )
                RoleSegmentButton(
                    label = stringResource(R.string.role_principal),
                    icon = Icons.Default.School,
                    selected = activeRole == UserRole.PRINCIPAL,
                    onClick = { onRoleChange(UserRole.PRINCIPAL) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("role_switch_principal")
                )
            }
        }
    }
}

@Composable
private fun RoleSegmentButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PureWhite else Navy800)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) RoyalBlue else PureWhite.copy(alpha = 0.8f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Navy900 else PureWhite,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
