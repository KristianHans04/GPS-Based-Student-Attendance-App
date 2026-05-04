package com.gpsstudentattendance.ui.student

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.gpsstudentattendance.data.model.AttendanceRecord
import com.gpsstudentattendance.data.model.AttendanceSession
import com.gpsstudentattendance.data.model.AttendanceStatus
import com.gpsstudentattendance.data.model.ClassInfo
import com.gpsstudentattendance.data.model.User
import com.gpsstudentattendance.data.repository.AttendanceRepository
import com.gpsstudentattendance.data.repository.AuthRepository
import com.gpsstudentattendance.data.repository.ClassRepository
import com.gpsstudentattendance.util.AppException
import com.gpsstudentattendance.util.AppResult
import com.gpsstudentattendance.util.DeviceIdHelper
import com.gpsstudentattendance.util.GeoUtils
import com.gpsstudentattendance.util.LocationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentDashboardState(
    val user: User? = null,
    val enrolledClasses: List<ClassInfo> = emptyList(),
    val activeSessions: List<AttendanceSession> = emptyList(),
    val recentHistory: List<AttendanceRecord> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class StudentDashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val classRepository: ClassRepository,
    private val attendanceRepository: AttendanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentDashboardState())
    val uiState: StateFlow<StudentDashboardState> = _uiState.asStateFlow()

    init {
        loadDashboard()
    }

    fun loadDashboard() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val userResult = authRepository.getCurrentUser()
            if (userResult is AppResult.Success) {
                val user = userResult.data
                _uiState.value = _uiState.value.copy(user = user)

                // Load enrolled classes
                launch {
                    classRepository.observeStudentClasses(user.uid).collect { classes ->
                        _uiState.value = _uiState.value.copy(enrolledClasses = classes)

                        // Load active sessions for enrolled classes
                        if (classes.isNotEmpty()) {
                            launch {
                                attendanceRepository.observeActiveSessionsForClasses(
                                    classes.map { it.id }
                                ).collect { sessions ->
                                    _uiState.value = _uiState.value.copy(activeSessions = sessions)
                                }
                            }
                        }
                    }
                }

                // Load recent history
                launch {
                    when (val historyResult = attendanceRepository.getStudentHistory(user.uid)) {
                        is AppResult.Success -> {
                            _uiState.value = _uiState.value.copy(
                                recentHistory = historyResult.data.take(5),
                                isLoading = false
                            )
                        }
                        is AppResult.Error -> {
                            _uiState.value = _uiState.value.copy(isLoading = false)
                        }
                        is AppResult.Loading -> {}
                    }
                }
            } else {
                _uiState.value = _uiState.value.copy(isLoading = false, error = "Failed to load user data")
            }
        }
    }
}

// Sign Attendance ViewModel
data class SignAttendanceState(
    val sessionCode: String = "",
    val step: AttendanceStep = AttendanceStep.ENTER_CODE,
    val session: AttendanceSession? = null,
    val classInfo: ClassInfo? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val successRecord: AttendanceRecord? = null,
    val locationStatus: String = "",
    val biometricPassed: Boolean = false
)

enum class AttendanceStep {
    ENTER_CODE,
    VERIFY_BIOMETRIC,
    FETCH_LOCATION,
    SUBMITTING,
    SUCCESS,
    ERROR
}

