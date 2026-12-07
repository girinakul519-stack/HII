package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AdminNotification
import com.example.data.model.AdminWorkspace
import com.example.data.model.AttendanceRecord
import com.example.data.model.Employee
import com.example.data.model.RoutePoint
import com.example.data.model.UiState
import com.example.data.preferences.LanguagePreferences
import com.example.data.repository.AdminRepository
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.i18n.stringsFor
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutAdmin
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.LiveMapScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.AirtelRed
import com.example.ui.theme.AirtelRedSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RpBoyAdminTheme
import com.example.ui.theme.StatusWarningAmber
import com.example.ui.theme.StatusWarningAmberBg
import com.example.ui.viewmodel.AdminViewModel
import com.example.util.AlarmAndNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_EMPLOYEES = "employees"
const val ROUTE_LIVE_MAP = "live_map"
const val ROUTE_REPORTS = "reports"
const val ROUTE_ALERTS = "alerts"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AlarmAndNotificationHelper.ensureChannel(this)
        setContent {
            val context = LocalContext.current
            val prefs = remember { LanguagePreferences(context.applicationContext) }
            val currentLanguage by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
            val scope = rememberCoroutineScope()
            val strings = remember(currentLanguage) { stringsFor(currentLanguage) }

            RpBoyAdminTheme(isBengali = currentLanguage == AppLanguage.BENGALI) {
                AppContent(
                    strings = strings,
                    currentLanguage = currentLanguage,
                    onLanguageChange = { lang ->
                        scope.launch { prefs.setLanguage(lang) }
                    }
                )
            }
        }
    }
}

@Composable
fun AppContent(
    strings: AppStrings,
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            strings = strings,
            currentLanguage = currentLanguage,
            onLanguageChange = onLanguageChange,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val email = user.email.orEmpty()
        key(uid) {
            MainAdminShell(
                currentUserId = uid,
                currentUserEmail = email,
                strings = strings,
                currentLanguage = currentLanguage,
                onLanguageChange = onLanguageChange
            )
        }
    }
}

