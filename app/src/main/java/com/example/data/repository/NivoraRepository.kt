package com.example.data.repository

import android.content.Context
import com.example.core.model.AppSettings
import com.example.core.model.BlockCategory
import com.example.core.model.BlockRule
import com.example.core.model.BlockedLogItem
import com.example.core.model.BookmarkItem
import com.example.core.model.DownloadItem
import com.example.core.model.DownloadStatus
import com.example.core.model.FolderItem
import com.example.core.model.GamblingAction
import com.example.core.model.GamblingLogItem
import com.example.core.model.HistoryItem
import com.example.core.model.ImportSummary
import com.example.core.model.SearchEngine
import com.example.core.model.SyncState
import com.example.core.model.TabState
import com.example.core.model.ThemeMode
import com.example.core.util.UrlUtils
import com.example.data.local.BlockRuleEntity
import com.example.data.local.BlockedLogEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.CookieVaultStore
import com.example.data.local.DownloadEntity
import com.example.data.local.FolderEntity
import com.example.data.local.GamblingLogEntity
import com.example.data.local.GamblingWarnedDailyEntity
import com.example.data.local.GamblingWhitelistEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.NivoraDatabase
import com.example.data.local.PreferencesStore
import com.example.data.local.SearchEngineEntity
import com.example.data.local.TabEntity
import com.example.data.local.WhitelistDomainEntity
import com.example.data.remote.FirebaseAvailability
import com.example.data.remote.FirestoreSyncRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Repositori utama Nivora: Room sebagai sumber kebenaran lokal, Firestore untuk sinkronisasi. */
class NivoraRepository(
    context: Context,
    val trackerBlocker: TrackerBlocker = TrackerBlocker(),
    val gamblingProtection: GamblingProtection = GamblingProtection(),
    val preferences: PreferencesStore = PreferencesStore(context),
    val cookieVault: CookieVaultStore = CookieVaultStore(context),
    val syncRepository: FirestoreSyncRepository = FirestoreSyncRepository(context)
) {
    private val db = NivoraDatabase.getInstance(context)
    val dao = db.dao()

    val settingsFlow: Flow<AppSettings> = preferences.settingsFlow.map { s ->
        gamblingProtection.setEnabled(s.gamblingProtectionEnabled)
        s
    }

    val bookmarksFlow: Flow<List<BookmarkItem>> = dao.observeBookmarks().map { rows ->
        rows.map { it.toDomain() }
    }

    val foldersFlow: Flow<List<FolderItem>> = dao.observeFolders().map { rows ->
        rows.map { it.toDomain() }
    }

    val historyFlow: Flow<List<HistoryItem>> = dao.observeHistory().map { rows ->
        rows.map { it.toDomain() }
    }

    val downloadsFlow: Flow<List<DownloadItem>> = dao.observeDownloads().map { rows ->
        rows.map { it.toDomain() }
    }

    val blockRulesFlow: Flow<List<BlockRule>> = dao.observeBlockRules().map { rows ->
        rows.map { it.toDomain() }.also { trackerBlocker.updateRules(it) }
    }

    val blockedLogFlow: Flow<List<BlockedLogItem>> = dao.observeBlockedLog().map { rows ->
        rows.map { it.toDomain() }
    }

    val whitelistDomainsFlow: Flow<Set<String>> = dao.observeWhitelistDomains().map { list ->
        list.toSet().also { trackerBlocker.updateWhitelist(it) }
    }

    val gamblingLogFlow: Flow<List<GamblingLogItem>> = dao.observeGamblingLog().map { rows ->
        rows.map { it.toDomain() }
    }

    val gamblingWhitelistFlow: Flow<Set<String>> = dao.observeGamblingWhitelist().map { list ->
        list.toSet().also { gamblingProtection.updateWhitelist(it) }
    }

    val gamblingWarnedDailyFlow: Flow<Map<String, String>> = dao.observeGamblingWarnedDaily().map { rows ->
        rows.associate { it.domain to it.dateKey }.also { gamblingProtection.updateWarnedToday(it) }
    }

    val searchEnginesFlow: Flow<List<SearchEngine>> = dao.observeSearchEngines().map { rows ->
        rows.map { it.toDomain() }
    }

    fun observeBlockedCountLast24h(): Flow<Int> =
        dao.observeBlockedCountSince(System.currentTimeMillis() - 24L * 60L * 60L * 1000L)

    fun observeBlockedCountLastWeek(): Flow<Int> =
        dao.observeBlockedCountSince(System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L)

    /** Mengisi aturan pemblokir bawaan dan mesin pencari default sekali saja saat database kosong. */
    suspend fun ensureDefaultsSeeded() {
        val currentRules = dao.getBlockRules()
        if (currentRules.isEmpty()) {
            val now = System.currentTimeMillis()
            dao.upsertBlockRules(
                TrackerBlocker.defaultRules().map { rule ->
                    BlockRuleEntity(
                        id = rule.id,
                        pattern = rule.pattern,
                        category = rule.category.name,
                        enabled = rule.enabled,
                        isBuiltIn = true,
                        updatedAt = now,
                        deletedAt = null
                    )
                }
            )
        }
        val currentEngines = dao.observeSearchEngines().first()
        if (currentEngines.isEmpty()) {
            dao.upsertSearchEngines(
                listOf(
                    SearchEngineEntity("google", "Google", "https://www.google.com/search?q=%s", true, true),
                    SearchEngineEntity("youtube", "YouTube", "https://www.youtube.com/results?search_query=%s", true, true),
                    SearchEngineEntity("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s", true, false)
                )
            )
        }
    }

    // --- Tabs ---
    suspend fun loadTabs(): List<TabState> = dao.getTabs().map {
        TabState(
            id = it.id,
            url = it.url,
            title = it.title,
            faviconUrl = it.faviconUrl,
            lastActiveAt = it.lastActiveAt,
            accentIndex = it.accentIndex,
            scrollPosition = it.scrollPosition
        )
    }

    suspend fun saveTab(tab: TabState) {
        dao.upsertTab(
            TabEntity(
                id = tab.id,
                url = tab.url,
                title = tab.title,
                faviconUrl = tab.faviconUrl,
                lastActiveAt = tab.lastActiveAt,
                accentIndex = tab.accentIndex,
                scrollPosition = tab.scrollPosition
            )
        )
    }

    suspend fun removeTab(tabId: String) {
        dao.deleteTab(tabId)
    }

    // --- Bookmarks & Folders ---
    suspend fun addBookmark(url: String, title: String, folderId: String? = null): BookmarkItem {
        val now = System.currentTimeMillis()
        val item = BookmarkItem(
            id = "bm_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            url = url.trim().take(2048),
            title = title.trim().ifBlank { UrlUtils.extractDomain(url).ifBlank { url } }.take(300),
            folderId = folderId,
            createdAt = now,
            updatedAt = now,
            syncState = if (isSignedIn()) SyncState.PENDING else SyncState.LOCAL
        )
        dao.upsertBookmark(item.toEntity())
        if (isSignedIn()) {
            val res = syncRepository.upsertBookmark(item)
            if (res.isSuccess) {
                dao.upsertBookmark(item.copy(syncState = SyncState.SYNCED).toEntity())
            }
        }
        return item
    }

    suspend fun deleteBookmark(id: String) {
        val now = System.currentTimeMillis()
        val existing = dao.getAllBookmarksIncludingDeleted().firstOrNull { it.id == id } ?: return
        dao.softDeleteBookmark(id, now, if (isSignedIn()) SyncState.PENDING.name else SyncState.LOCAL.name)
        if (isSignedIn()) {
            syncRepository.upsertBookmark(existing.toDomain().copy(deletedAt = now, updatedAt = now))
        }
    }

    suspend fun importBookmarksHtml(html: String): ImportSummary {
        val (items, failed) = UrlUtils.parseChromeBookmarksHtml(html)
        if (items.isNotEmpty()) {
            dao.upsertBookmarks(items.map { it.toEntity() })
            if (isSignedIn()) {
                items.forEach { syncRepository.upsertBookmark(it) }
            }
        }
        return ImportSummary(
            addedCount = items.size,
            failedCount = failed,
            addedIds = items.map { it.id }
        )
    }

    suspend fun undoBookmarkImport(ids: List<String>) {
        if (ids.isNotEmpty()) {
            dao.hardDeleteBookmarks(ids)
        }
    }

    suspend fun addFolder(name: String): FolderItem {
        val now = System.currentTimeMillis()
        val folder = FolderItem(
            id = "fld_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            name = name.trim().take(100),
            createdAt = now,
            updatedAt = now,
            syncState = if (isSignedIn()) SyncState.PENDING else SyncState.LOCAL
        )
        dao.upsertFolder(folder.toEntity())
        if (isSignedIn()) {
            syncRepository.upsertFolder(folder)
        }
        return folder
    }

    suspend fun deleteFolder(id: String) {
        val now = System.currentTimeMillis()
        dao.softDeleteFolder(id, now, if (isSignedIn()) SyncState.PENDING.name else SyncState.LOCAL.name)
    }

    // --- History ---
    suspend fun recordVisit(url: String, title: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        val now = System.currentTimeMillis()
        val existing = dao.findHistoryByUrl(url)
        val item = if (existing != null) {
            HistoryItem(
                id = existing.id,
                url = existing.url,
                title = title.ifBlank { existing.title }.take(300),
                visitedAt = now,
                visitCount = existing.visitCount + 1,
                updatedAt = now,
                syncState = if (isSignedIn()) SyncState.PENDING else SyncState.LOCAL
            )
        } else {
            HistoryItem(
                id = "hst_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                url = url.take(2048),
                title = title.ifBlank { UrlUtils.extractDomain(url).ifBlank { url } }.take(300),
                visitedAt = now,
                visitCount = 1,
                updatedAt = now,
                syncState = if (isSignedIn()) SyncState.PENDING else SyncState.LOCAL
            )
        }
        dao.upsertHistory(item.toEntity())
        if (isSignedIn()) {
            val res = syncRepository.upsertHistory(item)
            if (res.isSuccess) {
                dao.upsertHistory(item.copy(syncState = SyncState.SYNCED).toEntity())
            }
        }
    }

    suspend fun searchHistoryLocal(query: String): List<HistoryItem> =
        dao.searchHistory(query).map { it.toDomain() }

    suspend fun deleteHistoryItem(id: String) {
        val now = System.currentTimeMillis()
        dao.softDeleteHistory(id, now, if (isSignedIn()) SyncState.PENDING.name else SyncState.LOCAL.name)
    }

    suspend fun deleteHistoryForUrl(url: String) {
        val now = System.currentTimeMillis()
        dao.softDeleteHistoryByUrl(url, now, if (isSignedIn()) SyncState.PENDING.name else SyncState.LOCAL.name)
    }

    suspend fun deleteHistoryPeriod(days: Int?) {
        val now = System.currentTimeMillis()
        val state = if (isSignedIn()) SyncState.PENDING.name else SyncState.LOCAL.name
        if (days == null) {
            dao.softDeleteAllHistory(now, state)
        } else {
            val since = now - days.toLong() * 24L * 60L * 60L * 1000L
            dao.softDeleteHistorySince(since, now, state)
        }
    }

    // --- Downloads ---
    suspend fun saveDownload(item: DownloadItem) {
        dao.upsertDownload(item.toEntity())
    }

    suspend fun deleteDownload(id: String) {
        dao.deleteDownload(id)
    }

    // --- Blocker ---
    suspend fun logBlockedRequest(item: BlockedLogItem) {
        dao.insertBlockedLog(
            BlockedLogEntity(
                id = item.id,
                pageDomain = item.pageDomain,
                blockedHost = item.blockedHost,
                category = item.category.name,
                reason = item.reason,
                timestamp = item.timestamp
            )
        )
    }

    suspend fun logBlockedRequestsBatch(items: List<BlockedLogItem>) {
        if (items.isEmpty()) return
        dao.insertBlockedLogs(
            items.map { item ->
                BlockedLogEntity(
                    id = item.id,
                    pageDomain = item.pageDomain,
                    blockedHost = item.blockedHost,
                    category = item.category.name,
                    reason = item.reason,
                    timestamp = item.timestamp
                )
            }
        )
    }

    suspend fun toggleBlockRule(rule: BlockRule) {
        val updated = rule.copy(enabled = !rule.enabled, updatedAt = System.currentTimeMillis())
        dao.upsertBlockRule(updated.toEntity())
        if (isSignedIn()) {
            syncRepository.upsertBlockRule(updated)
        }
    }

    suspend fun addCustomBlockRule(pattern: String, category: BlockCategory) {
        val now = System.currentTimeMillis()
        val rule = BlockRule(
            id = "rule_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            pattern = pattern.trim().lowercase().removePrefix("www.").take(256),
            category = category,
            enabled = true,
            isBuiltIn = false,
            updatedAt = now
        )
        dao.upsertBlockRule(rule.toEntity())
        if (isSignedIn()) {
            syncRepository.upsertBlockRule(rule)
        }
    }

    suspend fun setDomainWhitelisted(domain: String, whitelisted: Boolean) {
        val clean = domain.trim().lowercase().removePrefix("www.")
        if (clean.isBlank()) return
        if (whitelisted) {
            dao.addWhitelistDomain(WhitelistDomainEntity(clean, System.currentTimeMillis()))
        } else {
            dao.removeWhitelistDomain(clean)
        }
    }

    // --- Proteksi Situs Judi ---
    suspend fun logGamblingEvent(
        domain: String,
        url: String,
        action: GamblingAction,
        rule: String,
        category: String = "Situs Judi"
    ) {
        val clean = GamblingProtection.normalizeHost(domain)
        if (clean.isBlank()) return
        dao.insertGamblingLog(
            GamblingLogEntity(
                id = "gbl_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                domain = clean,
                url = url.take(2048),
                category = category,
                action = action.name,
                rule = rule.take(200),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearGamblingLog() {
        dao.clearGamblingLog()
    }

    suspend fun setGamblingDomainWhitelisted(domain: String, whitelisted: Boolean) {
        val clean = GamblingProtection.normalizeHost(domain)
        if (clean.isBlank()) return
        if (whitelisted) {
            dao.addGamblingWhitelist(GamblingWhitelistEntity(clean, System.currentTimeMillis()))
            logGamblingEvent(clean, "https://$clean", GamblingAction.WHITELISTED, "Whitelist pengguna")
        } else {
            dao.removeGamblingWhitelist(clean)
        }
    }

    suspend fun markGamblingWarnedToday(domain: String) {
        val clean = GamblingProtection.normalizeHost(domain)
        if (clean.isBlank()) return
        val today = GamblingProtection.todayDateKey()
        dao.markGamblingWarnedDaily(GamblingWarnedDailyEntity(clean, today))
        dao.pruneGamblingWarnedDaily(today)
    }

    // --- Search Engines ---
    suspend fun upsertSearchEngine(engine: SearchEngine) {
        dao.upsertSearchEngine(
            SearchEngineEntity(
                id = engine.id,
                name = engine.name.trim(),
                urlTemplate = engine.urlTemplate.trim(),
                enabled = engine.enabled,
                isBuiltIn = engine.isBuiltIn
            )
        )
    }

    suspend fun deleteCustomSearchEngine(id: String) {
        dao.deleteCustomSearchEngine(id)
    }

    // --- Settings ---
    suspend fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
        pushSettingsIfSignedIn()
    }

    suspend fun setFontScale(scale: Int) {
        preferences.setFontScale(scale)
        pushSettingsIfSignedIn()
    }

    suspend fun setDesktopMode(enabled: Boolean) {
        preferences.setDesktopMode(enabled)
        pushSettingsIfSignedIn()
    }

    suspend fun setDefaultEngine(engineId: String) {
        preferences.setDefaultEngineId(engineId)
        pushSettingsIfSignedIn()
    }

    suspend fun setSiteEngineOverride(domain: String, engineId: String?) {
        preferences.setSiteEngineOverride(domain, engineId)
    }

    suspend fun setGamblingProtectionEnabled(enabled: Boolean) {
        gamblingProtection.setEnabled(enabled)
        preferences.setGamblingProtectionEnabled(enabled)
    }

    suspend fun setPerformanceMode(modeName: String) {
        preferences.setPerformanceMode(modeName)
    }

    suspend fun setHasCalibratedDevice(calibrated: Boolean) {
        preferences.setHasCalibratedDevice(calibrated)
    }

    suspend fun setLastUpdateCheckAt(epochMillis: Long) {
        preferences.setLastUpdateCheckAt(epochMillis)
    }

    // --- Sync Reconciliation ---
    suspend fun mergeRemoteBookmarks(remote: List<BookmarkItem>) {
        val local = dao.getAllBookmarksIncludingDeleted().associateBy { it.id }
        val updates = remote.filter { r ->
            val l = local[r.id]
            l == null || r.updatedAt >= l.updatedAt
        }.map { it.toEntity() }
        if (updates.isNotEmpty()) {
            dao.upsertBookmarks(updates)
        }
    }

    suspend fun mergeRemoteFolders(remote: List<FolderItem>) {
        remote.forEach { dao.upsertFolder(it.toEntity()) }
    }

    suspend fun mergeRemoteHistory(remote: List<HistoryItem>) {
        remote.forEach { dao.upsertHistory(it.toEntity()) }
    }

    suspend fun mergeRemoteBlockRules(remote: List<BlockRule>) {
        dao.upsertBlockRules(remote.map { it.toEntity() })
    }

    suspend fun syncAllNow(): Result<Unit> {
        if (!isSignedIn()) return Result.failure(IllegalStateException("Belum masuk akun Google."))
        val settings = settingsFlow.first()
        val displayName = FirebaseAvailability.currentUserOrNull()?.displayName
        val settingsRes = syncRepository.pushSettings(settings, displayName)
        if (settingsRes.isFailure) return settingsRes

        val bookmarks = bookmarksFlow.first()
        bookmarks.forEach { syncRepository.upsertBookmark(it) }

        val folders = foldersFlow.first()
        folders.forEach { syncRepository.upsertFolder(it) }

        val history = historyFlow.first().take(50)
        history.forEach { syncRepository.upsertHistory(it) }

        val customRules = blockRulesFlow.first().filter { !it.isBuiltIn }
        customRules.forEach { syncRepository.upsertBlockRule(it) }

        preferences.setLastSyncAt(System.currentTimeMillis())
        return Result.success(Unit)
    }

    suspend fun clearLocalSyncedData() {
        dao.clearAllBookmarks()
        dao.clearAllHistory()
    }

    private suspend fun pushSettingsIfSignedIn() {
        if (!isSignedIn()) return
        val settings = settingsFlow.first()
        val displayName = FirebaseAvailability.currentUserOrNull()?.displayName
        syncRepository.pushSettings(settings, displayName)
    }

    private fun isSignedIn(): Boolean = !FirebaseAvailability.currentUserOrNull()?.uid.isNullOrBlank()

    // --- Mappers ---
    private fun BookmarkEntity.toDomain() = BookmarkItem(
        id = id, url = url, title = title, folderId = folderId,
        createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt,
        syncState = SyncState.entries.firstOrNull { it.name == syncState } ?: SyncState.LOCAL
    )

    private fun BookmarkItem.toEntity() = BookmarkEntity(
        id = id, url = url, title = title, folderId = folderId,
        createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt,
        syncState = syncState.name
    )

    private fun FolderEntity.toDomain() = FolderItem(
        id = id, name = name, parentId = parentId,
        createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt,
        syncState = SyncState.entries.firstOrNull { it.name == syncState } ?: SyncState.LOCAL
    )

    private fun FolderItem.toEntity() = FolderEntity(
        id = id, name = name, parentId = parentId,
        createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt,
        syncState = syncState.name
    )

    private fun HistoryEntity.toDomain() = HistoryItem(
        id = id, url = url, title = title, visitedAt = visitedAt, visitCount = visitCount,
        updatedAt = updatedAt, deletedAt = deletedAt,
        syncState = SyncState.entries.firstOrNull { it.name == syncState } ?: SyncState.LOCAL
    )

    private fun HistoryItem.toEntity() = HistoryEntity(
        id = id, url = url, title = title, visitedAt = visitedAt, visitCount = visitCount,
        updatedAt = updatedAt, deletedAt = deletedAt,
        syncState = syncState.name
    )

    private fun DownloadEntity.toDomain() = DownloadItem(
        id = id, url = url, fileName = fileName, mimeType = mimeType, localPath = localPath,
        status = DownloadStatus.entries.firstOrNull { it.name == status } ?: DownloadStatus.MENUNGGU,
        bytesTotal = bytesTotal, bytesRead = bytesRead, failureReason = failureReason,
        systemDownloadId = systemDownloadId, createdAt = createdAt
    )

    private fun DownloadItem.toEntity() = DownloadEntity(
        id = id, url = url, fileName = fileName, mimeType = mimeType, localPath = localPath,
        status = status.name, bytesTotal = bytesTotal, bytesRead = bytesRead,
        failureReason = failureReason, systemDownloadId = systemDownloadId, createdAt = createdAt
    )

    private fun BlockRuleEntity.toDomain() = BlockRule(
        id = id, pattern = pattern,
        category = BlockCategory.entries.firstOrNull { it.name == category } ?: BlockCategory.PELACAK,
        enabled = enabled, isBuiltIn = isBuiltIn, updatedAt = updatedAt, deletedAt = deletedAt
    )

    private fun BlockRule.toEntity() = BlockRuleEntity(
        id = id, pattern = pattern, category = category.name,
        enabled = enabled, isBuiltIn = isBuiltIn, updatedAt = updatedAt, deletedAt = deletedAt
    )

    private fun BlockedLogEntity.toDomain() = BlockedLogItem(
        id = id, pageDomain = pageDomain, blockedHost = blockedHost,
        category = BlockCategory.entries.firstOrNull { it.name == category } ?: BlockCategory.PELACAK,
        reason = reason, timestamp = timestamp
    )

    private fun SearchEngineEntity.toDomain() = SearchEngine(
        id = id, name = name, urlTemplate = urlTemplate, enabled = enabled, isBuiltIn = isBuiltIn
    )

    private fun GamblingLogEntity.toDomain() = GamblingLogItem(
        id = id,
        domain = domain,
        url = url,
        category = category,
        action = GamblingAction.entries.firstOrNull { it.name == action } ?: GamblingAction.WARNED_DIRECT,
        rule = rule,
        timestamp = timestamp
    )
}
