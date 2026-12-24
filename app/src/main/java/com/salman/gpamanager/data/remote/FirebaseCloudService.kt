package com.salman.gpamanager.data.remote

import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class FirebaseUserInfo(
    val uid: String,
    val email: String,
    val fullName: String,
    val rollNumber: String
)

data class CloudBackupSnapshot(
    val backupJson: String?,
    val fullName: String?,
    val rollNumber: String?,
    val email: String?,
    val updatedAtMillis: Long?
)

class FirebaseCloudService {
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            firestoreSettings = firestoreSettings {
                setLocalCacheSettings(persistentCacheSettings { })
            }
        }
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    suspend fun signIn(email: String, password: String): Result<FirebaseUserInfo> {
        return try {
            val res = auth.signInWithEmailAndPassword(email.trim(), password).awaitTask()
            val user = res.user ?: return Result.failure(IllegalStateException("Sign in failed."))
            val profileDoc = runCatching {
                firestore.collection("users").document(user.uid).get().awaitTask()
            }.getOrNull()
            val fullName = profileDoc?.getString("fullName")
                ?.takeIf { it.isNotBlank() }
                ?: user.displayName.orEmpty().ifBlank { email.substringBefore("@") }
            val rollNumber = profileDoc?.getString("rollNumber").orEmpty().ifBlank { "N/A" }
            Result.success(
                FirebaseUserInfo(
                    uid = user.uid,
                    email = user.email ?: email.trim(),
                    fullName = fullName,
                    rollNumber = rollNumber
                )
            )
        } catch (t: Throwable) {
            Result.failure(Exception(mapAuthError(t)))
        }
    }

    suspend fun register(
        fullName: String,
        rollNumber: String,
        email: String,
        password: String
    ): Result<FirebaseUserInfo> {
        return try {
            val cleanEmail = email.trim()
            val cleanName = fullName.trim()
            val cleanRoll = rollNumber.trim()
            val res = auth.createUserWithEmailAndPassword(cleanEmail, password).awaitTask()
            val user = res.user ?: return Result.failure(IllegalStateException("Registration failed."))

            runCatching {
                user.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
                ).awaitTask()
            }

            val profileData = mapOf(
                "fullName" to cleanName,
                "rollNumber" to cleanRoll,
                "email" to cleanEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("users").document(user.uid)
                .set(profileData, SetOptions.merge())
                .awaitTask()

            Result.success(
                FirebaseUserInfo(
                    uid = user.uid,
                    email = user.email ?: cleanEmail,
                    fullName = cleanName,
                    rollNumber = cleanRoll
                )
            )
        } catch (t: Throwable) {
            Result.failure(Exception(mapAuthError(t)))
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        return try {
            auth.sendPasswordResetEmail(cleanEmail).awaitTask()
            android.util.Log.d("FirebaseAuth", "Password reset email sent to $cleanEmail")
            Result.success(Unit)
        } catch (t: Throwable) {
            android.util.Log.e("FirebaseAuth", "Password reset failed for $cleanEmail: ${t.message}", t)
            Result.failure(Exception(mapAuthError(t)))
        }
    }

    suspend fun updateProfileMetadata(
        uid: String,
        fullName: String,
        rollNumber: String,
        email: String
    ): Result<Unit> {
        return try {
            auth.currentUser?.let { user ->
                runCatching {
                    user.updateProfile(
                        UserProfileChangeRequest.Builder().setDisplayName(fullName.trim()).build()
                    ).awaitTask()
                }
            }
            firestore.collection("users").document(uid)
                .set(
                    mapOf(
                        "fullName" to fullName.trim(),
                        "rollNumber" to rollNumber.trim(),
                        "email" to email.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .awaitTask()
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(Exception(mapAuthError(t)))
        }
    }

    suspend fun updatePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
            val email = user.email ?: return Result.failure(IllegalStateException("No email on account."))
            val credential = EmailAuthProvider.getCredential(email, currentPassword)
            user.reauthenticate(credential).awaitTask()
            user.updatePassword(newPassword).awaitTask()
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(Exception(mapAuthError(t)))
        }
    }

    suspend fun uploadBackup(
        uid: String,
        fullName: String,
        rollNumber: String,
        email: String,
        backupJson: String
    ): Result<Long> {
        return try {
            val now = System.currentTimeMillis()
            val data = mapOf(
                "fullName" to fullName,
                "rollNumber" to rollNumber,
                "email" to email,
                "backup" to backupJson,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedAtMillis" to now
            )
            firestore.collection("users").document(uid)
                .set(data, SetOptions.merge())
                .awaitTask()
            Result.success(now)
        } catch (t: Throwable) {
            Result.failure(Exception(mapAuthError(t)))
        }
    }

    suspend fun downloadBackup(uid: String): Result<CloudBackupSnapshot> {
        return try {
            val doc = firestore.collection("users").document(uid).get().awaitTask()
            val backupJson = doc.getString("backup")
            val ts = doc.getTimestamp("updatedAt")?.toDate()?.time
                ?: doc.getLong("updatedAtMillis")
            Result.success(
                CloudBackupSnapshot(
                    backupJson = backupJson,
                    fullName = doc.getString("fullName"),
                    rollNumber = doc.getString("rollNumber"),
                    email = doc.getString("email"),
                    updatedAtMillis = ts
                )
            )
        } catch (t: Throwable) {
            Result.failure(Exception(mapAuthError(t)))
        }
    }

    fun signOut() {
        auth.signOut()
    }

    suspend fun sendFeedback(
        uid: String,
        email: String,
        name: String,
        roll: String,
        message: String,
        appVersion: String = "1.0"
    ): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null || currentUser.uid != uid) {
                return Result.failure(Exception("Feedback service not ready. Try again later."))
            }

            val cleanMessage = message.trim()
            require(cleanMessage.isNotBlank()) { "Feedback message cannot be empty." }
            require(cleanMessage.length <= 1000) { "Feedback message exceeds 1000 characters." }

            val data = mapOf(
                "uid" to uid,
                "email" to email.trim(),
                "name" to name.trim(),
                "roll" to roll.trim(),
                "message" to cleanMessage,
                "appVersion" to appVersion,
                "timestamp" to FieldValue.serverTimestamp()
            )
            firestore.collection("feedback").add(data).awaitTask()
            Result.success(Unit)
        } catch (t: Throwable) {
            android.util.Log.e("FirebaseFeedback", "Error writing feedback to Firestore", t)
            val msg = if (t.localizedMessage?.contains("PERMISSION_DENIED", ignoreCase = true) == true ||
                t.localizedMessage?.contains("permission", ignoreCase = true) == true) {
                "Feedback service not ready. Try again later."
            } else {
                t.localizedMessage ?: "Failed to send feedback."
            }
            Result.failure(Exception(msg))
        }
    }

    private fun mapAuthError(t: Throwable): String {
        return when (t) {
            is FirebaseNetworkException -> "Network error. Check your connection."
            is FirebaseAuthWeakPasswordException -> "Password must be at least 6 characters."
            is FirebaseAuthInvalidUserException -> "No account found with this email."
            is FirebaseAuthInvalidCredentialsException -> "Invalid email or credentials."
            is FirebaseAuthUserCollisionException -> "Email is already registered."
            else -> {
                val msg = t.localizedMessage ?: "Authentication error."
                if (msg.contains("too many requests", ignoreCase = true) || msg.contains("too-many-requests", ignoreCase = true)) {
                    "Too many requests. Try again later."
                } else if (msg.contains("network", ignoreCase = true) ||
                    msg.contains("offline", ignoreCase = true) ||
                    msg.contains("unavailable", ignoreCase = true)
                ) {
                    "Network error. Check your connection."
                } else {
                    msg.take(80)
                }
            }
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> cont.resume(result) }
        addOnFailureListener { ex -> cont.resumeWithException(ex) }
    }
}
