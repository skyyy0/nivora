package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

private const val TAG = "FirebaseAvailability"

/**
 * Helper aman untuk memastikan aplikasi tetap berjalan penuh secara lokal tanpa force close
 * apabila APK dibangun tanpa app/google-services.json (misalnya build publik GitHub Actions).
 */
object FirebaseAvailability {

    fun isInitialized(context: Context? = null): Boolean {
        return try {
            if (context != null) {
                FirebaseApp.getApps(context.applicationContext).isNotEmpty()
            } else {
                FirebaseApp.getInstance()
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun authOrNull(context: Context? = null): FirebaseAuth? {
        if (!isInitialized(context)) return null
        return try {
            FirebaseAuth.getInstance()
        } catch (e: Throwable) {
            Log.w(TAG, "FirebaseAuth tidak tersedia: ${e.message}")
            null
        }
    }

    fun currentUserOrNull(context: Context? = null): FirebaseUser? =
        authOrNull(context)?.currentUser

    fun firestoreOrNull(context: Context): FirebaseFirestore? {
        val appCtx = context.applicationContext
        if (!isInitialized(appCtx)) return null
        return try {
            val dbId = appCtx.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        } catch (e: Throwable) {
            Log.w(TAG, "FirebaseFirestore tidak tersedia: ${e.message}")
            null
        }
    }
}
