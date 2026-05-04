# GPS-Based Student Attendance App — Implementation Document

## Overview

A production-quality Android app that allows students to sign attendance only when physically within a classroom, prevents proxy sign-ins through biometric + device binding, and generates immediate post-class attendance reports.

**Architecture**: MVVM + Clean Architecture (Data → Domain → UI)
**Mobile**: Kotlin + Jetpack Compose (Material 3)
**Backend**: Firebase Spark (Free) — Auth + Cloud Firestore
**Min SDK**: 29 (Android 10) | **Target SDK**: 34 (Android 14)
**Scale**: Small (< 200 students, < 20 classes)

---

## Technology Stack

| Layer | Technology |
|-------|-----------|
| Language | Kotlin 1.9+ |
| UI Framework | Jetpack Compose + Material 3 |
| Architecture | MVVM + Clean Architecture |
| DI | Hilt (Dagger) |
| Navigation | Navigation Compose |
| Async | Kotlin Coroutines + Flow |
| Auth | Firebase Authentication |
| Database | Cloud Firestore |
| Server Validation | Firestore Security Rules |
| Location | Google Play Services Location (FusedLocationProviderClient) |
| Biometrics | AndroidX Biometric |
| Build System | Gradle (Kotlin DSL) |
| Testing | JUnit 5, MockK, Compose UI Testing, Turbine (Flow testing) |
| PDF Export | Android PdfDocument API |
| CSV Export | Custom writer (no external lib needed) |

---

## Anti-Proxy Strategy (No Cloud Functions)

Since we are on the free Firebase Spark plan (no Cloud Functions), the anti-proxy defense is layered:

1. **Device Binding** — Each student's Android device ID is stored in Firestore on first login. Only this device can submit attendance. Firestore Security Rules enforce device ID match.
2. **Biometric Gate** — Before every attendance submission, the student must pass Android BiometricPrompt (fingerprint/face). This proves the physical device owner is present.
3. **GPS Validation** — Client validates the student's GPS coordinates against the classroom geofence. Coordinates are stored with every attendance record for audit.
4. **Firestore Security Rules** — Server-side enforcement:
   - Only authenticated users can submit.
   - Users can only submit attendance for their own UID.
   - Device ID in submission must match registered device.
   - No duplicate submissions for the same session.
   - Timestamps use Firestore server timestamp.
5. **Attendance Session Token** — Each open session has a unique code. Students must submit this code (displayed in class) to sign attendance, preventing remote sign-in even with location spoofing.

---

## User Roles

| Role | Capabilities |
|------|-------------|
| **Student** | Self-register, login, bind device, join classes, sign attendance, view own history |
| **Lecturer** | Login, manage own classes, set classroom GPS, open/close sessions, view reports |
| **Admin** | Login, manage all users (create lecturers, view students), manage all classes, system reports |

**Role Assignment:**
- Students self-register (role locked to `student` via Security Rules).
- Admin creates lecturer accounts in-app.
- First admin is manually set in Firebase Console (one-time setup).

---

## 1. Project Setup & Build Configuration

- [ ] Create Android project with Kotlin DSL Gradle
- [ ] Configure `build.gradle.kts` (root) with Kotlin, Compose, Hilt, Firebase plugins
- [ ] Configure `app/build.gradle.kts` with all dependencies:
  - [ ] Jetpack Compose BOM + Material 3
  - [ ] Navigation Compose
  - [ ] Hilt + Hilt Navigation Compose
  - [ ] Firebase Auth + Firestore
  - [ ] Google Play Services Location
  - [ ] AndroidX Biometric
  - [ ] Kotlin Coroutines
  - [ ] Testing dependencies (JUnit, MockK, Compose Testing, Turbine)
- [ ] Set `minSdk = 29`, `targetSdk = 34`, `compileSdk = 34`
- [ ] Configure `AndroidManifest.xml`:
  - [ ] Internet permission
  - [ ] Fine location permission
  - [ ] Coarse location permission
  - [ ] USE_BIOMETRIC permission
  - [ ] ACCESS_NETWORK_STATE permission
