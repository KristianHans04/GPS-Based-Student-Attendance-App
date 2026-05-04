package com.gpsstudentattendance.ui.student

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.gpsstudentattendance.data.model.AttendanceStatus
import com.gpsstudentattendance.ui.components.AppButton
import com.gpsstudentattendance.ui.components.AppOutlinedButton
import com.gpsstudentattendance.ui.components.AppTextField
import com.gpsstudentattendance.ui.components.EmptyState
import com.gpsstudentattendance.ui.components.ErrorBanner
import com.gpsstudentattendance.ui.components.LoadingOverlay
import com.gpsstudentattendance.ui.components.StatCard
import com.gpsstudentattendance.ui.components.StatusBadge
import com.gpsstudentattendance.ui.theme.StatusLate
import com.gpsstudentattendance.ui.theme.StatusPresent
import com.gpsstudentattendance.util.BiometricHelper
import com.gpsstudentattendance.util.BiometricStatus
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDashboardScreen(
    viewModel: StudentDashboardViewModel,
    onNavigateToSignAttendance: () -> Unit,
    onNavigateToClasses: () -> Unit,
    onNavigateToHistory: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dashboard") }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingOverlay()
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Welcome, ${state.user?.name ?: "Student"}",
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            // Active sessions
            if (state.activeSessions.isNotEmpty()) {
                item {
                    Text(
                        text = "Active Sessions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(state.activeSessions) { session ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(12.dp),
                        onClick = onNavigateToSignAttendance
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.GpsFixed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    session.className,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Tap to sign attendance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Quick actions
            item {
                AppButton(
                    text = "Sign Attendance",
                    onClick = onNavigateToSignAttendance,
                    icon = Icons.Default.HowToReg
                )
            }

            // Stats
            if (state.recentHistory.isNotEmpty()) {
                item {
                    Text(
                        text = "Quick Stats",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatCard(
                            label = "Classes",
                            value = "${state.enrolledClasses.size}",
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = "Present",
                            value = "${state.recentHistory.count { it.status == AttendanceStatus.PRESENT }}",
                            color = StatusPresent,
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = "Late",
                            value = "${state.recentHistory.count { it.status == AttendanceStatus.LATE }}",
                            color = StatusLate,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Recent history
            if (state.recentHistory.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Activity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                items(state.recentHistory) { record ->
                    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(record.studentName.ifEmpty { "Attendance" }, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    dateFormat.format(record.timestamp.toDate()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(status = record.status)
                        }
                    }
                }
            }

            if (state.enrolledClasses.isEmpty() && state.recentHistory.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.Class,
                        title = "No classes yet",
                        message = "Join a class to start marking attendance"
                    )
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignAttendanceScreen(
    viewModel: SignAttendanceViewModel,
    biometricHelper: BiometricHelper,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var locationPermissionGranted by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        locationPermissionGranted = granted
        if (!granted) {
            // Permission denied — handled in UI
        }
    }

    // Request location permission on entry
    LaunchedEffect(Unit) {
        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    // Trigger biometric when step is VERIFY_BIOMETRIC
    LaunchedEffect(state.step) {
        if (state.step == AttendanceStep.VERIFY_BIOMETRIC) {
            val activity = context as? FragmentActivity
            if (activity != null) {
                when (biometricHelper.checkBiometricStatus()) {
                    BiometricStatus.AVAILABLE -> {
                        val result = biometricHelper.authenticate(activity)
                        viewModel.onBiometricResult(result)
                    }
                    BiometricStatus.NOT_ENROLLED, BiometricStatus.NOT_AVAILABLE -> {
                        // Skip biometric if not available, use device credential fallback
                        viewModel.skipBiometric()
                    }
                }
            } else {
                viewModel.skipBiometric()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sign Attendance") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (state.step) {
                AttendanceStep.ENTER_CODE -> {
                    Spacer(Modifier.height(32.dp))
                    Icon(
                        Icons.Default.HowToReg,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Enter Session Code",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        "Ask your lecturer for the 6-character code",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(32.dp))

                    if (state.error != null) {
                        ErrorBanner(message = state.error!!)
                        Spacer(Modifier.height(16.dp))
                    }

                    AppTextField(
                        value = state.sessionCode,
                        onValueChange = viewModel::updateSessionCode,
                        label = "Session Code",
                        enabled = !state.isLoading
                    )
                    Spacer(Modifier.height(16.dp))
                    AppButton(
                        text = "Verify Code",
                        onClick = { viewModel.validateSessionCode() },
                        isLoading = state.isLoading
                    )
                }

                AttendanceStep.VERIFY_BIOMETRIC -> {
                    Spacer(Modifier.height(48.dp))
                    LoadingOverlay(message = "Verifying your identity...")
                }

                AttendanceStep.FETCH_LOCATION -> {
                    Spacer(Modifier.height(48.dp))
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("Getting your location...", style = MaterialTheme.typography.titleMedium)
                    if (state.locationStatus.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(state.locationStatus, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(16.dp))
                    LoadingOverlay(message = "Checking GPS...")
                }

                AttendanceStep.SUBMITTING -> {
                    LoadingOverlay(message = "Submitting attendance...")
                }

                AttendanceStep.SUCCESS -> {
                    val record = state.successRecord
                    Spacer(Modifier.height(32.dp))
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(80.dp),
                        tint = StatusPresent
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Attendance Recorded!",
                        style = MaterialTheme.typography.headlineSmall,
                        color = StatusPresent
                    )
                    Spacer(Modifier.height(8.dp))
                    if (record != null) {
                        Text("Class: ${state.session?.className ?: ""}")
                        StatusBadge(status = record.status)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Distance: ${record.distanceFromClassroom.toInt()}m | Accuracy: ${record.accuracy.toInt()}m",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                    AppButton(
                        text = "Done",
                        onClick = {
                            viewModel.resetFlow()
                            onBack()
                        }
                    )
                }

                AttendanceStep.ERROR -> {
                    Spacer(Modifier.height(32.dp))
                    Icon(
                        Icons.Default.Error,
                        contentDescription = null,
                        modifier = Modifier.size(80.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Sign-In Failed",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    if (state.error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            state.error!!,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                    AppButton(text = "Try Again", onClick = { viewModel.resetFlow() })
                    Spacer(Modifier.height(8.dp))
                    AppOutlinedButton(text = "Go Back", onClick = {
                        viewModel.resetFlow()
                        onBack()
                    })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentClassesScreen(
    viewModel: StudentClassesViewModel,
    onNavigateToJoinClass: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("My Classes") })
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingOverlay()
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                // Join class section
                Text("Join a Class", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))

                if (state.joinError != null) {
                    ErrorBanner(message = state.joinError!!)
                    Spacer(Modifier.height(8.dp))
                }
                if (state.joinSuccess != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            state.joinSuccess!!,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppTextField(
                        value = state.joinCode,
                        onValueChange = viewModel::updateJoinCode,
                        label = "Class Code",
                        modifier = Modifier.weight(1f),
                        enabled = !state.joinLoading
                    )
                    AppButton(
                        text = "Join",
                        onClick = { viewModel.joinClass() },
                        modifier = Modifier.width(80.dp),
                        isLoading = state.joinLoading
                    )
                }
            }

            if (state.classes.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.Class,
                        title = "No classes",
                        message = "Enter a class code above to join your first class"
                    )
                }
            } else {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("Enrolled Classes (${state.classes.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(state.classes) { classInfo ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(classInfo.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Code: ${classInfo.code}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Lecturer: ${classInfo.lecturerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Location: ${classInfo.locationName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentHistoryScreen(
    viewModel: StudentHistoryViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Attendance History") })
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingOverlay()
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary stats
            item {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        label = "Present",
                        value = "${state.presentCount}",
                        color = StatusPresent,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "Late",
                        value = "${state.lateCount}",
                        color = StatusLate,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "Total",
                        value = "${state.totalRecords}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (state.records.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.History,
                        title = "No records yet",
                        message = "Your attendance history will appear here"
                    )
                }
            } else {
                items(state.records) { record ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Session ${record.sessionId.takeLast(6)}",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    dateFormat.format(record.timestamp.toDate()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (record.rejectionReason != null) {
                                    Text(
                                        "Reason: ${record.rejectionReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            StatusBadge(status = record.status)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentProfileScreen(
    user: com.gpsstudentattendance.data.model.User?,
    onLogout: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Profile") })
        }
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

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(user.name, style = MaterialTheme.typography.titleLarge)
                            Text(
                                user.role.value.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfileRow("Email", user.email)
                    ProfileRow("Student ID", user.studentId)
                    ProfileRow("Device", user.deviceModel.ifEmpty { "Not bound" })
                }
            }

            Spacer(Modifier.weight(1f))

            AppOutlinedButton(
                text = "Sign Out",
                onClick = onLogout
            )

            Spacer(Modifier.height(80.dp))
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
