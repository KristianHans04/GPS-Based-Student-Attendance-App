package com.gpsstudentattendance.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import com.gpsstudentattendance.data.model.ClassInfo
import com.gpsstudentattendance.util.AppException
import com.gpsstudentattendance.util.AppResult
import com.gpsstudentattendance.util.toAppException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClassRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    suspend fun createClass(
        name: String,
        code: String,
        lecturerId: String,
        lecturerName: String,
        location: GeoPoint,
        locationName: String,
        radiusMeters: Double
    ): AppResult<ClassInfo> {
        return try {
            // Check code uniqueness
            val existing = firestore.collection("classes")
                .whereEqualTo("code", code).get().await()
            if (!existing.isEmpty) {
                return AppResult.Error(AppException.Unknown(Exception("Class code '$code' already exists")))
            }

            val docRef = firestore.collection("classes").document()
            val classInfo = ClassInfo(
                id = docRef.id,
                name = name,
                code = code,
                lecturerId = lecturerId,
                lecturerName = lecturerName,
                location = location,
                locationName = locationName,
                radiusMeters = radiusMeters,
                studentIds = emptyList(),
                studentCount = 0,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            docRef.set(classInfo.toMap()).await()
            AppResult.Success(classInfo)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun updateClass(
        classId: String,
        name: String,
        location: GeoPoint,
        locationName: String,
        radiusMeters: Double
    ): AppResult<Unit> {
        return try {
            firestore.collection("classes").document(classId).update(
                mapOf(
                    "name" to name,
                    "location" to location,
                    "locationName" to locationName,
                    "radiusMeters" to radiusMeters,
                    "updatedAt" to Timestamp.now()
                )
            ).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun deleteClass(classId: String): AppResult<Unit> {
        return try {
            firestore.collection("classes").document(classId).delete().await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun getClass(classId: String): AppResult<ClassInfo> {
        return try {
            val doc = firestore.collection("classes").document(classId).get().await()
            if (!doc.exists()) return AppResult.Error(AppException.Unknown(Exception("Class not found")))
            val classInfo = ClassInfo.fromMap(doc.data ?: return AppResult.Error(AppException.Unknown()), doc.id)
            AppResult.Success(classInfo)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    fun observeLecturerClasses(lecturerId: String): Flow<List<ClassInfo>> = callbackFlow {
        val listener = firestore.collection("classes")
            .whereEqualTo("lecturerId", lecturerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val classes = snapshot?.documents?.mapNotNull { doc ->
                    doc.data?.let { ClassInfo.fromMap(it, doc.id) }
                } ?: emptyList()
                trySend(classes)
            }
        awaitClose { listener.remove() }
    }

    fun observeStudentClasses(studentUid: String): Flow<List<ClassInfo>> = callbackFlow {
        val listener = firestore.collection("classes")
            .whereArrayContains("studentIds", studentUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val classes = snapshot?.documents?.mapNotNull { doc ->
                    doc.data?.let { ClassInfo.fromMap(it, doc.id) }
                } ?: emptyList()
                trySend(classes)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getAllClasses(): AppResult<List<ClassInfo>> {
        return try {
            val snapshot = firestore.collection("classes").get().await()
            val classes = snapshot.documents.mapNotNull { doc ->
                doc.data?.let { ClassInfo.fromMap(it, doc.id) }
            }
            AppResult.Success(classes)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun joinClassByCode(code: String, studentUid: String): AppResult<ClassInfo> {
        return try {
            val snapshot = firestore.collection("classes")
                .whereEqualTo("code", code).get().await()
            if (snapshot.isEmpty) {
                return AppResult.Error(AppException.Unknown(Exception("No class found with code '$code'")))
            }
            val doc = snapshot.documents.first()
            val classInfo = ClassInfo.fromMap(doc.data ?: return AppResult.Error(AppException.Unknown()), doc.id)

            if (studentUid in classInfo.studentIds) {
                return AppResult.Error(AppException.Unknown(Exception("You are already enrolled in this class")))
            }

            firestore.collection("classes").document(doc.id).update(
                mapOf(
                    "studentIds" to FieldValue.arrayUnion(studentUid),
                    "studentCount" to FieldValue.increment(1),
                    "updatedAt" to Timestamp.now()
                )
            ).await()

            AppResult.Success(classInfo.copy(
                studentIds = classInfo.studentIds + studentUid,
                studentCount = classInfo.studentCount + 1
            ))
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun leaveClass(classId: String, studentUid: String): AppResult<Unit> {
        return try {
            firestore.collection("classes").document(classId).update(
                mapOf(
                    "studentIds" to FieldValue.arrayRemove(studentUid),
                    "studentCount" to FieldValue.increment(-1),
                    "updatedAt" to Timestamp.now()
                )
            ).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun removeStudent(classId: String, studentUid: String): AppResult<Unit> {
        return leaveClass(classId, studentUid)
    }
}