- [ ] Create Application class with `@HiltAndroidApp`
- [ ] Create `MainActivity` with `@AndroidEntryPoint` and Compose setup
- [ ] Set up project package structure:
  ```
  com.gpsstudentattendance/
  ├── GpsAttendanceApp.kt
  ├── MainActivity.kt
  ├── di/
  ├── data/
  │   ├── model/
  │   ├── repository/
  │   └── remote/
  ├── domain/
  │   └── usecase/
  ├── ui/
  │   ├── theme/
  │   ├── navigation/
  │   ├── components/
  │   ├── auth/
  │   ├── student/
  │   ├── lecturer/
  │   └── admin/
  └── util/
  ```

---

## 2. Firebase Configuration

- [ ] Create Firebase project in Firebase Console
- [ ] Enable Email/Password authentication provider
- [ ] Create Firestore database in production mode
- [ ] Download `google-services.json` and place in `app/` directory
- [ ] Add Firebase SDK dependencies to Gradle
- [ ] Test Firebase connection from the app
- [ ] Document Firebase Console setup steps in README

---

## 3. Database Schema (Cloud Firestore)

### Collection: `users`
```
users/{uid}
├── uid: string (Firebase Auth UID)
├── email: string
├── name: string
├── role: string ("student" | "lecturer" | "admin")
├── studentId: string (for students, unique identifier like matric number)
├── deviceId: string (bound Android device ID, set on first login)
├── deviceModel: string (for audit, e.g., "Samsung Galaxy A52")
├── createdAt: timestamp
└── updatedAt: timestamp
```

### Collection: `classes`
```
classes/{classId}
├── id: string (auto-generated)
├── name: string (e.g., "Introduction to Computer Science")
├── code: string (unique join code, e.g., "CS101-A")
├── lecturerId: string (uid of lecturer who owns this class)
├── lecturerName: string (denormalized for display)
├── location: geopoint (classroom center lat/lng)
├── locationName: string (human-readable, e.g., "Room 204, Block A")
├── radiusMeters: number (geofence radius, default 50)
├── studentIds: array<string> (UIDs of enrolled students)
├── studentCount: number (denormalized count)
├── createdAt: timestamp
└── updatedAt: timestamp
```

### Collection: `attendanceSessions`
```
attendanceSessions/{sessionId}
├── id: string (auto-generated)
├── classId: string (reference to class)
├── className: string (denormalized)
├── lecturerId: string (uid of lecturer)
├── sessionCode: string (6-char alphanumeric code displayed in class)
├── startTime: timestamp
├── endTime: timestamp (null while open)
├── status: string ("open" | "closed")
├── lateThresholdMinutes: number (minutes after start to mark as late, default 15)
├── createdAt: timestamp
└── updatedAt: timestamp
```

### Collection: `attendanceRecords`
```
attendanceRecords/{recordId}
├── id: string (auto-generated)
├── sessionId: string
├── classId: string
├── userId: string (student's Firebase UID)
├── studentId: string (student's matric/ID number)
├── studentName: string (denormalized)
├── timestamp: timestamp (server timestamp of submission)
├── location: geopoint (student's GPS at sign-in)
├── accuracy: number (GPS accuracy in meters)
├── distanceFromClassroom: number (calculated distance in meters)
├── deviceId: string (device that submitted)
├── status: string ("present" | "late" | "rejected")
├── rejectionReason: string (null if accepted; e.g., "outside_radius", "duplicate", "session_closed")
├── verificationMethod: string ("biometric_gps_device")
└── createdAt: timestamp
```

### Indexes Needed
```
attendanceRecords: (sessionId ASC, userId ASC) — for duplicate checks
attendanceRecords: (classId ASC, userId ASC, timestamp DESC) — for student history
attendanceRecords: (sessionId ASC, status ASC) — for session reports
attendanceSessions: (classId ASC, status ASC) — for active sessions
attendanceSessions: (lecturerId ASC, status ASC) — for lecturer dashboard
```

**Schema Tasks:**
- [ ] Define Kotlin data classes for all collections
- [ ] Implement Firestore document mapping (toMap/fromMap)
- [ ] Create Firestore index definitions (firestore.indexes.json)
- [ ] Validate schema supports all query patterns
- [ ] Ensure no data loss on updates (merge writes where appropriate)
- [ ] Ensure historical records are immutable (Security Rules prevent updates to attendance records)

