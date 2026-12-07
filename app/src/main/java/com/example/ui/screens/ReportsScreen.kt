package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.RoutePoint
import com.example.i18n.AppStrings
import com.example.ui.components.SelfieAvatar
import com.example.ui.components.SelfiePreviewDialog
import com.example.ui.theme.AirtelRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusActiveGreenBg
import com.example.ui.theme.StatusDutyBlue
import com.example.ui.theme.StatusDutyBlueBg
import com.example.ui.theme.StatusWarningAmber
import com.example.ui.theme.StatusWarningAmberBg
import com.example.util.GeoUtils
import com.example.util.ReportExportPayload
import com.example.util.ReportExporter
import com.example.util.TimeUtils
import kotlin.math.roundToLong

private enum class ReportTab {
    ATTENDANCE,
    DAILY,
    WEEKLY,
    MONTHLY,
    ROUTES,
    STOPS,
    PERFORMANCE
}

@Composable
fun ReportsScreen(
    employees: List<Employee>,
    attendance: List<AttendanceRecord>,
    routePoints: List<RoutePoint>,
    strings: AppStrings
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(ReportTab.ATTENDANCE) }
    var selfiePreview by remember { mutableStateOf<Pair<String, String?>?>(null) }

    val todayKey = remember { TimeUtils.todayDateKey() }
    val weekStartKey = remember { TimeUtils.dateKeyDaysAgo(7) }
    val monthPrefix = remember(todayKey) { todayKey.take(7) }

    val exportPayload = remember(selectedTab, employees, attendance, routePoints, todayKey) {
        buildExportPayload(selectedTab, employees, attendance, routePoints, todayKey, weekStartKey, monthPrefix)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Export PDF & Excel Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        ReportExporter.exportPdfAndShare(context, exportPayload)
                            .onFailure {
                                Toast.makeText(context, it.localizedMessage ?: "PDF export failed", Toast.LENGTH_SHORT).show()
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.exportPdf)
                }
                OutlinedButton(
                    onClick = {
                        ReportExporter.exportExcelAndShare(context, exportPayload)
                            .onFailure {
                                Toast.makeText(context, it.localizedMessage ?: "Excel export failed", Toast.LENGTH_SHORT).show()
                            }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("export_excel_button")
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, tint = StatusActiveGreen)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.exportExcel, color = StatusActiveGreen)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val tabs = listOf(
                ReportTab.ATTENDANCE to strings.attendanceTab,
                ReportTab.DAILY to strings.dailyReportTab,
                ReportTab.WEEKLY to strings.weeklyReportTab,
                ReportTab.MONTHLY to strings.monthlyReportTab,
                ReportTab.ROUTES to strings.routeHistoryTab,
                ReportTab.STOPS to strings.stopDurationTab,
                ReportTab.PERFORMANCE to strings.performanceTab
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs) { (tab, label) ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AirtelRed,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    ReportTab.ATTENDANCE, ReportTab.DAILY -> {
                        val list = if (selectedTab == ReportTab.DAILY) {
                            attendance.filter { it.dateKey == todayKey }
                        } else attendance
                        if (list.isEmpty()) {
                            item { EmptyReportCard(strings.noDataAvailable) }
                        } else {
                            items(list, key = { it.id }) { record ->
                                AttendanceDetailCard(
                                    record = record,
                                    strings = strings,
                                    onViewStartSelfie = {
                                        selfiePreview = "${record.employeeCode} • ${strings.dutyStartSelfie}" to record.startSelfieBase64
                                    },
                                    onViewEndSelfie = {
                                        selfiePreview = "${record.employeeCode} • ${strings.dutyEndSelfie}" to record.endSelfieBase64
                                    }
                                )
                            }
                        }
                    }

                    ReportTab.WEEKLY, ReportTab.MONTHLY -> {
                        val filtered = if (selectedTab == ReportTab.WEEKLY) {
                            attendance.filter { it.dateKey >= weekStartKey }
                        } else {
                            attendance.filter { it.dateKey.startsWith(monthPrefix) }
                        }
                        if (filtered.isEmpty()) {
                            item { EmptyReportCard(strings.noDataAvailable) }
                        } else {
                            val grouped = filtered.groupBy { it.employeeCode to it.employeeName }
                            items(grouped.entries.toList()) { (keyPair, records) ->
                                val totalHrs = records.sumOf { it.totalHours }
                                val totalStops = records.sumOf { it.stopCount }
                                val totalLongStays = records.sumOf { it.longStayCount }
                                SummaryMetricCard(
                                    title = "${keyPair.first} • ${keyPair.second}",
                                    subtitle = "${records.size} shifts • ${TimeUtils.formatHours(totalHrs)}",
                                    badge = "Stops: $totalStops | Long Stay: $totalLongStays"
                                )
                            }
                        }
                    }

                    ReportTab.ROUTES -> {
                        val grouped = routePoints.groupBy { it.employeeCode to it.dateKey }
                        if (grouped.isEmpty()) {
                            item { EmptyReportCard(strings.noDataAvailable) }
                        } else {
                            items(grouped.entries.toList()) { (keyPair, pts) ->
                                val distMeters = computeTotalDistanceMeters(pts)
                                SummaryMetricCard(
                                    title = "${keyPair.first} • ${keyPair.second}",
                                    subtitle = "${pts.size} GPS points • ${"%.2f".format(distMeters / 1000.0)} km covered",
                                    badge = pts.lastOrNull()?.address ?: "--"
                                )
                            }
                        }
                    }

                    ReportTab.STOPS -> {
                        val stops = routePoints.filter { it.stayDurationSec >= 60L || it.longStayTriggered }
                        if (stops.isEmpty()) {
                            item { EmptyReportCard(strings.noDataAvailable) }
                        } else {
                            items(stops, key = { it.id }) { pt ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Timer,
                                            contentDescription = null,
                                            tint = if (pt.longStayTriggered) AirtelRed else StatusWarningAmber
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${pt.employeeCode} • ${pt.employeeName}",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                pt.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = if (pt.longStayTriggered) StatusWarningAmberBg else StatusDutyBlueBg,
                                            shape = RoundedCornerShape(50.dp)
                                        ) {
                                            Text(
                                                text = TimeUtils.formatDurationSeconds(pt.stayDurationSec),
                                                color = if (pt.longStayTriggered) StatusWarningAmber else StatusDutyBlue,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ReportTab.PERFORMANCE -> {
                        if (employees.isEmpty()) {
                            item { EmptyReportCard(strings.noDataAvailable) }
                        } else {
                            items(employees, key = { it.id }) { emp ->
                                val empAtt = attendance.filter { it.employeeId == emp.id }
                                val empPts = routePoints.filter { it.employeeId == emp.id }
                                val km = computeTotalDistanceMeters(empPts) / 1000.0
                                val longStays = empAtt.sumOf { it.longStayCount }
                                SummaryMetricCard(
                                    title = "${emp.employeeCode} • ${emp.name}",
                                    subtitle = "Shifts: ${empAtt.size} | Hours: ${TimeUtils.formatHours(emp.totalDutyHours)} | Distance: ${"%.2f".format(km)} km",
                                    badge = "Long Stay Alerts: $longStays"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selfiePreview?.let { (title, base64) ->
        SelfiePreviewDialog(
            title = title,
            base64 = base64,
            strings = strings,
            onDismiss = { selfiePreview = null }
        )
    }
}

@Composable
private fun AttendanceDetailCard(
    record: AttendanceRecord,
    strings: AppStrings,
    onViewStartSelfie: () -> Unit,
    onViewEndSelfie: () -> Unit
) {
    val isCompleted = record.parsedStatus == AttendanceStatus.COMPLETED
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${record.employeeCode} • ${record.employeeName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = record.dateKey,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (isCompleted) StatusActiveGreenBg else StatusDutyBlueBg,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = "${strings.totalHours}: ${TimeUtils.formatHours(record.totalHours)}",
                        color = if (isCompleted) StatusActiveGreen else StatusDutyBlue,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SelfieAvatar(
                        base64 = record.startSelfieBase64,
                        contentDescription = strings.dutyStartSelfie,
                        accentColor = StatusActiveGreen,
                        sizeDp = 58,
                        onClick = onViewStartSelfie
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(strings.dutyStartSelfie, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(TimeUtils.formatTime(record.startTimeMs), style = MaterialTheme.typography.labelSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = StatusActiveGreen, modifier = Modifier.size(12.dp))
                        Text(record.startAddress, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SelfieAvatar(
                        base64 = record.endSelfieBase64,
                        contentDescription = strings.dutyEndSelfie,
                        accentColor = AirtelRed,
                        sizeDp = 58,
                        onClick = onViewEndSelfie
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(strings.dutyEndSelfie, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = record.endTimeMs?.let { TimeUtils.formatTime(it) } ?: "Active",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = AirtelRed, modifier = Modifier.size(12.dp))
                        Text(record.endAddress ?: "--", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    subtitle: String,
    badge: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))
            Surface(color = StatusDutyBlueBg, shape = RoundedCornerShape(50.dp)) {
                Text(
                    badge,
                    color = StatusDutyBlue,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyReportCard(message: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}

private fun computeTotalDistanceMeters(points: List<RoutePoint>): Double {
    if (points.size < 2) return 0.0
    var sum = 0.0
    for (i in 1 until points.size) {
        sum += GeoUtils.haversineMeters(
            points[i - 1].lat, points[i - 1].lng,
            points[i].lat, points[i].lng
        )
    }
    return sum
}

private fun buildExportPayload(
    tab: ReportTab,
    employees: List<Employee>,
    attendance: List<AttendanceRecord>,
    routePoints: List<RoutePoint>,
    todayKey: String,
    weekStartKey: String,
    monthPrefix: String
): ReportExportPayload {
    return when (tab) {
        ReportTab.ATTENDANCE, ReportTab.DAILY -> {
            val rows = (if (tab == ReportTab.DAILY) attendance.filter { it.dateKey == todayKey } else attendance)
                .map {
                    listOf(
                        it.employeeCode,
                        it.employeeName,
                        it.dateKey,
                        TimeUtils.formatTime(it.startTimeMs),
                        it.endTimeMs?.let { end -> TimeUtils.formatTime(end) } ?: "On Duty",
                        "${((it.totalHours * 100.0).roundToLong() / 100.0)}"
                    )
                }
            ReportExportPayload(
                fileBaseName = "nakul_attendance_$todayKey",
                title = "Attendance Report",
                subtitle = "Date: $todayKey | Total Shifts: ${rows.size}",
                headers = listOf("Emp ID", "Name", "Date", "Start", "End", "Hours"),
                rows = rows
            )
        }
        ReportTab.WEEKLY, ReportTab.MONTHLY -> {
            val filtered = if (tab == ReportTab.WEEKLY) {
                attendance.filter { it.dateKey >= weekStartKey }
            } else attendance.filter { it.dateKey.startsWith(monthPrefix) }
            val rows = filtered.groupBy { it.employeeCode to it.employeeName }.map { (k, recs) ->
                listOf(
                    k.first,
                    k.second,
                    recs.size.toString(),
                    TimeUtils.formatHours(recs.sumOf { it.totalHours }),
                    recs.sumOf { it.longStayCount }.toString()
                )
            }
            ReportExportPayload(
                fileBaseName = "nakul_${tab.name.lowercase()}_$todayKey",
                title = "${tab.name} Summary Report",
                subtitle = "Generated: $todayKey",
                headers = listOf("Emp ID", "Name", "Shifts", "Total Hours", "Long Stays"),
                rows = rows
            )
        }
        ReportTab.ROUTES -> {
            val rows = routePoints.groupBy { it.employeeCode to it.dateKey }.map { (k, pts) ->
                val km = computeTotalDistanceMeters(pts) / 1000.0
                listOf(k.first, k.second, pts.size.toString(), "%.2f km".format(km), pts.lastOrNull()?.address ?: "--")
            }
            ReportExportPayload(
                fileBaseName = "nakul_routes_$todayKey",
                title = "Route History Report",
                subtitle = "Generated: $todayKey",
                headers = listOf("Emp ID", "Date", "GPS Pts", "Distance", "Last Area"),
                rows = rows
            )
        }
        ReportTab.STOPS -> {
            val rows = routePoints.filter { it.stayDurationSec >= 60L || it.longStayTriggered }.map {
                listOf(
                    it.employeeCode,
                    it.employeeName,
                    it.dateKey,
                    TimeUtils.formatDurationSeconds(it.stayDurationSec),
                    it.address
                )
            }
            ReportExportPayload(
                fileBaseName = "nakul_stops_$todayKey",
                title = "Stop Duration Report",
                subtitle = "Generated: $todayKey",
                headers = listOf("Emp ID", "Name", "Date", "Stay Time", "Address"),
                rows = rows
            )
        }
        ReportTab.PERFORMANCE -> {
            val rows = employees.map { emp ->
                val empAtt = attendance.filter { it.employeeId == emp.id }
                val km = computeTotalDistanceMeters(routePoints.filter { it.employeeId == emp.id }) / 1000.0
                listOf(
                    emp.employeeCode,
                    emp.name,
                    emp.workingArea,
                    empAtt.size.toString(),
                    TimeUtils.formatHours(emp.totalDutyHours),
                    "%.2f km".format(km)
                )
            }
            ReportExportPayload(
                fileBaseName = "nakul_performance_$todayKey",
                title = "Employee Performance",
                subtitle = "Generated: $todayKey",
                headers = listOf("Emp ID", "Name", "Area", "Shifts", "Hours", "Distance"),
                rows = rows
            )
        }
    }
}
