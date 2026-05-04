package com.gpsstudentattendance.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {

    @Test
    fun `success result contains data`() {
        val result: AppResult<String> = AppResult.Success("hello")
        assertTrue(result is AppResult.Success)
        assertEquals("hello", (result as AppResult.Success).data)
    }

    @Test
    fun `error result contains exception`() {
        val result: AppResult<String> = AppResult.Error(AppException.InvalidCredentials())
        assertTrue(result is AppResult.Error)
        assertEquals("Invalid email or password", (result as AppResult.Error).exception.message)
    }

    @Test
    fun `toAppException maps firebase errors correctly`() {
        val emailInUse = Exception("email-already-in-use")
        val mapped = emailInUse.toAppException()
        assertTrue(mapped is AppException.EmailAlreadyInUse)
    }

    @Test
    fun `toAppException maps network errors correctly`() {
        val networkError = Exception("A network error has occurred")
        val mapped = networkError.toAppException()
        assertTrue(mapped is AppException.NetworkError)
    }

    @Test
    fun `toAppException returns Unknown for unmapped errors`() {
        val unknownError = Exception("Something completely unexpected")
        val mapped = unknownError.toAppException()
        assertTrue(mapped is AppException.Unknown)
    }

    @Test
    fun `AppException messages are user-friendly`() {
        val exceptions = listOf(
            AppException.InvalidCredentials(),
            AppException.EmailAlreadyInUse(),
            AppException.WeakPassword(),
            AppException.UserNotFound(),
            AppException.LocationPermissionDenied(),
            AppException.LocationDisabled(),
            AppException.LocationTimeout(),
            AppException.LocationLowAccuracy(45f),
            AppException.OutsideClassroomRadius(120.0, 50.0),
            AppException.DuplicateAttendance(),
            AppException.SessionClosed(),
            AppException.SessionNotFound(),
            AppException.DeviceMismatch(),
            AppException.NetworkError(),
            AppException.Unknown()
        )

        exceptions.forEach { ex ->
            assertTrue("${ex::class.simpleName} should have a non-empty message", ex.message.isNotBlank())
        }
    }
}
