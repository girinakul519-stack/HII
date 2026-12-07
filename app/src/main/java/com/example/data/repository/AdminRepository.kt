package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminNotification
import com.example.data.model.AdminWorkspace
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.NotificationType
import com.example.data.model.RoutePoint
import com.example.ui.theme.RouteColorPalette
import com.example.util.SecurityUtils
import com.example.util.TimeUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    private fun workspaceDoc(uid: String) = db.collection("users").document(uid)
    private fun employeesCol(uid: String) = workspaceDoc(uid).collection("employees")
    private fun attendanceCol(uid: String) = workspaceDoc(uid).collection("attendance")
    private fun routePointsCol(uid: String) = workspaceDoc(uid).collection("route_points")
    private fun notificationsCol(uid: String) = workspaceDoc(uid).collection("notifications")

    private fun <T> Flow<T>.logAndRethrowIfSignedIn(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeWorkspace(userId: String): Flow<AdminWorkspace?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            workspaceDoc(uid).snapshots()
                .map { it.toObject(AdminWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowIfSignedIn(uid, OperationType.GET, path)
        )
    }

    fun observeEmployees(userId: String): Flow<List<Employee>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/employees"
        emitAll(
            employeesCol(uid)
                .orderBy("employeeCode", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(Employee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeAttendance(userId: String): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/attendance"
        emitAll(
            attendanceCol(uid)
                .orderBy("startTimeMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeRoutePoints(userId: String): Flow<List<RoutePoint>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/route_points"
        emitAll(
            routePointsCol(uid)
                .orderBy("recordedAtMs", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(RoutePoint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    fun observeNotifications(userId: String): Flow<List<AdminNotification>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/notifications"
        emitAll(
            notificationsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(AdminNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowIfSignedIn(uid, OperationType.LIST, path)
        )
    }

    suspend fun ensureWorkspaceInitialized(userId: String, email: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val snap = workspaceDoc(uid).get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "brandName" to "NAKUL",
                    "ownerName" to "নকুল",
                    "adminEmail" to email.take(115),
                    "role" to "ADMIN",
                    "nextEmployeeSeq" to 101L,
                    "longStayMinutes" to 5L,
                    "longStayRadiusMeters" to 100L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                workspaceDoc(uid).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLongStayConfig(
        userId: String,
        minutes: Long,
        radiusMeters: Long
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val clampedMinutes = minutes.coerceIn(1L, 120L)
            val clampedRadius = radiusMeters.coerceIn(20L, 2000L)
            workspaceDoc(uid).update(
                mapOf(
                    "longStayMinutes" to clampedMinutes,
                    "longStayRadiusMeters" to clampedRadius,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createEmployee(
        userId: String,
        name: String,
        mobile: String,
        workingArea: String,
        rawPassword: String,
        existingCount: Int,
        nextSequence: Long
    ): Result<Employee> {
        var path = "users/$userId/employees"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            val cleanMobile = mobile.trim()
            val cleanArea = workingArea.trim()
            require(cleanName.length in 2..80) { "Employee name must be 2 to 80 characters." }
            require(cleanMobile.length in 6..20) { "Mobile number must be 6 to 20 characters." }
            require(cleanArea.length in 2..100) { "Working area must be 2 to 100 characters." }
            require(rawPassword.trim().length >= 4) { "Password/PIN must be at least 4 characters." }

            val seq = nextSequence.coerceAtLeast(101L)
            val employeeCode = "NKL-RP-$seq"
            val colorHex = RouteColorPalette[(existingCount) % RouteColorPalette.size]
            val passwordHash = SecurityUtils.hashPassword(rawPassword)
            val docRef = employeesCol(uid).document()
            path = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "employeeCode" to employeeCode,
                "name" to cleanName,
                "mobile" to cleanMobile,
                "workingArea" to cleanArea,
                "passwordHash" to passwordHash,
                "routeColorHex" to colorHex,
                "status" to EmployeeStatus.PENDING.name,
                "onDuty" to false,
                "totalDutyHours" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            workspaceDoc(uid).update(
                mapOf(
                    "nextEmployeeSeq" to (seq + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                Employee(
                    id = docRef.id,
                    userId = uid,
                    employeeCode = employeeCode,
                    name = cleanName,
                    mobile = cleanMobile,
                    workingArea = cleanArea,
                    passwordHash = passwordHash,
                    routeColorHex = colorHex,
                    status = EmployeeStatus.PENDING.name,
                    onDuty = false,
                    totalDutyHours = 0.0
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmployeeDetails(
        userId: String,
        employee: Employee,
        name: String,
        mobile: String,
        workingArea: String,
        newRawPassword: String?
    ): Result<Unit> {
        val path = "users/$userId/employees/${employee.id}"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            val cleanMobile = mobile.trim()
            val cleanArea = workingArea.trim()
            require(employee.id.isNotBlank()) { "Employee ID is required" }
            require(cleanName.length in 2..80) { "Employee name must be 2 to 80 characters." }
            require(cleanMobile.length in 6..20) { "Mobile number must be 6 to 20 characters." }
            require(cleanArea.length in 2..100) { "Working area must be 2 to 100 characters." }

            val passwordHash = if (!newRawPassword.isNullOrBlank()) {
                require(newRawPassword.trim().length >= 4) { "Password must be at least 4 characters." }
                SecurityUtils.hashPassword(newRawPassword)
            } else {
                employee.passwordHash
            }

            employeesCol(uid).document(employee.id).update(
                mapOf(
                    "name" to cleanName,
                    "mobile" to cleanMobile,
                    "workingArea" to cleanArea,
                    "passwordHash" to passwordHash,
                    "status" to employee.status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmployeeStatus(
        userId: String,
        employee: Employee,
        newStatus: EmployeeStatus
    ): Result<Unit> {
        val path = "users/$userId/employees/${employee.id}"
        return try {
            val uid = requireUserId(userId)
            require(employee.id.isNotBlank()) { "Employee ID is required" }
            employeesCol(uid).document(employee.id).update(
                mapOf(
                    "name" to employee.name,
                    "mobile" to employee.mobile,
                    "workingArea" to employee.workingArea,
                    "passwordHash" to employee.passwordHash,
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Automatic Account Activation:
     * Validates mandatory fields + live front-camera selfie (no gallery allowed),
     * activates employee immediately without separate Admin approval, and sends Admin notification.
     */
    suspend fun activateEmployeeWithLiveSelfie(
        userId: String,
        employee: Employee,
        name: String,
        mobile: String,
        workingArea: String,
        rawPassword: String,
        selfieBase64: String
    ): Result<Unit> {
        val path = "users/$userId/employees/${employee.id}"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            val cleanMobile = mobile.trim()
            val cleanArea = workingArea.trim()
            require(employee.id.isNotBlank()) { "Select an employee account." }
            require(cleanName.length in 2..80) { "Employee name must be 2 to 80 characters." }
            require(cleanMobile.length in 6..20) { "Valid mobile number is required." }
            require(cleanArea.length in 2..100) { "Working area is required." }
            require(selfieBase64.isNotBlank() && selfieBase64.length <= 150_000) {
                "A fresh live camera selfie is mandatory for activation."
            }

            val passwordHash = if (rawPassword.isNotBlank()) {
                require(rawPassword.trim().length >= 4) { "Password must be at least 4 characters." }
                SecurityUtils.hashPassword(rawPassword)
            } else {
                employee.passwordHash
            }

            employeesCol(uid).document(employee.id).update(
                mapOf(
                    "name" to cleanName,
                    "mobile" to cleanMobile,
                    "workingArea" to cleanArea,
                    "passwordHash" to passwordHash,
                    "selfieBase64" to selfieBase64,
                    "status" to EmployeeStatus.ACTIVE.name,
                    "activatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            createNotificationInternal(
                uid = uid,
                type = NotificationType.ACCOUNT_ACTIVATED,
                title = "Account Activated: ${employee.employeeCode}",
                message = "$cleanName (${employee.employeeCode}) verified live selfie and auto-activated for $cleanArea.",
                employeeId = employee.id,
                employeeCode = employee.employeeCode,
                employeeName = cleanName,
                address = cleanArea
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startDutyWithSelfie(
        userId: String,
        employee: Employee,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        address: String,
        selfieBase64: String
    ): Result<AttendanceRecord> {
        val path = "users/$userId/attendance"
        return try {
            val uid = requireUserId(userId)
            require(employee.parsedStatus == EmployeeStatus.ACTIVE) {
                "Only ACTIVE employees can start duty."
            }
            require(selfieBase64.isNotBlank() && selfieBase64.length <= 150_000) {
                "Live duty start selfie is required."
            }
            val nowMs = System.currentTimeMillis()
            val dateKey = TimeUtils.todayDateKey()
            val cleanAddress = address.take(190).ifBlank { "%.5f, %.5f".format(lat, lng) }

            val attRef = attendanceCol(uid).document()
            val attPayload = mapOf(
                "userId" to uid,
                "employeeId" to employee.id,
                "employeeCode" to employee.employeeCode,
                "employeeName" to employee.name,
                "dateKey" to dateKey,
                "status" to AttendanceStatus.ON_DUTY.name,
                "startTimeMs" to nowMs,
                "startLat" to lat,
                "startLng" to lng,
                "startAddress" to cleanAddress,
                "startSelfieBase64" to selfieBase64,
                "totalHours" to 0.0,
                "stopCount" to 0L,
                "longStayCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            attRef.set(attPayload).await()

            employeesCol(uid).document(employee.id).update(
                mapOf(
                    "onDuty" to true,
                    "lastLat" to lat,
                    "lastLng" to lng,
                    "lastAccuracyMeters" to accuracyMeters,
                    "lastAddress" to cleanAddress,
                    "lastLocationAt" to FieldValue.serverTimestamp(),
                    "totalDutyHours" to employee.totalDutyHours,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            routePointsCol(uid).document().set(
                mapOf(
                    "userId" to uid,
                    "employeeId" to employee.id,
                    "employeeCode" to employee.employeeCode,
                    "employeeName" to employee.name,
                    "attendanceId" to attRef.id,
                    "dateKey" to dateKey,
                    "lat" to lat,
                    "lng" to lng,
                    "accuracyMeters" to accuracyMeters,
                    "address" to cleanAddress,
                    "recordedAtMs" to nowMs,
                    "stayDurationSec" to 0L,
                    "longStayTriggered" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            createNotificationInternal(
                uid = uid,
                type = NotificationType.DUTY_START,
                title = "Duty Started: ${employee.employeeCode}",
                message = "${employee.name} started duty at $cleanAddress.",
                employeeId = employee.id,
                employeeCode = employee.employeeCode,
                employeeName = employee.name,
                address = cleanAddress
            )

            Result.success(
                AttendanceRecord(
                    id = attRef.id,
                    userId = uid,
                    employeeId = employee.id,
                    employeeCode = employee.employeeCode,
                    employeeName = employee.name,
                    dateKey = dateKey,
                    status = AttendanceStatus.ON_DUTY.name,
                    startTimeMs = nowMs,
                    startLat = lat,
                    startLng = lng,
                    startAddress = cleanAddress,
                    startSelfieBase64 = selfieBase64
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordDutyGpsFix(
        userId: String,
        employee: Employee,
        activeAttendance: AttendanceRecord,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        address: String,
        stayDurationSec: Long,
        longStayTriggered: Boolean,
        stopId: String?
    ): Result<Unit> {
        val path = "users/$userId/route_points"
        return try {
            val uid = requireUserId(userId)
            if (!employee.onDuty) return Result.success(Unit)
            val nowMs = System.currentTimeMillis()
            val cleanAddress = address.take(190).ifBlank { "%.5f, %.5f".format(lat, lng) }
            val elapsedHours = (((nowMs - activeAttendance.startTimeMs).coerceAtLeast(0L)) / 3600000.0 * 100.0)
                .roundToLong() / 100.0

            employeesCol(uid).document(employee.id).update(
                mapOf(
                    "onDuty" to true,
                    "lastLat" to lat,
                    "lastLng" to lng,
                    "lastAccuracyMeters" to accuracyMeters,
                    "lastAddress" to cleanAddress,
                    "lastLocationAt" to FieldValue.serverTimestamp(),
                    "totalDutyHours" to employee.totalDutyHours,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val ptPayload = mapOf(
                "userId" to uid,
                "employeeId" to employee.id,
                "employeeCode" to employee.employeeCode,
                "employeeName" to employee.name,
                "attendanceId" to activeAttendance.id,
                "dateKey" to activeAttendance.dateKey,
                "lat" to lat,
                "lng" to lng,
                "accuracyMeters" to accuracyMeters,
                "address" to cleanAddress,
                "recordedAtMs" to nowMs,
                "stayDurationSec" to stayDurationSec.coerceAtLeast(0L),
                "longStayTriggered" to longStayTriggered,
                "stopId" to stopId?.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            routePointsCol(uid).document().set(ptPayload).await()

            if (longStayTriggered) {
                attendanceCol(uid).document(activeAttendance.id).update(
                    mapOf(
                        "stopCount" to (activeAttendance.stopCount + 1L),
                        "longStayCount" to (activeAttendance.longStayCount + 1L),
                        "totalHours" to elapsedHours,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val stayMins = stayDurationSec / 60L
                val stayRemSec = stayDurationSec % 60L
                createNotificationInternal(
                    uid = uid,
                    type = NotificationType.LONG_STAY_ALERT,
                    title = "Long Stay Alert: ${employee.employeeCode}",
                    message = "${employee.name} (${employee.employeeCode}) stayed ${stayMins}m ${stayRemSec}s at $cleanAddress.",
                    employeeId = employee.id,
                    employeeCode = employee.employeeCode,
                    employeeName = employee.name,
                    address = cleanAddress,
                    stayDurationSec = stayDurationSec,
                    stopId = stopId
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun endDutyWithSelfie(
        userId: String,
        employee: Employee,
        activeAttendance: AttendanceRecord,
        lat: Double,
        lng: Double,
        address: String,
        selfieBase64: String
    ): Result<Unit> {
        val path = "users/$userId/attendance/${activeAttendance.id}"
        return try {
            val uid = requireUserId(userId)
            require(selfieBase64.isNotBlank() && selfieBase64.length <= 150_000) {
                "Live duty end selfie is required."
            }
            val nowMs = System.currentTimeMillis().coerceAtLeast(activeAttendance.startTimeMs)
            val shiftHours = (((nowMs - activeAttendance.startTimeMs) / 3600000.0) * 100.0)
                .roundToLong() / 100.0
            val cleanAddress = address.take(190).ifBlank { "%.5f, %.5f".format(lat, lng) }

            attendanceCol(uid).document(activeAttendance.id).update(
                mapOf(
                    "status" to AttendanceStatus.COMPLETED.name,
                    "endTimeMs" to nowMs,
                    "endLat" to lat,
                    "endLng" to lng,
                    "endAddress" to cleanAddress,
                    "endSelfieBase64" to selfieBase64,
                    "totalHours" to shiftHours,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            employeesCol(uid).document(employee.id).update(
                mapOf(
                    "onDuty" to false,
                    "lastLat" to lat,
                    "lastLng" to lng,
                    "lastAccuracyMeters" to (employee.lastAccuracyMeters ?: 10.0),
                    "lastAddress" to cleanAddress,
                    "lastLocationAt" to FieldValue.serverTimestamp(),
                    "totalDutyHours" to (employee.totalDutyHours + shiftHours),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            createNotificationInternal(
                uid = uid,
                type = NotificationType.DUTY_END,
                title = "Duty Ended: ${employee.employeeCode}",
                message = "${employee.name} ended duty (${TimeUtils.formatHours(shiftHours)}) at $cleanAddress.",
                employeeId = employee.id,
                employeeCode = employee.employeeCode,
                employeeName = employee.name,
                address = cleanAddress
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reportGpsUnavailable(
        userId: String,
        employee: Employee,
        reason: String
    ): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            val uid = requireUserId(userId)
            createNotificationInternal(
                uid = uid,
                type = NotificationType.GPS_UNAVAILABLE,
                title = "GPS Unavailable: ${employee.employeeCode}",
                message = "${employee.name} (${employee.employeeCode}): ${reason.take(200)}",
                employeeId = employee.id,
                employeeCode = employee.employeeCode,
                employeeName = employee.name
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendAnnouncement(
        userId: String,
        title: String,
        message: String
    ): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            val cleanMessage = message.trim()
            require(cleanTitle.length in 1..120) { "Announcement title is required." }
            require(cleanMessage.length in 1..500) { "Announcement message is required." }
            createNotificationInternal(
                uid = uid,
                type = NotificationType.ANNOUNCEMENT,
                title = cleanTitle,
                message = cleanMessage
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            val uid = requireUserId(userId)
            notificationsCol(uid).document(notificationId).update("readFlag", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(userId: String, unreadIds: List<String>): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            val uid = requireUserId(userId)
            if (unreadIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unreadIds.take(200).forEach { id ->
                batch.update(notificationsCol(uid).document(id), "readFlag", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEmployee(userId: String, employeeId: String): Result<Unit> {
        val path = "users/$userId/employees/$employeeId"
        return try {
            val uid = requireUserId(userId)
            employeesCol(uid).document(employeeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun createNotificationInternal(
        uid: String,
        type: NotificationType,
        title: String,
        message: String,
        employeeId: String? = null,
        employeeCode: String? = null,
        employeeName: String? = null,
        address: String? = null,
        stayDurationSec: Long? = null,
        stopId: String? = null
    ) {
        val payload = mapOf(
            "userId" to uid,
            "type" to type.name,
            "title" to title.take(120),
            "message" to message.take(500),
            "employeeId" to employeeId?.take(120),
            "employeeCode" to employeeCode?.take(32),
            "employeeName" to employeeName?.take(80),
            "address" to address?.take(200),
            "stayDurationSec" to stayDurationSec?.coerceIn(0L, 864000L),
            "stopId" to stopId?.take(120),
            "readFlag" to false,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        notificationsCol(uid).document().set(payload).await()
    }
}
