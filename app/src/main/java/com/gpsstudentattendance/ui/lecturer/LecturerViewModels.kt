package com.gpsstudentattendance.ui.lecturer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.GeoPoint
import com.gpsstudentattendance.data.model.AttendanceRecord
import com.gpsstudentattendance.data.model.AttendanceSession
import com.gpsstudentattendance.data.model.AttendanceStatus
import com.gpsstudentattendance.data.model.ClassInfo
import com.gpsstudentattendance.data.model.User
import com.gpsstudentattendance.data.repository.AttendanceRepository
import com.gpsstudentattendance.data.repository.AuthRepository
import com.gpsstudentattendance.data.repository.ClassRepository
import com.gpsstudentattendance.util.AppResult
import com.gpsstudentattendance.util.LocationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

// ---- Dashboard ----
data class LecturerDashboardState(
    val user: User? = null,
    val classes: List<ClassInfo> = emptyList(),
    val activeSessions: List<AttendanceSession> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class LecturerDashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val classRepository: ClassRepository,
    private val attendanceRepository: AttendanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LecturerDashboardState())
    val uiState: StateFlow<LecturerDashboardState> = _uiState.asStateFlow()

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

                launch {
                    classRepository.observeLecturerClasses(user.uid).collect { classes ->
                        _uiState.value = _uiState.value.copy(classes = classes, isLoading = false)
                    }
                }
                launch {
                    attendanceRepository.observeOpenSessions(user.uid).collect { sessions ->
                        _uiState.value = _uiState.value.copy(activeSessions = sessions)
                    }
                }
            } else {
                _uiState.value = _uiState.value.copy(isLoading = false, error = "Failed to load data")
            }
        }
    }
}

// ---- Create/Edit Class ----
data class CreateClassState(
    val name: String = "",
    val code: String = "",
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Double = 50.0,
    val locationFetched: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val success: Boolean = false,
    val isEditMode: Boolean = false,
    val classId: String? = null
)

@HiltViewModel
class CreateClassViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val classRepository: ClassRepository,
    private val locationHelper: LocationHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateClassState())
    val uiState: StateFlow<CreateClassState> = _uiState.asStateFlow()

    fun updateName(name: String) {
        _uiState.value = _uiState.value.copy(name = name, error = null)
    }

    fun updateCode(code: String) {
        _uiState.value = _uiState.value.copy(code = code.uppercase(), error = null)
    }

    fun updateLocationName(name: String) {
        _uiState.value = _uiState.value.copy(locationName = name, error = null)
    }

    fun updateRadius(radius: Double) {
        _uiState.value = _uiState.value.copy(radiusMeters = radius)
    }

    fun fetchCurrentLocation() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            when (val result = locationHelper.getCurrentLocation()) {
                is AppResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        latitude = result.data.latitude,
                        longitude = result.data.longitude,
                        locationFetched = true,
                        isLoading = false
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

    fun loadClassForEdit(classId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, isEditMode = true, classId = classId)
            when (val result = classRepository.getClass(classId)) {
                is AppResult.Success -> {
                    val cls = result.data
                    _uiState.value = _uiState.value.copy(
                        name = cls.name,
                        code = cls.code,
                        locationName = cls.locationName,
                        latitude = cls.location.latitude,
                        longitude = cls.location.longitude,
                        radiusMeters = cls.radiusMeters,
                        locationFetched = true,
                        isLoading = false
                    )
                }
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = result.exception.message)
                }
                is AppResult.Loading -> {}
            }
        }
    }

    fun saveClass() {
        val s = _uiState.value
        if (s.name.isBlank()) {
            _uiState.value = s.copy(error = "Class name is required")
            return
        }
        if (s.code.isBlank()) {
            _uiState.value = s.copy(error = "Class code is required")
            return
        }
        if (!s.locationFetched) {
            _uiState.value = s.copy(error = "Please set classroom location first")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, error = null)

            if (s.isEditMode && s.classId != null) {
                when (val result = classRepository.updateClass(
                    classId = s.classId,
                    name = s.name.trim(),
                    location = GeoPoint(s.latitude, s.longitude),
                    locationName = s.locationName.trim(),
                    radiusMeters = s.radiusMeters
                )) {
                    is AppResult.Success -> {
                        _uiState.value = _uiState.value.copy(isSaving = false, success = true)
                    }
                    is AppResult.Error -> {
                        _uiState.value = _uiState.value.copy(isSaving = false, error = result.exception.message)
                    }
                    is AppResult.Loading -> {}
                }
            } else {
                val userResult = authRepository.getCurrentUser()
                if (userResult is AppResult.Success) {
                    val user = userResult.data
                    when (val result = classRepository.createClass(
                        name = s.name.trim(),
                        code = s.code.trim(),
                        lecturerId = user.uid,
                        lecturerName = user.name,
                        location = GeoPoint(s.latitude, s.longitude),
                        locationName = s.locationName.trim(),
                        radiusMeters = s.radiusMeters
                    )) {
                        is AppResult.Success -> {
                            _uiState.value = _uiState.value.copy(isSaving = false, success = true)
                        }
                        is AppResult.Error -> {
                            _uiState.value = _uiState.value.copy(isSaving = false, error = result.exception.message)
                        }
                        is AppResult.Loading -> {}
                    }
                }
            }
        }
    }
}

