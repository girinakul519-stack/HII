package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AdminWorkspace
import com.example.data.model.Employee
import com.example.data.model.RoutePoint
import com.example.i18n.AppStrings
import com.example.ui.components.parseHexColor
import com.example.ui.theme.AirtelRed
import com.example.ui.theme.AirtelRedSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusActiveGreenBg
import com.example.ui.theme.StatusDutyBlue
import com.example.ui.theme.StatusDutyBlueBg
import com.example.util.TimeUtils
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState

@Composable
fun LiveMapScreen(
    employees: List<Employee>,
    routePoints: List<RoutePoint>,
    workspace: AdminWorkspace?,
    strings: AppStrings
) {
    var searchIdQuery by remember { mutableStateOf("") }
    var selectedEmployeeId by remember { mutableStateOf<String?>(null) }
    var selectedDateMode by remember { mutableStateOf("TODAY") } // TODAY, YESTERDAY, ALL

    val todayKey = remember { TimeUtils.todayDateKey() }
    val yesterdayKey = remember { TimeUtils.dateKeyDaysAgo(1) }

    val matchingEmployees = remember(employees, searchIdQuery) {
        val q = searchIdQuery.trim().lowercase()
        employees.filter { emp ->
            q.isEmpty() ||
                emp.employeeCode.lowercase().contains(q) ||
                emp.name.lowercase().contains(q)
        }
    }

    val activeDutyEmployees = remember(matchingEmployees) {
        matchingEmployees.filter { it.onDuty }
    }

    val visiblePoints = remember(routePoints, selectedEmployeeId, selectedDateMode, todayKey, yesterdayKey) {
        routePoints.filter { pt ->
            val matchEmp = selectedEmployeeId == null || pt.employeeId == selectedEmployeeId
            val matchDate = when (selectedDateMode) {
                "TODAY" -> pt.dateKey == todayKey
                "YESTERDAY" -> pt.dateKey == yesterdayKey
                else -> true
            }
            matchEmp && matchDate
        }
    }

    val hasValidMapsKey = remember {
        val key = BuildConfig.MAPS_API_KEY
        key.isNotBlank() && !key.startsWith("YOUR_")
    }

    val radiusMeters = (workspace?.longStayRadiusMeters ?: 100L).toDouble()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchIdQuery,
                    onValueChange = { searchIdQuery = it },
                    placeholder = { Text(strings.searchByEmployeeId) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_search_id_input")
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedDateMode == "TODAY",
                        onClick = { selectedDateMode = "TODAY" },
                        label = { Text(strings.todayRoute) },
                        leadingIcon = { Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AirtelRed,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite
                        )
                    )
                    FilterChip(
                        selected = selectedDateMode == "YESTERDAY",
                        onClick = { selectedDateMode = "YESTERDAY" },
                        label = { Text("Yesterday") },
                        leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AirtelRed,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite
                        )
                    )
                    FilterChip(
                        selected = selectedDateMode == "ALL",
                        onClick = { selectedDateMode = "ALL" },
                        label = { Text(strings.historicalRoute) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AirtelRed,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }

            item {
                // Employee Route Filter Pills (with permanent unique colors)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedEmployeeId == null,
                            onClick = { selectedEmployeeId = null },
                            label = { Text("All On Duty (${activeDutyEmployees.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AirtelRed,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                    items(matchingEmployees, key = { it.id }) { emp ->
                        val color = parseHexColor(emp.routeColorHex)
                        FilterChip(
                            selected = selectedEmployeeId == emp.id,
                            onClick = {
                                selectedEmployeeId = if (selectedEmployeeId == emp.id) null else emp.id
                            },
                            label = { Text(emp.employeeCode) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = color.copy(alpha = 0.16f),
                                selectedLabelColor = color
                            )
                        )
                    }
                }
            }

            item {
                // Map Canvas Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                        ) {
                            val centerLatLng = remember(activeDutyEmployees, visiblePoints) {
                                val firstDuty = activeDutyEmployees.firstOrNull { it.lastLat != null && it.lastLng != null }
                                val firstPt = visiblePoints.lastOrNull()
                                when {
                                    firstDuty != null -> LatLng(firstDuty.lastLat!!, firstDuty.lastLng!!)
                                    firstPt != null -> LatLng(firstPt.lat, firstPt.lng)
                                    else -> LatLng(22.5726, 88.3639)
                                }
                            }

                            if (hasValidMapsKey) {
                                val cameraState = rememberCameraPositionState {
                                    position = CameraPosition.fromLatLngZoom(centerLatLng, 14f)
                                }
                                GoogleMap(
                                    modifier = Modifier.fillMaxSize(),
                                    cameraPositionState = cameraState
                                ) {
                                    val pointsByEmp = visiblePoints.groupBy { it.employeeId }
                                    pointsByEmp.forEach { (empId, pts) ->
                                        val emp = employees.firstOrNull { it.id == empId }
                                        val color = parseHexColor(emp?.routeColorHex ?: "#D91E2A")
                                        val latLngs = pts.map { LatLng(it.lat, it.lng) }
                                        if (latLngs.size >= 2) {
                                            Polyline(
                                                points = latLngs,
                                                color = color,
                                                width = 10f
                                            )
                                        }
                                    }

                                    activeDutyEmployees
                                        .filter { selectedEmployeeId == null || it.id == selectedEmployeeId }
                                        .forEach { emp ->
                                            val lat = emp.lastLat
                                            val lng = emp.lastLng
                                            if (lat != null && lng != null) {
                                                val pos = LatLng(lat, lng)
                                                val color = parseHexColor(emp.routeColorHex)
                                                Marker(
                                                    state = MarkerState(position = pos),
                                                    title = "${emp.employeeCode} • ${emp.name}",
                                                    snippet = "±${emp.lastAccuracyMeters?.toInt() ?: 0}m • ${emp.lastAddress.orEmpty()}"
                                                )
                                                Circle(
                                                    center = pos,
                                                    radius = radiusMeters,
                                                    strokeColor = color,
                                                    fillColor = color.copy(alpha = 0.14f),
                                                    strokeWidth = 3f
                                                )
                                            }
                                        }
                                }
                            } else {
                                // Interactive Vector Radar Map fallback when MAPS_API_KEY isn't provided yet
                                VectorLiveTerritoryMap(
                                    activeEmployees = activeDutyEmployees.filter {
                                        selectedEmployeeId == null || it.id == selectedEmployeeId
                                    },
                                    routePoints = visiblePoints,
                                    allEmployees = employees
                                )
                            }

                            Surface(
                                color = PureWhite.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.GpsFixed,
                                        contentDescription = null,
                                        tint = StatusActiveGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.trackingOnlyActiveDuty,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (!hasValidMapsKey) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AirtelRedSoft)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = AirtelRed, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.mapsKeyNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AirtelRed
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "${strings.allOnDutyMap} (${activeDutyEmployees.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (activeDutyEmployees.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No RP Boys currently on duty. Start a shift from Dashboard -> Duty Check-In/Out to stream live GPS coordinates.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(activeDutyEmployees, key = { it.id }) { emp ->
                    val routeColor = parseHexColor(emp.routeColorHex)
                    val empRouteCount = visiblePoints.count { it.employeeId == emp.id }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (selectedEmployeeId == emp.id) 2.dp else 1.dp,
                                color = if (selectedEmployeeId == emp.id) routeColor else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                selectedEmployeeId = if (selectedEmployeeId == emp.id) null else emp.id
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(routeColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${emp.employeeCode} • ${emp.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(color = StatusActiveGreenBg, shape = RoundedCornerShape(50.dp)) {
                                    Text(
                                        text = "$empRouteCount pts",
                                        color = StatusActiveGreen,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = AirtelRed, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = emp.lastAddress ?: "Awaiting GPS fix...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val updatedMs = emp.lastLocationAt?.toDate()?.time ?: 0L
                                Text(
                                    text = "${strings.lastUpdate}: ${TimeUtils.formatTime(updatedMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(color = StatusDutyBlueBg, shape = RoundedCornerShape(50.dp)) {
                                    Text(
                                        text = "${strings.gpsAccuracy}: ±${emp.lastAccuracyMeters?.toInt() ?: 0}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusDutyBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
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

@Composable
private fun VectorLiveTerritoryMap(
    activeEmployees: List<Employee>,
    routePoints: List<RoutePoint>,
    allEmployees: List<Employee>
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9F2F3))
    ) {
        val w = size.width
        val h = size.height

        // Subtle topographic street grid
        val gridStep = 44f
        var x = 0f
        while (x < w) {
            drawLine(Color(0xFFEEDCDD), Offset(x, 0f), Offset(x, h), strokeWidth = 1.5f)
            x += gridStep
        }
        var y = 0f
        while (y < h) {
            drawLine(Color(0xFFEEDCDD), Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
            y += gridStep
        }

        // Normalize all coordinates into the canvas bounds
        val allCoords = buildList {
            routePoints.forEach { add(it.lat to it.lng) }
            activeEmployees.forEach { emp ->
                val lat = emp.lastLat
                val lng = emp.lastLng
                if (lat != null && lng != null) add(lat to lng)
            }
        }
        if (allCoords.isEmpty()) {
            drawCircle(
                color = AirtelRed.copy(alpha = 0.12f),
                radius = 60f,
                center = Offset(w / 2f, h / 2f)
            )
            drawCircle(
                color = AirtelRed.copy(alpha = 0.35f),
                radius = 60f,
                center = Offset(w / 2f, h / 2f),
                style = Stroke(width = 2.5f)
            )
            return@Canvas
        }

        val minLat = allCoords.minOf { it.first }
        val maxLat = allCoords.maxOf { it.first }
        val minLng = allCoords.minOf { it.second }
        val maxLng = allCoords.maxOf { it.second }
        val pad = 64f
        val latSpan = (maxLat - minLat).coerceAtLeast(0.002)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.002)

        fun toOffset(lat: Double, lng: Double): Offset {
            val nx = ((lng - minLng) / lngSpan).toFloat()
            val ny = 1f - ((lat - minLat) / latSpan).toFloat()
            return Offset(
                x = pad + nx * (w - pad * 2f),
                y = pad + ny * (h - pad * 2f)
            )
        }

        // Draw unique colored route polylines per employee
        routePoints.groupBy { it.employeeId }.forEach { (empId, pts) ->
            val emp = allEmployees.firstOrNull { it.id == empId }
            val routeColor = parseHexColor(emp?.routeColorHex ?: "#D91E2A")
            if (pts.size >= 2) {
                val path = Path()
                pts.forEachIndexed { idx, pt ->
                    val off = toOffset(pt.lat, pt.lng)
                    if (idx == 0) path.moveTo(off.x, off.y) else path.lineTo(off.x, off.y)
                }
                drawPath(
                    path = path,
                    color = routeColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            }
        }

        // Draw active employee pins and 100m geofence circles
        activeEmployees.forEach { emp ->
            val lat = emp.lastLat ?: return@forEach
            val lng = emp.lastLng ?: return@forEach
            val color = parseHexColor(emp.routeColorHex)
            val center = toOffset(lat, lng)
            drawCircle(
                color = color.copy(alpha = 0.16f),
                radius = 34f,
                center = center
            )
            drawCircle(
                color = color,
                radius = 34f,
                center = center,
                style = Stroke(width = 2.5f)
            )
            drawCircle(
                color = PureWhite,
                radius = 12f,
                center = center
            )
            drawCircle(
                color = color,
                radius = 8.5f,
                center = center
            )
        }
    }
}
