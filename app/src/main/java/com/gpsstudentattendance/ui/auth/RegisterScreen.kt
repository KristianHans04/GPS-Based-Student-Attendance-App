package com.gpsstudentattendance.ui.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gpsstudentattendance.data.model.UserRole
import com.gpsstudentattendance.ui.components.AppButton
import com.gpsstudentattendance.ui.components.AppTextField
import com.gpsstudentattendance.ui.components.ErrorBanner
import com.gpsstudentattendance.ui.components.LoadingOverlay
import com.gpsstudentattendance.ui.components.PasswordTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Account") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            Text(
                text = "Create Account",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Fill in your details to get started",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            // Role selector
            Text(
                text = "I am a...",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf(UserRole.STUDENT to "Student", UserRole.LECTURER to "Lecturer").forEach { (role, label) ->
                    FilterChip(
                        selected = state.regRole == role,
                        onClick = { viewModel.updateRegRole(role) },
                        label = { Text(label) },
                        enabled = !state.isLoading,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (state.error != null) {
                ErrorBanner(message = state.error!!)
                Spacer(Modifier.height(16.dp))
            }

            AppTextField(
                value = state.regName,
                onValueChange = viewModel::updateRegName,
                label = "Full Name",
                leadingIcon = Icons.Default.Person,
                isError = state.nameError != null,
                errorMessage = state.nameError,
                enabled = !state.isLoading
            )

            Spacer(Modifier.height(12.dp))

            AppTextField(
                value = state.regEmail,
                onValueChange = viewModel::updateRegEmail,
                label = "Email Address",
                keyboardType = KeyboardType.Email,
                leadingIcon = Icons.Default.Email,
                isError = state.emailError != null,
                errorMessage = state.emailError,
                enabled = !state.isLoading
            )

            Spacer(Modifier.height(12.dp))

            if (state.regRole == UserRole.STUDENT) {
                AppTextField(
                    value = state.regStudentId,
                    onValueChange = viewModel::updateRegStudentId,
                    label = "Student ID (Matric Number)",
                    leadingIcon = Icons.Default.Badge,
                    isError = state.studentIdError != null,
                    errorMessage = state.studentIdError,
                    enabled = !state.isLoading
                )
                Spacer(Modifier.height(12.dp))
            }

            PasswordTextField(
                value = state.regPassword,
                onValueChange = viewModel::updateRegPassword,
                label = "Password",
                imeAction = ImeAction.Next,
                isError = state.passwordError != null,
                errorMessage = state.passwordError,
                enabled = !state.isLoading
            )

            Spacer(Modifier.height(12.dp))

            PasswordTextField(
                value = state.regConfirmPassword,
                onValueChange = viewModel::updateRegConfirmPassword,
                label = "Confirm Password",
                imeAction = ImeAction.Done,
                onImeAction = { viewModel.register() },
                isError = state.confirmPasswordError != null,
                errorMessage = state.confirmPasswordError,
                enabled = !state.isLoading
            )

            Spacer(Modifier.height(24.dp))

            AppButton(
                text = "Create Account",
                onClick = { viewModel.register() },
                isLoading = state.isLoading
            )

            Spacer(Modifier.height(16.dp))

            TextButton(onClick = onNavigateBack) {
                Text("Already have an account? Sign In")
            }

            Spacer(Modifier.height(24.dp))
        }

        if (state.isLoading) LoadingOverlay()
    }
}