// ---- Class Detail ----
data class ClassDetailState(
    val classInfo: ClassInfo? = null,
    val sessions: List<AttendanceSession> = emptyList(),
    val students: List<User> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val openSessionResult: AttendanceSession? = null,
    val isOpeningSession: Boolean = false
)

@HiltViewModel
class ClassDetailViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val classRepository: ClassRepository,
    private val attendanceRepository: AttendanceRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val classId: String = savedStateHandle["classId"] ?: ""

    private val _uiState = MutableStateFlow(ClassDetailState())
    val uiState: StateFlow<ClassDetailState> = _uiState.asStateFlow()

    init {
        loadClassDetail()
    }

    fun loadClassDetail() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val classResult = classRepository.getClass(classId)) {
                is AppResult.Success -> {
                    _uiState.value = _uiState.value.copy(classInfo = classResult.data)

                    // Load enrolled students
                    launch {
                        val userResult = authRepository.getAllUsers()
                        if (userResult is AppResult.Success) {
                            val enrolled = userResult.data.filter { it.uid in classResult.data.studentIds }
                            _uiState.value = _uiState.value.copy(students = enrolled)
                        }
                    }

                    // Load session history
                    launch {
                        when (val sessionsResult = attendanceRepository.getSessionHistory(classId)) {
                            is AppResult.Success -> {
                                _uiState.value = _uiState.value.copy(
                                    sessions = sessionsResult.data,
                                    isLoading = false
                                )
                            }
                            is AppResult.Error -> {
                                _uiState.value = _uiState.value.copy(isLoading = false)
                            }
                            is AppResult.Loading -> {}
                        }
                    }
                }
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = classResult.exception.message
                    )
                }
                is AppResult.Loading -> {}
            }
        }
    }

    fun openSession(lateThresholdMinutes: Int = 15) {
        val classInfo = _uiState.value.classInfo ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isOpeningSession = true, error = null)
            val userResult = authRepository.getCurrentUser()
            if (userResult is AppResult.Success) {
                when (val result = attendanceRepository.openSession(
                    classId = classInfo.id,
                    className = classInfo.name,
                    lecturerId = userResult.data.uid,
                    lateThresholdMinutes = lateThresholdMinutes
                )) {
                    is AppResult.Success -> {
                        _uiState.value = _uiState.value.copy(
                            isOpeningSession = false,
                            openSessionResult = result.data
                        )
                    }
                    is AppResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isOpeningSession = false,
                            error = result.exception.message
                        )
                    }
                    is AppResult.Loading -> {}
                }
            }
        }
    }

    fun clearOpenSessionResult() {
        _uiState.value = _uiState.value.copy(openSessionResult = null)
    }

    fun removeStudent(studentUid: String) {
        viewModelScope.launch {
            classRepository.removeStudent(classId, studentUid)
            loadClassDetail()
        }
    }
}

// ---- Active Session ----
data class ActiveSessionState(
    val session: AttendanceSession? = null,
    val records: List<AttendanceRecord> = emptyList(),
    val isLoading: Boolean = true,
    val isClosing: Boolean = false,
    val isClosed: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ActiveSessionViewModel @Inject constructor(
    private val attendanceRepository: AttendanceRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val sessionId: String = savedStateHandle["sessionId"] ?: ""

    private val _uiState = MutableStateFlow(ActiveSessionState())
    val uiState: StateFlow<ActiveSessionState> = _uiState.asStateFlow()

    init {
        loadSession()
    }

    private fun loadSession() {
        viewModelScope.launch {
            // Observe attendance records in real-time
            attendanceRepository.observeSessionRecords(sessionId).collect { records ->
                _uiState.value = _uiState.value.copy(
                    records = records.filter { it.status != AttendanceStatus.REJECTED },
                    isLoading = false
                )
            }
        }
    }

    fun setSession(session: AttendanceSession) {
        _uiState.value = _uiState.value.copy(session = session)
    }

    fun closeSession() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isClosing = true)
            when (attendanceRepository.closeSession(sessionId)) {
                is AppResult.Success -> {
                    _uiState.value = _uiState.value.copy(isClosing = false, isClosed = true)
                }
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(isClosing = false, error = "Failed to close session")
                }
                is AppResult.Loading -> {}
            }
        }
    }
}

