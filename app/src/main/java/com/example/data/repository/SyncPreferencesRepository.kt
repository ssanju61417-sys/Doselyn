package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.mediTrackDataStore: DataStore<Preferences> by preferencesDataStore(name = "meditrack_prefs")

@Serializable
data class CachedMedicineReminderItem(
    val id: String,
    val name: String,
    val barcode: String,
    val expiryDateIso: String,
    val expiryEpochMillis: Long,
    val reminderDaysBefore: Long,
    val status: String
)

data class SyncSettings(
    val webhookBaseUrl: String = "",
    val defaultReminderDays: Int = 14,
    val notificationsEnabled: Boolean = true
)

class SyncPreferencesRepository(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val WEBHOOK_BASE_URL = stringPreferencesKey("webhook_base_url")
        val DEFAULT_REMINDER_DAYS = intPreferencesKey("default_reminder_days")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val CACHED_MEDICINES = stringPreferencesKey("cached_medicines_json")
    }

    val settingsFlow: Flow<SyncSettings> = appContext.mediTrackDataStore.data.map { prefs ->
        SyncSettings(
            webhookBaseUrl = prefs[Keys.WEBHOOK_BASE_URL].orEmpty(),
            defaultReminderDays = prefs[Keys.DEFAULT_REMINDER_DAYS] ?: 14,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
        )
    }

    suspend fun getSettings(): SyncSettings = settingsFlow.first()

    suspend fun updateWebhookBaseUrl(url: String) {
        appContext.mediTrackDataStore.edit { prefs ->
            prefs[Keys.WEBHOOK_BASE_URL] = url.trim()
        }
    }

    suspend fun updateDefaultReminderDays(days: Int) {
        appContext.mediTrackDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_REMINDER_DAYS] = days.coerceIn(1, 365)
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        appContext.mediTrackDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun saveCachedMedicinesForWorker(items: List<CachedMedicineReminderItem>) {
        val encoded = json.encodeToString(items)
        appContext.mediTrackDataStore.edit { prefs ->
            prefs[Keys.CACHED_MEDICINES] = encoded
        }
    }

    suspend fun loadCachedMedicinesForWorker(): List<CachedMedicineReminderItem> {
        val raw = appContext.mediTrackDataStore.data.first()[Keys.CACHED_MEDICINES] ?: return emptyList()
        return runCatching { json.decodeFromString<List<CachedMedicineReminderItem>>(raw) }
            .getOrDefault(emptyList())
    }
}