---

## 4. Firestore Security Rules

- [ ] Write comprehensive security rules covering:
  - [ ] **Users collection:**
    - Only authenticated users can read their own profile
    - Admin can read any user profile
    - Users can create their own profile with role locked to "student"
    - Users can update their own profile (except role field)
    - Admin can update any user's role
    - Device ID can only be set once (empty → value), not changed afterward
  - [ ] **Classes collection:**
    - Any authenticated user can read classes they're enrolled in or own
    - Lecturers and admins can create classes
    - Only the owning lecturer or admin can update a class
    - Students can add themselves to the studentIds array (join class)
  - [ ] **AttendanceSessions collection:**
    - Any authenticated user can read sessions for classes they're part of
    - Only lecturers (class owner) or admins can create/update sessions
  - [ ] **AttendanceRecords collection:**
    - Students can create records only for their own UID
    - Device ID in record must match the student's registered device ID
    - No updating or deleting attendance records (immutable audit log)
    - Lecturers and admins can read records for their classes
    - Students can read their own records
- [ ] Deploy security rules to Firebase
- [ ] Test security rules with the Firebase emulator or manual testing

---

## 5. Dependency Injection (Hilt)

- [ ] Create `AppModule` providing:
  - [ ] Firebase Auth instance
  - [ ] Firestore instance
  - [ ] FusedLocationProviderClient
  - [ ] Repositories (AuthRepository, ClassRepository, AttendanceRepository, ReportRepository)
- [ ] Annotate Application class with `@HiltAndroidApp`
- [ ] Annotate MainActivity with `@AndroidEntryPoint`
- [ ] Annotate ViewModels with `@HiltViewModel`

---

## 6. Authentication Module

### 6.1 Firebase Auth Integration
- [ ] Create `AuthRepository` interface and `AuthRepositoryImpl`
- [ ] Implement email/password registration
  - [ ] Validate email format
  - [ ] Validate password strength (min 8 chars, mixed case, digit)
  - [ ] Create Firebase Auth user
  - [ ] Create Firestore user document (role: student)
  - [ ] Handle errors: email already in use, weak password, network failure
- [ ] Implement email/password login
  - [ ] Validate inputs
  - [ ] Sign in with Firebase Auth
  - [ ] Fetch user profile from Firestore
  - [ ] Handle errors: wrong credentials, user not found, network failure
- [ ] Implement logout
  - [ ] Sign out of Firebase Auth
  - [ ] Clear local state
- [ ] Implement auth state observation (Flow<User?>)
- [ ] Implement session persistence (Firebase handles this, verify it works)

### 6.2 Biometric Authentication
- [ ] Create `BiometricHelper` utility
- [ ] Check device biometric capability (BiometricManager)
- [ ] Handle three states: BIOMETRIC_SUCCESS, BIOMETRIC_ERROR_NONE_ENROLLED, BIOMETRIC_ERROR_NO_HARDWARE
- [ ] Implement BiometricPrompt for fingerprint/face
- [ ] Store biometric preference in local SharedPreferences
- [ ] Enable biometric login as alternative to password (after initial setup)
- [ ] Use biometric as gate before attendance submission (mandatory)
- [ ] Handle biometric failure/cancellation gracefully
- [ ] Fallback to password if biometrics unavailable

### 6.3 Device Binding
- [ ] Create `DeviceIdHelper` utility
- [ ] Generate stable device identifier (ANDROID_ID from Settings.Secure)
- [ ] On first login, store device ID in user's Firestore document
- [ ] On subsequent logins, verify device ID matches stored value
- [ ] If device mismatch, show error and instruct student to contact admin
- [ ] Admin can reset a student's device binding (for phone replacement)
- [ ] Store device model name for audit purposes
- [ ] **Testing note:** Device binding is per-account, not per-device. Multiple accounts (student, lecturer, admin) can all be bound to the same physical device. This enables single-device testing of all roles.

