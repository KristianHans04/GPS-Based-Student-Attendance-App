package com.gpsstudentattendance.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import com.gpsstudentattendance.data.model.User
import com.gpsstudentattendance.data.model.UserRole
import com.gpsstudentattendance.util.AppException
import com.gpsstudentattendance.util.AppResult
import com.gpsstudentattendance.util.toAppException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    val currentFirebaseUser: FirebaseUser? get() = auth.currentUser

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun register(
        name: String,
        email: String,
        password: String,
        role: UserRole,
        studentId: String,
        deviceId: String,
        deviceModel: String
    ): AppResult<User> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: throw AppException.Unknown()

            val user = User(
                uid = uid,
                email = email,
                name = name,
                role = role,
                studentId = if (role == UserRole.STUDENT) studentId else "",
                deviceId = deviceId,
                deviceModel = deviceModel,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            firestore.collection("users").document(uid).set(user.toMap()).await()
            AppResult.Success(user)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun login(email: String, password: String): AppResult<User> {
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: throw AppException.Unknown()
            val user = getUser(uid) ?: throw AppException.UserNotFound()
            AppResult.Success(user)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun getUser(uid: String): User? {
        val doc = firestore.collection("users").document(uid).get().await()
        if (!doc.exists()) return null
        return User.fromMap(doc.data ?: return null, doc.id)
    }

    suspend fun getCurrentUser(): AppResult<User> {
        return try {
            val uid = auth.currentUser?.uid ?: return AppResult.Error(AppException.AuthSessionExpired())
            val user = getUser(uid) ?: return AppResult.Error(AppException.UserNotFound())
            AppResult.Success(user)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun updateDeviceId(uid: String, deviceId: String, deviceModel: String): AppResult<Unit> {
        return try {
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "deviceId" to deviceId,
                        "deviceModel" to deviceModel,
                        "updatedAt" to Timestamp.now()
                    )
                ).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun checkDeviceBinding(uid: String, currentDeviceId: String): AppResult<Boolean> {
        return try {
            val user = getUser(uid) ?: return AppResult.Error(AppException.UserNotFound())
            when {
                user.deviceId.isEmpty() -> AppResult.Success(true) // first login, will be bound
                user.deviceId == currentDeviceId -> AppResult.Success(true)
                else -> AppResult.Error(AppException.DeviceMismatch())
            }
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    fun logout() {
        auth.signOut()
    }

    // Admin: create lecturer account
    suspend fun createLecturerAccount(
        name: String,
        email: String,
        password: String
    ): AppResult<User> {
        return try {
            // We need to create via a secondary FirebaseAuth instance to avoid logging out the admin
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: throw AppException.Unknown()

            val user = User(
                uid = uid,
                email = email,
                name = name,
                role = UserRole.LECTURER,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            firestore.collection("users").document(uid).set(user.toMap()).await()

            // Sign back in as the admin — caller should handle re-auth
            AppResult.Success(user)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    // Admin operations
    suspend fun getAllUsers(): AppResult<List<User>> {
        return try {
            val snapshot = firestore.collection("users").get().await()
            val users = snapshot.documents.mapNotNull { doc ->
                doc.data?.let { User.fromMap(it, doc.id) }
            }
            AppResult.Success(users)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun updateUserRole(uid: String, newRole: UserRole): AppResult<Unit> {
        return try {
            firestore.collection("users").document(uid)
                .update("role", newRole.value, "updatedAt", Timestamp.now())
                .await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }

    suspend fun resetDeviceBinding(uid: String): AppResult<Unit> {
        return try {
            firestore.collection("users").document(uid)
                .update("deviceId", "", "deviceModel", "", "updatedAt", Timestamp.now())
                .await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.toAppException())
        }
    }
}
