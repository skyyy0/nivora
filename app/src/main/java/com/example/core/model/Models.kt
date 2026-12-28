package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/** Status UI seragam di seluruh ViewModel Nivora. */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
    data class Data<T>(val value: T) : UiState<T>
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap")
}

enum class LoadMode {
    STANDARD,
    RELOAD,
    DESKTOP,
    MOBILE
}

enum class SuggestionSource(val label: String) {
    RIWAYAT("Riwayat"),
    BOOKMARK("Bookmark"),
    WEB("Web")
}

enum class BlockCategory(val label: String) {
    IKLAN("Iklan"),
    PELACAK("Pelacak"),
    ANALYTICS("Analytics"),
    MEDIA("Media"),
    CDN("CDN pihak ketiga")
}

enum class DownloadStatus(val label: String) {
    MENUNGGU("Menunggu"),
    MENGUNDUH("Mengunduh"),
    SELESAI("Selesai"),
    GAGAL("Gagal")
}

enum class SyncState {
    LOCAL,
    PENDING,
    SYNCED,
    CONFLICT
}

enum class SiteDataTab(val label: String) {
    COOKIES("Cookies"),
    STORAGE("Storage"),
    BLOCKED("Diblokir"),
    GAMBLING("Navigasi diblokir")
}

enum class ConflictResolution {
    REPLACE,
    KEEP_SEPARATE,
    CANCEL
}

enum class AppDestination {
    BROWSER,
    TAB_SWITCHER,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    BLOCKER,
    PARTNER_HUB,
    SETTINGS
}

enum class UserRole(val label: String) {
    USER("Pengguna"),
    PARTNER("Partner"),
    DEVELOPER("Developer")
}

enum class AdSize(val label: String, val heightDp: Int, val partnerAllowed: Boolean) {
    SMALL("Kecil", 64, true),
    MEDIUM("Sedang", 120, false),
    LARGE("Besar", 180, false),
    BANNER("Banner Penuh", 96, false),
    FULL("Kartu Promo", 240, false)
}

enum class AdPlacement(val label: String) {
    HOME("Beranda"),
    BROWSER("Browser"),
    BOTH("Keduanya")
}

enum class GamblingLevel(val label: String) {
    LEVEL_1_VERIFIED("Daftar blokir terverifikasi"),
    LEVEL_2_HOST_HEURISTIC("Heuristik domain"),
    LEVEL_3_CONTENT_HEURISTIC("Heuristik konten halaman")
}

enum class GamblingAction(val label: String) {
    BLOCKED_REDIRECT("Pengalihan diblokir"),
    WARNED_DIRECT("Peringatan ditampilkan"),
    FORCE_OPENED("Dibuka paksa oleh pengguna"),
    WHITELISTED("Ditandai tepercaya")
}

data class GamblingDecision(
    val flagged: Boolean,
    val shouldBlock: Boolean = false,
    val host: String = "",
    val level: GamblingLevel? = null,
    val rule: String = "",
    val reason: String = ""
)

data class BlockedNavState(
    val url: String,
    val domain: String,
    val category: String = "Situs Judi",
    val rule: String,
    val reason: String
)

data class GamblingAlertState(
    val url: String,
    val domain: String,
    val level: GamblingLevel,
    val rule: String,
    val reason: String
)