### 6.4 Auth ViewModel
- [ ] Create `AuthViewModel` with states for login, register, loading, error
- [ ] Handle all auth use cases
- [ ] Manage UI state with StateFlow
- [ ] Expose navigation events

---

## 7. User Management

- [ ] Create `UserRepository` interface and implementation
- [ ] Implement user profile fetch (own profile)
- [ ] Implement user profile update (name, email)
- [ ] Implement user list for admin (all students, all lecturers)
- [ ] Implement role change by admin (promote student to lecturer, etc.)
- [ ] Implement device ID reset by admin (for phone replacement)
- [ ] Implement user search by student ID or name (admin)
- [ ] Create `UserViewModel` for profile management
- [ ] Create `AdminUsersViewModel` for admin user management

---

## 8. Class Management

### 8.1 Class CRUD (Lecturer/Admin)
- [ ] Create `ClassRepository` interface and implementation
- [ ] Implement class creation:
  - [ ] Name, unique code, location (GPS), radius, schedule info
  - [ ] Validate unique class code
  - [ ] Store lecturerId and lecturerName
  - [ ] Default radius: 50 meters
- [ ] Implement class update:
  - [ ] Edit name, location, radius
  - [ ] Only owning lecturer or admin can edit
- [ ] Implement class deletion:
  - [ ] Soft delete or prevent if has attendance records
  - [ ] Only owning lecturer or admin can delete
- [ ] Implement class list for lecturer (own classes)
- [ ] Implement class list for admin (all classes)

### 8.2 Student Enrollment
- [ ] Implement join class by code (student enters class code)
  - [ ] Validate class code exists
  - [ ] Add student UID to class studentIds array
  - [ ] Increment studentCount
  - [ ] Prevent duplicate joins
- [ ] Implement leave class (student)
  - [ ] Remove student UID from studentIds
  - [ ] Decrement studentCount
- [ ] Implement remove student from class (lecturer/admin)
- [ ] Implement enrolled students list (lecturer/admin view)

### 8.3 Classroom Location Setup
- [ ] Implement GPS picker for classroom location:
  - [ ] Lecturer opens location picker
  - [ ] Gets current GPS location
  - [ ] Option to adjust location on a simple map or use current location
  - [ ] Save as Firestore GeoPoint
  - [ ] Save human-readable location name
  - [ ] Save radius in meters (configurable, default 50m)
- [ ] Validate location data before saving
- [ ] Show saved location details in class info

### 8.4 Class ViewModels
- [ ] Create `ClassManagementViewModel` (lecturer)
- [ ] Create `ClassDetailViewModel`
- [ ] Create `JoinClassViewModel` (student)
- [ ] Handle all loading/error/success states

---

## 9. GPS & Location Module

### 9.1 Location Helper
- [ ] Create `LocationHelper` utility class
- [ ] Request location using `FusedLocationProviderClient`
- [ ] Use `Priority.PRIORITY_HIGH_ACCURACY` for best GPS accuracy
- [ ] Implement location request with timeout (30 seconds)
- [ ] Return location with accuracy metadata

### 9.2 Permission Handling
- [ ] Request `ACCESS_FINE_LOCATION` permission at runtime
- [ ] Handle permission granted → proceed with location
- [ ] Handle permission denied → show clear explanation why it's needed
- [ ] Handle "Don't ask again" → direct user to app settings
- [ ] Handle location services disabled → prompt to enable GPS
- [ ] Check Google Play Services availability

### 9.3 Geofence Validation
- [ ] Implement Haversine formula for distance calculation
- [ ] Calculate distance between student location and classroom center
- [ ] Compare distance against classroom radius
- [ ] Account for GPS accuracy in distance check:
  - [ ] If (distance + accuracy) > radius → definitely outside, reject
  - [ ] If (distance - accuracy) < radius → likely inside, accept
  - [ ] If borderline → accept with warning (benefit of doubt)
- [ ] Minimum accuracy threshold: 30 meters (reject if GPS too inaccurate)
- [ ] Return validation result with distance, accuracy, and pass/fail

### 9.4 Anti-Spoofing Considerations
- [ ] Check if mock locations are enabled (for audit logging)
- [ ] Log mock location flag with attendance record
- [ ] Combined with device binding + biometrics, GPS spoofing alone is insufficient for proxy
- [ ] Store raw GPS data for post-hoc audit by lecturer/admin