@Composable
fun MainAdminShell(
    currentUserId: String,
    currentUserEmail: String,
    strings: AppStrings,
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: AdminViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AdminViewModel(AdminRepository(db), currentUserId, currentUserEmail)
            }
        }
    )

    // Request POST_NOTIFICATIONS on Android 13+ gracefully
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val employeesState by viewModel.employeesState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val routePointsState by viewModel.routePointsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val activeAlarm by viewModel.activeLongStayAlarm.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val workspace: AdminWorkspace? = (workspaceState as? UiState.Success)?.data
    val employees: List<Employee> = (employeesState as? UiState.Success)?.data.orEmpty()
    val attendance: List<AttendanceRecord> = (attendanceState as? UiState.Success)?.data.orEmpty()
    val routePoints: List<RoutePoint> = (routePointsState as? UiState.Success)?.data.orEmpty()
    val notifications: List<AdminNotification> = (notificationsState as? UiState.Success)?.data.orEmpty()

    // Trigger Android status-bar notifications for newly arriving unread alerts
    var notifiedIds by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(notifications) {
        val unread = notifications.filter { !it.readFlag && it.id !in notifiedIds }
        if (unread.isNotEmpty()) {
            unread.take(3).forEach { notif ->
                AlarmAndNotificationHelper.postSystemNotification(
                    context = context,
                    title = notif.title,
                    body = notif.message,
                    notificationId = notif.id.hashCode()
                )
            }
            notifiedIds = notifiedIds + unread.map { it.id }
        }
    }

    val kpis = remember(employees, attendance, notifications) {
        viewModel.computeKpis(employees, attendance, notifications)
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    val destinations = remember(strings) {
        listOf(
            NavDestination(ROUTE_DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
            NavDestination(ROUTE_EMPLOYEES, strings.navEmployees, Icons.Filled.Groups, Icons.Outlined.Groups),
            NavDestination(ROUTE_LIVE_MAP, strings.navLiveMap, Icons.Filled.LocationOn, Icons.Outlined.LocationOn),
            NavDestination(ROUTE_REPORTS, strings.navReports, Icons.Filled.Assessment, Icons.Outlined.Assessment),
            NavDestination(ROUTE_ALERTS, strings.navAlerts, Icons.Filled.Notifications, Icons.Outlined.Notifications)
        )
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(ROUTE_DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val primaryError = (employeesState as? UiState.Error)?.message
        ?: (workspaceState as? UiState.Error)?.message
    val isInitialLoading = employeesState is UiState.Loading && workspaceState is UiState.Loading

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = PureWhite,
                        tonalElevation = 6.dp
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest.route == ROUTE_ALERTS && kpis.unreadAlerts > 0) {
                                                Badge(containerColor = AirtelRed, contentColor = PureWhite) {
                                                    Text(kpis.unreadAlerts.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AirtelRed,
                                    selectedTextColor = AirtelRed,
                                    indicatorColor = AirtelRedSoft
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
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
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest.route == ROUTE_ALERTS && kpis.unreadAlerts > 0) {
                                                Badge(containerColor = AirtelRed, contentColor = PureWhite) {
                                                    Text(kpis.unreadAlerts.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = AirtelRed,
                                    selectedTextColor = AirtelRed,
                                    indicatorColor = AirtelRedSoft
                                )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AnimatedVisibility(visible = activeAlarm != null) {
                        Surface(
                            color = StatusWarningAmberBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = StatusWarningAmber)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            strings.longStayAlarmTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusWarningAmber
                                        )
                                        Text(
                                            activeAlarm.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        AlarmAndNotificationHelper.stopAudibleAlarm()
                                        viewModel.dismissLongStayAlarm()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(strings.dismissAlarm)
                                }
                            }
                        }
                    }

                    when {
                        isInitialLoading -> LoadingStateView()
                        primaryError != null -> ErrorStateView(
                            message = primaryError,
                            retryLabel = strings.retry,
                            onRetry = { navigateTopLevel(ROUTE_DASHBOARD) }
                        )
                        else -> {
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_DASHBOARD,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable(ROUTE_DASHBOARD) {
                                    DashboardScreen(
                                        kpis = kpis,
                                        workspace = workspace,
                                        employees = employees,
                                        attendance = attendance,
                                        notifications = notifications,
                                        strings = strings,
                                        currentLanguage = currentLanguage,
                                        onLanguageChange = onLanguageChange,
                                        onSignOut = { signOutAdmin(credentialManager, scope) },
                                        onNavigateEmployees = { navigateTopLevel(ROUTE_EMPLOYEES) },
                                        onNavigateLiveMap = { navigateTopLevel(ROUTE_LIVE_MAP) },
                                        onNavigateReports = { navigateTopLevel(ROUTE_REPORTS) },
                                        onNavigateAlerts = { navigateTopLevel(ROUTE_ALERTS) },
                                        onSaveLongStayRule = viewModel::updateLongStayConfig,
                                        onSendAnnouncement = { t, b -> viewModel.sendAnnouncement(t, b) },
                                        onActivateEmployeeSelfie = { emp, n, m, a, p, s ->
                                            viewModel.activateEmployeeWithLiveSelfie(emp, n, m, a, p, s)
                                        },
                                        onStartDuty = { emp, lat, lng, acc, addr, selfie ->
                                            viewModel.startDuty(emp, lat, lng, acc, addr, selfie)
                                        },
                                        onPushGpsFix = { emp, att, lat, lng, acc, addr, extraSec ->
                                            viewModel.pushLiveGpsFix(emp, att, lat, lng, acc, addr, extraSec)
                                        },
                                        onEndDuty = { emp, att, lat, lng, addr, selfie ->
                                            viewModel.endDuty(emp, att, lat, lng, addr, selfie)
                                        },
                                        onReportGpsUnavailable = viewModel::reportGpsUnavailable
                                    )
                                }

                                composable(ROUTE_EMPLOYEES) {
                                    EmployeesScreen(
                                        employees = employees,
                                        nextEmployeeSeq = workspace?.nextEmployeeSeq ?: (101L + employees.size),
                                        strings = strings,
                                        onCreateEmployee = { n, m, a, p -> viewModel.createEmployee(n, m, a, p) },
                                        onUpdateEmployee = { emp, n, m, a, p -> viewModel.updateEmployeeDetails(emp, n, m, a, p) },
                                        onUpdateStatus = viewModel::setEmployeeStatus,
                                        onActivateWithLiveSelfie = { emp, n, m, a, p, s ->
                                            viewModel.activateEmployeeWithLiveSelfie(emp, n, m, a, p, s)
                                        }
                                    )
                                }

                                composable(ROUTE_LIVE_MAP) {
                                    LiveMapScreen(
                                        employees = employees,
                                        routePoints = routePoints,
                                        workspace = workspace,
                                        strings = strings
                                    )
                                }

                                composable(ROUTE_REPORTS) {
                                    ReportsScreen(
                                        employees = employees,
                                        attendance = attendance,
                                        routePoints = routePoints,
                                        strings = strings
                                    )
                                }

                                composable(ROUTE_ALERTS) {
                                    NotificationsScreen(
                                        notifications = notifications,
                                        strings = strings,
                                        onMarkRead = viewModel::markNotificationRead,
                                        onMarkAllRead = { viewModel.markAllNotificationsRead(notifications) },
                                        onSendAnnouncement = { t, b -> viewModel.sendAnnouncement(t, b) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
