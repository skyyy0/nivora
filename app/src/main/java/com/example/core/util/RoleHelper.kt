package com.example.core.util

import com.example.core.model.UserRole

/**
 * Resolusi peran Nivora secara deterministik dari email Google terverifikasi.
 * Penegakan keamanan sebenarnya tetap berada di firestore.rules (email_verified == true).
 */
object RoleHelper {
    const val DEVELOPER_EMAIL = "sekay77771@gmail.com"
    const val PARTNER_EMAIL = "ap8607345@gmail.com"
    const val DEVELOPER_NAME = "skydev"
    const val DEVELOPER_WEBSITE = "https://skydev.cyou"

    fun resolveRole(email: String?, emailVerified: Boolean): UserRole {
        if (!emailVerified || email.isNullOrBlank()) return UserRole.USER
        val normalized = email.trim().lowercase()
        return when (normalized) {
            DEVELOPER_EMAIL -> UserRole.DEVELOPER
            PARTNER_EMAIL -> UserRole.PARTNER
            else -> UserRole.USER
        }
    }

    fun isDeveloperEmail(email: String?): Boolean =
        email?.trim()?.lowercase() == DEVELOPER_EMAIL

    fun isPartnerEmail(email: String?): Boolean =
        email?.trim()?.lowercase() == PARTNER_EMAIL
}