### 9.5 Edge Cases
- [ ] Handle GPS timeout (no fix in 30 seconds) → show clear error
- [ ] Handle airplane mode → show connectivity error
- [ ] Handle location turned off mid-flow → handle gracefully
- [ ] Handle rapid consecutive sign-in attempts → debounce
- [ ] Handle app backgrounding during location fetch → cancel gracefully

---

## 10. Attendance Flow

### 10.1 Attendance Session Management (Lecturer)
- [ ] Create `AttendanceSessionRepository`
- [ ] Implement open session:
  - [ ] Select class
  - [ ] Generate 6-character alphanumeric session code
  - [ ] Set start time (server timestamp)
  - [ ] Set late threshold (default 15 minutes)
  - [ ] Status: "open"
  - [ ] Only one session open per class at a time
- [ ] Implement close session:
  - [ ] Set end time (server timestamp)
  - [ ] Status: "closed"
  - [ ] Trigger report generation (client-side)
- [ ] Implement auto-close session (optional, after configurable duration)
- [ ] Implement active sessions list (lecturer dashboard)
- [ ] Implement session history (lecturer view)

### 10.2 Student Attendance Sign-In
- [ ] Create `AttendanceRepository`
- [ ] Implement sign-in flow:
  1. [ ] Student sees active session for enrolled class
  2. [ ] Student enters session code (displayed by lecturer in class)
  3. [ ] Validate session code matches open session
  4. [ ] Trigger biometric verification → BiometricPrompt
  5. [ ] If biometric passes, request GPS location
  6. [ ] Validate GPS against classroom geofence
  7. [ ] If GPS passes, submit attendance record to Firestore
  8. [ ] Show success with details (class, time, status)
  9. [ ] If any step fails, show clear error and reason
- [ ] Determine status:
  - [ ] "present" if within lateThresholdMinutes of session start
  - [ ] "late" if after lateThresholdMinutes but session still open
  - [ ] "rejected" if outside radius, wrong device, duplicate, or session closed
- [ ] Store full context with record (location, accuracy, distance, device ID, verification method)

### 10.3 Duplicate Prevention
- [ ] Before submitting, query Firestore for existing record with same sessionId + userId
- [ ] If record exists and status is "present" or "late", block duplicate
- [ ] If record exists and status is "rejected", allow retry
- [ ] Security Rules also enforce this as a second layer
- [ ] Show clear message: "You've already signed attendance for this session"

### 10.4 Attendance ViewModels
- [ ] Create `AttendanceSignInViewModel` (student)
  - [ ] States: idle, verifying_biometric, fetching_location, validating, submitting, success, error
  - [ ] Each state has clear UI representation
- [ ] Create `AttendanceSessionViewModel` (lecturer)
  - [ ] States: loading, creating, active, closing, closed, error
- [ ] Create `AttendanceHistoryViewModel` (student)
  - [ ] Load paginated attendance history for current user

---

## 11. Reports & Analytics

### 11.1 Report Generation
- [ ] Create `ReportRepository`
- [ ] Implement per-session report:
  - [ ] Query all attendance records for a session
  - [ ] Cross-reference with class enrolled students
  - [ ] Calculate: total enrolled, present count, late count, absent count
  - [ ] Generate absentee list
  - [ ] Calculate attendance percentage
  - [ ] Generate report immediately when session closes
- [ ] Implement per-class report:
  - [ ] Aggregate across all sessions for a class
  - [ ] Per-student attendance percentage
  - [ ] Attendance trend over time
  - [ ] Most/least attended sessions
- [ ] Implement per-student report:
  - [ ] All classes, all sessions, attendance record
  - [ ] Overall attendance percentage
  - [ ] Per-class attendance percentage
  - [ ] Late vs present breakdown

### 11.2 Report Display
- [ ] Session summary screen (lecturer): present/late/absent list
- [ ] Class analytics screen (lecturer): charts/graphs of attendance trends
- [ ] Student history screen (student): own attendance with status per session
- [ ] Admin overview screen: system-wide statistics

