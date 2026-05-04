package com.gpsstudentattendance.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoUtilsTest {

    @Test
    fun `distance between same point is zero`() {
        val distance = GeoUtils.distanceMeters(0.0, 0.0, 0.0, 0.0)
        assertEquals(0.0, distance, 0.01)
    }

    @Test
    fun `distance between known coordinates is accurate`() {
        val distance = GeoUtils.distanceMeters(6.5244, 3.3792, 9.0579, 7.4951)
        assertTrue("Distance should be ~534km, got ${distance / 1000}km", distance > 500_000 && distance < 570_000)
    }

    @Test
    fun `short distance calculation is accurate`() {
        val lat1 = 6.5244
        val lng1 = 3.3792
        val lat2 = 6.5253
        val lng2 = 3.3792
        val distance = GeoUtils.distanceMeters(lat1, lng1, lat2, lng2)
        assertTrue("Distance should be ~100m, got ${distance}m", distance > 80 && distance < 120)
    }

    @Test
    fun `geofence validates inside correctly`() {
        val result = GeoUtils.validateGeofence(
            studentLat = 6.5244, studentLng = 3.3792,
            studentAccuracy = 10f,
            classroomLat = 6.5244, classroomLng = 3.3792,
            classroomRadiusMeters = 50.0
        )
        assertTrue(result.isInside)
        assertEquals(0.0, result.distance, 1.0)
    }

    @Test
    fun `geofence rejects outside correctly`() {
        val result = GeoUtils.validateGeofence(
            studentLat = 6.5264, studentLng = 3.3792,
            studentAccuracy = 10f,
            classroomLat = 6.5244, classroomLng = 3.3792,
            classroomRadiusMeters = 50.0
        )
        assertFalse(result.isInside)
    }

    @Test
    fun `geofence accepts with accuracy tolerance`() {
        val result = GeoUtils.validateGeofence(
            studentLat = 6.52480, studentLng = 3.3792,
            studentAccuracy = 10f,
            classroomLat = 6.5244, classroomLng = 3.3792,
            classroomRadiusMeters = 50.0
        )
        assertTrue(result.isInside)
    }

    @Test
    fun `geofence rejects low accuracy`() {
        val result = GeoUtils.validateGeofence(
            studentLat = 6.5244, studentLng = 3.3792,
            studentAccuracy = 50f,
            classroomLat = 6.5244, classroomLng = 3.3792,
            classroomRadiusMeters = 50.0
        )
        assertFalse(result.isInside)
    }

    @Test
    fun `geofence detects mock location`() {
        val result = GeoUtils.validateGeofence(
            studentLat = 6.5244, studentLng = 3.3792,
            studentAccuracy = 5f,
            classroomLat = 6.5244, classroomLng = 3.3792,
            classroomRadiusMeters = 50.0,
            isMockLocation = true
        )
        assertTrue(result.isMockLocation)
    }

    @Test
    fun `session code generation produces valid codes`() {
        val code = GeoUtils.generateSessionCode()
        assertEquals(6, code.length)
        assertTrue(code.all { it.isLetterOrDigit() })
        assertFalse(code.contains('0'))
        assertFalse(code.contains('O'))
        assertFalse(code.contains('1'))
        assertFalse(code.contains('I'))
    }

    @Test
    fun `session codes are unique`() {
        val codes = (1..100).map { GeoUtils.generateSessionCode() }.toSet()
        assertTrue(codes.size > 95)
    }

    @Test
    fun `distance is symmetric`() {
        val d1 = GeoUtils.distanceMeters(6.5244, 3.3792, 9.0579, 7.4951)
        val d2 = GeoUtils.distanceMeters(9.0579, 7.4951, 6.5244, 3.3792)
        assertEquals(d1, d2, 0.01)
    }
}
