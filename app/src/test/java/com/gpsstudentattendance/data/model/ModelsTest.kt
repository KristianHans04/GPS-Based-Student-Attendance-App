package com.gpsstudentattendance.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelsTest {

    @Test
    fun `UserRole fromValue maps correctly`() {
        assertEquals(UserRole.STUDENT, UserRole.fromValue("student"))
        assertEquals(UserRole.LECTURER, UserRole.fromValue("lecturer"))
        assertEquals(UserRole.ADMIN, UserRole.fromValue("admin"))
    }

    @Test
    fun `SessionStatus fromValue maps correctly`() {
        assertEquals(SessionStatus.OPEN, SessionStatus.fromValue("open"))
        assertEquals(SessionStatus.CLOSED, SessionStatus.fromValue("closed"))
        assertEquals(SessionStatus.OPEN, SessionStatus.fromValue("unknown"))
    }

    @Test
    fun `AttendanceStatus fromValue maps correctly`() {
        assertEquals(AttendanceStatus.PRESENT, AttendanceStatus.fromValue("present"))
        assertEquals(AttendanceStatus.LATE, AttendanceStatus.fromValue("late"))
        assertEquals(AttendanceStatus.REJECTED, AttendanceStatus.fromValue("rejected"))
        assertEquals(AttendanceStatus.PRESENT, AttendanceStatus.fromValue("unknown"))
    }

    @Test
    fun `User toMap and fromMap roundtrip`() {
        val user = User(
            uid = "test-uid",
            email = "test@test.com",
            name = "Test User",
            role = UserRole.STUDENT,
            studentId = "STU001",
            deviceId = "device123",
            deviceModel = "Samsung Galaxy"
        )
        val map = user.toMap()
        val restored = User.fromMap(map, "test-uid")

        assertEquals(user.uid, restored.uid)
        assertEquals(user.email, restored.email)
        assertEquals(user.name, restored.name)
        assertEquals(user.role, restored.role)
        assertEquals(user.studentId, restored.studentId)
        assertEquals(user.deviceId, restored.deviceId)
    }

    @Test
    fun `AttendanceRecord toMap preserves all fields`() {
        val record = AttendanceRecord(
            sessionId = "sess1",
            classId = "class1",
            userId = "user1",
            studentId = "STU001",
            studentName = "Test Student",
            latitude = 6.5244,
            longitude = 3.3792,
            accuracy = 10f,
            distanceFromClassroom = 25.0,
            deviceId = "device1",
            status = AttendanceStatus.PRESENT,
            isMockLocation = false
        )
        val map = record.toMap()

        assertEquals("sess1", map["sessionId"])
        assertEquals("class1", map["classId"])
        assertEquals("user1", map["userId"])
        assertEquals(6.5244, map["latitude"])
        assertEquals(3.3792, map["longitude"])
        assertEquals("present", map["status"])
    }

    @Test
    fun `User fromMap handles missing fields`() {
        val map = mapOf<String, Any?>("email" to "test@test.com")
        val user = User.fromMap(map, "uid1")

        assertEquals("uid1", user.uid)
        assertEquals("test@test.com", user.email)
        assertEquals("", user.name)
        assertEquals(UserRole.STUDENT, user.role)
    }

    @Test
    fun `ClassInfo toMap contains all fields`() {
        val classInfo = ClassInfo(
            name = "Test Class",
            code = "TC101",
            lecturerId = "lec1",
            lecturerName = "Dr. Test",
            radiusMeters = 75.0,
            studentCount = 5
        )
        val map = classInfo.toMap()

        assertEquals("Test Class", map["name"])
        assertEquals("TC101", map["code"])
        assertEquals("lec1", map["lecturerId"])
        assertEquals(75.0, map["radiusMeters"])
        assertEquals(5, map["studentCount"])
    }
}
