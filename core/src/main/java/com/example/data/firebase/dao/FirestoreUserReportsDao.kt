package com.example.data.firebase.dao

import android.content.Context
import android.util.Log
import com.example.core.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.FirestoreUserReportEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Data Access Object for the Cloud Firestore 'user_reports' collection.
 * Enables citizens to submit, track, and receive official updates on civic issues in Balasore.
 */
class FirestoreUserReportsDao(private val context: Context) {

    private val db: FirebaseFirestore? by lazy {
        try {
            val dbId = com.example.data.firebase.getFirestoreDatabaseId(context)
            FirebaseFirestore.getInstance(dbId)
        } catch (e: Exception) {
            Log.w(TAG, "Failed initializing Firestore with named DB: ${e.message}")
            null
        }
    }

    private val reportsCollection
        get() = db?.collection(COLLECTION_NAME)

    private fun currentSignedInUid(): String? = try {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            FirebaseAuth.getInstance().currentUser?.uid
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Real-time Flow of all public citizen reports in Balasore.
     */
    fun observeAllReports(limitCount: Long = 50): Flow<List<FirestoreUserReportEntity>> {
        val col = reportsCollection ?: throw IllegalStateException("Firestore database uninitialized")
        return col.orderBy("reportedTimestamp", Query.Direction.DESCENDING)
            .limit(limitCount)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { doc ->
                    FirestoreUserReportEntity.fromFirestoreMap(doc.data ?: emptyMap()).copy(id = doc.id)
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, COLLECTION_NAME)
                emit(emptyList())
            }
            .flowOn(Dispatchers.IO)
    }

    /**
     * Real-time Flow of reports submitted specifically by the current user.
     */
    fun observeUserReports(userId: String): Flow<List<FirestoreUserReportEntity>> {
        val col = reportsCollection ?: throw IllegalStateException("Firestore database uninitialized")
        return col.whereEqualTo("userId", userId)
            .orderBy("reportedTimestamp", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { doc ->
                    FirestoreUserReportEntity.fromFirestoreMap(doc.data ?: emptyMap()).copy(id = doc.id)
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, COLLECTION_NAME)
                emit(emptyList())
            }
            .flowOn(Dispatchers.IO)
    }

    /**
     * Submits a new citizen civic issue report to Firestore (requires Google Sign-In).
     */
    suspend fun submitReport(report: FirestoreUserReportEntity): Result<String> = withContext(Dispatchers.IO) {
        val col = reportsCollection ?: return@withContext Result.failure(Exception("Firestore not initialized"))
        val signedInUid = currentSignedInUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in with Google to submit reports."))
        val docId = report.id.ifBlank { col.document().id }
        val path = "$COLLECTION_NAME/$docId"
        try {
            val now = System.currentTimeMillis()
            val finalReport = report.copy(
                id = docId,
                userId = signedInUid,
                reportedTimestamp = if (report.reportedTimestamp > 0) report.reportedTimestamp else now,
                lastUpdatedTimestamp = now
            )
            col.document(docId).set(finalReport.toFirestoreMap(), SetOptions.merge()).await()
            Log.d(TAG, "Citizen civic report submitted successfully: $docId")
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Updates status (e.g. IN_PROGRESS, RESOLVED) and official resolution notes of a report.
     */
    suspend fun updateReportStatus(
        reportId: String,
        newStatus: String,
        notes: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "$COLLECTION_NAME/$reportId"
        try {
            val col = reportsCollection ?: return@withContext Result.failure(Exception("Firestore not initialized"))
            if (currentSignedInUid() == null) {
                return@withContext Result.failure(IllegalStateException("Sign in with Google to update reports."))
            }
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "lastUpdatedTimestamp" to System.currentTimeMillis()
            )
            if (notes != null) {
                updates["resolutionNotes"] = notes
            }
            col.document(reportId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes a user report.
     */
    suspend fun deleteReport(reportId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "$COLLECTION_NAME/$reportId"
        try {
            val col = reportsCollection ?: return@withContext Result.failure(Exception("Firestore not initialized"))
            if (currentSignedInUid() == null) {
                return@withContext Result.failure(IllegalStateException("Sign in with Google to delete reports."))
            }
            col.document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "FirestoreUserReportsDao"
        const val COLLECTION_NAME = "user_reports"
    }
}
