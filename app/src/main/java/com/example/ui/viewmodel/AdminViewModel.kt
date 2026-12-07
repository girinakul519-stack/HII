package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminNotification
import com.example.data.model.AdminWorkspace
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.RoutePoint
import com.example.data.model.UiState
import com.example.data.repository.AdminRepository
import com.example.util.LongStayTracker
import com.example.util.TimeUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardKpis(
    val totalRpBoys: Int = 0,
    val activeEmployees: Int = 0,
    val onDutyNow: Int = 0,
    val offlineEmployees: Int = 0,
    val unreadAlerts: Int = 0,
    val todayAttendanceCount: Int = 0
)

class AdminViewModel(
    private val repository: AdminRepository,
    private val currentUserId: String,
    private val currentUserEmail: String
) : ViewModel() {

    private val longStayTrackers = mutableMapOf<String, LongStayTracker>()

    private fun <T> Flow<T>.toUiState(errorMessage: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: errorMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val workspaceState: StateFlow<UiState<AdminWorkspace?>> =
        repository.observeWorkspace(currentUserId).toUiState("Failed to load workspace")

    val employeesState: StateFlow<UiState<List<Employee>>> =
        repository.observeEmployees(currentUserId).toUiState("Failed to load RP Boy accounts")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId).toUiState("Failed to load attendance")

    val routePointsState: StateFlow<UiState<List<RoutePoint>>> =
        repository.observeRoutePoints(currentUserId).toUiState("Failed to load GPS routes")

    val notificationsState: StateFlow<UiState<List<AdminNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("Failed to load notifications")

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _activeLongStayAlarm = MutableStateFlow<String?>(null)
    val activeLongStayAlarm: StateFlow<String?> = _activeLongStayAlarm.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureWorkspaceInitialized(currentUserId, currentUserEmail)
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun dismissLongStayAlarm() {
        _activeLongStayAlarm.value = null
    }

    fun computeKpis(
        employees: List<Employee>,
        attendance: List<AttendanceRecord>,
        notifications: List<AdminNotification>
    ): DashboardKpis {
        val todayKey = TimeUtils.todayDateKey()
        val active = employees.count { it.parsedStatus == EmployeeStatus.ACTIVE }
        val onDuty = employees.count { it.onDuty }
        val offline = employees.count { !it.onDuty }
        val unread = notifications.count { !it.readFlag }
        val todayAtt = attendance.count { it.dateKey == todayKey }
        return DashboardKpis(
            totalRpBoys = employees.size,
            activeEmployees = active,
            onDutyNow = onDuty,
            offlineEmployees = offline,
            unreadAlerts = unread,
            todayAttendanceCount = todayAtt
        )
    }

    fun createEmployee(
        name: String,
        mobile: String,
        workingArea: String,
        rawPassword: String,
        onCreated: (Employee) -> Unit = {}
    ) {
        viewModelScope.launch {
            val currentList = (employeesState.value as? UiState.Success)?.data.orEmpty()
            val nextSeq = (workspaceState.value as? UiState.Success)?.data?.nextEmployeeSeq ?: (101L + currentList.size)
            val result = repository.createEmployee(
                userId = currentUserId,
                name = name,
                mobile = mobile,
                workingArea = workingArea,
                rawPassword = rawPassword,
                existingCount = currentList.size,
                nextSequence = nextSeq
            )
            result.onSuccess { created ->
                _actionMessage.value = "Created ${created.employeeCode} (${created.name})"
                onCreated(created)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to create account"
            }
        }
    }

    fun updateEmployeeDetails(
        employee: Employee,
        name: String,
        mobile: String,
        workingArea: String,
        newRawPassword: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateEmployeeDetails(
                userId = currentUserId,
                employee = employee,
                name = name,
                mobile = mobile,
                workingArea = workingArea,
                newRawPassword = newRawPassword
            ).onSuccess {
                _actionMessage.value = "Updated ${employee.employeeCode}"
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update employee"
            }
        }
    }

    fun setEmployeeStatus(employee: Employee, status: EmployeeStatus) {
        viewModelScope.launch {
            repository.updateEmployeeStatus(currentUserId, employee, status)
                .onSuccess { _actionMessage.value = "${employee.employeeCode} -> ${status.name}" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Status update failed" }
        }
    }

    fun activateEmployeeWithLiveSelfie(
        employee: Employee,
        name: String,
        mobile: String,
        workingArea: String,
        rawPassword: String,
        selfieBase64: String,
        onActivated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.activateEmployeeWithLiveSelfie(
                userId = currentUserId,
                employee = employee,
                name = name,
                mobile = mobile,
                workingArea = workingArea,
                rawPassword = rawPassword,
                selfieBase64 = selfieBase64
            ).onSuccess {
                _actionMessage.value = "${employee.employeeCode} activated automatically!"
                onActivated()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Activation failed"
            }
        }
    }

    fun startDuty(
        employee: Employee,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        address: String,
        selfieBase64: String,
        onStarted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            longStayTrackers.getOrPut(employee.id) { LongStayTracker() }.reset()
            repository.startDutyWithSelfie(
                userId = currentUserId,
                employee = employee,
                lat = lat,
                lng = lng,
                accuracyMeters = accuracyMeters,
                address = address,
                selfieBase64 = selfieBase64
            ).onSuccess {
                _actionMessage.value = "${employee.employeeCode} duty started"
                onStarted()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not start duty"
            }
        }
    }

    fun pushLiveGpsFix(
        employee: Employee,
        activeAttendance: AttendanceRecord,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        address: String,
        simulatedExtraStaySec: Long = 0L,
        onLongStayTriggered: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ws = (workspaceState.value as? UiState.Success)?.data
            val thresholdMinutes = ws?.longStayMinutes ?: 5L
            val radiusMeters = ws?.longStayRadiusMeters ?: 100L
            val tracker = longStayTrackers.getOrPut(employee.id) { LongStayTracker() }
            val nowMs = System.currentTimeMillis()
            val eval = tracker.evaluate(
                lat = lat,
                lng = lng,
                nowMs = nowMs + simulatedExtraStaySec * 1000L,
                thresholdMinutes = thresholdMinutes,
                radiusMeters = radiusMeters
            )
            val triggered = eval.shouldTriggerLongStayAlert
            repository.recordDutyGpsFix(
                userId = currentUserId,
                employee = employee,
                activeAttendance = activeAttendance,
                lat = lat,
                lng = lng,
                accuracyMeters = accuracyMeters,
                address = address,
                stayDurationSec = eval.stayDurationSec,
                longStayTriggered = triggered,
                stopId = eval.stopId
            ).onSuccess {
                if (triggered) {
                    val alertMsg = "${employee.employeeCode} (${employee.name}) stayed at $address"
                    _activeLongStayAlarm.value = alertMsg
                    onLongStayTriggered(alertMsg)
                }
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "GPS update failed"
            }
        }
    }

    fun endDuty(
        employee: Employee,
        activeAttendance: AttendanceRecord,
        lat: Double,
        lng: Double,
        address: String,
        selfieBase64: String,
        onEnded: () -> Unit = {}
    ) {
        viewModelScope.launch {
            longStayTrackers.remove(employee.id)
            repository.endDutyWithSelfie(
                userId = currentUserId,
                employee = employee,
                activeAttendance = activeAttendance,
                lat = lat,
                lng = lng,
                address = address,
                selfieBase64 = selfieBase64
            ).onSuccess {
                _actionMessage.value = "${employee.employeeCode} duty ended"
                onEnded()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not end duty"
            }
        }
    }

    fun reportGpsUnavailable(employee: Employee, reason: String) {
        viewModelScope.launch {
            repository.reportGpsUnavailable(currentUserId, employee, reason)
                .onSuccess { _actionMessage.value = "GPS Unavailable alert logged for ${employee.employeeCode}" }
        }
    }

    fun updateLongStayConfig(minutes: Long, radiusMeters: Long) {
        viewModelScope.launch {
            repository.updateLongStayConfig(currentUserId, minutes, radiusMeters)
                .onSuccess { _actionMessage.value = "Long stay rule updated: ${minutes}m / ${radiusMeters}m" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save rule" }
        }
    }

    fun sendAnnouncement(title: String, message: String, onSent: () -> Unit = {}) {
        viewModelScope.launch {
            repository.sendAnnouncement(currentUserId, title, message)
                .onSuccess {
                    _actionMessage.value = "Announcement sent to all RP Boys"
                    onSent()
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to send announcement" }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun markAllNotificationsRead(notifications: List<AdminNotification>) {
        val unread = notifications.filter { !it.readFlag }.map { it.id }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(currentUserId, unread)
        }
    }

    fun deleteEmployee(employeeId: String) {
        viewModelScope.launch {
            repository.deleteEmployee(currentUserId, employeeId)
                .onSuccess { _actionMessage.value = "Employee removed" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun activeAttendanceFor(employeeId: String, attendanceList: List<AttendanceRecord>): AttendanceRecord? =
        attendanceList.firstOrNull { it.employeeId == employeeId && it.parsedStatus == AttendanceStatus.ON_DUTY }
}
