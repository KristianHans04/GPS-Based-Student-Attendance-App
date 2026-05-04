package com.gpsstudentattendance.util

sealed class AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>()
    data class Error(val exception: AppException) : AppResult<Nothing>()
    data object Loading : AppResult<Nothing>()
}

sealed class AppException(
    override val message: String,
    override val cause: Throwable? = null
) : Exception(message, cause) {

    // Auth
    class InvalidCredentials : AppException("Invalid email or password")
    class EmailAlreadyInUse : AppException("An account with this email already exists")
    class WeakPassword : AppException("Password must be at least 8 characters with a mix of letters and numbers")
    class UserNotFound : AppException("No account found with this email")
    class AuthSessionExpired : AppException("Your session has expired. Please log in again")

    // Location
    class LocationPermissionDenied : AppException("Location permission is required to sign attendance")
    class LocationDisabled : AppException("Please enable GPS/Location Services to sign attendance")
    class LocationTimeout : AppException("Could not get your location. Please try again in an open area")
    class LocationLowAccuracy(val accuracy: Float) :
        AppException("GPS accuracy is too low (${accuracy.toInt()}m). Move to an open area and try again")

    // Attendance
    class OutsideClassroomRadius(val distance: Double, val radius: Double) :
        AppException("You are ${distance.toInt()}m from the classroom (allowed: ${radius.toInt()}m radius)")
    class DuplicateAttendance : AppException("You have already signed attendance for this session")
    class SessionClosed : AppException("This attendance session has been closed")
    class SessionNotFound : AppException("Invalid session code. Please check and try again")
    class DeviceMismatch : AppException("This device is not registered to your account. Contact your admin")

    // Network
    class NetworkError(cause: Throwable? = null) :
        AppException("Network error. Please check your connection and try again", cause)

    // Generic
    class Unknown(cause: Throwable? = null) :
        AppException("An unexpected error occurred. Please try again", cause)
}

fun Throwable.toAppException(): AppException {
    return when {
        this is AppException -> this
        message?.contains("PERMISSION_DENIED") == true -> AppException.InvalidCredentials()
        message?.contains("email-already-in-use") == true -> AppException.EmailAlreadyInUse()
        message?.contains("weak-password") == true -> AppException.WeakPassword()
        message?.contains("user-not-found") == true -> AppException.UserNotFound()
        message?.contains("wrong-password") == true -> AppException.InvalidCredentials()
        message?.contains("invalid-credential") == true -> AppException.InvalidCredentials()
        message?.contains("network") == true -> AppException.NetworkError(this)
        message?.contains("UNAVAILABLE") == true -> AppException.NetworkError(this)
        else -> AppException.Unknown(this)
    }
}