@HiltViewModel
class SignAttendanceViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val attendanceRepository: AttendanceRepository,
    private val classRepository: ClassRepository,
    private val locationHelper: LocationHelper,
    private val deviceIdHelper: DeviceIdHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignAttendanceState())
    val uiState: StateFlow<SignAttendanceState> = _uiState.asStateFlow()

    fun updateSessionCode(code: String) {
        _uiState.value = _uiState.value.copy(sessionCode = code.uppercase(), error = null)
    }

    fun validateSessionCode() {
        val code = _uiState.value.sessionCode.trim()
        if (code.length != 6) {
            _uiState.value = _uiState.value.copy(error = "Session code must be 6 characters")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            when (val result = attendanceRepository.getSessionByCode(code)) {
                is AppResult.Success -> {
                    val session = result.data
                    // Fetch class info for geofence data
                    when (val classResult = classRepository.getClass(session.classId)) {
                        is AppResult.Success -> {
                            _uiState.value = _uiState.value.copy(
                                session = session,
                                classInfo = classResult.data,
                                step = AttendanceStep.VERIFY_BIOMETRIC,
                                isLoading = false
                            )
                        }
                        is AppResult.Error -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = "Could not load class information"
                            )
                        }
                        is AppResult.Loading -> {}
                    }
                }
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = result.exception.message
                    )
                }
                is AppResult.Loading -> {}
            }
        }
    }

    fun onBiometricResult(success: Boolean) {
        if (success) {
            _uiState.value = _uiState.value.copy(
                biometricPassed = true,
                step = AttendanceStep.FETCH_LOCATION,
                locationStatus = "Getting your location..."
            )
            fetchLocationAndSubmit()
        } else {
            _uiState.value = _uiState.value.copy(
                error = "Biometric verification failed. Please try again.",
                step = AttendanceStep.VERIFY_BIOMETRIC
            )
        }
    }

    fun skipBiometric() {
        _uiState.value = _uiState.value.copy(
            biometricPassed = true,
            step = AttendanceStep.FETCH_LOCATION,
            locationStatus = "Getting your location..."
        )
        fetchLocationAndSubmit()
    }

    private fun fetchLocationAndSubmit() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            when (val locationResult = locationHelper.getCurrentLocation()) {
                is AppResult.Success -> {
                    val location = locationResult.data
                    val classInfo = _uiState.value.classInfo!!
                    val session = _uiState.value.session!!

                    // Validate geofence
                    @Suppress("DEPRECATION")
                    val isMock = location.isFromMockProvider
                    val geoResult = GeoUtils.validateGeofence(
                        studentLat = location.latitude,
                        studentLng = location.longitude,
                        studentAccuracy = location.accuracy,
                        classroomLat = classInfo.location.latitude,
                        classroomLng = classInfo.location.longitude,
                        classroomRadiusMeters = classInfo.radiusMeters,
                        isMockLocation = isMock
                    )

                    _uiState.value = _uiState.value.copy(
                        locationStatus = "Location found. Distance: ${geoResult.distance.toInt()}m (accuracy: ${geoResult.accuracy.toInt()}m)"
                    )

                    // Determine status
                    val userResult = authRepository.getCurrentUser()
                    if (userResult !is AppResult.Success) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = "Session expired. Please log in again.",
                            step = AttendanceStep.ERROR
                        )
                        return@launch
                    }
                    val user = userResult.data

                    val status: AttendanceStatus
                    val rejectionReason: String?

                    if (!geoResult.isInside) {
                        if (location.accuracy > 30f) {
                            status = AttendanceStatus.REJECTED
                            rejectionReason = "low_accuracy"
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = "GPS accuracy too low (${location.accuracy.toInt()}m). Move to an open area.",
                                step = AttendanceStep.ERROR
                            )
                            return@launch
                        } else {
                            status = AttendanceStatus.REJECTED
                            rejectionReason = "outside_radius"
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = "You are ${geoResult.distance.toInt()}m from the classroom (allowed: ${classInfo.radiusMeters.toInt()}m radius)",
                                step = AttendanceStep.ERROR
                            )
                            return@launch
                        }
                    } else {
                        // Check if late
                        val elapsedMinutes = (Timestamp.now().seconds - session.startTime.seconds) / 60
                        status = if (elapsedMinutes > session.lateThresholdMinutes) {
                            AttendanceStatus.LATE
                        } else {
                            AttendanceStatus.PRESENT
                        }
                        rejectionReason = null
                    }

                    // Submit
                    _uiState.value = _uiState.value.copy(step = AttendanceStep.SUBMITTING)

                    val record = AttendanceRecord(
                        sessionId = session.id,
                        classId = session.classId,
                        userId = user.uid,
                        studentId = user.studentId,
                        studentName = user.name,
                        timestamp = Timestamp.now(),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracy = location.accuracy,
                        distanceFromClassroom = geoResult.distance,
                        deviceId = deviceIdHelper.getDeviceId(),
                        status = status,
                        rejectionReason = rejectionReason,
                        isMockLocation = geoResult.isMockLocation
                    )

                    when (val submitResult = attendanceRepository.submitAttendance(record)) {
                        is AppResult.Success -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                successRecord = submitResult.data,
                                step = AttendanceStep.SUCCESS
                            )
                        }
                        is AppResult.Error -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = submitResult.exception.message,
                                step = AttendanceStep.ERROR
                            )
                        }
                        is AppResult.Loading -> {}
                    }
                }
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = locationResult.exception.message,
                        step = AttendanceStep.ERROR
                    )
                }
                is AppResult.Loading -> {}
            }
        }
    }

    fun resetFlow() {
        _uiState.value = SignAttendanceState()
    }
}

