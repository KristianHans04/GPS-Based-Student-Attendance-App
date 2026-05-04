package com.gpsstudentattendance.ui.lecturer

import android.Manifest
import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.gpsstudentattendance.data.model.AttendanceRecord
import com.gpsstudentattendance.data.model.AttendanceStatus
import com.gpsstudentattendance.data.model.SessionStatus
import com.gpsstudentattendance.ui.components.AppButton
import com.gpsstudentattendance.ui.components.AppOutlinedButton
import com.gpsstudentattendance.ui.components.AppTextField
import com.gpsstudentattendance.ui.components.EmptyState
import com.gpsstudentattendance.ui.components.ErrorBanner
import com.gpsstudentattendance.ui.components.LoadingOverlay
import com.gpsstudentattendance.ui.components.StatCard
import com.gpsstudentattendance.ui.components.StatusBadge
import com.gpsstudentattendance.ui.theme.StatusAbsent
import com.gpsstudentattendance.ui.theme.StatusLate
import com.gpsstudentattendance.ui.theme.StatusPresent
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LecturerDashboardScreen(
    viewModel: LecturerDashboardViewModel,
    onNavigateToClasses: () -> Unit,
    onNavigateToCreateClass: () -> Unit,
    onNavigateToClassDetail: (String) -> Unit,
    onNavigateToActiveSession: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Lecturer Dashboard") })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateToCreateClass,
                icon = { Icon(Icons.Default.Add, "Create Class") },
                text = { Text("New Class") }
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
                    "Welcome, ${state.user?.name ?: "Lecturer"}",
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            // Active sessions
            if (state.activeSessions.isNotEmpty()) {
                item {
                    Text("Active Sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(state.activeSessions) { session ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { onNavigateToActiveSession(session.id) }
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
                                Text(session.className, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Code: ${session.sessionCode}", style = MaterialTheme.typography.bodyMedium)
                                Text("Tap to manage", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // My classes
            item {
                Text("My Classes (${state.classes.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            if (state.classes.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.Class,
                        title = "No classes yet",
                        message = "Create your first class to start taking attendance"
                    )
                }
            } else {
                items(state.classes) { classInfo ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { onNavigateToClassDetail(classInfo.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(classInfo.name, style = MaterialTheme.typography.titleMedium)
                                Text("Code: ${classInfo.code}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${classInfo.studentCount} students • ${classInfo.locationName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.People, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun CreateClassScreen(
    viewModel: CreateClassViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.fetchCurrentLocation()
    }

    LaunchedEffect(state.success) {
        if (state.success) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditMode) "Edit Class" else "Create Class") },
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
                label = "Class Name (e.g., Intro to CS)",
                enabled = !state.isSaving
            )
            Spacer(Modifier.height(12.dp))

            AppTextField(
                value = state.code,
                onValueChange = viewModel::updateCode,
                label = "Class Code (e.g., CS101-A)",
                enabled = !state.isSaving && !state.isEditMode
            )
            Spacer(Modifier.height(16.dp))

            // Location section
            Text("Classroom Location", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))

            AppTextField(
                value = state.locationName,
                onValueChange = viewModel::updateLocationName,
                label = "Location Name (e.g., Room 204, Block A)",
                enabled = !state.isSaving
            )
            Spacer(Modifier.height(12.dp))

            AppButton(
                text = if (state.locationFetched) "Update GPS Location" else "Set Current GPS Location",
                onClick = { locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                isLoading = state.isLoading,
                icon = Icons.Default.LocationOn
            )

            if (state.locationFetched) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "📍 Lat: ${"%.6f".format(state.latitude)}, Lng: ${"%.6f".format(state.longitude)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(16.dp))

            // Radius slider
            Text(
                "Geofence Radius: ${state.radiusMeters.toInt()}m",
                style = MaterialTheme.typography.titleSmall
            )
            Slider(
                value = state.radiusMeters.toFloat(),
                onValueChange = { viewModel.updateRadius(it.toDouble()) },
                valueRange = 25f..200f,
                steps = 6,
                enabled = !state.isSaving
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("25m", style = MaterialTheme.typography.bodySmall)
                Text("200m", style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(32.dp))

            AppButton(
                text = if (state.isEditMode) "Save Changes" else "Create Class",
                onClick = { viewModel.saveClass() },
                isLoading = state.isSaving
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassDetailScreen(
    viewModel: ClassDetailViewModel,
    onBack: () -> Unit,
    onNavigateToEditClass: (String) -> Unit,
    onNavigateToActiveSession: (String) -> Unit,
    onNavigateToSessionReport: (String, String) -> Unit,
    onNavigateToClassReports: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(state.openSessionResult) {
        state.openSessionResult?.let { session ->
            viewModel.clearOpenSessionResult()
            onNavigateToActiveSession(session.id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.classInfo?.name ?: "Class Detail") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingOverlay()
            return@Scaffold
        }

        val classInfo = state.classInfo ?: return@Scaffold

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Class info card
            item {
                Spacer(Modifier.height(8.dp))
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Code: ${classInfo.code}", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = { clipboardManager.setText(AnnotatedString(classInfo.code)) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, "Copy code", modifier = Modifier.size(16.dp))
                            }
                        }
                        Text("📍 ${classInfo.locationName}", style = MaterialTheme.typography.bodyMedium)
                        Text("Radius: ${classInfo.radiusMeters.toInt()}m", style = MaterialTheme.typography.bodySmall)
                        Text("${classInfo.studentCount} students enrolled", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (state.error != null) {
                item { ErrorBanner(message = state.error!!) }
            }

            // Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppButton(
                        text = "Start Session",
                        onClick = { viewModel.openSession() },
                        modifier = Modifier.weight(1f),
                        isLoading = state.isOpeningSession,
                        icon = Icons.Default.PlayArrow
                    )
                    AppOutlinedButton(
                        text = "Reports",
                        onClick = { onNavigateToClassReports(classInfo.id) },
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Assessment
                    )
                }
            }

            // Students
            item {
                Text("Enrolled Students (${state.students.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (state.students.isEmpty()) {
                item {
                    Text(
                        "No students enrolled yet. Share class code: ${classInfo.code}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.students) { student ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(student.name, style = MaterialTheme.typography.bodyLarge)
                                Text(student.studentId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.removeStudent(student.uid) }) {
                                Icon(Icons.Default.PersonRemove, "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Session History
            item {
                Spacer(Modifier.height(8.dp))
                Text("Session History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (state.sessions.isEmpty()) {
                item {
                    Text("No sessions yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(state.sessions) { session ->
                    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        onClick = { onNavigateToSessionReport(session.id, classInfo.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (session.status == SessionStatus.OPEN) Icons.Default.Schedule else Icons.Default.History,
                                contentDescription = null,
                                tint = if (session.status == SessionStatus.OPEN) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dateFormat.format(session.startTime.toDate()), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Code: ${session.sessionCode} • ${session.status.value}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
fun ActiveSessionScreen(
    viewModel: ActiveSessionViewModel,
    onBack: () -> Unit,
    onNavigateToReport: (String, String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val clipboardManager = LocalClipboardManager.current
    var showCloseDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.isClosed) {
        if (state.isClosed) {
            val session = state.session
            if (session != null) {
                onNavigateToReport(session.id, session.classId)
            } else {
                onBack()
            }
        }
    }

    if (showCloseDialog) {
        AlertDialog(
            onDismissRequest = { showCloseDialog = false },
            title = { Text("Close Session?") },
            text = { Text("This will stop accepting attendance. A report will be generated.") },
            confirmButton = {
                TextButton(onClick = {
                    showCloseDialog = false
                    viewModel.closeSession()
                }) { Text("Close Session") }
            },
            dismissButton = {
                TextButton(onClick = { showCloseDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Active Session") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val session = state.session
            if (session != null) {
                Text(session.className, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(24.dp))

                // Session code display
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Session Code", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                session.sessionCode,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 8.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { clipboardManager.setText(AnnotatedString(session.sessionCode)) }) {
                                Icon(Icons.Default.ContentCopy, "Copy")
                            }
                        }
                        Text("Share this code with students", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Live attendance count
                StatCard(
                    label = "Students signed in",
                    value = "${state.records.size}",
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))

                // Signed-in students list
                if (state.records.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.records) { record ->
                            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, null, tint = StatusPresent)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(record.studentName, style = MaterialTheme.typography.bodyLarge)
                                        Text(record.studentId, style = MaterialTheme.typography.bodySmall)
                                    }
                                    StatusBadge(status = record.status)
                                }
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Waiting for students...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                }

                Spacer(Modifier.height(16.dp))

                AppButton(
                    text = "Close Session",
                    onClick = { showCloseDialog = true },
                    isLoading = state.isClosing,
                    icon = Icons.Default.Close
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionReportScreen(
    viewModel: SessionReportViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Session Report") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val file = viewModel.exportCsv(context)
                        if (file != null) {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Report"))
                        }
                    }) {
                        Icon(Icons.Default.FileDownload, "Export CSV")
                    }
                }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary stats
            item {
                Spacer(Modifier.height(8.dp))
                Text(state.classInfo?.name ?: "", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard("Present", "${state.presentCount}", StatusPresent, Modifier.weight(1f))
                    StatCard("Late", "${state.lateCount}", StatusLate, Modifier.weight(1f))
                    StatCard("Absent", "${state.absentCount}", StatusAbsent, Modifier.weight(1f))
                }
            }

            // Attendance percentage
            item {
                val total = state.enrolledStudents.size
                val attended = state.presentCount + state.lateCount
                val pct = if (total > 0) (attended * 100 / total) else 0
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Attendance Rate", style = MaterialTheme.typography.labelMedium)
                        Text("$pct%", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                        Text("$attended / $total students", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Present list
            val presentRecords = state.records.filter { it.status == AttendanceStatus.PRESENT }
            if (presentRecords.isNotEmpty()) {
                item { Text("Present (${presentRecords.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(presentRecords) { record ->
                    AttendanceRecordItem(record, dateFormat)
                }
            }

            // Late list
            val lateRecords = state.records.filter { it.status == AttendanceStatus.LATE }
            if (lateRecords.isNotEmpty()) {
                item { Text("Late (${lateRecords.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(lateRecords) { record ->
                    AttendanceRecordItem(record, dateFormat)
                }
            }

            // Absent list
            if (state.absentStudents.isNotEmpty()) {
                item { Text("Absent (${state.absentStudents.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(state.absentStudents) { student ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, null, tint = StatusAbsent)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(student.name, style = MaterialTheme.typography.bodyLarge)
                                Text(student.studentId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun AttendanceRecordItem(record: AttendanceRecord, dateFormat: SimpleDateFormat) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp)) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(record.studentName, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${record.studentId} • ${dateFormat.format(record.timestamp.toDate())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Distance: ${record.distanceFromClassroom.toInt()}m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(status = record.status)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassReportsScreen(
    viewModel: ClassReportsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${state.classInfo?.name ?: ""} Reports") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard("Sessions", "${state.sessions.size}", modifier = Modifier.weight(1f))
                    StatCard("Students", "${state.studentStats.size}", modifier = Modifier.weight(1f))
                }
            }

            if (state.studentStats.isEmpty()) {
                item {
                    EmptyState(icon = Icons.Default.Assessment, title = "No data", message = "No attendance data yet")
                }
            } else {
                item { Text("Student Attendance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(state.studentStats) { stat ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stat.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${stat.presentCount}P / ${stat.lateCount}L / ${stat.absentCount}A of ${stat.totalSessions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "${"%.0f".format(stat.attendancePercentage)}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = when {
                                    stat.attendancePercentage >= 75 -> StatusPresent
                                    stat.attendancePercentage >= 50 -> StatusLate
                                    else -> StatusAbsent
                                },
                                fontWeight = FontWeight.Bold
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
fun LecturerProfileScreen(
    user: com.gpsstudentattendance.data.model.User?,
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
                        Icon(Icons.Default.Person, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(user.name, style = MaterialTheme.typography.titleLarge)
                            Text("Lecturer", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text("Email", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(user.email, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            AppOutlinedButton(text = "Sign Out", onClick = onLogout)
            Spacer(Modifier.height(80.dp))
        }
    }
}
