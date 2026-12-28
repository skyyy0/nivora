package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

/** Mengurai ContextWrapper (seperti dialog/bottom sheet Compose) ke host Activity. */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Upaya auto-login diam saat aplikasi dimulai (satu opsi per GetCredentialRequest). */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = FirebaseAvailability.authOrNull(context) ?: run {
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/** Alur login interaktif Google Sign-In memakai GetSignInWithGoogleOption dengan fallback GetGoogleIdOption. */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager? = null,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Tidak dapat membuka Google Sign-In tanpa konteks Activity.")
        return
    }
    val auth = FirebaseAvailability.authOrNull(context) ?: run {
        onAuthError("Build ini belum memiliki konfigurasi google-services.json sehingga login Google belum aktif.")
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onAuthError("Konfigurasi OAuth Google Sign-In belum lengkap (default_web_client_id tidak ditemukan).")
        return
    }
    val cm = credentialManager ?: CredentialManager.create(activity)
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = clientId).build())
        .build()

    scope.launch {
        try {
            val cred = try {
                cm.getCredential(activity, primaryRequest).credential
            } catch (e: Exception) {
                if (e is NoCredentialException || e is GetCredentialUnsupportedException) {
                    Log.w(TAG, "Primary Google Sign-In option failed (${e.javaClass.simpleName}), trying GetGoogleIdOption fallback.")
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(
                            GetGoogleIdOption.Builder()
                                .setFilterByAuthorizedAccounts(false)
                                .setServerClientId(clientId)
                                .setAutoSelectEnabled(false)
                                .build()
                        )
                        .build()
                    cm.getCredential(activity, fallbackRequest).credential
                } else {
                    throw e
                }
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipe kredensial tidak dikenali.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device: ${e.message}", e)
            onAuthError("Akun Google tidak ditemukan atau SHA-1 APK belum cocok di Firebase Console.")
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "FirebaseAuth error: ${e.errorCode} - ${e.message}", e)
            val friendly = when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Login Google belum diaktifkan di Firebase Console (Authentication → Sign-in method → Google)."
                "ERROR_INVALID_CREDENTIAL" ->
                    "Token Google tidak valid. Pastikan SHA-1 & Web Client ID cocok dengan google-services.json."
                "ERROR_USER_DISABLED" ->
                    "Akun Google ini dinonaktifkan pada proyek Firebase."
                "ERROR_NETWORK_REQUEST_FAILED" ->
                    "Koneksi internet bermasalah saat menghubungi Firebase."
                else -> "Firebase menolak login (${e.errorCode}): ${e.localizedMessage ?: "gagal masuk"}"
            }
            onAuthError(friendly)
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google Sign-In credential error: ${e.type} - ${e.message}", e)
            val msg = e.message.orEmpty()
            val friendly = when {
                msg.contains("developer error", ignoreCase = true) ||
                    msg.contains("10:", ignoreCase = true) ||
                    msg.contains("28444", ignoreCase = true) ->
                    "Login Google ditolak (DEVELOPER_ERROR / SHA-1): pastikan SHA-1 76:4B:04:... terdaftar di Firebase dan APK ditandatangani dengan keystore yang sama."
                msg.contains("16:", ignoreCase = true) ->
                    "Google Play Services membatalkan atau belum mendukung Credential Manager di perangkat ini."
                msg.contains("network", ignoreCase = true) ->
                    "Koneksi internet bermasalah saat menghubungi Google."
                else -> "Gagal masuk dengan Google (${e.localizedMessage ?: e.type})."
            }
            onAuthError(friendly)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            val msg = e.message.orEmpty()
            val friendly = if (msg.contains("app check", ignoreCase = true) || msg.contains("attestation", ignoreCase = true)) {
                "Firebase App Check menolak build debug ini. Tambahkan Debug Token perangkat di Firebase Console atau nonaktifkan enforcement pada debug."
            } else {
                e.localizedMessage ?: "Gagal masuk dengan Google."
            }
            onAuthError(friendly)
        }
    }
}

/** Mengecek apakah APK ini sudah terkonfigurasi untuk login Google & Firebase. */
fun isGoogleSignInConfigured(context: Context): Boolean =
    FirebaseAvailability.isInitialized(context) && resolveWebClientId(context) != null

/** Sign-out aman dalam NonCancellable agar listener dan credential state dibersihkan utuh. */
fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeAuthSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeAuthSignOut()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                FirebaseAvailability.authOrNull()?.signOut()
                onSignOutComplete()
            }
        }
    }
}

/**
 * Membaca default_web_client_id secara dinamis dari resource yang dihasilkan google-services.json
 * agar build CI tetap sukses tanpa konflik duplikasi resource saat google-services.json absen.
 */
private fun resolveWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return try {
        context.getString(resId).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}
