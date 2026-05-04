package com.gpsstudentattendance.ui.navigation

import com.gpsstudentattendance.data.model.UserRole

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object Register : Screen("register")

    // Student
    data object StudentDashboard : Screen("student/dashboard")
    data object StudentClasses : Screen("student/classes")
    data object JoinClass : Screen("student/join_class")
    data object SignAttendance : Screen("student/sign_attendance")
    data object StudentHistory : Screen("student/history")
    data object StudentProfile : Screen("student/profile")

    // Lecturer
    data object LecturerDashboard : Screen("lecturer/dashboard")
    data object LecturerClasses : Screen("lecturer/classes")
    data object CreateClass : Screen("lecturer/create_class")
    data object EditClass : Screen("lecturer/edit_class/{classId}") {
        fun createRoute(classId: String) = "lecturer/edit_class/$classId"
    }
    data object ClassDetail : Screen("lecturer/class_detail/{classId}") {
        fun createRoute(classId: String) = "lecturer/class_detail/$classId"
    }
    data object ActiveSession : Screen("lecturer/active_session/{sessionId}") {
        fun createRoute(sessionId: String) = "lecturer/active_session/$sessionId"
    }
    data object SessionReport : Screen("lecturer/session_report/{sessionId}/{classId}") {
        fun createRoute(sessionId: String, classId: String) = "lecturer/session_report/$sessionId/$classId"
    }
    data object ClassReports : Screen("lecturer/class_reports/{classId}") {
        fun createRoute(classId: String) = "lecturer/class_reports/$classId"
    }
    data object LecturerProfile : Screen("lecturer/profile")

    // Admin
    data object AdminDashboard : Screen("admin/dashboard")
    data object AdminUsers : Screen("admin/users")
    data object CreateLecturer : Screen("admin/create_lecturer")
    data object AdminReports : Screen("admin/reports")
    data object AdminProfile : Screen("admin/profile")
}

data class BottomNavItem(
    val label: String,
    val icon: String, // using icon name as reference
    val route: String
)

fun getBottomNavItems(role: UserRole): List<BottomNavItem> {
    return when (role) {
        UserRole.STUDENT -> listOf(
            BottomNavItem("Home", "home", Screen.StudentDashboard.route),
            BottomNavItem("Classes", "school", Screen.StudentClasses.route),
            BottomNavItem("History", "history", Screen.StudentHistory.route),
            BottomNavItem("Profile", "person", Screen.StudentProfile.route)
        )
        UserRole.LECTURER -> listOf(
            BottomNavItem("Home", "home", Screen.LecturerDashboard.route),
            BottomNavItem("Classes", "school", Screen.LecturerClasses.route),
            BottomNavItem("Profile", "person", Screen.LecturerProfile.route)
        )
        UserRole.ADMIN -> listOf(
            BottomNavItem("Home", "home", Screen.AdminDashboard.route),
            BottomNavItem("Users", "people", Screen.AdminUsers.route),
            BottomNavItem("Reports", "assessment", Screen.AdminReports.route),
            BottomNavItem("Profile", "person", Screen.AdminProfile.route)
        )
    }
}
