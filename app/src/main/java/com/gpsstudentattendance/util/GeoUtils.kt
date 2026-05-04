package com.gpsstudentattendance.util

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GeoUtils {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /**
     * Haversine distance in meters between two GPS coordinates.
     */
    fun distanceMeters(
        lat1: Double, lng1: Double,
        lat2: Double, lng2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    data class GeofenceResult(
        val distance: Double,
        val radius: Double,
        val accuracy: Float,
        val isInside: Boolean,
        val isMockLocation: Boolean
    )

    /**
     * Validate whether a student's GPS position is within the classroom geofence.
     * Uses accuracy tolerance: accept if (distance - accuracy) < radius.
     */
    fun validateGeofence(
        studentLat: Double,
        studentLng: Double,
        studentAccuracy: Float,
        classroomLat: Double,
        classroomLng: Double,
        classroomRadiusMeters: Double,
        maxAccuracyMeters: Float = 30f,
        isMockLocation: Boolean = false
    ): GeofenceResult {
        val distance = distanceMeters(studentLat, studentLng, classroomLat, classroomLng)

        // Accept if the closest possible position (distance - accuracy) is within radius
        val effectiveDistance = (distance - studentAccuracy).coerceAtLeast(0.0)
        val isInside = effectiveDistance <= classroomRadiusMeters && studentAccuracy <= maxAccuracyMeters

        return GeofenceResult(
            distance = distance,
            radius = classroomRadiusMeters,
            accuracy = studentAccuracy,
            isInside = isInside,
            isMockLocation = isMockLocation
        )
    }

    fun generateSessionCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O/1/I to avoid confusion
        return (1..6).map { chars.random() }.joinToString("")
    }
}
