package com.gpsstudentattendance.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gpsstudentattendance.data.model.User
import com.gpsstudentattendance.data.model.UserRole
import com.gpsstudentattendance.data.repository.AuthRepository
import com.gpsstudentattendance.util.AppResult
import com.gpsstudentattendance.util.DeviceIdHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isLoading: Boolean = false,
    val user: User? = null,
    val error: String? = null,
    val isLoggedIn: Boolean = false,
    // Registration fields
    val regName: String = "",
    val regEmail: String = "",
    val regRole: UserRole = UserRole.STUDENT,
    val regStudentId: String = "",
    val regPassword: String = "",
    val regConfirmPassword: String = "",
    // Login fields
    val loginEmail: String = "",
    val loginPassword: String = "",
    // Validation errors
    val nameError: String? = null,
    val emailError: String? = null,
    val studentIdError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val deviceIdHelper: DeviceIdHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        checkAuthState()
    }

    private fun checkAuthState() {
        viewModelScope.launch {
            authRepository.authStateFlow().collect { firebaseUser ->
                if (firebaseUser != null) {
                    when (val result = authRepository.getCurrentUser()) {
                        is AppResult.Success -> {
                            _uiState.value = _uiState.value.copy(
                                user = result.data,
                                isLoggedIn = true,
                                isLoading = false,
                                error = null
                            )
                        }
                        is AppResult.Error -> {
                            _uiState.value = _uiState.value.copy(
                                isLoggedIn = false,
                                isLoading = false
                            )
                        }
                        is AppResult.Loading -> {}
                    }
                } else {
                    _uiState.value = _uiState.value.copy(
                        user = null,
                        isLoggedIn = false,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun updateLoginEmail(email: String) {
        _uiState.value = _uiState.value.copy(loginEmail = email, error = null)
    }

    fun updateLoginPassword(password: String) {
        _uiState.value = _uiState.value.copy(loginPassword = password, error = null)
    }

    fun updateRegName(name: String) {
        _uiState.value = _uiState.value.copy(regName = name, nameError = null, error = null)
    }

    fun updateRegEmail(email: String) {
        _uiState.value = _uiState.value.copy(regEmail = email, emailError = null, error = null)
    }

    fun updateRegRole(role: UserRole) {
        _uiState.value = _uiState.value.copy(regRole = role, studentIdError = null, error = null)
    }

    fun updateRegStudentId(id: String) {
        _uiState.value = _uiState.value.copy(regStudentId = id, studentIdError = null, error = null)
    }

    fun updateRegPassword(password: String) {
        _uiState.value = _uiState.value.copy(regPassword = password, passwordError = null, error = null)
    }

    fun updateRegConfirmPassword(password: String) {
        _uiState.value = _uiState.value.copy(regConfirmPassword = password, confirmPasswordError = null, error = null)
    }

    fun login() {
        val state = _uiState.value
        if (state.loginEmail.isBlank() || state.loginPassword.isBlank()) {
            _uiState.value = state.copy(error = "Please fill in all fields")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            when (val result = authRepository.login(state.loginEmail.trim(), state.loginPassword)) {
                is AppResult.Success -> {
                    val user = result.data
                    val deviceId = deviceIdHelper.getDeviceId()

                    // Handle device binding
                    if (user.deviceId.isEmpty()) {
                        authRepository.updateDeviceId(user.uid, deviceId, deviceIdHelper.getDeviceModel())
                    } else if (user.deviceId != deviceId) {
                        authRepository.logout()
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = "This account is bound to a different device. Contact your admin."
                        )
                        return@launch
                    }

                    _uiState.value = _uiState.value.copy(
                        user = user,
                        isLoggedIn = true,
                        isLoading = false,
                        error = null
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

    fun quickLogin(email: String, password: String) {
        _uiState.value = _uiState.value.copy(loginEmail = email, loginPassword = password)
        login()
    }

    fun register() {
        val state = _uiState.value
        var hasError = false
        var updatedState = state.copy(error = null)

        if (state.regName.isBlank()) {
            updatedState = updatedState.copy(nameError = "Name is required")
            hasError = true
        }
        if (state.regEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(state.regEmail).matches()) {
            updatedState = updatedState.copy(emailError = "Valid email is required")
            hasError = true
        }
        if (state.regStudentId.isBlank() && state.regRole == UserRole.STUDENT) {
            updatedState = updatedState.copy(studentIdError = "Student ID is required")
            hasError = true
        }
        if (state.regPassword.length < 8) {
            updatedState = updatedState.copy(passwordError = "Password must be at least 8 characters")
            hasError = true
        }
        if (state.regPassword != state.regConfirmPassword) {
            updatedState = updatedState.copy(confirmPasswordError = "Passwords do not match")
            hasError = true
        }

        if (hasError) {
            _uiState.value = updatedState
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = authRepository.register(
                name = state.regName.trim(),
                email = state.regEmail.trim(),
                password = state.regPassword,
                role = state.regRole,
                studentId = state.regStudentId.trim(),
                deviceId = deviceIdHelper.getDeviceId(),
                deviceModel = deviceIdHelper.getDeviceModel()
            )
            when (result) {
                is AppResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        user = result.data,
                        isLoggedIn = true,
                        isLoading = false,
                        error = null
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

    fun logout() {
        authRepository.logout()
        _uiState.value = AuthUiState()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
