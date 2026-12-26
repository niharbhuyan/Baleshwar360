package com.example.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.core.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

enum class CarpoolCorridor(
    val code: String,
    val labelEn: String,
    val labelOd: String
) {
    STATION_REMUNA("STATION_REMUNA", "Station ↔ Remuna", "ଷ୍ଟେସନ୍ ↔ ରେମୁଣା"),
    BALGOPALPUR_INDUSTRIAL("BALGOPALPUR_INDUSTRIAL", "Balgopalpur Ind. Estate", "ବାଲଗୋପାଳପୁର ଶିଳ୍ପାଞ୍ଚଳ"),
    FM_UNIVERSITY("FM_UNIVERSITY", "FM University / Nuapadhi", "ଫକୀର ମୋହନ ବିଶ୍ୱବିଦ୍ୟାଳୟ"),
    NH16_CUTTACK_BBSR("NH16_CUTTACK_BBSR", "NH-16 Cuttack / BBSR", "NH-16 କଟକ / ଭୁବନେଶ୍ୱର"),
    CHANDIPUR_COAST("CHANDIPUR_COAST", "Chandipur Coast", "ଚାନ୍ଦିପୁର ଉପକୂଳ");

    companion object {
        fun fromCode(raw: String?): CarpoolCorridor =
            entries.firstOrNull { it.code == raw } ?: STATION_REMUNA
    }
}

enum class CarpoolStatus(val code: String) {
    OPEN("OPEN"),
    FULL("FULL"),
    CANCELLED("CANCELLED");