### 11.3 Report Export
- [ ] Implement CSV export:
  - [ ] Per-session attendance list (student name, ID, time, status)
  - [ ] Per-class summary (student name, sessions attended/total, percentage)
  - [ ] Use Android's file sharing intent for export
- [ ] Implement PDF export:
  - [ ] Use Android PdfDocument API
  - [ ] Formatted attendance report with header, table, summary
  - [ ] Share via Android share sheet

### 11.4 Report ViewModels
- [ ] Create `SessionReportViewModel` (lecturer)
- [ ] Create `ClassReportViewModel` (lecturer)
- [ ] Create `StudentHistoryViewModel` (student)
- [ ] Create `AdminReportViewModel` (admin)
- [ ] Handle loading states, empty states, error states

---

## 12. UI/UX Implementation

### 12.1 Theme & Design System
- [ ] Define Material 3 color scheme (light + dark mode support)
- [ ] Define typography scale
- [ ] Define shape/corner radius tokens
- [ ] Create consistent spacing/padding constants
- [ ] Create app-wide theme composable

### 12.2 Reusable Components
- [ ] `AppTopBar` — consistent top bar with title and optional actions
- [ ] `AppButton` — primary/secondary/outlined button variants
- [ ] `AppTextField` — styled text input with validation support
- [ ] `AppCard` — styled card for list items
- [ ] `LoadingOverlay` — full-screen loading with message
- [ ] `ErrorBanner` — inline error display
- [ ] `EmptyState` — placeholder for empty lists
- [ ] `SuccessDialog` — confirmation dialog
- [ ] `StatusBadge` — colored badge for present/late/absent status

### 12.3 Auth Screens
- [ ] **Login Screen:**
  - [ ] Email and password fields with validation
  - [ ] Login button with loading state
  - [ ] Biometric login button (if available and set up)
  - [ ] **Quick-login buttons** (debug builds only) for Student, Lecturer, Admin test accounts
  - [ ] Auto-seed test accounts on first launch (debug only)
  - [ ] Link to registration
  - [ ] Error display for failed login
- [ ] **Registration Screen:**
  - [ ] Name, email, student ID, password, confirm password fields
  - [ ] Input validation with inline errors
  - [ ] Register button with loading state
  - [ ] Link back to login
  - [ ] Error display for failed registration
  - [ ] Success → auto-navigate to student dashboard

### 12.4 Student Screens
- [ ] **Student Dashboard:**
  - [ ] Welcome message with student name
  - [ ] Active sessions section (classes with open attendance)
  - [ ] Quick action: Sign attendance
  - [ ] Recent attendance history preview
  - [ ] Navigation to all classes, history, profile
- [ ] **Sign Attendance Screen:**
  - [ ] Session code input field
  - [ ] "Sign Attendance" button
  - [ ] Step-by-step progress indicator (biometric → GPS → submit)
  - [ ] Clear success/failure state with details
  - [ ] Animated feedback for each step
- [ ] **My Classes Screen:**
  - [ ] List of enrolled classes
  - [ ] Join class button (enter code)
  - [ ] Class card: name, code, lecturer, location
- [ ] **Attendance History Screen:**
  - [ ] Filterable list of past attendance records
  - [ ] Per-record: class name, date, time, status badge
  - [ ] Summary statistics at top (total, present %, late %)
- [ ] **Profile Screen:**
  - [ ] Display name, email, student ID
  - [ ] Device info (bound device model)
  - [ ] Biometric setup toggle
  - [ ] Logout button

### 12.5 Lecturer Screens
- [ ] **Lecturer Dashboard:**
  - [ ] Welcome message
  - [ ] Active sessions section
  - [ ] Quick actions: Start session, View reports
  - [ ] My classes overview
- [ ] **My Classes Screen (Lecturer):**
  - [ ] List of owned classes
  - [ ] Create class FAB
  - [ ] Class card: name, code, student count, location
- [ ] **Create/Edit Class Screen:**
  - [ ] Class name, code fields
  - [ ] Location picker (use current GPS or enter manually)
  - [ ] Radius slider (25m – 200m, default 50m)
  - [ ] Location name text field
  - [ ] Save button
