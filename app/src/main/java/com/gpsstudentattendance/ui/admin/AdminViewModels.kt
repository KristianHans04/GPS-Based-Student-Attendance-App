package com.gpsstudentattendance.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gpsstudentattendance.data.model.AttendanceRecord
import com.gpsstudentattendance.data.model.AttendanceStatus
import com.gpsstudentattendance.data.model.ClassInfo
import com.gpsstudentattendance.data.model.User
import com.gpsstudentattendance.data.model.UserRole
import com.gpsstudentattendance.data.repository.AttendanceRepository
import com.gpsstudentattendance.data.repository.AuthRepository
import com.gpsstudentattendance.data.repository.ClassRepository
import com.gpsstudentattendance.util.AppResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---- Admin Dashboard ----
data class AdminDashboardState(
    val user: User? = null,
    val totalStudents: Int = 0,
    val totalLecturers: Int = 0,
    val totalClasses: Int = 0,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val classRepository: ClassRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminDashboardState())
    val uiState: StateFlow<AdminDashboardState> = _uiState.asStateFlow()

    init { loadDashboard() }

    fun loadDashboard() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            val userResult = authRepository.getCurrentUser()
            if (userResult is AppResult.Success) {
                _uiState.value = _uiState.value.copy(user = userResult.data)
            }

            val usersResult = authRepository.getAllUsers()
            if (usersResult is AppResult.Success) {
                _uiState.value = _uiState.value.copy(
                    totalStudents = usersResult.data.count { it.role == UserRole.STUDENT },
                    totalLecturers = usersResult.data.count { it.role == UserRole.LECTURER }
                )
            }

            val classesResult = classRepository.getAllClasses()
            if (classesResult is AppResult.Success) {
                _uiState.value = _uiState.value.copy(
                    totalClasses = classesResult.data.size,
                    isLoading = false
                )
            } else {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }
}

// ---- User Management ----
data class AdminUsersState(
    val students: List<User> = emptyList(),
    val lecturers: List<User> = emptyList(),
    val selectedTab: Int = 0,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val error: String? = null,
    val actionMessage: String? = null
)

@HiltViewModel
class AdminUsersViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUsersState())
    val uiState: StateFlow<AdminUsersState> = _uiState.asStateFlow()

    init { loadUsers() }

    fun loadUsers() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = authRepository.getAllUsers()) {
                is AppResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        students = result.data.filter { it.role == UserRole.STUDENT },
                        lecturers = result.data.filter { it.role == UserRole.LECTURER },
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

    fun updateTab(tab: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = tab)
    }

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun resetDeviceBinding(uid: String) {
        viewModelScope.launch {
            when (authRepository.resetDeviceBinding(uid)) {
                is AppResult.Success -> {
                    _uiState.value = _uiState.value.copy(actionMessage = "Device binding reset successfully")
                    loadUsers()
                }
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(error = "Failed to reset device binding")
                }
                is AppResult.Loading -> {}
            }
        }
    }

    fun updateUserRole(uid: String, newRole: UserRole) {
        viewModelScope.launch {
            when (authRepository.updateUserRole(uid, newRole)) {
                is AppResult.Success -> {
                    _uiState.value = _uiState.value.copy(actionMessage = "Role updated successfully")
                    loadUsers()
                }
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(error = "Failed to update role")
                }
                is AppResult.Loading -> {}
            }
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(actionMessage = null, error = null)
    }
}

// ---- Create Lecturer ----
data class CreateLecturerState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val success: Boolean = false
)

@HiltViewModel
class CreateLecturerViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateLecturerState())
    val uiState: StateFlow<CreateLecturerState> = _uiState.asStateFlow()

    fun updateName(name: String) { _uiState.value = _uiState.value.copy(name = name, error = null) }
    fun updateEmail(email: String) { _uiState.value = _uiState.value.copy(email = email, error = null) }
    fun updatePassword(password: String) { _uiState.value = _uiState.value.copy(password = password, error = null) }

    fun createLecturer() {
        val s = _uiState.value
        if (s.name.isBlank() || s.email.isBlank() || s.password.length < 8) {
            _uiState.value = s.copy(error = "All fields are required. Password must be 8+ characters.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            when (authRepository.createLecturerAccount(s.name.trim(), s.email.trim(), s.password)) {
                is AppResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, success = true)
                }
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = "Failed to create lecturer account")
                }
                is AppResult.Loading -> {}
            }
        }
    }
}
