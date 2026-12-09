package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.model.Medicine
import com.example.data.model.MedicineStatus
import com.example.data.repository.CachedMedicineReminderItem
import com.example.data.repository.SyncPreferencesRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

object ExpiryNotificationHelper {
    const val CHANNEL_ID = "meditrack_expiry_reminders"
    private const val WORK_NAME = "meditrack_daily_expiry_check"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun scheduleDailyWorker(context: Context) {
        val request = PeriodicWorkRequestBuilder<ExpiryReminderWorker>(24, TimeUnit.HOURS).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun evaluateAndNotify(
        context: Context,
        items: List<CachedMedicineReminderItem>,
        notificationsEnabled: Boolean
    ): ExpiryCheckSummary {
        val today = LocalDate.now(ZoneOffset.UTC)
        val expired = mutableListOf<CachedMedicineReminderItem>()
        val expiringSoon = mutableListOf<CachedMedicineReminderItem>()

        for (item in items) {
            if (item.status != MedicineStatus.ACTIVE.name) continue
            val expiryDate = runCatching { LocalDate.parse(item.expiryDateIso) }.getOrNull()
                ?: Instant.ofEpochMilli(item.expiryEpochMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val days = ChronoUnit.DAYS.between(today, expiryDate)
            when {
                days < 0 -> expired.add(item)
                days <= item.reminderDaysBefore -> expiringSoon.add(item)
            }
        }

        val summary = ExpiryCheckSummary(
            expiredCount = expired.size,
            expiringSoonCount = expiringSoon.size,
            alertNames = (expired + expiringSoon).map { it.name }
        )

        if (!notificationsEnabled || (expired.isEmpty() && expiringSoon.isEmpty())) {
            return summary
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return summary
        }

        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            expired.isNotEmpty() && expiringSoon.isNotEmpty() ->
                "${expired.size} expired & ${expiringSoon.size} expiring soon"
            expired.isNotEmpty() ->
                "${expired.size} medicine(s) expired"
            else ->
                "${expiringSoon.size} medicine(s) expiring soon"
        }
        val body = (expired + expiringSoon)
            .take(3)
            .joinToString(", ") { "${it.name} (${it.expiryDateIso})" }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MediTrack Expiry Reminder")
            .setContentText("$title: $body")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$title\n$body"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(2048, notification)
        return summary
    }
}

data class ExpiryCheckSummary(
    val expiredCount: Int,
    val expiringSoonCount: Int,
    val alertNames: List<String>
)

fun Medicine.toCachedReminderItem(): CachedMedicineReminderItem = CachedMedicineReminderItem(
    id = id,
    name = name,
    barcode = barcode,
    expiryDateIso = expiryDateIso,
    expiryEpochMillis = expiryEpochMillis,
    reminderDaysBefore = reminderDaysBefore,
    status = status
)

class ExpiryReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val prefs = SyncPreferencesRepository(applicationContext)
        val settings = prefs.getSettings()
        val items = prefs.loadCachedMedicinesForWorker()
        ExpiryNotificationHelper.evaluateAndNotify(
            context = applicationContext,
            items = items,
            notificationsEnabled = settings.notificationsEnabled
        )
        return Result.success()
    }
}
