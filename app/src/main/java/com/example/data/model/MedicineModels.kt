package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MedicineStatus {
    ACTIVE,
    CONSUMED,
    DISCARDED;

    companion object {
        fun fromRaw(raw: String?): MedicineStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ScanLookupStatus {
    PENDING,
    FOUND,
    NOT_FOUND;

    companion object {
        fun fromRaw(raw: String?): ScanLookupStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ExpiryUrgency {
    EXPIRED,
    EXPIRING_SOON,
    SAFE
}

@Keep
@IgnoreExtraProperties
data class Medicine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val barcode: String = "",
    val name: String = "",
    val genericName: String? = null,
    val manufacturer: String? = null,
    val dosageForm: String? = null,
    val strength: String? = null,
    val activeIngredients: String? = null,
    val lookupSource: String = "Manual",
    val expiryDateIso: String = "",
    val expiryEpochMillis: Long = 0L,
    val reminderDaysBefore: Long = 14L,
    val quantity: Long = 1L,
    val notes: String? = null,
    val status: String = MedicineStatus.ACTIVE.name,
    val reminderSent: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): MedicineStatus = MedicineStatus.fromRaw(status)

    fun daysRemaining(nowMillis: Long = System.currentTimeMillis()): Long {
        val today = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val expiry = runCatching { LocalDate.parse(expiryDateIso) }.getOrNull()
            ?: Instant.ofEpochMilli(expiryEpochMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return ChronoUnit.DAYS.between(today, expiry)
    }

    fun urgency(nowMillis: Long = System.currentTimeMillis()): ExpiryUrgency {
        val days = daysRemaining(nowMillis)
        return when {
            days < 0 -> ExpiryUrgency.EXPIRED
            days <= reminderDaysBefore -> ExpiryUrgency.EXPIRING_SOON
            else -> ExpiryUrgency.SAFE
        }
    }

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "barcode" to barcode.trim().take(64),
            "name" to name.trim().take(120),
            "genericName" to genericName?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
            "manufacturer" to manufacturer?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
            "dosageForm" to dosageForm?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            "strength" to strength?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            "activeIngredients" to activeIngredients?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            "lookupSource" to lookupSource.trim().ifEmpty { "Manual" }.take(60),
            "expiryDateIso" to expiryDateIso.trim(),
            "expiryEpochMillis" to expiryEpochMillis,
            "reminderDaysBefore" to reminderDaysBefore.coerceIn(1L, 365L),
            "quantity" to quantity.coerceIn(1L, 9999L),
            "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "status" to MedicineStatus.fromRaw(status).name,
            "reminderSent" to reminderSent,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class ScanEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val barcode: String = "",
    val barcodeFormat: String = "UNKNOWN",
    val lookupStatus: String = ScanLookupStatus.PENDING.name,
    val resolvedName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun lookupStatusEnum(): ScanLookupStatus = ScanLookupStatus.fromRaw(lookupStatus)

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "barcode" to barcode.trim().take(64),
            "barcodeFormat" to barcodeFormat.trim().ifEmpty { "UNKNOWN" }.take(40),
            "lookupStatus" to ScanLookupStatus.fromRaw(lookupStatus).name,
            "resolvedName" to resolvedName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

data class MedicineLookupResult(
    val found: Boolean,
    val barcode: String,
    val name: String = "",
    val genericName: String? = null,
    val manufacturer: String? = null,
    val dosageForm: String? = null,
    val strength: String? = null,
    val activeIngredients: String? = null,
    val purposeOrRoute: String? = null,
    val lookupSource: String = "Manual",
    val detectedExpiryIso: String? = null
)

fun isoDateToUtcEpochMillis(isoDate: String): Long {
    val parsed = LocalDate.parse(isoDate)
    return parsed.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

fun utcEpochMillisToIsoDate(epochMillis: Long): String {
    return Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).toLocalDate().toString()
}
