package com.gpsstudentattendance.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gpsstudentattendance.data.model.UserRole
import com.gpsstudentattendance.ui.admin.AdminDashboardScreen
import com.gpsstudentattendance.ui.admin.AdminDashboardViewModel
import com.gpsstudentattendance.ui.admin.AdminProfileScreen
import com.gpsstudentattendance.ui.admin.AdminUsersScreen
import com.gpsstudentattendance.ui.admin.AdminUsersViewModel
import com.gpsstudentattendance.ui.admin.CreateLecturerScreen
import com.gpsstudentattendance.ui.admin.CreateLecturerViewModel
import com.gpsstudentattendance.ui.auth.AuthViewModel
import com.gpsstudentattendance.ui.auth.LoginScreen
import com.gpsstudentattendance.ui.auth.RegisterScreen
import com.gpsstudentattendance.ui.lecturer.ActiveSessionScreen
import com.gpsstudentattendance.ui.lecturer.ActiveSessionViewModel
import com.gpsstudentattendance.ui.lecturer.ClassDetailScreen
import com.gpsstudentattendance.ui.lecturer.ClassDetailViewModel
import com.gpsstudentattendance.ui.lecturer.ClassReportsScreen
import com.gpsstudentattendance.ui.lecturer.ClassReportsViewModel
import com.gpsstudentattendance.ui.lecturer.CreateClassScreen
import com.gpsstudentattendance.ui.lecturer.CreateClassViewModel
import com.gpsstudentattendance.ui.lecturer.LecturerDashboardScreen
import com.gpsstudentattendance.ui.lecturer.LecturerDashboardViewModel
import com.gpsstudentattendance.ui.lecturer.LecturerProfileScreen
import com.gpsstudentattendance.ui.lecturer.SessionReportScreen
import com.gpsstudentattendance.ui.lecturer.SessionReportViewModel
import com.gpsstudentattendance.ui.student.SignAttendanceScreen
import com.gpsstudentattendance.ui.student.SignAttendanceViewModel
import com.gpsstudentattendance.ui.student.StudentClassesScreen
import com.gpsstudentattendance.ui.student.StudentClassesViewModel
import com.gpsstudentattendance.ui.student.StudentDashboardScreen
import com.gpsstudentattendance.ui.student.StudentDashboardViewModel
import com.gpsstudentattendance.ui.student.StudentHistoryScreen
import com.gpsstudentattendance.ui.student.StudentHistoryViewModel
import com.gpsstudentattendance.ui.student.StudentProfileScreen
import com.gpsstudentattendance.util.BiometricHelper

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = hiltViewModel()
    val authState by authViewModel.uiState.collectAsState()

    if (authState.isLoggedIn && authState.user != null) {
        MainScaffold(
            navController = navController,
            user = authState.user!!,
            authViewModel = authViewModel
        )
    } else {
        AuthNavHost(
            navController = navController,
            authViewModel = authViewModel
        )
    }
}

