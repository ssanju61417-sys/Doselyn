package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.LocalMedicineCatalog
import com.example.data.model.Medicine
import com.example.data.model.MedicineLookupResult
import com.example.data.model.MedicineStatus
import com.example.data.model.ScanEvent
import com.example.data.model.ScanLookupStatus
import com.example.data.model.UiState
import com.example.data.model.isoDateToUtcEpochMillis
import com.example.data.model.utcEpochMillisToIsoDate
import com.example.data.remote.MedicineLookupService
import com.example.data.repository.MediTrackRepository
import com.example.data.repository.SyncPreferencesRepository
import com.example.data.repository.SyncSettings
import com.example.notifications.toCachedReminderItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneOffset

data class ScanDraftState(
    val barcode: String = "",
    val barcodeFormat: String = "",
    val scanEventId: String? = null,
    val isSyncedToCloud: Boolean = false,
    val webhookStatus: String? = null,
    val isLookingUp: Boolean = false,
    val lookupResult: MedicineLookupResult? = null,
    val name: String = "",
    val genericName: String = "",
    val manufacturer: String = "",
    val dosageForm: String = "",
    val strength: String = "",
    val activeIngredients: String = "",
    val lookupSource: String = "Manual",
    val expiryDateIso: String = LocalDate.now(ZoneOffset.UTC).plusYears(1).toString(),
    val reminderDaysBefore: Int = 14,
    val quantity: Int = 1,
    val notes: String = "",
    val isSaving: Boolean = false,
    val validationError: String? = null
)