- [ ] **Class Detail Screen (Lecturer):**
  - [ ] Class info section
  - [ ] Enrolled students list
  - [ ] Session history list
  - [ ] Start new session button
  - [ ] Edit class button
- [ ] **Active Session Screen:**
  - [ ] Display session code prominently (large, readable)
  - [ ] Live attendance count
  - [ ] List of students who have signed in (real-time)
  - [ ] Close session button
  - [ ] Timer showing session duration
- [ ] **Session Report Screen:**
  - [ ] Summary: present / late / absent counts with percentages
  - [ ] Present list with timestamps
  - [ ] Late list with timestamps
  - [ ] Absent list
  - [ ] Export buttons (CSV, PDF)
- [ ] **Class Reports Screen:**
  - [ ] Per-student attendance table (name, sessions attended, percentage)
  - [ ] Overall class attendance stats
  - [ ] Export option

### 12.6 Admin Screens
- [ ] **Admin Dashboard:**
  - [ ] System overview stats (total students, lecturers, classes, sessions)
  - [ ] Quick actions: Manage users, View reports
- [ ] **User Management Screen:**
  - [ ] Tabbed view: Students | Lecturers
  - [ ] Search by name or ID
  - [ ] User card: name, email, role, device status
  - [ ] Add lecturer button
  - [ ] User detail → edit role, reset device
- [ ] **Create Lecturer Screen:**
  - [ ] Name, email, password fields
  - [ ] Create button
- [ ] **Admin Reports Screen:**
  - [ ] System-wide attendance overview
  - [ ] Per-class summary list
  - [ ] Export option

### 12.7 Navigation
- [ ] Implement Navigation Compose with NavHost
- [ ] Define route constants for all screens
- [ ] Implement bottom navigation bar:
  - [ ] Student: Dashboard, Classes, History, Profile
  - [ ] Lecturer: Dashboard, Classes, Reports, Profile
  - [ ] Admin: Dashboard, Users, Reports, Profile
- [ ] Handle role-based navigation (different nav bars per role)
- [ ] Handle deep links for session codes (optional)
- [ ] Implement proper back stack management
- [ ] Handle auth state → redirect to login if unauthenticated

---

## 13. Notifications & User Feedback

- [ ] Implement in-app feedback for all critical actions:
  - [ ] Login success → navigate to dashboard with welcome
  - [ ] Login failure → inline error with specific message
  - [ ] Registration success → navigate with confirmation
  - [ ] Registration failure → inline error
  - [ ] Attendance sign-in success → success dialog with details
  - [ ] Attendance rejected → error dialog with specific reason
  - [ ] Location permission denied → instructional dialog
  - [ ] GPS disabled → prompt to enable
  - [ ] Poor GPS accuracy → warning with retry option
  - [ ] Device mismatch → error with admin contact info
  - [ ] Session code invalid → inline error
  - [ ] Network error → snackbar with retry action
- [ ] Implement Snackbar for transient messages
- [ ] Implement Dialog for important confirmations
- [ ] Ensure all error messages are user-friendly (not raw exception text)

---

## 14. Error Handling

- [ ] Create sealed class `AppResult<T>` (Success, Error, Loading)
- [ ] Create `AppException` hierarchy:
  - [ ] `AuthException` (invalid credentials, email in use, etc.)
  - [ ] `LocationException` (permission denied, GPS off, timeout, low accuracy)
  - [ ] `AttendanceException` (outside radius, duplicate, session closed, device mismatch)
  - [ ] `NetworkException` (no internet, timeout)
- [ ] Map Firebase exceptions to app-specific exceptions
- [ ] Ensure all repository methods return `AppResult`
- [ ] Ensure all ViewModels handle errors and expose user-friendly messages
- [ ] Implement global error handler for uncaught exceptions (crash reporting prep)
- [ ] Handle Firestore offline mode gracefully (show offline indicator)

---

## 15. Testing

### 15.1 Unit Tests
- [ ] **AuthRepository tests:**
  - [ ] Login with valid credentials → success
  - [ ] Login with invalid credentials → specific error
  - [ ] Registration with valid data → success
  - [ ] Registration with existing email → error
  - [ ] Registration with weak password → error
  - [ ] Logout clears session
