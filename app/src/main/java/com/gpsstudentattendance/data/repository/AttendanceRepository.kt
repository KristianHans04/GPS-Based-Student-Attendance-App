package com.gpsstudentattendance.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gpsstudentattendance.data.model.AttendanceRecord
import com.gpsstudentattendance.data.model.AttendanceSession
import com.gpsstudentattendance.data.model.AttendanceStatus
import com.gpsstudentattendance.data.model.SessionStatus
import com.gpsstudentattendance.util.AppException
import com.gpsstudentattendance.util.AppResult
import com.gpsstudentattendance.util.GeoUtils
import com.gpsstudentattendance.util.toAppException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttendanceRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    // ---- Session management (lecturer) ----

    suspend fun openSession(
        classId: String,
        className: String,
        lecturerId: String,
        lateThresholdMinutes: Int = 15
    ): AppResult<AttendanceSession> {
        return try {
            // Check if there's already an open session for this class
            val existing = firestore.collection("attendanceSessions")
                .whereEqualTo("classId", classId)
                .whereEqualTo("status", SessionStatus.OPEN.value)
                .get().await()
            if (!existing.isEmpty) {
                return AppResult.Error(
                    AppException.Unknown(Exception("This class already has an open session"))
                )
            }

            val docRef = firestore.collection("attendanceSessions").document()
            val session = AttendanceSession(
                id = docRef.id,
                classId = classId,
                className = className,
                lecturerId = lecturerId,
                sessionCode = GeoUtils.generateSessionCode(),
                startTime = Timestamp.now(),
                status = SessionStatus.OPEN,
                lateThresholdMinutes = lateThresholdMinutes,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            docRef.set(session.toMap()).await()
            AppResult.Success(session)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun closeSession(sessionId: String): AppResult<Unit> {
        return try {
            firestore.collection("attendanceSessions").document(sessionId).update(
                mapOf(
                    "status" to SessionStatus.CLOSED.value,
                    "endTime" to Timestamp.now(),
                    "updatedAt" to Timestamp.now()
                )
            ).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun getSessionByCode(code: String): AppResult<AttendanceSession> {
        return try {
            val snapshot = firestore.collection("attendanceSessions")
                .whereEqualTo("sessionCode", code)
                .whereEqualTo("status", SessionStatus.OPEN.value)
                .get().await()
            if (snapshot.isEmpty) {
                return AppResult.Error(AppException.SessionNotFound())
            }
            val doc = snapshot.documents.first()
            val session = AttendanceSession.fromMap(
                doc.data ?: return AppResult.Error(AppException.Unknown()),
                doc.id
            )
            AppResult.Success(session)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    fun observeOpenSessions(lecturerId: String): Flow<List<AttendanceSession>> = callbackFlow {
        val listener = firestore.collection("attendanceSessions")
            .whereEqualTo("lecturerId", lecturerId)
            .whereEqualTo("status", SessionStatus.OPEN.value)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val sessions = snapshot?.documents?.mapNotNull { doc ->
                    doc.data?.let { AttendanceSession.fromMap(it, doc.id) }
                } ?: emptyList()
                trySend(sessions)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getSessionHistory(classId: String): AppResult<List<AttendanceSession>> {
        return try {
            val snapshot = firestore.collection("attendanceSessions")
                .whereEqualTo("classId", classId)
                .orderBy("startTime", Query.Direction.DESCENDING)
                .get().await()
            val sessions = snapshot.documents.mapNotNull { doc ->
                doc.data?.let { AttendanceSession.fromMap(it, doc.id) }
            }
            AppResult.Success(sessions)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    // Observe active sessions for classes the student is enrolled in
    fun observeActiveSessionsForClasses(classIds: List<String>): Flow<List<AttendanceSession>> = callbackFlow {
        if (classIds.isEmpty()) {
            trySend(emptyList())
            awaitClose()
            return@callbackFlow
        }

        // Firestore whereIn supports max 30 items
        val chunkedIds = classIds.take(30)
        val listener = firestore.collection("attendanceSessions")
            .whereIn("classId", chunkedIds)
            .whereEqualTo("status", SessionStatus.OPEN.value)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val sessions = snapshot?.documents?.mapNotNull { doc ->
                    doc.data?.let { AttendanceSession.fromMap(it, doc.id) }
                } ?: emptyList()
                trySend(sessions)
            }
        awaitClose { listener.remove() }
    }

    // ---- Attendance records (student) ----

    suspend fun submitAttendance(record: AttendanceRecord): AppResult<AttendanceRecord> {
        return try {
            // Check for duplicate
            val existing = firestore.collection("attendanceRecords")
                .whereEqualTo("sessionId", record.sessionId)
                .whereEqualTo("userId", record.userId)
                .get().await()

            val previousAttempt = existing.documents.firstOrNull()?.let { doc ->
                doc.data?.let { AttendanceRecord.fromMap(it, doc.id) }
            }

            if (previousAttempt != null &&
                (previousAttempt.status == AttendanceStatus.PRESENT || previousAttempt.status == AttendanceStatus.LATE)
            ) {
                return AppResult.Error(AppException.DuplicateAttendance())
            }

            val docRef = firestore.collection("attendanceRecords").document()
            val recordWithId = record.copy(id = docRef.id)
            docRef.set(recordWithId.toMap()).await()
            AppResult.Success(recordWithId)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    // Real-time session attendance for lecturer active view
    fun observeSessionRecords(sessionId: String): Flow<List<AttendanceRecord>> = callbackFlow {
        val listener = firestore.collection("attendanceRecords")
            .whereEqualTo("sessionId", sessionId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val records = snapshot?.documents?.mapNotNull { doc ->
                    doc.data?.let { AttendanceRecord.fromMap(it, doc.id) }
                } ?: emptyList()
                trySend(records)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getSessionRecords(sessionId: String): AppResult<List<AttendanceRecord>> {
        return try {
            val snapshot = firestore.collection("attendanceRecords")
                .whereEqualTo("sessionId", sessionId)
                .get().await()
            val records = snapshot.documents.mapNotNull { doc ->
                doc.data?.let { AttendanceRecord.fromMap(it, doc.id) }
            }
            AppResult.Success(records)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun getStudentHistory(userId: String): AppResult<List<AttendanceRecord>> {
        return try {
            val snapshot = firestore.collection("attendanceRecords")
                .whereEqualTo("userId", userId)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get().await()
            val records = snapshot.documents.mapNotNull { doc ->
                doc.data?.let { AttendanceRecord.fromMap(it, doc.id) }
            }
            AppResult.Success(records)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun getClassRecords(classId: String): AppResult<List<AttendanceRecord>> {
        return try {
            val snapshot = firestore.collection("attendanceRecords")
                .whereEqualTo("classId", classId)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get().await()
            val records = snapshot.documents.mapNotNull { doc ->
                doc.data?.let { AttendanceRecord.fromMap(it, doc.id) }
            }
            AppResult.Success(records)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }
}