// ---- Session Report ----
data class SessionReportState(
    val session: AttendanceSession? = null,
    val classInfo: ClassInfo? = null,
    val records: List<AttendanceRecord> = emptyList(),
    val enrolledStudents: List<User> = emptyList(),
    val presentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val absentStudents: List<User> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class SessionReportViewModel @Inject constructor(
    private val attendanceRepository: AttendanceRepository,
    private val classRepository: ClassRepository,
    private val authRepository: AuthRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val sessionId: String = savedStateHandle["sessionId"] ?: ""
    private val classId: String = savedStateHandle["classId"] ?: ""

    private val _uiState = MutableStateFlow(SessionReportState())
    val uiState: StateFlow<SessionReportState> = _uiState.asStateFlow()

    init {
        loadReport()
    }

    fun loadReport() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            // Load class info
            val classResult = classRepository.getClass(classId)
            val classInfo = (classResult as? AppResult.Success)?.data

            // Load attendance records
            val recordsResult = attendanceRepository.getSessionRecords(sessionId)
            val records = (recordsResult as? AppResult.Success)?.data ?: emptyList()

            // Load enrolled students
            val usersResult = authRepository.getAllUsers()
            val allUsers = (usersResult as? AppResult.Success)?.data ?: emptyList()
            val enrolled = allUsers.filter { it.uid in (classInfo?.studentIds ?: emptyList()) }

            val acceptedRecords = records.filter { it.status != AttendanceStatus.REJECTED }
            val presentIds = acceptedRecords.map { it.userId }.toSet()
            val absent = enrolled.filter { it.uid !in presentIds }

            _uiState.value = _uiState.value.copy(
                classInfo = classInfo,
                records = records,
                enrolledStudents = enrolled,
                presentCount = records.count { it.status == AttendanceStatus.PRESENT },
                lateCount = records.count { it.status == AttendanceStatus.LATE },
                absentCount = absent.size,
                absentStudents = absent,
                isLoading = false
            )
        }
    }

    fun exportCsv(context: Context): File? {
        val state = _uiState.value
        val dateFormat = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.getDefault())
        val recordDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val fileName = "attendance_${state.classInfo?.code ?: "report"}_${dateFormat.format(Date())}.csv"

        return try {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "reports")
            dir.mkdirs()
            val file = File(dir, fileName)

            FileWriter(file).use { writer ->
                writer.append("Student Name,Student ID,Status,Time,Distance (m),Accuracy (m)\n")
                state.records
                    .filter { it.status != AttendanceStatus.REJECTED }
                    .forEach { record ->
                        writer.append("${record.studentName},${record.studentId},${record.status.value},")
                        writer.append("${recordDateFormat.format(record.timestamp.toDate())},")
                        writer.append("${record.distanceFromClassroom.toInt()},${record.accuracy.toInt()}\n")
                    }
                // Add absent students
                state.absentStudents.forEach { student ->
                    writer.append("${student.name},${student.studentId},absent,,,\n")
                }
            }
            file
        } catch (e: Exception) {
            null
        }
    }
}

// ---- Class Reports ----
data class ClassReportsState(
    val classInfo: ClassInfo? = null,
    val sessions: List<AttendanceSession> = emptyList(),
    val studentStats: List<StudentAttendanceStat> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

data class StudentAttendanceStat(
    val name: String,
    val studentId: String,
    val totalSessions: Int,
    val presentCount: Int,
    val lateCount: Int,
    val absentCount: Int,
    val attendancePercentage: Double
)

@HiltViewModel
class ClassReportsViewModel @Inject constructor(
    private val classRepository: ClassRepository,
    private val attendanceRepository: AttendanceRepository,
    private val authRepository: AuthRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val classId: String = savedStateHandle["classId"] ?: ""

    private val _uiState = MutableStateFlow(ClassReportsState())
    val uiState: StateFlow<ClassReportsState> = _uiState.asStateFlow()

    init {
        loadReports()
    }

    fun loadReports() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            val classResult = classRepository.getClass(classId)
            val classInfo = (classResult as? AppResult.Success)?.data ?: return@launch

            val sessionsResult = attendanceRepository.getSessionHistory(classId)
            val sessions = (sessionsResult as? AppResult.Success)?.data ?: emptyList()

            val recordsResult = attendanceRepository.getClassRecords(classId)
            val records = (recordsResult as? AppResult.Success)?.data ?: emptyList()

            val usersResult = authRepository.getAllUsers()
            val allUsers = (usersResult as? AppResult.Success)?.data ?: emptyList()
            val enrolled = allUsers.filter { it.uid in classInfo.studentIds }

            // Calculate per-student stats
            val totalSessions = sessions.size
            val stats = enrolled.map { student ->
                val studentRecords = records.filter { it.userId == student.uid && it.status != AttendanceStatus.REJECTED }
                val present = studentRecords.count { it.status == AttendanceStatus.PRESENT }
                val late = studentRecords.count { it.status == AttendanceStatus.LATE }
                val attended = present + late
                StudentAttendanceStat(
                    name = student.name,
                    studentId = student.studentId,
                    totalSessions = totalSessions,
                    presentCount = present,
                    lateCount = late,
                    absentCount = totalSessions - attended,
                    attendancePercentage = if (totalSessions > 0) (attended.toDouble() / totalSessions) * 100 else 0.0
                )
            }.sortedByDescending { it.attendancePercentage }

            _uiState.value = _uiState.value.copy(
                classInfo = classInfo,
                sessions = sessions,
                studentStats = stats,
                isLoading = false
            )
        }
    }
}
