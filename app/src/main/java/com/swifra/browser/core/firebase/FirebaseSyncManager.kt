package com.swifra.browser.core.firebase

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.swifra.browser.core.crypto.EncryptedPayload
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firebase Free Tier (Spark Plan) integration manager for Swifra Browser.
 * Gracefully guards all Firebase calls with [isConfigured] so the app runs
 * cleanly both before and after `app/google-services.json` is provisioned.
 */
@Singleton
class FirebaseSyncManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun isConfigured(): Boolean = try {
        FirebaseApp.getApps(context).isNotEmpty()
    } catch (_: Exception) {
        false
    }

    fun currentUid(): String? = if (isConfigured()) {
        runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    } else null

    fun currentEmail(): String? = if (isConfigured()) {
        runCatching { FirebaseAuth.getInstance().currentUser?.email }.getOrNull()
    } else null

    suspend fun signInOrSignUpEmail(email: String, password: String): Result<String> {
        if (!isConfigured()) {
            return Result.success("local:$email")
        }
        return runCatching {
            val auth = FirebaseAuth.getInstance()
            val result = try {
                auth.signInWithEmailAndPassword(email, password).await()
            } catch (_: Exception) {
                auth.createUserWithEmailAndPassword(email, password).await()
            }
            val uid = result.user?.uid ?: throw IllegalStateException("Firebase Auth returned null user")
            logEvent("swifra_sync_sign_in")
            uid
        }
    }

    suspend fun uploadEncryptedSnapshot(payload: EncryptedPayload): Result<Boolean> {
        if (!isConfigured()) return Result.success(false)
        val uid = currentUid() ?: return Result.success(false)
        return runCatching {
            val doc = mapOf(
                "ct" to payload.ciphertextBase64,
                "iv" to payload.ivBase64,
                "keyVersion" to payload.keyVersion,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("sync")
                .document("snapshot")
                .set(doc, SetOptions.merge())
                .await()
            logEvent("swifra_sync_upload")
            true
        }
    }

    suspend fun downloadEncryptedSnapshot(): Result<EncryptedPayload?> {
        if (!isConfigured()) return Result.success(null)
        val uid = currentUid() ?: return Result.success(null)
        return runCatching {
            val snap = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("sync")
                .document("snapshot")
                .get()
                .await()
            if (!snap.exists()) return@runCatching null
            val ct = snap.getString("ct") ?: return@runCatching null
            val iv = snap.getString("iv") ?: return@runCatching null
            val keyVersion = snap.getLong("keyVersion")?.toInt() ?: 1
            logEvent("swifra_sync_restore")
            EncryptedPayload(ciphertextBase64 = ct, ivBase64 = iv, keyVersion = keyVersion)
        }
    }

    fun signOut() {
        if (!isConfigured()) return
        runCatching { FirebaseAuth.getInstance().signOut() }
    }

    suspend fun deleteCloudAccount(): Result<Unit> {
        if (!isConfigured()) return Result.success(Unit)
        return runCatching {
            val auth = FirebaseAuth.getInstance()
            val uid = auth.currentUser?.uid
            if (uid != null) {
                runCatching {
                    FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(uid)
                        .collection("sync")
                        .document("snapshot")
                        .delete()
                        .await()
                }
                auth.currentUser?.delete()?.await()
            }
            auth.signOut()
        }
    }

    fun fetchRemoteConfig() {
        if (!isConfigured()) return
        runCatching {
            FirebaseRemoteConfig.getInstance().fetchAndActivate()
        }
    }

    fun logEvent(name: String, params: Bundle? = null) {
        if (!isConfigured()) return
        runCatching {
            FirebaseAnalytics.getInstance(context).logEvent(name, params)
        }
    }

    fun recordNonFatal(throwable: Throwable) {
        if (!isConfigured()) return
        runCatching {
            FirebaseCrashlytics.getInstance().recordException(throwable)
        }
    }
}