- [ ] **GPS/Location tests:**
  - [ ] Distance calculation (Haversine) accuracy
  - [ ] Inside radius → accepted
  - [ ] Outside radius → rejected
  - [ ] Borderline with accuracy tolerance
  - [ ] Low accuracy → rejected
  - [ ] Mock location detection
- [ ] **Attendance logic tests:**
  - [ ] Sign-in within time window → present
  - [ ] Sign-in after late threshold → late
  - [ ] Sign-in after session closed → rejected
  - [ ] Duplicate prevention
  - [ ] Device ID mismatch → rejected
  - [ ] Session code validation
- [ ] **Report generation tests:**
  - [ ] Correct present/late/absent counts
  - [ ] Correct attendance percentages
  - [ ] Empty session report
  - [ ] Full session report
  - [ ] Per-student history accuracy
- [ ] **ViewModel tests:**
  - [ ] Auth state transitions
  - [ ] Attendance flow state machine
  - [ ] Error state handling
  - [ ] Loading state management

### 15.2 Integration Tests
- [ ] Firebase Auth integration (emulator)
- [ ] Firestore read/write operations
- [ ] Security rules validation
- [ ] End-to-end attendance flow (mock location)

### 15.3 UI Tests (Compose)
- [ ] Login screen renders correctly
- [ ] Registration form validation shows errors
- [ ] Attendance sign-in flow UI states
- [ ] Dashboard renders with data
- [ ] Navigation between screens
- [ ] Error dialogs appear correctly
- [ ] Success states render correctly

### 15.4 Edge Case Tests
- [ ] Network offline during attendance submission
- [ ] App killed during attendance flow
- [ ] Multiple rapid sign-in attempts
- [ ] Very large/small GPS coordinates
- [ ] Session with 0 attendees
- [ ] Class with 0 students enrolled
- [ ] User with no classes enrolled

---

## 16. Build & Deployment

- [ ] Configure ProGuard/R8 rules for release build
- [ ] Configure signing config for release APK
- [ ] Build debug APK for testing
- [ ] Build release APK
- [ ] Test release APK on Android 10+ device/emulator
- [ ] Verify all flows work in release build
- [ ] Document APK location in README
- [ ] Create comprehensive README with:
  - [ ] Project description
  - [ ] Setup instructions (Firebase, build)
  - [ ] Architecture overview
  - [ ] Screenshots (after UI is done)
  - [ ] Test instructions

---

## 17. Android 10+ Compatibility

- [ ] Verify runtime permission flow works on Android 10 (API 29)
- [ ] Verify biometric API works on Android 10+
- [ ] Verify location access complies with Android 10 background location restrictions
- [ ] Test with targetSdk 34 (Android 14) permission behaviors
- [ ] Ensure no deprecated API usage without fallbacks
- [ ] Test on Android 10 emulator image
- [ ] Test on Android 14 emulator image

---

## Execution Order

1. ✅ Inspect codebase (empty repo confirmed)
2. ✅ Create this implementation document
3. [ ] Project setup & Gradle configuration (Section 1)
4. [ ] Firebase configuration (Section 2)
5. [ ] Data models & database schema (Section 3)
6. [ ] Firestore Security Rules (Section 4)
7. [ ] Dependency injection setup (Section 5)
8. [ ] Theme & reusable components (Section 12.1, 12.2)
9. [ ] Authentication module + screens (Section 6, 12.3)
10. [ ] Navigation framework (Section 12.7)
11. [ ] User management (Section 7)
12. [ ] Class management + screens (Section 8, 12.5 class screens)
13. [ ] GPS & location module (Section 9)
14. [ ] Attendance flow + screens (Section 10, 12.4 attendance screens)
15. [ ] Reports & analytics + screens (Section 11, 12.5 report screens)
16. [ ] Admin screens (Section 12.6)
17. [ ] Notifications & error handling (Section 13, 14)
18. [ ] Testing (Section 15)
19. [ ] Android 10+ compatibility verification (Section 17)
20. [ ] Build & deployment (Section 16)
