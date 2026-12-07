package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class EmployeeStatus {
    PENDING,
    ACTIVE,
    INACTIVE,
    SUSPENDED;

    companion object {
        fun fromRaw(raw: String?): EmployeeStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AttendanceStatus {
    ON_DUTY,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: ON_DUTY
    }
}

enum class NotificationType {
    ACCOUNT_ACTIVATED,
    DUTY_START,
    DUTY_END,
    LONG_STAY_ALERT,
    GPS_UNAVAILABLE,
    ANNOUNCEMENT;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: ANNOUNCEMENT
    }
}

@Keep
@IgnoreExtraProperties
data class AdminWorkspace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brandName: String = "NAKUL",
    val ownerName: String = "নকুল",
    val adminEmail: String = "",
    val role: String = "ADMIN",
    val nextEmployeeSeq: Long = 101L,
    val longStayMinutes: Long = 5L,
    val longStayRadiusMeters: Long = 100L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeCode: String = "",
    val name: String = "",
    val mobile: String = "",
    val workingArea: String = "",
    val passwordHash: String = "",
    val routeColorHex: String = "#D91E2A",
    val status: String = EmployeeStatus.PENDING.name,
    val onDuty: Boolean = false,
    val selfieBase64: String? = null,
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val lastAccuracyMeters: Double? = null,
    val lastAddress: String? = null,
    @ServerTimestamp val lastLocationAt: Timestamp? = null,
    @ServerTimestamp val activatedAt: Timestamp? = null,
    val totalDutyHours: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: EmployeeStatus
        get() = EmployeeStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val dateKey: String = "",
    val status: String = AttendanceStatus.ON_DUTY.name,
    val startTimeMs: Long = 0L,
    val endTimeMs: Long? = null,
    val startLat: Double = 0.0,
    val startLng: Double = 0.0,
    val startAddress: String = "",
    val startSelfieBase64: String? = null,
    val endLat: Double? = null,
    val endLng: Double? = null,
    val endAddress: String? = null,
    val endSelfieBase64: String? = null,
    val totalHours: Double = 0.0,
    val stopCount: Long = 0L,
    val longStayCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AttendanceStatus
        get() = AttendanceStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class RoutePoint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val attendanceId: String = "",
    val dateKey: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val address: String = "",
    val recordedAtMs: Long = 0L,
    val stayDurationSec: Long = 0L,
    val longStayTriggered: Boolean = false,
    val stopId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = NotificationType.ANNOUNCEMENT.name,
    val title: String = "",
    val message: String = "",
    val employeeId: String? = null,
    val employeeCode: String? = null,
    val employeeName: String? = null,
    val address: String? = null,
    val stayDurationSec: Long? = null,
    val stopId: String? = null,
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedType: NotificationType
        get() = NotificationType.fromRaw(type)
}
