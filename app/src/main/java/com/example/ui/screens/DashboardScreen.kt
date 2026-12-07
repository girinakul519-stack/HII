package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AdminNotification
import com.example.data.model.AdminWorkspace
import com.example.data.model.AttendanceRecord
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.ui.components.AnnouncementDialog
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LiveCameraSelfieDialog
import com.example.ui.components.LongStayConfigDialog
import com.example.ui.components.SelfieAvatar
import com.example.ui.theme.AirtelRed
import com.example.ui.theme.AirtelRedDark
import com.example.ui.theme.AirtelRedSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusActiveGreenBg
import com.example.ui.theme.StatusDutyBlue
import com.example.ui.theme.StatusDutyBlueBg
import com.example.ui.theme.StatusOfflineSlate
import com.example.ui.theme.StatusOfflineSlateBg
import com.example.ui.theme.StatusWarningAmber
import com.example.ui.theme.StatusWarningAmberBg
import com.example.ui.viewmodel.DashboardKpis
import com.example.util.AlarmAndNotificationHelper
import com.example.util.GeoUtils
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun DashboardScreen(
    kpis: DashboardKpis,
    workspace: AdminWorkspace?,
    employees: List<Employee>,
    attendance: List<AttendanceRecord>,
    notifications: List<AdminNotification>,
    strings: AppStrings,
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onSignOut: () -> Unit,
    onNavigateEmployees: () -> Unit,
    onNavigateLiveMap: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateAlerts: () -> Unit,
    onSaveLongStayRule: (Long, Long) -> Unit,
    onSendAnnouncement: (String, String) -> Unit,
    onActivateEmployeeSelfie: (Employee, String, String, String, String, String) -> Unit,
    onStartDuty: (Employee, Double, Double, Double, String, String) -> Unit,
    onPushGpsFix: (Employee, AttendanceRecord, Double, Double, Double, String, Long) -> Unit,
    onEndDuty: (Employee, AttendanceRecord, Double, Double, String, String) -> Unit,
    onReportGpsUnavailable: (Employee, String) -> Unit
) {
    var showLongStayDialog by remember { mutableStateOf(false) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }
    var showSelfActivationDialog by remember { mutableStateOf(false) }
    var showDutyTerminalDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                // Hero Distributor Command Header
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_distributor_banner_1796649983447),
                            contentDescription = "NAKUL Airtel Distributor Header",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            AirtelRedDark.copy(alpha = 0.92f),
                                            AirtelRed.copy(alpha = 0.80f)
                                        )
                                    )
                                )
                        )
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.brandTagline,
                                        color = PureWhite.copy(alpha = 0.88f),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = strings.appTitle,
                                        color = PureWhite,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        color = PureWhite.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(50.dp)
                                    ) {
                                        Text(
                                            text = strings.ownerBadge,
                                            color = PureWhite,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilterChip(
                                        selected = true,
                                        onClick = {
                                            val next = if (currentLanguage == AppLanguage.ENGLISH) {
                                                AppLanguage.BENGALI
                                            } else {
                                                AppLanguage.ENGLISH
                                            }
                                            onLanguageChange(next)
                                        },
                                        label = {
                                            Text(
                                                if (currentLanguage == AppLanguage.ENGLISH) "বাংলা" else "EN",
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Translate,
                                                contentDescription = "Switch Language",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PureWhite,
                                            selectedLabelColor = AirtelRed,
                                            selectedLeadingIconColor = AirtelRed
                                        ),
                                        modifier = Modifier.testTag("dashboard_language_toggle")
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = onSignOut,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(PureWhite.copy(alpha = 0.18f))
                                            .testTag("sign_out_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = strings.signOut,
                                            tint = PureWhite
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                // 4 Primary KPI Cards
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiMetricCard(
                            title = strings.totalRpBoys,
                            value = kpis.totalRpBoys.toString(),
                            icon = Icons.Default.Groups,
                            accentColor = AirtelRed,
                            containerColor = AirtelRedSoft,
                            onClick = onNavigateEmployees,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = strings.activeEmployees,
                            value = kpis.activeEmployees.toString(),
                            icon = Icons.Default.CheckCircle,
                            accentColor = StatusActiveGreen,
                            containerColor = StatusActiveGreenBg,
                            onClick = onNavigateEmployees,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiMetricCard(
                            title = strings.onDutyNow,
                            value = kpis.onDutyNow.toString(),
                            icon = Icons.Default.MyLocation,
                            accentColor = StatusDutyBlue,
                            containerColor = StatusDutyBlueBg,
                            onClick = onNavigateLiveMap,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = strings.offlineEmployees,
                            value = kpis.offlineEmployees.toString(),
                            icon = Icons.Default.PersonOff,
                            accentColor = StatusOfflineSlate,
                            containerColor = StatusOfflineSlateBg,
                            onClick = onNavigateEmployees,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                // 4 Main Shortcut Action Cards (Daily Attendance, Live GPS, Notifications, Daily Work Reports)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionButtonCard(
                            title = strings.dailyAttendance,
                            subtitle = "${kpis.todayAttendanceCount} today",
                            icon = Icons.Default.EventAvailable,
                            onClick = onNavigateReports,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_daily_attendance")
                        )
                        QuickActionButtonCard(
                            title = strings.liveGpsTracking,
                            subtitle = "${kpis.onDutyNow} live",
                            icon = Icons.Default.LocationOn,
                            onClick = onNavigateLiveMap,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_live_gps")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionButtonCard(
                            title = strings.notificationsTitle,
                            subtitle = "${kpis.unreadAlerts} unread",
                            icon = Icons.Default.NotificationsActive,
                            badgeCount = kpis.unreadAlerts,
                            onClick = onNavigateAlerts,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_notifications")
                        )
                        QuickActionButtonCard(
                            title = strings.dailyWorkReports,
                            subtitle = "PDF & Excel",
                            icon = Icons.Default.Assessment,
                            onClick = onNavigateReports,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_reports")
                        )
                    }
                }
            }

            item {
                // Large Action Buttons: Live Selfie Auto-Activation & Duty Check-In/Out Terminal
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showSelfActivationDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("open_selfie_activation_button")
                        ) {
                            Icon(Icons.Default.FaceRetouchingNatural, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.employeeSelfActivation, style = MaterialTheme.typography.titleMedium)
                        }

                        OutlinedButton(
                            onClick = { showDutyTerminalDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("open_duty_terminal_button")
                        ) {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = AirtelRed)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.dutyTerminal, color = AirtelRed, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }

            item {
                // Long Stay Rule Configuration + Broadcast Announcement Card
                val mins = workspace?.longStayMinutes ?: 5L
                val radius = workspace?.longStayRadiusMeters ?: 100L
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StatusWarningAmberBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = StatusWarningAmber)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.longStayRuleTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.longStayRuleSummary.format(mins, radius),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showLongStayDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("configure_long_stay_button")
                            ) {
                                Text(strings.configureRule, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { showAnnouncementDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_announcement_button")
                            ) {
                                Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.broadcastAnnouncement, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLongStayDialog) {
        LongStayConfigDialog(
            initialMinutes = workspace?.longStayMinutes ?: 5L,
            initialRadiusMeters = workspace?.longStayRadiusMeters ?: 100L,
            strings = strings,
            onDismiss = { showLongStayDialog = false },
            onSave = { mins, radius ->
                onSaveLongStayRule(mins, radius)
                showLongStayDialog = false
            }
        )
    }

    if (showAnnouncementDialog) {
        AnnouncementDialog(
            strings = strings,
            onDismiss = { showAnnouncementDialog = false },
            onSend = { title, body ->
                onSendAnnouncement(title, body)
                showAnnouncementDialog = false
            }
        )
    }

    if (showSelfActivationDialog) {
        LiveSelfieActivationDialog(
            employees = employees,
            strings = strings,
            onDismiss = { showSelfActivationDialog = false },
            onSubmit = { emp, name, mobile, area, pwd, selfie ->
                onActivateEmployeeSelfie(emp, name, mobile, area, pwd, selfie)
                showSelfActivationDialog = false
            }
        )
    }

    if (showDutyTerminalDialog) {
        DutyCheckInOutDialog(
            employees = employees,
            attendance = attendance,
            strings = strings,
            onDismiss = { showDutyTerminalDialog = false },
            onStartDuty = onStartDuty,
            onPushGpsFix = onPushGpsFix,
            onEndDuty = onEndDuty,
            onReportGpsUnavailable = onReportGpsUnavailable
        )
    }
}

@Composable
private fun QuickActionButtonCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BadgedBox(
                badge = {
                    if (badgeCount > 0) {
                        Badge(containerColor = AirtelRed, contentColor = PureWhite) {
                            Text(badgeCount.toString())
                        }
                    }
                }
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AirtelRedSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = AirtelRed)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSelfieActivationDialog(
    employees: List<Employee>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSubmit: (Employee, String, String, String, String, String) -> Unit
) {
    BackHandler(onBack = onDismiss)
    var expanded by remember { mutableStateOf(false) }
    var selectedEmployee by remember {
        mutableStateOf(employees.firstOrNull { it.parsedStatus == EmployeeStatus.PENDING } ?: employees.firstOrNull())
    }
    var name by remember(selectedEmployee) { mutableStateOf(selectedEmployee?.name.orEmpty()) }
    var mobile by remember(selectedEmployee) { mutableStateOf(selectedEmployee?.mobile.orEmpty()) }
    var area by remember(selectedEmployee) { mutableStateOf(selectedEmployee?.workingArea.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var capturedSelfieBase64 by remember { mutableStateOf<String?>(null) }
    var showCamera by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.liveSelfieTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.liveSelfieSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (employees.isEmpty()) {
                    Text(strings.noEmployeesYet, style = MaterialTheme.typography.bodyMedium, color = AirtelRed)
                } else {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedEmployee?.let { "${it.employeeCode} • ${it.name}" }.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("RP Boy Account") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            employees.forEach { emp ->
                                DropdownMenuItem(
                                    text = { Text("${emp.employeeCode} • ${emp.name} (${emp.status})") },
                                    onClick = {
                                        selectedEmployee = emp
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.fullName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text(strings.mobileNumber) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = area,
                        onValueChange = { area = it },
                        label = { Text(strings.workingArea) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("${strings.passwordPin} (optional if unchanged)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SelfieAvatar(
                            base64 = capturedSelfieBase64,
                            contentDescription = "Live Captured Selfie",
                            sizeDp = 56
                        )
                        Button(
                            onClick = { showCamera = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_live_camera_activation_button")
                        ) {
                            Text(
                                if (capturedSelfieBase64 == null) strings.captureLiveSelfie
                                else strings.retakeSelfie
                            )
                        }
                    }
                    Text(
                        text = strings.galleryDisabledNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = AirtelRed
                    )
                }
            }
        },
        confirmButton = {
            val target = selectedEmployee
            Button(
                onClick = {
                    if (target != null && capturedSelfieBase64 != null) {
                        onSubmit(target, name, mobile, area, password, capturedSelfieBase64!!)
                    }
                },
                enabled = target != null &&
                    name.trim().length >= 2 &&
                    mobile.trim().length >= 6 &&
                    area.trim().length >= 2 &&
                    !capturedSelfieBase64.isNullOrBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = StatusActiveGreen),
                modifier = Modifier.testTag("submit_selfie_activation_button")
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.submitAndActivate)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

    if (showCamera) {
        LiveCameraSelfieDialog(
            title = strings.liveSelfieTitle,
            strings = strings,
            onCapturedBase64 = { encoded ->
                capturedSelfieBase64 = encoded
                showCamera = false
            },
            onDismiss = { showCamera = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DutyCheckInOutDialog(
    employees: List<Employee>,
    attendance: List<AttendanceRecord>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onStartDuty: (Employee, Double, Double, Double, String, String) -> Unit,
    onPushGpsFix: (Employee, AttendanceRecord, Double, Double, Double, String, Long) -> Unit,
    onEndDuty: (Employee, AttendanceRecord, Double, Double, String, String) -> Unit,
    onReportGpsUnavailable: (Employee, String) -> Unit
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fusedClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPerm = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    val activeEmployees = remember(employees) {
        employees.filter { it.parsedStatus == EmployeeStatus.ACTIVE }
    }
    var expanded by remember { mutableStateOf(false) }
    var selectedEmployee by remember(activeEmployees) { mutableStateOf(activeEmployees.firstOrNull()) }
    var capturedSelfieBase64 by remember { mutableStateOf<String?>(null) }
    var showCamera by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val activeShift = selectedEmployee?.let { emp ->
        attendance.firstOrNull { it.employeeId == emp.id && it.status == "ON_DUTY" }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentFix(): Triple<Double, Double, Double>? {
        if (!hasLocationPerm) return null
        return try {
            val loc = fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
                ?: fusedClient.lastLocation.await()
            loc?.let { Triple(it.latitude, it.longitude, it.accuracy.toDouble().coerceAtLeast(3.0)) }
        } catch (_: Exception) {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.dutyTerminal, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeEmployees.isEmpty()) {
                    Text(
                        "No ACTIVE employees yet. Create an employee and complete Live Selfie Activation first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AirtelRed
                    )
                } else {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedEmployee?.let {
                                "${it.employeeCode} • ${it.name} ${if (it.onDuty) "(ON DUTY)" else ""}"
                            }.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Active RP Boy") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            activeEmployees.forEach { emp ->
                                DropdownMenuItem(
                                    text = { Text("${emp.employeeCode} • ${emp.name}") },
                                    onClick = {
                                        selectedEmployee = emp
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (!hasLocationPerm) {
                        Button(
                            onClick = {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusDutyBlue),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enable Device GPS Permission")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelfieAvatar(
                            base64 = capturedSelfieBase64,
                            contentDescription = "Duty Selfie",
                            sizeDp = 50
                        )
                        OutlinedButton(
                            onClick = { showCamera = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (capturedSelfieBase64 == null) strings.captureLiveSelfie else strings.retakeSelfie)
                        }
                    }

                    val emp = selectedEmployee
                    if (emp != null) {
                        if (activeShift == null) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val fix = fetchCurrentFix()
                                        if (fix == null) {
                                            statusText = "GPS unavailable — notification sent to Admin."
                                            onReportGpsUnavailable(emp, "GPS signal unavailable on duty start.")
                                        } else {
                                            val addr = GeoUtils.resolveAddress(context, fix.first, fix.second)
                                            onStartDuty(emp, fix.first, fix.second, fix.third, addr, capturedSelfieBase64!!)
                                            capturedSelfieBase64 = null
                                            statusText = "Duty started at $addr"
                                        }
                                    }
                                },
                                enabled = !capturedSelfieBase64.isNullOrBlank() && hasLocationPerm,
                                colors = ButtonDefaults.buttonColors(containerColor = StatusActiveGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("duty_start_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.startDutyWithSelfie)
                            }
                        } else {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val fix = fetchCurrentFix()
                                        if (fix == null) {
                                            statusText = "GPS signal lost — logged GPS Unavailable alert."
                                            onReportGpsUnavailable(emp, "GPS signal unavailable during active duty.")
                                        } else {
                                            val addr = GeoUtils.resolveAddress(context, fix.first, fix.second)
                                            onPushGpsFix(emp, activeShift, fix.first, fix.second, fix.third, addr, 0L)
                                            statusText = "GPS updated: $addr (±${fix.third.toInt()}m)"
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusDutyBlue),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Log Live GPS Breadcrumb")
                            }

                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val fix = fetchCurrentFix() ?: Triple(
                                            emp.lastLat ?: 22.5726,
                                            emp.lastLng ?: 88.3639,
                                            10.0
                                        )
                                        val addr = GeoUtils.resolveAddress(context, fix.first, fix.second)
                                        onPushGpsFix(emp, activeShift, fix.first, fix.second, fix.third, addr, 320L)
                                        AlarmAndNotificationHelper.triggerAudibleLongStayAlarm(context)
                                        statusText = "Geofence stationary check sent (>5m within 100m)"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = StatusWarningAmber)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.simulateGpsStopAlert, color = StatusWarningAmber)
                            }

                            Button(
                                onClick = {
                                    scope.launch {
                                        val fix = fetchCurrentFix() ?: Triple(
                                            emp.lastLat ?: 22.5726,
                                            emp.lastLng ?: 88.3639,
                                            10.0
                                        )
                                        val addr = GeoUtils.resolveAddress(context, fix.first, fix.second)
                                        onEndDuty(emp, activeShift, fix.first, fix.second, addr, capturedSelfieBase64!!)
                                        capturedSelfieBase64 = null
                                        statusText = "Duty ended at $addr"
                                    }
                                },
                                enabled = !capturedSelfieBase64.isNullOrBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("duty_end_button")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.endDutyWithSelfie)
                            }
                        }
                    }

                    if (statusText != null) {
                        Text(
                            text = statusText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusDutyBlue
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )

    if (showCamera) {
        LiveCameraSelfieDialog(
            title = if (activeShift == null) strings.dutyStartSelfie else strings.dutyEndSelfie,
            strings = strings,
            onCapturedBase64 = { encoded ->
                capturedSelfieBase64 = encoded
                showCamera = false
            },
            onDismiss = { showCamera = false }
        )
    }
}