    companion object {
        fun fromCode(raw: String?): CarpoolStatus =
            entries.firstOrNull { it.code == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class CarpoolRide(
    @DocumentId val id: String = "",
    val userId: String = "",
    val driverName: String = "",
    val origin: String = "",
    val destination: String = "",
    val corridor: String = CarpoolCorridor.STATION_REMUNA.code,
    val departureWindow: String = "",
    val seatsAvailable: Int = 1,
    val fareContributionInr: Int = 0,
    val vehicleType: String = "Hatchback",
    val contactHint: String = "",
    val status: String = CarpoolStatus.OPEN.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HeritagePassportStamp(
    @DocumentId val id: String = "",
    val userId: String = "",
    val stampId: String = "",
    val siteTitle: String = "",
    val stampBadge: String = "",
    val notes: String = "",
    @ServerTimestamp val earnedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudTravelJournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val locationName: String = "",
    val category: String = "Beach",
    val notes: String = "",
    val moodTag: String = "Inspired",
    val rating: Int = 5,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Google Sign-In gated Firestore repository for:
 * - Balasore Daily Carpool & NH-16 Commute Share (/carpool_rides)
 * - Cloud-Synced Heritage Passport Stamps (/users/{uid}/heritage_passport)
 * - Cloud-Synced Travel Journal (/users/{uid}/travel_journal)
 */
class NextGenCloudRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            com.example.data.firebase.getFirestoreDatabaseId(context.applicationContext)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to use cloud features.")
    }

    // ------------------------------------------------------------------------
    // 1. BALASORE DAILY CARPOOL & NH-16 COMMUTE SHARE
    // ------------------------------------------------------------------------

    fun observeActiveCarpoolRides(): Flow<List<CarpoolRide>> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank()) return emptyFlow()

        return flow {
            val path = "carpool_rides"
            emitAll(
                db.collection(path)
                    .whereIn("status", listOf("OPEN", "FULL"))
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            CarpoolRide::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    suspend fun postCarpoolRide(
        driverName: String,
        origin: String,
        destination: String,
        corridor: CarpoolCorridor,
        departureWindow: String,
        seatsAvailable: Int,
        fareContributionInr: Int,
        vehicleType: String,
        contactHint: String
    ): Result<String> {
        var docPath = "carpool_rides"
        return try {
            val uid = requireUserId()
            val safeDriver = driverName.trim().take(100).ifBlank { "Balasore Commuter" }
            val safeOrigin = origin.trim().take(120)
            val safeDestination = destination.trim().take(120)
            val safeDeparture = departureWindow.trim().take(80)
            require(safeOrigin.isNotBlank()) { "Origin cannot be empty." }
            require(safeDestination.isNotBlank()) { "Destination cannot be empty." }
            require(safeDeparture.isNotBlank()) { "Departure window cannot be empty." }

            val clampedSeats = seatsAvailable.coerceIn(1, 6)
            val clampedFare = fareContributionInr.coerceIn(0, 2000)
            val rideId = "ride_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("carpool_rides").document(rideId)
            docPath = docRef.path

            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "driverName" to safeDriver,
                "origin" to safeOrigin,
                "destination" to safeDestination,
                "corridor" to corridor.code,
                "departureWindow" to safeDeparture,
                "seatsAvailable" to clampedSeats,
                "fareContributionInr" to clampedFare,
                "vehicleType" to vehicleType.trim().take(40).ifBlank { "Hatchback" },
                "contactHint" to contactHint.trim().take(120),
                "status" to CarpoolStatus.OPEN.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(rideId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCarpoolSeatsOrStatus(
        rideId: String,
        seatsAvailable: Int,
        status: CarpoolStatus
    ): Result<Unit> {
        val docPath = "carpool_rides/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank()) { "Ride ID is required." }
            val clampedSeats = seatsAvailable.coerceIn(0, 6)
            db.collection("carpool_rides").document(rideId).update(
                mapOf(
                    "seatsAvailable" to clampedSeats,
                    "status" to status.code,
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

    suspend fun deleteCarpoolRide(rideId: String): Result<Unit> {
        val docPath = "carpool_rides/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank()) { "Ride ID is required." }
            db.collection("carpool_rides").document(rideId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------------
    // 2. CLOUD-SYNCED HERITAGE PASSPORT & TRAVEL JOURNAL
    // ------------------------------------------------------------------------

    fun observeHeritagePassportStamps(): Flow<List<HeritagePassportStamp>> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return emptyFlow()

        return flow {
            val path = "users/$uid/heritage_passport"
            emitAll(
                db.collection("users").document(uid).collection("heritage_passport")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            HeritagePassportStamp::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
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
    }

    suspend fun upsertHeritagePassportStamp(
        stampId: String,
        siteTitle: String,
        stampBadge: String,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/heritage_passport/$stampId"
        return try {
            val uid = requireUserId()
            require(stampId.isNotBlank()) { "Stamp ID cannot be blank." }
            val docRef = db.collection("users").document(uid)
                .collection("heritage_passport").document(stampId)
            docPath = docRef.path

            val safeTitle = siteTitle.trim().take(180).ifBlank { stampId }
            val safeBadge = stampBadge.trim().take(100).ifBlank { "Heritage Stamp" }
            val safeNotes = notes.trim().take(500)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "siteTitle" to safeTitle,
                        "stampBadge" to safeBadge,
                        "notes" to safeNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "stampId" to stampId,
                        "siteTitle" to safeTitle,
                        "stampBadge" to safeBadge,
                        "notes" to safeNotes,
                        "earnedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHeritagePassportStamp(stampId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/heritage_passport/$stampId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("heritage_passport").document(stampId)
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

    fun observeCloudTravelJournal(): Flow<List<CloudTravelJournalEntry>> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return emptyFlow()

        return flow {
            val path = "users/$uid/travel_journal"
            emitAll(
                db.collection("users").document(uid).collection("travel_journal")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            CloudTravelJournalEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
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
    }

    suspend fun saveCloudTravelJournalEntry(
        title: String,
        locationName: String,
        category: String,
        notes: String,
        moodTag: String,
        rating: Int
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/travel_journal"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(160)
            val safeLocation = locationName.trim().take(160)
            val safeNotes = notes.trim().take(2000)
            require(safeTitle.isNotBlank()) { "Journal title cannot be blank." }
            require(safeLocation.isNotBlank()) { "Location cannot be blank." }
            require(safeNotes.isNotBlank()) { "Notes cannot be blank." }

            val entryId = "jrn_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid)
                .collection("travel_journal").document(entryId)
            docPath = docRef.path

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "locationName" to safeLocation,
                    "category" to category.trim().take(60).ifBlank { "Heritage" },
                    "notes" to safeNotes,
                    "moodTag" to moodTag.trim().take(50).ifBlank { "Memorable" },
                    "rating" to rating.coerceIn(1, 5),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(entryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudTravelJournalEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/travel_journal/$entryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("travel_journal").document(entryId)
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