// Student Classes & Join
data class StudentClassesState(
    val classes: List<ClassInfo> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val joinCode: String = "",
    val joinLoading: Boolean = false,
    val joinError: String? = null,
    val joinSuccess: String? = null
)

@HiltViewModel
class StudentClassesViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val classRepository: ClassRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentClassesState())
    val uiState: StateFlow<StudentClassesState> = _uiState.asStateFlow()

    init {
        loadClasses()
    }

    private fun loadClasses() {
        viewModelScope.launch {
            val userResult = authRepository.getCurrentUser()
            if (userResult is AppResult.Success) {
                classRepository.observeStudentClasses(userResult.data.uid).collect { classes ->
                    _uiState.value = _uiState.value.copy(classes = classes, isLoading = false)
                }
            }
        }
    }

    fun updateJoinCode(code: String) {
        _uiState.value = _uiState.value.copy(joinCode = code.uppercase(), joinError = null)
    }

    fun joinClass() {
        val code = _uiState.value.joinCode.trim()
        if (code.isEmpty()) {
            _uiState.value = _uiState.value.copy(joinError = "Please enter a class code")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(joinLoading = true, joinError = null)
            val userResult = authRepository.getCurrentUser()
            if (userResult is AppResult.Success) {
                when (val result = classRepository.joinClassByCode(code, userResult.data.uid)) {
                    is AppResult.Success -> {
                        _uiState.value = _uiState.value.copy(
                            joinLoading = false,
                            joinSuccess = "Joined '${result.data.name}' successfully!",
                            joinCode = ""
                        )
                    }
                    is AppResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            joinLoading = false,
                            joinError = result.exception.message
                        )
                    }
                    is AppResult.Loading -> {}
                }
            }
        }
    }

    fun leaveClass(classId: String) {
        viewModelScope.launch {
            val userResult = authRepository.getCurrentUser()
            if (userResult is AppResult.Success) {
                classRepository.leaveClass(classId, userResult.data.uid)
            }
        }
    }

    fun clearJoinSuccess() {
        _uiState.value = _uiState.value.copy(joinSuccess = null)
    }
}

// Student History
data class StudentHistoryState(
    val records: List<AttendanceRecord> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val totalRecords: Int = 0,
    val presentCount: Int = 0,
    val lateCount: Int = 0,
    val rejectedCount: Int = 0
)

@HiltViewModel
class StudentHistoryViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val attendanceRepository: AttendanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentHistoryState())
    val uiState: StateFlow<StudentHistoryState> = _uiState.asStateFlow()

    init {
        loadHistory()
    }

    fun loadHistory() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val userResult = authRepository.getCurrentUser()
            if (userResult is AppResult.Success) {
                when (val result = attendanceRepository.getStudentHistory(userResult.data.uid)) {
                    is AppResult.Success -> {
                        val records = result.data
                        val accepted = records.filter { it.status != AttendanceStatus.REJECTED }
                        _uiState.value = _uiState.value.copy(
                            records = records,
                            isLoading = false,
                            totalRecords = records.size,
                            presentCount = records.count { it.status == AttendanceStatus.PRESENT },
                            lateCount = records.count { it.status == AttendanceStatus.LATE },
                            rejectedCount = records.count { it.status == AttendanceStatus.REJECTED }
                        )
                    }
                    is AppResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = result.exception.message
                        )
                    }
                    is AppResult.Loading -> {}
                }
            }
        }
    }
}
