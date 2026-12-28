package com.example.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.R
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.AppSettings
import com.example.core.model.GamblingLogItem
import com.example.core.model.ThemeMode
import com.example.core.model.UpdateReleaseInfo
import com.example.core.model.UserRole
import com.example.core.perf.DevicePerformanceProfile
import com.example.core.perf.PerformanceModePref
import com.example.core.util.RoleHelper
import com.example.data.remote.isGoogleSignInConfigured
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutGoogle
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Layar Pengaturan, Tampilan, Akun & Peran (Developer centang merah / Partner), Proteksi Situs Judi, & Tentang skydev. */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    perfProfile: DevicePerformanceProfile,
    currentUser: FirebaseUser?,
    userRole: UserRole,
    gamblingWhitelist: Set<String>,
    gamblingLogs: List<GamblingLogItem>,
    syncInProgress: Boolean,
    syncError: String?,
    updateInfo: UpdateReleaseInfo?,
    updateChecking: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetFontScale: (Int) -> Unit,
    onSetDesktopMode: (Boolean) -> Unit,
    onSetPerformanceMode: (PerformanceModePref) -> Unit,
    onRunCalibration: () -> Unit,
    onToggleGamblingProtection: (Boolean) -> Unit,
    onRemoveGamblingWhitelist: (String) -> Unit,
    onClearGamblingLogs: () -> Unit,
    onOpenSearchEngines: () -> Unit,
    onOpenBlocker: () -> Unit,
    onOpenPartnerHub: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenGoogleSearchLogin: () -> Unit,
    onOpenInExternalBrowser: (String) -> Unit = {},
    onSyncNow: () -> Unit,
    onBeforeSignOut: suspend () -> Unit,
    onClearLocalOnSignOut: () -> Unit,
    onAuthChanged: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (UpdateReleaseInfo) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val googleConfigured = remember(context) { isGoogleSignInConfigured(context) }
    var signInLoading by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NivoraSpacing.Sm, vertical = NivoraSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text("Pengaturan", style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer {}
                    .padding(horizontal = NivoraSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Md)
            ) {
                if (updateInfo?.hasUpdate == true) {
                    item(key = "update_banner", contentType = "banner") {
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Card),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Lg),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                                Spacer(modifier = Modifier.width(NivoraSpacing.Md))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Nivora v${updateInfo.latestVersion} tersedia", style = MaterialTheme.typography.titleMedium)
                                    Text("Unduh & pasang rilis terbaru.", style = MaterialTheme.typography.bodyMedium)
                                }
                                Button(onClick = { onDownloadUpdate(updateInfo) }) {
                                    Text("Unduh")
                                }
                            }
                        }
                    }
                }

                // Akun Google & Peran Terverifikasi
                item(key = "account_section", contentType = "section") {
                    SectionCard(title = "Akun & Sinkronisasi") {
                        if (currentUser == null) {
                            Text(
                                text = "Semua fitur berjalan penuh secara lokal. Masuk dengan Google untuk menyinkronkan bookmark, riwayat, folder, dan pengaturan. Cookie dan data situs tidak pernah masuk Firestore.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                            Text(
                                text = if (googleConfigured) {
                                    "Konfigurasi Google Sign-In aktif pada APK ini. Pengujian login penuh memerlukan Google Play Services."
                                } else {
                                    "Status APK ini: google-services.json belum terpasang pada build ini (tambahkan secret GOOGLE_SERVICES_JSON di GitHub Actions)."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (googleConfigured) MaterialTheme.colorScheme.onSurfaceVariant else NivoraColors.StatusWarning
                            )
                            Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                            Button(
                                onClick = {
                                    signInLoading = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = null,
                                        onAuthSuccess = {
                                            signInLoading = false
                                            onAuthChanged()
                                            onShowMessage("Berhasil masuk dengan Google.")
                                        },
                                        onAuthError = { msg ->
                                            signInLoading = false
                                            onShowMessage(msg)
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            signInLoading = false
                                        }
                                    )
                                },
                                enabled = !signInLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("google_sign_in_button")
                            ) {
                                if (signInLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(NivoraSpacing.Sm))
                                    Text(stringResource(R.string.action_sign_in_google))
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(NivoraSpacing.Md))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                                    ) {
                                        Text(
                                            text = currentUser.displayName ?: "Akun Google",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        when (userRole) {
                                            UserRole.DEVELOPER -> Icon(
                                                imageVector = Icons.Rounded.Verified,
                                                contentDescription = "Developer terverifikasi centang merah",
                                                tint = NivoraColors.DeveloperBadgeRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            UserRole.PARTNER -> Icon(
                                                imageVector = Icons.Rounded.WorkspacePremium,
                                                contentDescription = "Partner terverifikasi",
                                                tint = NivoraColors.PartnerBadgeGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            UserRole.USER -> Unit
                                        }
                                    }
                                    Text(
                                        text = currentUser.email.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val roleCaption = when (userRole) {
                                        UserRole.DEVELOPER -> "Developer • Akses penuh & iklan bebas"
                                        UserRole.PARTNER -> "Partner • Akses terkunci & iklan kecil"
                                        UserRole.USER -> if ((RoleHelper.isDeveloperEmail(currentUser.email) || RoleHelper.isPartnerEmail(currentUser.email)) && !currentUser.isEmailVerified) {
                                            "Email belum terverifikasi oleh Google"
                                        } else {
                                            "Akun standar"
                                        }
                                    }
                                    Text(
                                        text = roleCaption,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (userRole) {
                                            UserRole.DEVELOPER -> NivoraColors.DeveloperBadgeRed
                                            UserRole.PARTNER -> NivoraColors.PartnerBadgeGold
                                            UserRole.USER -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                            val dateFormatter = remember {
                                SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID"))
                            }
                            val lastSyncLabel = settings.lastSyncAt?.let {
                                dateFormatter.format(Date(it))
                            } ?: "Belum pernah disinkronkan"
                            Text(
                                text = "Sinkron terakhir: $lastSyncLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            syncError?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                            Row(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !syncInProgress,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                    Text(if (syncInProgress) "Menyinkronkan..." else stringResource(R.string.action_sync_now))
                                }
                                OutlinedButton(onClick = { showSignOutDialog = true }) {
                                    Text(stringResource(R.string.action_sign_out))
                                }
                            }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                            OutlinedButton(
                                onClick = onOpenGoogleSearchLogin,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_google_web_login_button")
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                Text("Masuk Google di browser (Search)")
                            }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                            OutlinedButton(
                                onClick = {
                                    onOpenInExternalBrowser("https://accounts.google.com/ServiceLogin?continue=https://www.google.com")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_google_external_chrome_button")
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                Text("Buka di Chrome (pilih akun HP)")
                            }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                            Text(
                                text = "Demi keamanan Google, WebView tidak dapat membaca daftar akun Google dari sistem HP secara langsung. Masuk langsung di Nivora untuk sesi di sini, atau buka di Chrome untuk memakai pemilih akun HP.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Proteksi Situs Judi (Prioritas 4)
                item(key = "gambling_section", contentType = "section") {
                    SectionCard(title = "Proteksi Situs Judi") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.GppGood,
                                    contentDescription = null,
                                    tint = if (settings.gamblingProtectionEnabled) NivoraColors.StatusSafe else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(NivoraSpacing.Md))
                                Column {
                                    Text("Proteksi situs judi", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Blokir pengalihan lintas domain & peringatkan kunjungan langsung",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.gamblingProtectionEnabled,
                                onCheckedChange = onToggleGamblingProtection,
                                modifier = Modifier.testTag("gambling_protection_switch")
                            )
                        }

                        if (gamblingWhitelist.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                            Text("Whitelist situs tepercaya (${gamblingWhitelist.size})", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                            gamblingWhitelist.forEach { domain ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(domain, style = MaterialTheme.typography.bodyMedium)
                                    IconButton(onClick = { onRemoveGamblingWhitelist(domain) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Hapus $domain dari whitelist", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        if (gamblingLogs.isNotEmpty()) {
                            val recentLogs = remember(gamblingLogs) { gamblingLogs.take(5) }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Log terbaru (${gamblingLogs.size})", style = MaterialTheme.typography.labelLarge)
                                TextButton(onClick = onClearGamblingLogs) {
                                    Text("Bersihkan")
                                }
                            }
                            recentLogs.forEach { log ->
                                Column(modifier = Modifier.padding(vertical = NivoraSpacing.Xs)) {
                                    Text(
                                        text = "${log.action.label}: ${log.domain}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = log.rule,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Ruang Partner & Developer
                item(key = "partner_section", contentType = "section") {
                    SectionCard(title = "Akses Khusus & Iklan") {
                        SettingsNavRow(
                            icon = when (userRole) {
                                UserRole.DEVELOPER -> Icons.Rounded.Verified
                                UserRole.PARTNER -> Icons.Rounded.WorkspacePremium
                                UserRole.USER -> Icons.Rounded.Lock
                            },
                            label = when (userRole) {
                                UserRole.DEVELOPER -> "Panel Developer & Iklan Bebas"
                                UserRole.PARTNER -> "Ruang Partner & Iklan Kecil"
                                UserRole.USER -> "Ruang Partner & Developer (Terkunci)"
                            },
                            onClick = onOpenPartnerHub
                        )
                    }
                }

                // Pintasan Pustaka & Privasi
                item(key = "library_section", contentType = "section") {
                    SectionCard(title = "Pustaka & Privasi") {
                        SettingsNavRow(Icons.Rounded.Bookmark, "Bookmark", onOpenBookmarks)
                        SettingsNavRow(Icons.Rounded.History, "Riwayat", onOpenHistory)
                        SettingsNavRow(Icons.Rounded.Download, "Unduhan", onOpenDownloads)
                        SettingsNavRow(Icons.Rounded.Shield, "Pemblokir Tracker", onOpenBlocker)
                        SettingsNavRow(Icons.Rounded.Search, "Mesin Pencari", onOpenSearchEngines)
                    }
                }

                // Preferensi Tampilan
                item(key = "appearance_section", contentType = "section") {
                    SectionCard(title = "Tampilan") {
                        Text("Tema", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                        Row(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                        Text("Ukuran font halaman", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                        Row(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)) {
                            listOf(85, 100, 115, 130).forEach { scale ->
                                FilterChip(
                                    selected = settings.fontScale == scale,
                                    onClick = { onSetFontScale(scale) },
                                    label = { Text("$scale%") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Small),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "Pratinjau langsung: Nivora menampilkan apa yang situs simpan tentangmu.",
                                fontSize = (14f * settings.fontScale / 100f).sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Md)
                            )
                        }

                        Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mode Desktop", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Ubah User-Agent dan viewport halaman",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = settings.desktopMode, onCheckedChange = onSetDesktopMode)
                        }
                    }
                }

                // Engine Performa Adaptif (Hardware Detection)
                item(key = "performance_section", contentType = "section") {
                    val ramText = remember(perfProfile.specs.totalRamGb) {
                        String.format(Locale.US, "%.1f GB", perfProfile.specs.totalRamGb)
                    }
                    val hzText = remember(perfProfile.specs.refreshRateHz, perfProfile.specs.maxRefreshRateHz) {
                        if (perfProfile.specs.maxRefreshRateHz > perfProfile.specs.refreshRateHz) {
                            "${perfProfile.specs.refreshRateHz} Hz (maks ${perfProfile.specs.maxRefreshRateHz} Hz)"
                        } else {
                            "${perfProfile.specs.maxRefreshRateHz} Hz"
                        }
                    }
                    SectionCard(title = "Engine Performa Adaptif") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Md)
                        ) {
                            ChipsetLogoBadge(brand = perfProfile.specs.brand, size = 36.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Profil aktif: ${perfProfile.effectiveTier.label} (${perfProfile.modePref.label})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = perfProfile.specs.chipsetLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                        Text(
                            text = perfProfile.effectiveTier.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Small),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Md),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    "Merek: ${perfProfile.specs.brand.displayName} • ${perfProfile.specs.chipsetLabel}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    "RAM: $ramText • CPU: ${perfProfile.specs.cpuCores} core • ${perfProfile.specs.primaryAbi}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    "Layar: $hzText • OpenGL ES ${perfProfile.specs.glEsVersion}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    "Tab WebView aktif maks: ${perfProfile.maxLiveWebViews} • Pre-raster scroll: ${if (perfProfile.offscreenPreRaster) "Aktif" else "Hemat"}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (perfProfile.specs.powerSaveActive || perfProfile.specs.thermalThrottled) {
                                    Text(
                                        text = if (perfProfile.specs.thermalThrottled) {
                                            "Suhu perangkat tinggi — engine menurunkan beban otomatis."
                                        } else {
                                            "Mode hemat daya aktif — blur & beban GPU diturunkan otomatis."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NivoraColors.StatusWarning
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            PerformanceModePref.entries.forEach { mode ->
                                FilterChip(
                                    selected = perfProfile.modePref == mode,
                                    onClick = { onSetPerformanceMode(mode) },
                                    label = { Text(mode.label, maxLines = 1) },
                                    modifier = Modifier.testTag("perf_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                        OutlinedButton(
                            onClick = onRunCalibration,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rerun_calibration_button")
                        ) {
                            Text("Deteksi ulang hardware")
                        }
                    }
                }

                // Tentang Nivora & Identitas Pengembang skydev
                item(key = "about_section", contentType = "section") {
                    SectionCard(title = "Tentang Nivora") {
                        Text(
                            text = "Nivora Browser — Peramban mandiri dengan pencarian terintegrasi.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                        Text("Developer: ${RoleHelper.DEVELOPER_NAME}", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(RoleHelper.DEVELOPER_WEBSITE) }
                                .padding(vertical = NivoraSpacing.Xs)
                                .testTag("developer_website_link"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                        ) {
                            Text(
                                text = RoleHelper.DEVELOPER_WEBSITE,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Buka situs resmi skydev",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                        Text("Versi: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyMedium)
                        Text("Tanggal build: ${BuildConfig.BUILD_DATE}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Commit: ${BuildConfig.COMMIT_HASH}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                        OutlinedButton(
                            onClick = onCheckUpdates,
                            enabled = !updateChecking,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (updateChecking) "Memeriksa pembaruan..." else "Periksa pembaruan")
                        }
                    }
                }

                item(key = "bottom_spacer", contentType = "spacer") { Spacer(modifier = Modifier.height(NivoraSpacing.Xxl)) }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Keluar dari akun Google?") },
            text = { Text("Pilih apakah bookmark dan riwayat lokal tetap disimpan di perangkat ini.") },
            confirmButton = {
                Button(onClick = {
                    showSignOutDialog = false
                    signOutGoogle(
                        credentialManager = CredentialManager.create(context),
                        scope = scope,
                        onBeforeAuthSignOut = onBeforeSignOut,
                        onSignOutComplete = {
                            onAuthChanged()
                            onShowMessage("Keluar akun. Data lokal tetap disimpan.")
                        }
                    )
                }) {
                    Text("Simpan lokal")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSignOutDialog = false
                    signOutGoogle(
                        credentialManager = CredentialManager.create(context),
                        scope = scope,
                        onBeforeAuthSignOut = {
                            onBeforeSignOut()
                            onClearLocalOnSignOut()
                        },
                        onSignOutComplete = {
                            onAuthChanged()
                            onShowMessage("Keluar akun dan data lokal dihapus.")
                        }
                    )
                }) {
                    Text("Hapus lokal", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val border = remember(outlineColor) { BorderStroke(1.dp, outlineColor) }
    Surface(
        shape = RoundedCornerShape(NivoraRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NivoraSpacing.Lg)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(NivoraSpacing.Md))
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = NivoraSpacing.Md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(NivoraSpacing.Md))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
