package com.gpsstudentattendance.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DeviceUnknown
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gpsstudentattendance.data.model.User
import com.gpsstudentattendance.ui.components.AppButton
import com.gpsstudentattendance.ui.components.AppOutlinedButton
import com.gpsstudentattendance.ui.components.AppTextField
import com.gpsstudentattendance.ui.components.EmptyState
import com.gpsstudentattendance.ui.components.ErrorBanner
import com.gpsstudentattendance.ui.components.LoadingOverlay
import com.gpsstudentattendance.ui.components.PasswordTextField
import com.gpsstudentattendance.ui.components.StatCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AdminDashboardViewModel,
    onNavigateToUsers: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Admin Dashboard") }) }
    ) { padding ->
        if (state.isLoading) {
            LoadingOverlay()
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
        ) {
            Text(
                "Welcome, ${state.user?.name ?: "Admin"}",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(24.dp))

            // Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCard("Students", "${state.totalStudents}", modifier = Modifier.weight(1f))
                StatCard("Lecturers", "${state.totalLecturers}", modifier = Modifier.weight(1f))
                StatCard("Classes", "${state.totalClasses}", modifier = Modifier.weight(1f))
            }

            Spacer(Modifier.height(32.dp))

            AppButton(
                text = "Manage Users",
                onClick = onNavigateToUsers,
                icon = Icons.Default.People
            )
            Spacer(Modifier.height(12.dp))
            AppOutlinedButton(
                text = "View Reports",
                onClick = onNavigateToReports,
                icon = Icons.Default.Assessment
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(
    viewModel: AdminUsersViewModel,
    onNavigateToCreateLecturer: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("User Management") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateToCreateLecturer,
                icon = { Icon(Icons.Default.PersonAdd, "Add Lecturer") },
                text = { Text("Add Lecturer") }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingOverlay()
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.error != null) {
                ErrorBanner(message = state.error!!, modifier = Modifier.padding(16.dp))
            }

            TabRow(selectedTabIndex = state.selectedTab) {
                Tab(
                    selected = state.selectedTab == 0,
                    onClick = { viewModel.updateTab(0) },
                    text = { Text("Students (${state.students.size})") }
                )
                Tab(
                    selected = state.selectedTab == 1,
                    onClick = { viewModel.updateTab(1) },
                    text = { Text("Lecturers (${state.lecturers.size})") }
                )
            }

            val users = if (state.selectedTab == 0) state.students else state.lecturers
            val filteredUsers = if (state.searchQuery.isNotBlank()) {
                users.filter {
                    it.name.contains(state.searchQuery, ignoreCase = true) ||
                    it.studentId.contains(state.searchQuery, ignoreCase = true) ||
                    it.email.contains(state.searchQuery, ignoreCase = true)
                }
            } else users

            AppTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                label = "Search by name, ID, or email",
                modifier = Modifier.padding(16.dp)
            )

            if (filteredUsers.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.People,
                    title = "No users found",
                    message = if (state.searchQuery.isNotBlank()) "No results for '${state.searchQuery}'" else "No users in this category"
                )
            } else {
                LazyColumn(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredUsers) { user ->
                        UserCard(
                            user = user,
                            onResetDevice = { viewModel.resetDeviceBinding(user.uid) }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
private fun UserCard(user: User, onResetDevice: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (user.role == com.gpsstudentattendance.data.model.UserRole.STUDENT) Icons.Default.School else Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(user.name, style = MaterialTheme.typography.titleMedium)
                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (user.studentId.isNotEmpty()) {
                        Text("ID: ${user.studentId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (user.deviceId.isNotEmpty()) Icons.Default.PhoneAndroid else Icons.Default.DeviceUnknown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (user.deviceId.isNotEmpty()) user.deviceModel else "No device bound",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (user.deviceId.isNotEmpty()) {
                    TextButton(onClick = onResetDevice) {
                        Text("Reset Device", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateLecturerScreen(
    viewModel: CreateLecturerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.success) {
        if (state.success) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Lecturer Account") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (state.error != null) {
                ErrorBanner(message = state.error!!)
                Spacer(Modifier.height(16.dp))
            }

            AppTextField(
                value = state.name,
                onValueChange = viewModel::updateName,
                label = "Full Name",
                leadingIcon = Icons.Default.Person,
                enabled = !state.isLoading
            )
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = state.email,
                onValueChange = viewModel::updateEmail,
                label = "Email Address",
                keyboardType = KeyboardType.Email,
                leadingIcon = Icons.Default.Email,
                enabled = !state.isLoading
            )
            Spacer(Modifier.height(12.dp))
            PasswordTextField(
                value = state.password,
                onValueChange = viewModel::updatePassword,
                label = "Password",
                enabled = !state.isLoading
            )
            Spacer(Modifier.height(24.dp))
            AppButton(
                text = "Create Lecturer",
                onClick = { viewModel.createLecturer() },
                isLoading = state.isLoading
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminProfileScreen(
    user: User?,
    onLogout: () -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Profile") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
        ) {
            if (user == null) {
                LoadingOverlay()
                return@Scaffold
            }

            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AdminPanelSettings, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(user.name, style = MaterialTheme.typography.titleLarge)
                            Text("Administrator", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text("Email", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(user.email)
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            AppOutlinedButton(text = "Sign Out", onClick = onLogout)
            Spacer(Modifier.height(80.dp))
        }
    }
}
