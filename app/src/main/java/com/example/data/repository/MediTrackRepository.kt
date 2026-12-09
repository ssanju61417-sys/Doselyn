package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Medicine
import com.example.data.model.MedicineStatus
import com.example.data.model.ScanEvent
import com.example.data.model.ScanLookupStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MediTrackRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeMedicines(userId: String): Flow<List<Medicine>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        val path = "users/$uid/medicines"
        emitAll(
            db.collection("users").document(uid).collection("medicines")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Medicine::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<Medicine> { it.expiryEpochMillis }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeScanEvents(userId: String): Flow<List<ScanEvent>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        val path = "users/$uid/scan_events"
        emitAll(
            db.collection("users").document(uid).collection("scan_events")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScanEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordScanEvent(barcode: String, barcodeFormat: String): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scan_events"
        return try {
            val uid = requireUserId()
            val cleanBarcode = barcode.trim().take(64)
            require(cleanBarcode.isNotEmpty()) { "Barcode cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("scan_events").document()
            docPath = docRef.path
            val event = ScanEvent(
                userId = uid,
                barcode = cleanBarcode,
                barcodeFormat = barcodeFormat.trim().ifEmpty { "BARCODE" }.take(40),
                lookupStatus = ScanLookupStatus.PENDING.name
            )
            docRef.set(event.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateScanEventLookup(
        scanId: String,
        status: ScanLookupStatus,
        resolvedName: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scan_events/$scanId"
        return try {
            val uid = requireUserId()
            require(scanId.isNotBlank()) { "Scan ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("scan_events").document(scanId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "lookupStatus" to status.name,
                "resolvedName" to resolvedName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.update(updates as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveMedicine(medicine: Medicine): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines"
        return try {
            val uid = requireUserId()
            require(medicine.barcode.trim().isNotEmpty()) { "Barcode is required" }
            require(medicine.name.trim().isNotEmpty()) { "Medicine name is required" }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(medicine.expiryDateIso.trim())) {
                "Expiry date must be YYYY-MM-DD"
            }
            require(medicine.expiryEpochMillis > 0L) { "Expiry timestamp must be valid" }

            val docRef = db.collection("users").document(uid).collection("medicines").document()
            docPath = docRef.path
            docRef.set(medicine.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMedicineDetails(
        medicineId: String,
        name: String,
        expiryDateIso: String,
        expiryEpochMillis: Long,
        reminderDaysBefore: Long,
        quantity: Long,
        notes: String?,
        status: MedicineStatus
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines/$medicineId"
        return try {
            val uid = requireUserId()
            require(medicineId.isNotBlank()) { "Medicine ID cannot be blank" }
            require(name.trim().isNotEmpty()) { "Medicine name cannot be blank" }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(expiryDateIso.trim())) {
                "Expiry date must be YYYY-MM-DD"
            }

            val docRef = db.collection("users").document(uid).collection("medicines").document(medicineId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "name" to name.trim().take(120),
                "expiryDateIso" to expiryDateIso.trim(),
                "expiryEpochMillis" to expiryEpochMillis,
                "reminderDaysBefore" to reminderDaysBefore.coerceIn(1L, 365L),
                "quantity" to quantity.coerceIn(1L, 9999L),
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "status" to status.name,
                "reminderSent" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.update(updates as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMedicineStatus(
        medicineId: String,
        status: MedicineStatus,
        reminderSent: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines/$medicineId"
        return try {
            val uid = requireUserId()
            require(medicineId.isNotBlank()) { "Medicine ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("medicines").document(medicineId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "reminderSent" to reminderSent,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMedicine(medicineId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines/$medicineId"
        return try {
            val uid = requireUserId()
            require(medicineId.isNotBlank()) { "Medicine ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("medicines").document(medicineId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
