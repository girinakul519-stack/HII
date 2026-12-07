package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object SecurityUtils {
    fun hashPassword(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.trim().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object GeoUtils {
    fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    @Suppress("DEPRECATION")
    suspend fun resolveAddress(context: Context, lat: Double, lng: Double): String =
        withContext(Dispatchers.IO) {
            try {
                if (Geocoder.isPresent()) {
                    val geocoder = Geocoder(context, Locale.getDefault())
                    val results = geocoder.getFromLocation(lat, lng, 1)
                    val first = results?.firstOrNull()
                    if (first != null) {
                        val parts = listOfNotNull(
                            first.subLocality ?: first.thoroughfare,
                            first.locality,
                            first.adminArea
                        ).filter { it.isNotBlank() }
                        if (parts.isNotEmpty()) {
                            return@withContext parts.joinToString(", ").take(190)
                        }
                    }
                }
            } catch (_: Exception) {
                // Fallback to coordinate string
            }
            "%.5f, %.5f".format(Locale.US, lat, lng)
        }
}

object ImageCodec {
    fun bitmapToCompressedBase64(bitmap: Bitmap): String {
        val maxDim = 240
        val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = if (targetW != bitmap.width || targetH != bitmap.height) {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 55, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun base64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}

object TimeUtils {
    fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun dateKeyDaysAgo(days: Int): String {
        val ms = System.currentTimeMillis() - days * 86_400_000L
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))
    }

    fun formatTime(ms: Long): String {
        if (ms <= 0L) return "--:--"
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(ms))
    }

    fun formatDateTime(ms: Long): String {
        if (ms <= 0L) return "--"
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ms))
    }

    fun formatDurationSeconds(seconds: Long): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }

    fun formatHours(hours: Double): String =
        "%.2f hrs".format(Locale.US, hours.coerceAtLeast(0.0))
}

data class StayEvaluation(
    val stayDurationSec: Long,
    val shouldTriggerLongStayAlert: Boolean,
    val stopId: String
)

/**
 * Tracks a single active duty employee's stationary anchor and guarantees
 * zero duplicate alerts for the same continuous stop.
 */
class LongStayTracker {
    private var anchorLat: Double? = null
    private var anchorLng: Double? = null
    private var anchorTimeMs: Long = 0L
    private var currentStopId: String = UUID.randomUUID().toString().take(12)
    private var alertSentForCurrentStop: Boolean = false

    fun reset() {
        anchorLat = null
        anchorLng = null
        anchorTimeMs = 0L
        currentStopId = UUID.randomUUID().toString().take(12)
        alertSentForCurrentStop = false
    }

    fun evaluate(
        lat: Double,
        lng: Double,
        nowMs: Long,
        thresholdMinutes: Long,
        radiusMeters: Long
    ): StayEvaluation {
        val aLat = anchorLat
        val aLng = anchorLng
        if (aLat == null || aLng == null) {
            anchorLat = lat
            anchorLng = lng
            anchorTimeMs = nowMs
            currentStopId = "stop_${nowMs}_${UUID.randomUUID().toString().take(6)}"
            alertSentForCurrentStop = false
            return StayEvaluation(0L, false, currentStopId)
        }

        val distance = GeoUtils.haversineMeters(aLat, aLng, lat, lng)
        if (distance > radiusMeters.toDouble()) {
            // Employee moved outside stop radius -> start fresh stop window
            anchorLat = lat
            anchorLng = lng
            anchorTimeMs = nowMs
            currentStopId = "stop_${nowMs}_${UUID.randomUUID().toString().take(6)}"
            alertSentForCurrentStop = false
            return StayEvaluation(0L, false, currentStopId)
        }

        val staySec = ((nowMs - anchorTimeMs) / 1000L).coerceAtLeast(0L)
        val thresholdSec = thresholdMinutes * 60L
        val shouldTrigger = staySec >= thresholdSec && !alertSentForCurrentStop
        if (shouldTrigger) {
            alertSentForCurrentStop = true
        }
        return StayEvaluation(staySec, shouldTrigger, currentStopId)
    }
}

object AlarmAndNotificationHelper {
    private const val CHANNEL_ID = "rp_boy_admin_alerts"
    private var activeRingtone: Ringtone? = null

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "RP Boy Admin Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Account activations, duty check-ins, and long-stay alerts"
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun postSystemNotification(context: Context, title: String, body: String, notificationId: Int) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Ignored if permission revoked
        }
    }

    fun triggerAudibleLongStayAlarm(context: Context) {
        try {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            activeRingtone?.stop()
            activeRingtone = RingtoneManager.getRingtone(context, alarmUri)
            activeRingtone?.play()
        } catch (_: Exception) {
            try {
                ToneGenerator(AudioManager.STREAM_ALARM, 90)
                    .startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1200)
            } catch (_: Exception) {
            }
        }
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(800)
            }
        } catch (_: Exception) {
        }
    }

    fun stopAudibleAlarm() {
        try {
            activeRingtone?.stop()
            activeRingtone = null
        } catch (_: Exception) {
        }
    }
}