data class GamblingLogItem(
    val id: String,
    val domain: String,
    val url: String,
    val category: String,
    val action: GamblingAction,
    val rule: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class TabState(
    val id: String,
    val url: String = "",
    val title: String = "Tab Baru",
    val faviconUrl: String? = null,
    val lastActiveAt: Long = System.currentTimeMillis(),
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val progress: Int = 0,
    val loading: Boolean = false,
    val errorMessage: String? = null,
    val errorUrl: String? = null,
    val accentIndex: Int = 0,
    val scrollPosition: Int = 0,
    val gamblingBlockedCount: Int = 0,
    val gamblingWarningDomain: String? = null,
    val blockedNavState: BlockedNavState? = null
) {
    val isNewTab: Boolean get() = url.isBlank() && blockedNavState == null
}

data class ClosedTabRecord(
    val tab: TabState,
    val closedAt: Long = System.currentTimeMillis()
)

data class BookmarkItem(
    val id: String,
    val url: String,
    val title: String,
    val folderId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    val syncState: SyncState = SyncState.LOCAL
)

data class FolderItem(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    val syncState: SyncState = SyncState.LOCAL
)

data class HistoryItem(
    val id: String,
    val url: String,
    val title: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val visitCount: Int = 1,
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    val syncState: SyncState = SyncState.LOCAL
)

data class DownloadItem(
    val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String,
    val localPath: String,
    val status: DownloadStatus,
    val bytesTotal: Long = 0L,
    val bytesRead: Long = 0L,
    val failureReason: String? = null,
    val systemDownloadId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class CookieItem(
    val domain: String,
    val name: String,
    val value: String,
    val path: String = "/",
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val sameSite: String = "Lax",
    val expiresAt: Long? = null,
    val source: String = "webview"
) {
    val isSession: Boolean get() = expiresAt == null
    val key: Pair<String, String> get() = name to path
}

data class StorageEntry(
    val key: String,
    val value: String
)

data class SiteDataSnapshot(
    val domain: String,
    val cookies: List<CookieItem> = emptyList(),
    val localStorage: List<StorageEntry> = emptyList(),
    val sessionStorage: List<StorageEntry> = emptyList(),
    val indexedDbNames: List<String> = emptyList(),
    val cacheEntryCount: Int = 0,
    val approxBytes: Long = 0L,
    val lastSeenAt: Long = System.currentTimeMillis()
)

data class BlockRule(
    val id: String,
    val pattern: String,
    val category: BlockCategory,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

data class BlockedLogItem(
    val id: String,
    val pageDomain: String,
    val blockedHost: String,
    val category: BlockCategory,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class InterceptDecision(
    val blocked: Boolean,
    val host: String = "",
    val category: BlockCategory? = null,
    val reason: String = ""
)

data class DownloadRequest(
    val url: String,
    val userAgent: String,
    val contentDisposition: String,
    val mimeType: String,
    val contentLength: Long
)

data class SearchEngine(
    val id: String,
    val name: String,
    val urlTemplate: String,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false
)

data class SuggestionItem(
    val text: String,
    val url: String? = null,
    val source: SuggestionSource
)

data class AiSummary(
    val cacheKey: String,
    val query: String,
    val summary: String,
    val sourceUrl: String,
    val sourceTitle: String,
    val bullets: List<String> = emptyList(),
    val sourceLinks: List<Pair<String, String>> = emptyList(),
    val providerLabel: String = "Ringkasan Web",
    val createdAt: Long = System.currentTimeMillis()
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val fontScale: Int = 100,
    val desktopMode: Boolean = false,
    val defaultEngineId: String = "google",
    val perSiteEngineOverrides: Map<String, String> = emptyMap(),
    val gamblingProtectionEnabled: Boolean = true,
    val performanceMode: String = "AUTO",
    val hasCalibratedDevice: Boolean = false,
    val lastSyncAt: Long? = null,
    val lastUpdateCheckAt: Long? = null
)

data class AdItem(
    val id: String,
    val title: String,
    val description: String = "",
    val targetUrl: String,
    val imageUrl: String? = null,
    val size: AdSize = AdSize.SMALL,
    val placement: AdPlacement = AdPlacement.HOME,
    val enabled: Boolean = true,
    val ownerUid: String = "",
    val ownerRole: UserRole = UserRole.PARTNER,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class PartnerLockedItem(
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    val linkUrl: String? = null,
    val authorName: String? = null,
    val tier: UserRole = UserRole.PARTNER,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class UpdateReleaseInfo(
    val latestVersion: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val notes: String,
    val hasUpdate: Boolean
)

data class ImportSummary(
    val addedCount: Int,
    val failedCount: Int,
    val addedIds: List<String>
)

data class CookieConflict(
    val incoming: CookieItem,
    val existing: CookieItem,
    val resolution: ConflictResolution? = null
)

data class CookieDiff(
    val toAdd: List<CookieItem>,
    val toReplace: List<Pair<CookieItem, CookieItem>>,
    val toRemove: List<CookieItem>,
    val conflicts: List<CookieConflict>,
    val expiredDropped: List<CookieItem>,
    val duplicateNotes: List<String>,
    val sessionCount: Int
)

data class CookieUndoSnapshot(
    val domain: String,
    val cookies: List<CookieItem>,
    val createdAt: Long = System.currentTimeMillis()
)

data class ApplyCookieResult(
    val successCount: Int,
    val failedCount: Int
)

data class EngineState(
    val url: String = "",
    val title: String = "",
    val progress: Int = 0,
    val loading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val errorMessage: String? = null
)

// --- Firestore DTO Models (strict parity with firestore.rules) ---

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
    @DocumentId val id: String = "",
    val displayName: String? = null,
    val themeMode: String = ThemeMode.DARK.name,
    val fontScale: Long = 100L,
    val desktopMode: Boolean = false,
    val defaultEngineId: String = "google",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookmarkDto(
    @DocumentId val id: String = "",
    val url: String = "",
    val title: String = "",
    val folderId: String? = null,
    val deletedAt: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HistoryDto(
    @DocumentId val id: String = "",
    val url: String = "",
    val title: String = "",
    val visitCount: Long = 1L,
    val visitedAt: Long = 0L,
    val deletedAt: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FolderDto(
    @DocumentId val id: String = "",
    val name: String = "",
    val parentId: String? = null,
    val deletedAt: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockRuleDto(
    @DocumentId val id: String = "",
    val pattern: String = "",
    val category: String = BlockCategory.PELACAK.name,
    val enabled: Boolean = true,
    val deletedAt: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdDto(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String? = null,
    val targetUrl: String = "",
    val imageUrl: String? = null,
    val size: String = AdSize.SMALL.name,
    val placement: String = AdPlacement.HOME.name,
    val enabled: Boolean = true,
    val ownerUid: String = "",
    val ownerRole: String = UserRole.PARTNER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PartnerContentDto(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "",
    val linkUrl: String? = null,
    val authorName: String? = null,
    val tier: String = UserRole.PARTNER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
