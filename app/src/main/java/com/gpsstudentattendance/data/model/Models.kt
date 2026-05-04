package com.gpsstudentattendance.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.GeoPoint

enum class UserRole(val value: String) {
    STUDENT("student"),
    LECTURER("lecturer"),
    ADMIN("admin");

    companion object {
        fun fromValue(value: String): UserRole = entries.first { it.value == value }
    }
}

data class User(
    @DocumentId val uid: String = "",
    val email: String = "",
    val name: String = "",
    val role: UserRole = UserRole.STUDENT,
    val studentId: String = "",
    val deviceId: String = "",
    val deviceModel: String = "",
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "uid" to uid,
        "email" to email,
        "name" to name,
        "role" to role.value,
        "studentId" to studentId,
        "deviceId" to deviceId,
        "deviceModel" to deviceModel,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(map: Map<String, Any?>, id: String): User = User(
            uid = id,
            email = map["email"] as? String ?: "",
            name = map["name"] as? String ?: "",
            role = UserRole.fromValue(map["role"] as? String ?: "student"),
            studentId = map["studentId"] as? String ?: "",
            deviceId = map["deviceId"] as? String ?: "",
            deviceModel = map["deviceModel"] as? String ?: "",
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now(),
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

data class ClassInfo(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val lecturerId: String = "",
    val lecturerName: String = "",
    val location: GeoPoint = GeoPoint(0.0, 0.0),
    val locationName: String = "",
    val radiusMeters: Double = 50.0,
    val studentIds: List<String> = emptyList(),
    val studentCount: Int = 0,
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "name" to name,
        "code" to code,
        "lecturerId" to lecturerId,
        "lecturerName" to lecturerName,
        "location" to location,
        "locationName" to locationName,
        "radiusMeters" to radiusMeters,
        "studentIds" to studentIds,
        "studentCount" to studentCount,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(map: Map<String, Any?>, id: String): ClassInfo = ClassInfo(
            id = id,
            name = map["name"] as? String ?: "",
            code = map["code"] as? String ?: "",
            lecturerId = map["lecturerId"] as? String ?: "",
            lecturerName = map["lecturerName"] as? String ?: "",
            location = map["location"] as? GeoPoint ?: GeoPoint(0.0, 0.0),
            locationName = map["locationName"] as? String ?: "",
            radiusMeters = (map["radiusMeters"] as? Number)?.toDouble() ?: 50.0,
            studentIds = (map["studentIds"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            studentCount = (map["studentCount"] as? Number)?.toInt() ?: 0,
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now(),
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

data class AttendanceSession(
    @DocumentId val id: String = "",
    val classId: String = "",
    val className: String = "",
    val lecturerId: String = "",
    val sessionCode: String = "",
    val startTime: Timestamp = Timestamp.now(),
    val endTime: Timestamp? = null,
    val status: SessionStatus = SessionStatus.OPEN,
    val lateThresholdMinutes: Int = 15,
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "classId" to classId,
        "className" to className,
        "lecturerId" to lecturerId,
        "sessionCode" to sessionCode,
        "startTime" to startTime,
        "endTime" to endTime,
        "status" to status.value,
        "lateThresholdMinutes" to lateThresholdMinutes,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(map: Map<String, Any?>, id: String): AttendanceSession = AttendanceSession(
            id = id,
            classId = map["classId"] as? String ?: "",
            className = map["className"] as? String ?: "",
            lecturerId = map["lecturerId"] as? String ?: "",
            sessionCode = map["sessionCode"] as? String ?: "",
            startTime = map["startTime"] as? Timestamp ?: Timestamp.now(),
            endTime = map["endTime"] as? Timestamp,
            status = SessionStatus.fromValue(map["status"] as? String ?: "open"),
            lateThresholdMinutes = (map["lateThresholdMinutes"] as? Number)?.toInt() ?: 15,
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now(),
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

enum class SessionStatus(val value: String) {
    OPEN("open"),
    CLOSED("closed");

    companion object {
        fun fromValue(value: String): SessionStatus = entries.firstOrNull { it.value == value } ?: OPEN
    }
}

data class AttendanceRecord(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val classId: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val timestamp: Timestamp = Timestamp.now(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracy: Float = 0f,
    val distanceFromClassroom: Double = 0.0,
    val deviceId: String = "",
    val status: AttendanceStatus = AttendanceStatus.PRESENT,
    val rejectionReason: String? = null,
    val verificationMethod: String = "biometric_gps_device",
    val isMockLocation: Boolean = false,
    val createdAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "sessionId" to sessionId,
        "classId" to classId,
        "userId" to userId,
        "studentId" to studentId,
        "studentName" to studentName,
        "timestamp" to timestamp,
        "latitude" to latitude,
        "longitude" to longitude,
        "accuracy" to accuracy,
        "distanceFromClassroom" to distanceFromClassroom,
        "deviceId" to deviceId,
        "status" to status.value,
        "rejectionReason" to rejectionReason,
        "verificationMethod" to verificationMethod,
        "isMockLocation" to isMockLocation,
        "createdAt" to createdAt
    )

    companion object {
        fun fromMap(map: Map<String, Any?>, id: String): AttendanceRecord = AttendanceRecord(
            id = id,
            sessionId = map["sessionId"] as? String ?: "",
            classId = map["classId"] as? String ?: "",
            userId = map["userId"] as? String ?: "",
            studentId = map["studentId"] as? String ?: "",
            studentName = map["studentName"] as? String ?: "",
            timestamp = map["timestamp"] as? Timestamp ?: Timestamp.now(),
            latitude = (map["latitude"] as? Number)?.toDouble() ?: 0.0,
            longitude = (map["longitude"] as? Number)?.toDouble() ?: 0.0,
            accuracy = (map["accuracy"] as? Number)?.toFloat() ?: 0f,
            distanceFromClassroom = (map["distanceFromClassroom"] as? Number)?.toDouble() ?: 0.0,
            deviceId = map["deviceId"] as? String ?: "",
            status = AttendanceStatus.fromValue(map["status"] as? String ?: "present"),
            rejectionReason = map["rejectionReason"] as? String,
            verificationMethod = map["verificationMethod"] as? String ?: "biometric_gps_device",
            isMockLocation = map["isMockLocation"] as? Boolean ?: false,
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

enum class AttendanceStatus(val value: String) {
    PRESENT("present"),
    LATE("late"),
    REJECTED("rejected");

    companion object {
        fun fromValue(value: String): AttendanceStatus = entries.firstOrNull { it.value == value } ?: PRESENT
    }
}
