# GPS-Based Student Attendance App

A production-quality Android application that allows students to sign attendance only when physically within a classroom using GPS verification, with strong anti-proxy protections.

## Features

- **GPS-Based Attendance** — Geofence validation ensures students are inside the classroom
- **Anti-Proxy Protection** — Device binding + biometric verification + session codes
- **Three User Roles** — Student, Lecturer, Admin
- **Real-Time Sessions** — Lecturers open sessions, students sign with 6-character codes
- **Instant Reports** — Present/Late/Absent breakdown after each session
- **CSV Export** — Export attendance reports for external use
- **Material 3 Design** — Modern, clean, production-ready Android UI

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM + Clean Architecture |
| DI | Hilt |
| Backend | Firebase (Auth + Firestore) |
| Location | Google Play Services Location |
| Biometrics | AndroidX Biometric |
| Min SDK | 29 (Android 10) |

## Setup Instructions

### 1. Firebase Setup
1. Go to [Firebase Console](https://console.firebase.google.com/)
2. Create a new project (or use existing)
3. Add an Android app with package name: `com.gpsstudentattendance`
4. Download `google-services.json`
5. Replace `app/google-services.json` with your downloaded file
6. Enable **Email/Password** authentication in Firebase Console → Authentication → Sign-in method
7. Create a **Cloud Firestore** database in Firebase Console → Firestore Database
8. Deploy security rules from `firestore/firestore.rules`
9. Deploy indexes from `firestore/firestore.indexes.json`

### 2. Admin Account Setup
1. Register a normal account through the app
2. In Firebase Console → Firestore → `users` collection, find your user document
3. Change the `role` field from `"student"` to `"admin"`

### 3. Build
```bash
./gradlew assembleDebug
```

The debug APK will be at: `app/build/outputs/apk/debug/app-debug.apk`

### 4. Dev Mode Quick Login
Debug builds include quick-login buttons on the login screen for testing all 3 roles:
- **Student**: student@test.com / test1234
- **Lecturer**: lecturer@test.com / test1234
- **Admin**: admin@test.com / test1234

Create these accounts via the Register screen first, then use quick-login.
All roles can be tested on a single device (device binding is per-account, not per-device).

## Architecture

```
com.gpsstudentattendance/
├── di/            — Hilt dependency injection modules
├── data/
│   ├── model/     — Data classes (User, ClassInfo, AttendanceSession, AttendanceRecord)
│   └── repository/ — Firebase repositories (Auth, Class, Attendance)
├── ui/
│   ├── theme/     — Material 3 theming (colors, typography)
│   ├── navigation/ — NavHost, routes, role-based bottom nav
│   ├── components/ — Reusable composables (buttons, fields, cards, badges)
│   ├── auth/      — Login/Register screens + ViewModel
│   ├── student/   — Student dashboard, sign attendance, history, profile
│   ├── lecturer/  — Class management, sessions, reports
│   └── admin/     — User management, system overview
└── util/          — Helpers (GPS, biometric, device ID, error handling)
```

## Anti-Proxy Layers

1. **Device Binding** — Each account is bound to one physical device
2. **Biometric Verification** — Required before every attendance submission
3. **GPS Geofence** — Must be within classroom radius
4. **Session Code** — Must enter code displayed by lecturer in class
5. **Firestore Security Rules** — Server-side enforcement of all above

## Testing

```bash
./gradlew test        # Unit tests
./gradlew connectedAndroidTest  # Instrumented tests
```

## License

Private project — all rights reserved.