class MediTrackViewModel(
    private val repository: MediTrackRepository,
    private val lookupService: MedicineLookupService,
    private val prefsRepository: SyncPreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    val medicinesState: StateFlow<UiState<List<Medicine>>> = repository.observeMedicines(currentUserId)
        .onEach { list ->
            val cached = list.map { it.toCachedReminderItem() }
            prefsRepository.saveCachedMedicinesForWorker(cached)
        }
        .map<List<Medicine>, UiState<List<Medicine>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing medicines", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load medicines"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val scanEventsState: StateFlow<List<ScanEvent>> = repository.observeScanEvents(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing scan events", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val syncSettings: StateFlow<SyncSettings> = prefsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SyncSettings()
        )

    private val _scanDraft = MutableStateFlow(ScanDraftState())
    val scanDraft: StateFlow<ScanDraftState> = _scanDraft.asStateFlow()

    private val _nameSearchResults = MutableStateFlow<List<MedicineLookupResult>>(
        LocalMedicineCatalog.searchByName("", limit = 15)
            .map { it.toLookupResult(barcode = it.barcodes.firstOrNull() ?: "NO-BARCODE") }
    )
    val nameSearchResults: StateFlow<List<MedicineLookupResult>> = _nameSearchResults.asStateFlow()

    private val _isSearchingNames = MutableStateFlow(false)
    val isSearchingNames: StateFlow<Boolean> = _isSearchingNames.asStateFlow()

    private val _webhookHealthStatus = MutableStateFlow<String?>(null)
    val webhookHealthStatus: StateFlow<String?> = _webhookHealthStatus.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private var searchJob: kotlinx.coroutines.Job? = null

    fun searchMedicinesByName(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (query.trim().length >= 2) {
                _isSearchingNames.value = true
                kotlinx.coroutines.delay(250)
            }
            val results = lookupService.searchByName(query)
            _nameSearchResults.value = results
            _isSearchingNames.value = false
        }
    }

    fun startCatalogOrManualEntry(
        selected: MedicineLookupResult?,
        detectedExpiryIso: String? = null,
        customNameFallback: String = ""
    ) {
        val defaultLeadDays = syncSettings.value.defaultReminderDays
        val barcodeValue = selected?.barcode?.takeIf { it.isNotBlank() } ?: "NO-BARCODE"
        val resolvedName = selected?.name?.takeIf { it.isNotBlank() } ?: customNameFallback.trim()
        val expiry = detectedExpiryIso
            ?: selected?.detectedExpiryIso
            ?: LocalDate.now(ZoneOffset.UTC).plusYears(1).toString()

        _scanDraft.value = ScanDraftState(
            barcode = barcodeValue,
            barcodeFormat = if (barcodeValue == "NO-BARCODE") "NO_BARCODE" else "CATALOG",
            isLookingUp = false,
            lookupResult = selected,
            name = resolvedName,
            genericName = selected?.genericName.orEmpty(),
            manufacturer = selected?.manufacturer.orEmpty(),
            dosageForm = selected?.dosageForm.orEmpty(),
            strength = selected?.strength.orEmpty(),
            activeIngredients = selected?.activeIngredients.orEmpty(),
            lookupSource = selected?.lookupSource ?: "Manual",
            expiryDateIso = expiry,
            reminderDaysBefore = defaultLeadDays,
            notes = selected?.purposeOrRoute.orEmpty().take(200)
        )
    }

    fun startOcrLabelFlow(ocrLines: List<String>) {
        val fullText = ocrLines.joinToString("\n")
        val detectedExpiry = LocalMedicineCatalog.extractExpiryDateFromText(fullText)
        val catalogMatch = LocalMedicineCatalog.matchFromOcrLines(ocrLines)
        if (catalogMatch != null) {
            startCatalogOrManualEntry(
                selected = catalogMatch.toLookupResult(
                    barcode = catalogMatch.barcodes.firstOrNull() ?: "NO-BARCODE",
                    detectedExpiryIso = detectedExpiry
                ),
                detectedExpiryIso = detectedExpiry
            )
            return
        }

        val nameCandidate = LocalMedicineCatalog.extractBestMedicineNameCandidate(ocrLines).orEmpty()
        val defaultLeadDays = syncSettings.value.defaultReminderDays
        _scanDraft.value = ScanDraftState(
            barcode = "NO-BARCODE",
            barcodeFormat = "OCR_LABEL",
            isLookingUp = nameCandidate.length >= 3,
            name = nameCandidate,
            lookupSource = "Label OCR",
            expiryDateIso = detectedExpiry ?: LocalDate.now(ZoneOffset.UTC).plusYears(1).toString(),
            reminderDaysBefore = defaultLeadDays
        )

        if (nameCandidate.length >= 3) {
            viewModelScope.launch {
                val matches = lookupService.searchByName(nameCandidate)
                val first = matches.firstOrNull()
                _scanDraft.update { current ->
                    if (first != null) {
                        current.copy(
                            isLookingUp = false,
                            lookupResult = first,
                            name = first.name,
                            genericName = first.genericName.orEmpty(),
                            manufacturer = first.manufacturer.orEmpty(),
                            dosageForm = first.dosageForm.orEmpty(),
                            strength = first.strength.orEmpty(),
                            activeIngredients = first.activeIngredients.orEmpty(),
                            lookupSource = "${first.lookupSource} (OCR)",
                            notes = first.purposeOrRoute.orEmpty().take(200)
                        )
                    } else {
                        current.copy(isLookingUp = false)
                    }
                }
            }
        }
    }

    fun startBarcodeScanFlow(rawBarcode: String, format: String) {
        val clean = lookupService.normalizeBarcode(rawBarcode)
        if (clean.isBlank()) {
            _events.tryEmit("Invalid barcode format")
            return
        }
        val gs1Expiry = lookupService.extractGs1ExpiryIso(rawBarcode)
        val defaultLeadDays = syncSettings.value.defaultReminderDays
        _scanDraft.value = ScanDraftState(
            barcode = clean,
            barcodeFormat = format.ifBlank { "BARCODE" },
            isLookingUp = true,
            expiryDateIso = gs1Expiry ?: LocalDate.now(ZoneOffset.UTC).plusYears(1).toString(),
            reminderDaysBefore = defaultLeadDays
        )

        viewModelScope.launch {
            // 1. Immediately sync scanned barcode to Firestore so website & backend see it live
            val scanCreateResult = repository.recordScanEvent(clean, format)
            val scanId = scanCreateResult.getOrNull()
            _scanDraft.update {
                it.copy(
                    scanEventId = scanId,
                    isSyncedToCloud = scanCreateResult.isSuccess
                )
            }

            // 2. Push to optional companion website / Python backend URL if configured
            val webhookUrl = syncSettings.value.webhookBaseUrl
            if (webhookUrl.isNotBlank()) {
                val webhookResult = lookupService.pushScanWebhook(webhookUrl, currentUserId, clean, format)
                _scanDraft.update {
                    it.copy(
                        webhookStatus = if (webhookResult.isSuccess) {
                            "Sent to website webhook"
                        } else {
                            "Webhook sync skipped (${webhookResult.exceptionOrNull()?.message ?: "unreachable"})"
                        }
                    )
                }
            }

            // 3. Check user's own saved cabinet first so repeat scans of previously entered medicines auto-fill
            val savedMatch = (medicinesState.value as? UiState.Success)?.data
                ?.firstOrNull { it.barcode.equals(clean, ignoreCase = true) }

            val lookup = if (savedMatch != null) {
                MedicineLookupResult(
                    found = true,
                    barcode = clean,
                    name = savedMatch.name,
                    genericName = savedMatch.genericName,
                    manufacturer = savedMatch.manufacturer,
                    dosageForm = savedMatch.dosageForm,
                    strength = savedMatch.strength,
                    activeIngredients = savedMatch.activeIngredients,
                    purposeOrRoute = savedMatch.notes,
                    lookupSource = "Saved Cabinet",
                    detectedExpiryIso = gs1Expiry
                )
            } else {
                lookupService.lookupBarcode(rawBarcode)
            }

            if (scanId != null) {
                repository.updateScanEventLookup(
                    scanId = scanId,
                    status = if (lookup.found) ScanLookupStatus.FOUND else ScanLookupStatus.NOT_FOUND,
                    resolvedName = lookup.name.takeIf { it.isNotBlank() }
                )
            }

            _scanDraft.update { current ->
                current.copy(
                    isLookingUp = false,
                    lookupResult = lookup,
                    name = if (lookup.found) lookup.name else current.name,
                    genericName = lookup.genericName.orEmpty(),
                    manufacturer = lookup.manufacturer.orEmpty(),
                    dosageForm = lookup.dosageForm.orEmpty(),
                    strength = lookup.strength.orEmpty(),
                    activeIngredients = lookup.activeIngredients.orEmpty(),
                    lookupSource = lookup.lookupSource,
                    expiryDateIso = lookup.detectedExpiryIso ?: current.expiryDateIso,
                    notes = lookup.purposeOrRoute.orEmpty().take(200)
                )
            }
        }
    }

    fun updateDraftName(value: String) {
        _scanDraft.update { it.copy(name = value, validationError = null) }
    }

    fun updateDraftGenericName(value: String) {
        _scanDraft.update { it.copy(genericName = value) }
    }

    fun updateDraftManufacturer(value: String) {
        _scanDraft.update { it.copy(manufacturer = value) }
    }

    fun updateDraftStrength(value: String) {
        _scanDraft.update { it.copy(strength = value) }
    }

    fun updateDraftDosageForm(value: String) {
        _scanDraft.update { it.copy(dosageForm = value) }
    }

    fun updateDraftExpiryIso(value: String) {
        _scanDraft.update { it.copy(expiryDateIso = value, validationError = null) }
    }

    fun updateDraftExpiryMillis(utcMillis: Long) {
        _scanDraft.update {
            it.copy(
                expiryDateIso = utcEpochMillisToIsoDate(utcMillis),
                validationError = null
            )
        }
    }

    fun updateDraftReminderDays(days: Int) {
        _scanDraft.update { it.copy(reminderDaysBefore = days.coerceIn(1, 365)) }
    }

    fun updateDraftQuantity(quantity: Int) {
        _scanDraft.update { it.copy(quantity = quantity.coerceIn(1, 9999)) }
    }

    fun updateDraftNotes(notes: String) {
        _scanDraft.update { it.copy(notes = notes.take(500)) }
    }

    fun saveDraftMedicine(onSaved: () -> Unit) {
        val draft = _scanDraft.value
        val cleanName = draft.name.trim()
        val cleanBarcode = draft.barcode.trim()
        val cleanExpiry = draft.expiryDateIso.trim()

        if (cleanBarcode.isEmpty()) {
            _scanDraft.update { it.copy(validationError = "Barcode is required") }
            return
        }
        if (cleanName.isEmpty()) {
            _scanDraft.update { it.copy(validationError = "Please enter the medicine name") }
            return
        }
        val expiryMillis = runCatching { isoDateToUtcEpochMillis(cleanExpiry) }.getOrNull()
        if (expiryMillis == null || expiryMillis <= 0L) {
            _scanDraft.update { it.copy(validationError = "Enter a valid expiry date (YYYY-MM-DD)") }
            return
        }

        _scanDraft.update { it.copy(isSaving = true, validationError = null) }

        val medicine = Medicine(
            userId = currentUserId,
            barcode = cleanBarcode,
            name = cleanName,
            genericName = draft.genericName.takeIf { it.isNotBlank() },
            manufacturer = draft.manufacturer.takeIf { it.isNotBlank() },
            dosageForm = draft.dosageForm.takeIf { it.isNotBlank() },
            strength = draft.strength.takeIf { it.isNotBlank() },
            activeIngredients = draft.activeIngredients.takeIf { it.isNotBlank() },
            lookupSource = draft.lookupSource,
            expiryDateIso = cleanExpiry,
            expiryEpochMillis = expiryMillis,
            reminderDaysBefore = draft.reminderDaysBefore.toLong(),
            quantity = draft.quantity.toLong(),
            notes = draft.notes.takeIf { it.isNotBlank() },
            status = MedicineStatus.ACTIVE.name,
            reminderSent = false
        )

        viewModelScope.launch {
            val saveResult = repository.saveMedicine(medicine)
            if (saveResult.isSuccess) {
                val savedId = saveResult.getOrNull().orEmpty()
                val webhookUrl = syncSettings.value.webhookBaseUrl
                if (webhookUrl.isNotBlank()) {
                    lookupService.pushMedicineWebhook(webhookUrl, medicine.copy(id = savedId))
                }
                _scanDraft.update { it.copy(isSaving = false) }
                _events.tryEmit("Saved $cleanName to Doselyn")
                onSaved()
            } else {
                val msg = saveResult.exceptionOrNull()?.localizedMessage ?: "Failed to save medicine"
                _scanDraft.update { it.copy(isSaving = false, validationError = msg) }
            }
        }
    }

    fun updateExistingMedicine(
        medicineId: String,
        name: String,
        expiryDateIso: String,
        reminderDaysBefore: Int,
        quantity: Int,
        notes: String?,
        status: MedicineStatus,
        onComplete: () -> Unit = {}
    ) {
        val expiryMillis = runCatching { isoDateToUtcEpochMillis(expiryDateIso.trim()) }.getOrNull()
        if (name.isBlank() || expiryMillis == null || expiryMillis <= 0L) {
            _events.tryEmit("Enter a valid name and YYYY-MM-DD expiry date")
            return
        }
        viewModelScope.launch {
            val result = repository.updateMedicineDetails(
                medicineId = medicineId,
                name = name,
                expiryDateIso = expiryDateIso,
                expiryEpochMillis = expiryMillis,
                reminderDaysBefore = reminderDaysBefore.toLong(),
                quantity = quantity.toLong(),
                notes = notes,
                status = status
            )
            if (result.isSuccess) {
                _events.tryEmit("Updated $name")
                onComplete()
            } else {
                _events.tryEmit(result.exceptionOrNull()?.localizedMessage ?: "Update failed")
            }
        }
    }

    fun markMedicineStatus(medicine: Medicine, status: MedicineStatus) {
        viewModelScope.launch {
            val res = repository.updateMedicineStatus(
                medicineId = medicine.id,
                status = status,
                reminderSent = medicine.reminderSent
            )
            if (res.isSuccess) {
                _events.tryEmit("${medicine.name} marked ${status.name.lowercase()}")
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to update status")
            }
        }
    }

    fun deleteMedicine(medicine: Medicine, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deleteMedicine(medicine.id)
            if (res.isSuccess) {
                _events.tryEmit("Removed ${medicine.name}")
                onDeleted()
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to remove medicine")
            }
        }
    }

    fun saveWebhookUrl(url: String) {
        viewModelScope.launch {
            prefsRepository.updateWebhookBaseUrl(url)
            _webhookHealthStatus.value = null
            _events.tryEmit(if (url.isBlank()) "Webhook URL cleared" else "Backend URL saved")
        }
    }

    fun testWebhook(url: String) {
        viewModelScope.launch {
            _webhookHealthStatus.value = "Checking..."
            val res = lookupService.testWebhookHealth(url)
            _webhookHealthStatus.value = res.getOrElse {
                "Failed: ${it.localizedMessage ?: "Unreachable"}"
            }
        }
    }

    fun updateDefaultReminderDays(days: Int) {
        viewModelScope.launch {
            prefsRepository.updateDefaultReminderDays(days)
        }
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.updateNotificationsEnabled(enabled)
        }
    }

    private companion object {
        const val TAG = "MediTrackVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
