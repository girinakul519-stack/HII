package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.i18n.AppStrings
import com.example.ui.components.EmployeeStatusBadge
import com.example.ui.components.LiveCameraSelfieDialog
import com.example.ui.components.SelfieAvatar
import com.example.ui.components.SelfiePreviewDialog
import com.example.ui.components.parseHexColor
import com.example.ui.theme.AirtelRed
import com.example.ui.theme.AirtelRedSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusDutyBlue
import com.example.ui.theme.StatusDutyBlueBg

@Composable
fun EmployeesScreen(
    employees: List<Employee>,
    nextEmployeeSeq: Long,
    strings: AppStrings,
    onCreateEmployee: (String, String, String, String) -> Unit,
    onUpdateEmployee: (Employee, String, String, String, String?) -> Unit,
    onUpdateStatus: (Employee, EmployeeStatus) -> Unit,
    onActivateWithLiveSelfie: (Employee, String, String, String, String, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<EmployeeStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var selfiePreviewEmployee by remember { mutableStateOf<Employee?>(null) }
    var activatingEmployee by remember { mutableStateOf<Employee?>(null) }

    val filteredEmployees = remember(employees, searchQuery, selectedStatusFilter) {
        employees.filter { emp ->
            val matchesStatus = selectedStatusFilter == null || emp.parsedStatus == selectedStatusFilter
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                emp.employeeCode.lowercase().contains(q) ||
                emp.name.lowercase().contains(q) ||
                emp.workingArea.lowercase().contains(q) ||
                emp.mobile.lowercase().contains(q)
            matchesStatus && matchesQuery
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("add_rp_boy_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.addRpBoy, style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchEmployeeHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employee_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedStatusFilter == null,
                        onClick = { selectedStatusFilter = null },
                        label = { Text("All (${employees.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AirtelRed,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
                items(EmployeeStatus.entries) { status ->
                    val label = when (status) {
                        EmployeeStatus.ACTIVE -> strings.statusActive
                        EmployeeStatus.PENDING -> strings.statusPending
                        EmployeeStatus.INACTIVE -> strings.statusInactive
                        EmployeeStatus.SUSPENDED -> strings.statusSuspended
                    }
                    FilterChip(
                        selected = selectedStatusFilter == status,
                        onClick = {
                            selectedStatusFilter = if (selectedStatusFilter == status) null else status
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AirtelRed,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredEmployees.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_empty_field_team_1796649984571),
                        contentDescription = "Empty RP Boy Team",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(180.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = strings.noEmployeesYet,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredEmployees, key = { it.id }) { emp ->
                        EmployeeCard(
                            employee = emp,
                            strings = strings,
                            onViewSelfie = { selfiePreviewEmployee = emp },
                            onEdit = { editingEmployee = emp },
                            onStatusChange = { newStatus -> onUpdateStatus(emp, newStatus) },
                            onLiveSelfieActivate = { activatingEmployee = emp }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateEmployeeDialog(
            previewCode = "NKL-RP-$nextEmployeeSeq",
            strings = strings,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, mobile, area, pwd ->
                onCreateEmployee(name, mobile, area, pwd)
                showCreateDialog = false
            }
        )
    }

    editingEmployee?.let { emp ->
        EditEmployeeDialog(
            employee = emp,
            strings = strings,
            onDismiss = { editingEmployee = null },
            onSave = { name, mobile, area, newPwd ->
                onUpdateEmployee(emp, name, mobile, area, newPwd)
                editingEmployee = null
            }
        )
    }

    selfiePreviewEmployee?.let { emp ->
        SelfiePreviewDialog(
            title = "${emp.employeeCode} • ${emp.name}",
            base64 = emp.selfieBase64,
            strings = strings,
            onDismiss = { selfiePreviewEmployee = null }
        )
    }

    activatingEmployee?.let { emp ->
        LiveCameraSelfieDialog(
            title = "${strings.liveSelfieTitle} (${emp.employeeCode})",
            strings = strings,
            onCapturedBase64 = { encoded ->
                onActivateWithLiveSelfie(emp, emp.name, emp.mobile, emp.workingArea, "", encoded)
                activatingEmployee = null
            },
            onDismiss = { activatingEmployee = null }
        )
    }
}

@Composable
private fun EmployeeCard(
    employee: Employee,
    strings: AppStrings,
    onViewSelfie: () -> Unit,
    onEdit: () -> Unit,
    onStatusChange: (EmployeeStatus) -> Unit,
    onLiveSelfieActivate: () -> Unit
) {
    val routeColor = remember(employee.routeColorHex) { parseHexColor(employee.routeColorHex) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SelfieAvatar(
                    base64 = employee.selfieBase64,
                    contentDescription = "${employee.name} profile selfie",
                    accentColor = routeColor,
                    sizeDp = 56,
                    onClick = onViewSelfie
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = employee.employeeCode,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            color = AirtelRed
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(routeColor)
                        )
                        if (employee.onDuty) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(color = StatusDutyBlueBg, shape = RoundedCornerShape(50.dp)) {
                                Text(
                                    text = "ON DUTY",
                                    color = StatusDutyBlue,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = employee.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(employee.mobile, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = AirtelRed)
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(employee.workingArea, style = MaterialTheme.typography.bodySmall)
                    }
                }
                EmployeeStatusBadge(status = employee.parsedStatus, strings = strings)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.resetPassword, maxLines = 1)
                }

                if (employee.parsedStatus == EmployeeStatus.PENDING) {
                    Button(
                        onClick = onLiveSelfieActivate,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusActiveGreen),
                        modifier = Modifier.weight(1.2f).height(44.dp)
                    ) {
                        Icon(Icons.Default.FaceRetouchingNatural, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.employeeSelfActivation, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onViewSelfie,
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text(strings.viewSelfie, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (employee.parsedStatus != EmployeeStatus.ACTIVE) {
                    TextButton(
                        onClick = { onStatusChange(EmployeeStatus.ACTIVE) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusActiveGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.activate, color = StatusActiveGreen)
                    }
                }
                if (employee.parsedStatus != EmployeeStatus.INACTIVE) {
                    TextButton(
                        onClick = { onStatusChange(EmployeeStatus.INACTIVE) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.deactivate)
                    }
                }
                if (employee.parsedStatus != EmployeeStatus.SUSPENDED) {
                    TextButton(
                        onClick = { onStatusChange(EmployeeStatus.SUSPENDED) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, tint = AirtelRed, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.suspend, color = AirtelRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateEmployeeDialog(
    previewCode: String,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addRpBoy, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = AirtelRedSoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.autoGeneratedId, style = MaterialTheme.typography.bodySmall)
                        Text(
                            previewCode,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = AirtelRed
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.fullName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_emp_name")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text(strings.mobileNumber) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_emp_mobile")
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text(strings.workingArea) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_emp_area")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(strings.assignPassword) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_emp_password")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, mobile, area, password) },
                enabled = name.trim().length >= 2 &&
                    mobile.trim().length >= 6 &&
                    area.trim().length >= 2 &&
                    password.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                modifier = Modifier.testTag("confirm_create_emp_button")
            ) {
                Text(strings.createAccount)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun EditEmployeeDialog(
    employee: Employee,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?) -> Unit
) {
    var name by remember { mutableStateOf(employee.name) }
    var mobile by remember { mutableStateOf(employee.mobile) }
    var area by remember { mutableStateOf(employee.workingArea) }
    var newPassword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${employee.employeeCode} • ${employee.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("${strings.resetPassword} (leave blank to keep)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, mobile, area, newPassword.takeIf { it.isNotBlank() }) },
                enabled = name.trim().length >= 2 && mobile.trim().length >= 6 && area.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = AirtelRed)
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