@Composable
private fun AuthNavHost(
    navController: NavHostController,
    authViewModel: AuthViewModel
) {
    NavHost(navController = navController, startDestination = Screen.Login.route) {
        composable(Screen.Login.route) {
            LoginScreen(
                viewModel = authViewModel,
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                }
            )
        }
        composable(Screen.Register.route) {
            RegisterScreen(
                viewModel = authViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun MainScaffold(
    navController: NavHostController,
    user: com.gpsstudentattendance.data.model.User,
    authViewModel: AuthViewModel
) {
    val role = user.role
    val navItems = getNavItemsWithIcons(role)
    val startDestination = when (role) {
        UserRole.STUDENT -> Screen.StudentDashboard.route
        UserRole.LECTURER -> Screen.LecturerDashboard.route
        UserRole.ADMIN -> Screen.AdminDashboard.route
    }

    // Check if current route is a bottom nav item (to show/hide bottom bar)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val bottomNavRoutes = navItems.map { it.route }
    val showBottomBar = currentRoute in bottomNavRoutes

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            // ---- Student ----
            composable(Screen.StudentDashboard.route) {
                val vm: StudentDashboardViewModel = hiltViewModel()
                StudentDashboardScreen(
                    viewModel = vm,
                    onNavigateToSignAttendance = { navController.navigate(Screen.SignAttendance.route) },
                    onNavigateToClasses = { navController.navigate(Screen.StudentClasses.route) },
                    onNavigateToHistory = { navController.navigate(Screen.StudentHistory.route) }
                )
            }
            composable(Screen.StudentClasses.route) {
                val vm: StudentClassesViewModel = hiltViewModel()
                StudentClassesScreen(viewModel = vm, onNavigateToJoinClass = {})
            }
            composable(Screen.SignAttendance.route) {
                val vm: SignAttendanceViewModel = hiltViewModel()
                val biometricHelper: BiometricHelper = hiltViewModel<BiometricHolderViewModel>().biometricHelper
                SignAttendanceScreen(
                    viewModel = vm,
                    biometricHelper = biometricHelper,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.StudentHistory.route) {
                val vm: StudentHistoryViewModel = hiltViewModel()
                StudentHistoryScreen(viewModel = vm)
            }
            composable(Screen.StudentProfile.route) {
                StudentProfileScreen(user = user, onLogout = { authViewModel.logout() })
            }

            // ---- Lecturer ----
            composable(Screen.LecturerDashboard.route) {
                val vm: LecturerDashboardViewModel = hiltViewModel()
                LecturerDashboardScreen(
                    viewModel = vm,
                    onNavigateToClasses = { navController.navigate(Screen.LecturerClasses.route) },
                    onNavigateToCreateClass = { navController.navigate(Screen.CreateClass.route) },
                    onNavigateToClassDetail = { classId ->
                        navController.navigate(Screen.ClassDetail.createRoute(classId))
                    },
                    onNavigateToActiveSession = { sessionId ->
                        navController.navigate(Screen.ActiveSession.createRoute(sessionId))
                    }
                )
            }
            composable(Screen.LecturerClasses.route) {
                val vm: LecturerDashboardViewModel = hiltViewModel()
                LecturerDashboardScreen(
                    viewModel = vm,
                    onNavigateToClasses = {},
                    onNavigateToCreateClass = { navController.navigate(Screen.CreateClass.route) },
                    onNavigateToClassDetail = { classId ->
                        navController.navigate(Screen.ClassDetail.createRoute(classId))
                    },
                    onNavigateToActiveSession = { sessionId ->
                        navController.navigate(Screen.ActiveSession.createRoute(sessionId))
                    }
                )
            }
            composable(Screen.CreateClass.route) {
                val vm: CreateClassViewModel = hiltViewModel()
                CreateClassScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }
            composable(Screen.EditClass.route) {
                val classId = it.arguments?.getString("classId") ?: return@composable
                val vm: CreateClassViewModel = hiltViewModel()
                vm.loadClassForEdit(classId)
                CreateClassScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }
            composable(Screen.ClassDetail.route) {
                val vm: ClassDetailViewModel = hiltViewModel()
                ClassDetailScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onNavigateToEditClass = { classId ->
                        navController.navigate(Screen.EditClass.createRoute(classId))
                    },
                    onNavigateToActiveSession = { sessionId ->
                        navController.navigate(Screen.ActiveSession.createRoute(sessionId))
                    },
                    onNavigateToSessionReport = { sessionId, classId ->
                        navController.navigate(Screen.SessionReport.createRoute(sessionId, classId))
                    },
                    onNavigateToClassReports = { classId ->
                        navController.navigate(Screen.ClassReports.createRoute(classId))
                    }
                )
            }
            composable(Screen.ActiveSession.route) {
                val vm: ActiveSessionViewModel = hiltViewModel()
                ActiveSessionScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onNavigateToReport = { sessionId, classId ->
                        navController.navigate(Screen.SessionReport.createRoute(sessionId, classId)) {
                            popUpTo(Screen.LecturerDashboard.route)
                        }
                    }
                )
            }
            composable(Screen.SessionReport.route) {
                val vm: SessionReportViewModel = hiltViewModel()
                SessionReportScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }
            composable(Screen.ClassReports.route) {
                val vm: ClassReportsViewModel = hiltViewModel()
                ClassReportsScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }
            composable(Screen.LecturerProfile.route) {
                LecturerProfileScreen(user = user, onLogout = { authViewModel.logout() })
            }

            // ---- Admin ----
            composable(Screen.AdminDashboard.route) {
                val vm: AdminDashboardViewModel = hiltViewModel()
                AdminDashboardScreen(
                    viewModel = vm,
                    onNavigateToUsers = { navController.navigate(Screen.AdminUsers.route) },
                    onNavigateToReports = { navController.navigate(Screen.AdminReports.route) }
                )
            }
            composable(Screen.AdminUsers.route) {
                val vm: AdminUsersViewModel = hiltViewModel()
                AdminUsersScreen(
                    viewModel = vm,
                    onNavigateToCreateLecturer = { navController.navigate(Screen.CreateLecturer.route) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.CreateLecturer.route) {
                val vm: CreateLecturerViewModel = hiltViewModel()
                CreateLecturerScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }
            composable(Screen.AdminReports.route) {
                // Reuse a simplified admin report view
                Text("Admin Reports - Coming Soon", modifier = Modifier.padding(innerPadding))
            }
            composable(Screen.AdminProfile.route) {
                AdminProfileScreen(user = user, onLogout = { authViewModel.logout() })
            }
        }
    }
}

// Helper ViewModel to inject BiometricHelper into composable
@dagger.hilt.android.lifecycle.HiltViewModel
class BiometricHolderViewModel @javax.inject.Inject constructor(
    val biometricHelper: BiometricHelper
) : androidx.lifecycle.ViewModel()

data class NavItemWithIcon(
    val label: String,
    val icon: ImageVector,
    val route: String
)

private fun getNavItemsWithIcons(role: UserRole): List<NavItemWithIcon> {
    return when (role) {
        UserRole.STUDENT -> listOf(
            NavItemWithIcon("Home", Icons.Default.Home, Screen.StudentDashboard.route),
            NavItemWithIcon("Classes", Icons.Default.School, Screen.StudentClasses.route),
            NavItemWithIcon("History", Icons.Default.History, Screen.StudentHistory.route),
            NavItemWithIcon("Profile", Icons.Default.Person, Screen.StudentProfile.route)
        )
        UserRole.LECTURER -> listOf(
            NavItemWithIcon("Home", Icons.Default.Home, Screen.LecturerDashboard.route),
            NavItemWithIcon("Classes", Icons.Default.School, Screen.LecturerClasses.route),
            NavItemWithIcon("Profile", Icons.Default.Person, Screen.LecturerProfile.route)
        )
        UserRole.ADMIN -> listOf(
            NavItemWithIcon("Home", Icons.Default.Home, Screen.AdminDashboard.route),
            NavItemWithIcon("Users", Icons.Default.People, Screen.AdminUsers.route),
            NavItemWithIcon("Reports", Icons.Default.Assessment, Screen.AdminReports.route),
            NavItemWithIcon("Profile", Icons.Default.Person, Screen.AdminProfile.route)
        )
    }
}
