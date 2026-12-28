package com.example.feature.browser

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.ViewGroup
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.model.AdItem
import com.example.core.model.AdPlacement
import com.example.core.model.AdSize
import com.example.core.model.AppDestination
import com.example.core.model.AppSettings
import com.example.core.model.ApplyCookieResult
import com.example.core.model.BlockCategory
import com.example.core.model.BlockRule
import com.example.core.model.BlockedLogItem
import com.example.core.model.BlockedNavState
import com.example.core.model.BookmarkItem
import com.example.core.model.ClosedTabRecord
import com.example.core.model.CookieDiff
import com.example.core.model.CookieItem
import com.example.core.model.CookieUndoSnapshot
import com.example.core.model.DownloadItem
import com.example.core.model.DownloadStatus
import com.example.core.model.FolderItem
import com.example.core.model.GamblingAction
import com.example.core.model.GamblingAlertState
import com.example.core.model.GamblingDecision
import com.example.core.model.GamblingLogItem
import com.example.core.model.HistoryItem
import com.example.core.model.ImportSummary
import com.example.core.model.LoadMode
import com.example.core.model.PartnerLockedItem
import com.example.core.model.SearchEngine
import com.example.core.model.SiteDataSnapshot
import com.example.core.model.SuggestionItem
import com.example.core.model.SuggestionSource
import com.example.core.model.TabState
import com.example.core.model.ThemeMode
import com.example.core.model.UpdateReleaseInfo
import com.example.core.model.UserRole
import com.example.core.perf.DevicePerformanceEngine
import com.example.core.perf.DevicePerformanceProfile
import com.example.core.perf.PerformanceModePref
import com.example.core.util.CookieNormalizer
import com.example.core.util.RoleHelper
import com.example.core.util.UrlUtils
import com.example.data.engine.WebKitEngine
import com.example.data.remote.AdsAndPartnerRepository
import com.example.data.remote.AiSummaryRepository
import com.example.data.remote.AiSummaryState
import com.example.data.remote.FirebaseAvailability
import com.example.data.remote.ReleaseCheckerClient
import com.example.data.remote.SuggestionClient
import com.example.data.repository.NivoraRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

private const val THIRTY_MINUTES_MS = 30L * 60L * 1000L
private const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L

/** ViewModel utama yang mengorkestrasi seluruh fitur browser Nivora. */
class BrowserViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    val repository = NivoraRepository(application.applicationContext)
    private val adsPartnerRepo = AdsAndPartnerRepository(application.applicationContext)
    private val suggestionClient = SuggestionClient()
    private val releaseChecker = ReleaseCheckerClient()
    private val aiSummaryRepo = AiSummaryRepository(repository.dao)

    private val webViews = mutableMapOf<String, WebView>()
    private val liveWebViewOrder = ArrayDeque<String>()
    private val lastScrollPositions = mutableMapOf<String, Int>()
    private val dismissedAdTabs = mutableSetOf<String>()
    private var maxLiveWebViews = 2
    private var accumulatedScrollDelta = 0
    private val _performanceProfile = MutableStateFlow(
        DevicePerformanceEngine.quickEstimate(application.applicationContext)
    )
    val performanceProfile: StateFlow<DevicePerformanceProfile> = _performanceProfile.asStateFlow()
    private val _calibrationVisible = MutableStateFlow(false)
    val calibrationVisible: StateFlow<Boolean> = _calibrationVisible.asStateFlow()
    private val _calibrationInProgress = MutableStateFlow(false)
    val calibrationInProgress: StateFlow<Boolean> = _calibrationInProgress.asStateFlow()
    private val _calibrationStatus = MutableStateFlow("Menyiapkan pemeriksaan hardware...")
    val calibrationStatus: StateFlow<String> = _calibrationStatus.asStateFlow()
    private val pendingBlockedLogs = ConcurrentLinkedQueue<BlockedLogItem>()
    private val pendingBlockedCount = AtomicInteger(0)
    private var blockedFlushJob: Job? = null
    private var activeSyncJob: Job? = null
    private var adsJob: Job? = null
    private var partnerJob: Job? = null
    private var suggestionJob: Job? = null
    private var aiSummaryJob: Job? = null

    val settings: StateFlow<AppSettings> = repository.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AppSettings()
    )

    val bookmarks: StateFlow<List<BookmarkItem>> = repository.bookmarksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val folders: StateFlow<List<FolderItem>> = repository.foldersFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val history: StateFlow<List<HistoryItem>> = repository.historyFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val downloads: StateFlow<List<DownloadItem>> = repository.downloadsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val blockRules: StateFlow<List<BlockRule>> = repository.blockRulesFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    @OptIn(FlowPreview::class)
    val blockedLog: StateFlow<List<BlockedLogItem>> = repository.blockedLogFlow
        .conflate()
        .debounce(250L)
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            emptyList()
        )

    val whitelistDomains: StateFlow<Set<String>> = repository.whitelistDomainsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptySet()
    )

    val gamblingLog: StateFlow<List<GamblingLogItem>> = repository.gamblingLogFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList()
    )

    val gamblingWhitelist: StateFlow<Set<String>> = repository.gamblingWhitelistFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptySet()
    )

    val gamblingWarnedDaily: StateFlow<Map<String, String>> = repository.gamblingWarnedDailyFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyMap()
    )

    val searchEngines: StateFlow<List<SearchEngine>> = repository.searchEnginesFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    @OptIn(FlowPreview::class)
    val blockedCount24h: StateFlow<Int> = repository.observeBlockedCountLast24h()
        .conflate()
        .debounce(250L)
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            0
        )

    @OptIn(FlowPreview::class)
    val blockedCountWeek: StateFlow<Int> = repository.observeBlockedCountLastWeek()
        .conflate()
        .debounce(300L)
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            0
        )

    private val _sessionBlockedCount = MutableStateFlow(0)
    val sessionBlockedCount: StateFlow<Int> = _sessionBlockedCount.asStateFlow()

    private val _tabs = MutableStateFlow<List<TabState>>(listOf(TabState(id = newTabId(), accentIndex = 0)))
    val tabs: StateFlow<List<TabState>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_tabs.value.first().id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _closedTabs = MutableStateFlow<List<ClosedTabRecord>>(emptyList())
    val closedTabs: StateFlow<List<ClosedTabRecord>> = _closedTabs.asStateFlow()

    private val _destination = MutableStateFlow(AppDestination.BROWSER)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _omniboxVisible = MutableStateFlow(false)
    val omniboxVisible: StateFlow<Boolean> = _omniboxVisible.asStateFlow()

    private val _omniboxQuery = MutableStateFlow("")
    val omniboxQuery: StateFlow<String> = _omniboxQuery.asStateFlow()

    private val _suggestions = MutableStateFlow<List<SuggestionItem>>(emptyList())
    val suggestions: StateFlow<List<SuggestionItem>> = _suggestions.asStateFlow()

    private val _addressBarVisible = MutableStateFlow(true)
    val addressBarVisible: StateFlow<Boolean> = _addressBarVisible.asStateFlow()

    private val _browserAdVisible = MutableStateFlow(false)
    val browserAdVisible: StateFlow<Boolean> = _browserAdVisible.asStateFlow()

    private val _findInPageVisible = MutableStateFlow(false)
    val findInPageVisible: StateFlow<Boolean> = _findInPageVisible.asStateFlow()

    private val _siteDataSheetOpen = MutableStateFlow(false)
    val siteDataSheetOpen: StateFlow<Boolean> = _siteDataSheetOpen.asStateFlow()

    private val _siteData = MutableStateFlow<SiteDataSnapshot?>(null)
    val siteData: StateFlow<SiteDataSnapshot?> = _siteData.asStateFlow()

    private val _siteDataLoading = MutableStateFlow(false)
    val siteDataLoading: StateFlow<Boolean> = _siteDataLoading.asStateFlow()

    private val _cookiePasteSheetOpen = MutableStateFlow(false)
    val cookiePasteSheetOpen: StateFlow<Boolean> = _cookiePasteSheetOpen.asStateFlow()

    private val _undoSnapshotAvailable = MutableStateFlow<CookieUndoSnapshot?>(null)
    val undoSnapshotAvailable: StateFlow<CookieUndoSnapshot?> = _undoSnapshotAvailable.asStateFlow()

    private val _aiSummaryState = MutableStateFlow<AiSummaryState>(AiSummaryState.Idle)
    val aiSummaryState: StateFlow<AiSummaryState> = _aiSummaryState.asStateFlow()

    private val _pageMenuOpen = MutableStateFlow(false)
    val pageMenuOpen: StateFlow<Boolean> = _pageMenuOpen.asStateFlow()

    private val _searchEnginesSheetOpen = MutableStateFlow(false)
    val searchEnginesSheetOpen: StateFlow<Boolean> = _searchEnginesSheetOpen.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _syncInProgress = MutableStateFlow(false)
    val syncInProgress: StateFlow<Boolean> = _syncInProgress.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _updateInfo = MutableStateFlow<UpdateReleaseInfo?>(null)
    val updateInfo: StateFlow<UpdateReleaseInfo?> = _updateInfo.asStateFlow()

    private val _updateChecking = MutableStateFlow(false)
    val updateChecking: StateFlow<Boolean> = _updateChecking.asStateFlow()

    private val _lastImportSummary = MutableStateFlow<ImportSummary?>(null)
    val lastImportSummary: StateFlow<ImportSummary?> = _lastImportSummary.asStateFlow()

    private val _gamblingAlert = MutableStateFlow<GamblingAlertState?>(null)
    val gamblingAlert: StateFlow<GamblingAlertState?> = _gamblingAlert.asStateFlow()

    private val _userRole = MutableStateFlow(UserRole.USER)
    val userRole: StateFlow<UserRole> = _userRole.asStateFlow()

    private val _activeAds = MutableStateFlow<List<AdItem>>(emptyList())
    val activeAds: StateFlow<List<AdItem>> = _activeAds.asStateFlow()

    private val _managedAds = MutableStateFlow<List<AdItem>>(emptyList())
    val managedAds: StateFlow<List<AdItem>> = _managedAds.asStateFlow()

    private val _partnerItems = MutableStateFlow<List<PartnerLockedItem>>(emptyList())
    val partnerItems: StateFlow<List<PartnerLockedItem>> = _partnerItems.asStateFlow()

    private val _partnerLoading = MutableStateFlow(false)
    val partnerLoading: StateFlow<Boolean> = _partnerLoading.asStateFlow()

    private val _partnerError = MutableStateFlow<String?>(null)
    val partnerError: StateFlow<String?> = _partnerError.asStateFlow()

    val engine = WebKitEngine(
        context = application.applicationContext,
        trackerBlocker = repository.trackerBlocker,
        gamblingProtection = repository.gamblingProtection,
        onBlockedRequest = { log ->
            enqueueBlockedLog(log)
        },
        onGamblingDecision = { targetUrl, decision ->
            handleGamblingDecision(targetUrl, decision)
        },
        onDownloadRequested = { req, fileName, dmId ->
            val status = if (dmId != null) DownloadStatus.MENGUNDUH else DownloadStatus.GAGAL
            val item = DownloadItem(
                id = "dl_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                url = req.url,
                fileName = fileName,
                mimeType = req.mimeType,
                localPath = "/Download/$fileName",
                status = status,
                bytesTotal = req.contentLength.coerceAtLeast(0L),
                bytesRead = 0L,
                failureReason = if (dmId == null) "DownloadManager tidak tersedia." else null,
                systemDownloadId = dmId
            )
            viewModelScope.launch { repository.saveDownload(item) }
            showMessage(
                if (dmId != null) "Mengunduh $fileName" else "Unduhan gagal dimulai: $fileName"
            )
        },
        onPageCommitted = { url, title ->
            updateActiveTabState(url = url, title = title)
            viewModelScope.launch {
                repository.recordVisit(url, title)
                maybeTriggerAiSummary(url)
                maybeScanPageForGambling(url)
            }
        },
        onScrollChanged = { scrollY, deltaY ->
            val current = _activeTabId.value
            lastScrollPositions[current] = scrollY
            val hasBrowserAd = _activeAds.value.any {
                it.placement == AdPlacement.BROWSER || it.placement == AdPlacement.BOTH
            }
            if (hasBrowserAd && scrollY > 220 && current !in dismissedAdTabs) {
                if (!_browserAdVisible.value) {
                    _browserAdVisible.value = true
                }
            } else if (scrollY <= 48 && _browserAdVisible.value) {
                _browserAdVisible.value = false
            }
            if (scrollY <= 48) {
                accumulatedScrollDelta = 0
                if (!_addressBarVisible.value) {
                    _addressBarVisible.value = true
                }
                return@WebKitEngine
            }
            // Akumulasi delta agar tidak recompose pada tiap pixel scroll
            if ((deltaY > 0 && accumulatedScrollDelta < 0) || (deltaY < 0 && accumulatedScrollDelta > 0)) {
                accumulatedScrollDelta = deltaY
            } else {
                accumulatedScrollDelta += deltaY
            }
            if (accumulatedScrollDelta > 96 && scrollY > 160) {
                if (_addressBarVisible.value) {
                    _addressBarVisible.value = false
                }
                accumulatedScrollDelta = 0
            } else if (accumulatedScrollDelta < -64) {
                if (!_addressBarVisible.value) {
                    _addressBarVisible.value = true
                }
                accumulatedScrollDelta = 0
            }
        },
        onErrorOccurred = { url, msg ->
            _tabs.value = _tabs.value.map {
                if (it.id == _activeTabId.value) {
                    it.copy(errorMessage = msg, errorUrl = url, loading = false)
                } else it
            }
        }
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
            val savedSettings = repository.settingsFlow.first()
            val modePref = PerformanceModePref.entries.firstOrNull {
                it.name == savedSettings.performanceMode
            } ?: PerformanceModePref.AUTO
            if (!savedSettings.hasCalibratedDevice) {
                runDeviceCalibration(showDialog = true, modePrefOverride = modePref)
            } else {
                applyPerformanceProfile(
                    DevicePerformanceEngine.detectProfile(getApplication(), modePref)
                )
            }
            val savedTabs = repository.loadTabs()
            if (savedTabs.isNotEmpty()) {
                val webTabs = savedTabs.filter { !it.isNewTab }
                val existingNewTab = savedTabs.firstOrNull { it.isNewTab }
                val startTab = existingNewTab ?: TabState(
                    id = newTabId(),
                    url = "",
                    title = "Tab Baru",
                    accentIndex = webTabs.size % 5
                )
                // Selalu mulai di Tab Baru agar tidak langsung membuka situs terakhir/web pengembang
                _tabs.value = listOf(startTab) + webTabs
                _activeTabId.value = startTab.id
            }
            observePublicAds()
            refreshUserRole()
            checkForUpdatesIfDue(force = false)
        }
        viewModelScope.launch {
            engine.state.collect { eng ->
                val activeId = _activeTabId.value
                val currentList = _tabs.value
                val idx = currentList.indexOfFirst { it.id == activeId && !it.isNewTab }
                if (idx == -1) return@collect
                val tab = currentList[idx]
                val nextTitle = eng.title.ifBlank { tab.title }
                if (
                    tab.progress == eng.progress &&
                    tab.loading == eng.loading &&
                    tab.canGoBack == eng.canGoBack &&
                    tab.canGoForward == eng.canGoForward &&
                    tab.title == nextTitle
                ) {
                    return@collect
                }
                val updated = currentList.toMutableList()
                updated[idx] = tab.copy(
                    progress = eng.progress,
                    loading = eng.loading,
                    canGoBack = eng.canGoBack,
                    canGoForward = eng.canGoForward,
                    title = nextTitle
                )
                _tabs.value = updated
            }
        }
    }

    fun getOrCreateWebView(tabId: String): WebView {
        val existing = webViews[tabId]
        if (existing != null) {
            touchWebViewOrder(tabId)
            if (tabId == _activeTabId.value) {
                engine.attachWebView(existing)
                setWebViewActiveState(existing, isActive = true)
                pauseInactiveWebViews(activeTabId = tabId)
            }
            return existing
        }
        val currentSettings = settings.value
        val wv = engine.createWebView(currentSettings.desktopMode, currentSettings.fontScale)
        webViews[tabId] = wv
        touchWebViewOrder(tabId)
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        if (tab != null && tab.url.isNotBlank()) {
            wv.loadUrl(tab.url)
        }
        if (tabId == _activeTabId.value) {
            engine.attachWebView(wv)
            setWebViewActiveState(wv, isActive = true)
            pauseInactiveWebViews(activeTabId = tabId)
        } else {
            setWebViewActiveState(wv, isActive = false)
        }
        evictOldestWebViews(keepTabId = tabId)
        return wv
    }

    private fun touchWebViewOrder(tabId: String) {
        liveWebViewOrder.remove(tabId)
        liveWebViewOrder.addLast(tabId)
    }

    private fun setWebViewActiveState(wv: WebView, isActive: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val priority = if (isActive) {
                WebView.RENDERER_PRIORITY_IMPORTANT
            } else {
                WebView.RENDERER_PRIORITY_WAIVED
            }
            wv.setRendererPriorityPolicy(priority, true)
        }
        if (isActive) {
            wv.onResume()
            wv.resumeTimers()
        } else {
            wv.onPause()
        }
    }

    private fun destroyWebViewSafely(wv: WebView) {
        runCatching {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.onPause()
            wv.destroy()
        }
    }

    private fun evictOldestWebViews(keepTabId: String) {
        while (webViews.size > maxLiveWebViews && liveWebViewOrder.isNotEmpty()) {
            val candidate = liveWebViewOrder.firstOrNull {
                it != keepTabId && it != _activeTabId.value
            } ?: break
            liveWebViewOrder.remove(candidate)
            webViews.remove(candidate)?.let { destroyWebViewSafely(it) }
        }
    }

    private fun pauseInactiveWebViews(activeTabId: String) {
        webViews.forEach { (id, wv) ->
            if (id != activeTabId) {
                setWebViewActiveState(wv, isActive = false)
            }
        }
    }

    fun pauseAllWebViews() {
        webViews.values.forEach { wv ->
            setWebViewActiveState(wv, isActive = false)
        }
    }

    fun resumeActiveWebView() {
        val active = activeTab()
        if (_destination.value == AppDestination.BROWSER && !active.isNewTab) {
            webViews[active.id]?.let { wv ->
                setWebViewActiveState(wv, isActive = true)
            }
        }
    }

    fun trimWebViewMemory(aggressive: Boolean = false) {
        val keepId = if (_destination.value == AppDestination.BROWSER && !activeTab().isNewTab) {
            _activeTabId.value
        } else {
            null
        }
        val toEvict = webViews.keys.filter { id ->
            aggressive && id != keepId
        }
        toEvict.forEach { id ->
            liveWebViewOrder.remove(id)
            webViews.remove(id)?.let { destroyWebViewSafely(it) }
        }
        webViews.forEach { (id, wv) ->
            runCatching { wv.clearCache(false) }
            if (id != keepId) {
                setWebViewActiveState(wv, isActive = false)
            }
        }
    }

    fun activeTab(): TabState =
        _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: _tabs.value.first()

    fun activeSearchEngine(): SearchEngine {
        val engines = searchEngines.value
        val currentSettings = settings.value
        val domain = UrlUtils.extractDomain(activeTab().url)
        val overrideId = if (domain.isNotBlank()) currentSettings.perSiteEngineOverrides[domain] else null
        val targetId = overrideId ?: currentSettings.defaultEngineId
        return engines.firstOrNull { it.id == targetId && it.enabled }
            ?: engines.firstOrNull { it.enabled }
            ?: SearchEngine("google", "Google", "https://www.google.com/search?q=%s", true, true)
    }

    // --- Navigation ---
    fun navigateTo(destination: AppDestination) {
        _destination.value = destination
        _pageMenuOpen.value = false
    }

    fun openNewTab(initialUrl: String = "") {
        val tab = TabState(
            id = newTabId(),
            url = initialUrl,
            title = if (initialUrl.isBlank()) "Tab Baru" else UrlUtils.extractDomain(initialUrl),
            accentIndex = _tabs.value.size % 5
        )
        _tabs.value = listOf(tab) + _tabs.value
        _activeTabId.value = tab.id
        _destination.value = AppDestination.BROWSER
        _aiSummaryState.value = AiSummaryState.Idle
        _addressBarVisible.value = true
        _browserAdVisible.value = false
        viewModelScope.launch { repository.saveTab(tab) }
        if (initialUrl.isNotBlank()) {
            val wv = getOrCreateWebView(tab.id)
            engine.attachWebView(wv)
            wv.loadUrl(initialUrl)
        }
    }

    fun selectTab(tabId: String) {
        _activeTabId.value = tabId
        _destination.value = AppDestination.BROWSER
        _addressBarVisible.value = true
        _browserAdVisible.value = false
        val wv = webViews[tabId]
        if (wv != null) {
            touchWebViewOrder(tabId)
            setWebViewActiveState(wv, isActive = true)
        }
        pauseInactiveWebViews(activeTabId = tabId)
        engine.attachWebView(wv)
        _aiSummaryState.value = AiSummaryState.Idle
    }

    fun closeTab(tabId: String) {
        val currentList = _tabs.value
        val target = currentList.firstOrNull { it.id == tabId } ?: return
        _closedTabs.value = (listOf(ClosedTabRecord(target)) + _closedTabs.value)
            .filter { System.currentTimeMillis() - it.closedAt <= THIRTY_MINUTES_MS }
            .take(10)
        liveWebViewOrder.remove(tabId)
        webViews.remove(tabId)?.let { destroyWebViewSafely(it) }
        viewModelScope.launch { repository.removeTab(tabId) }

        val remaining = currentList.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            openNewTab()
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                val nextId = remaining.first().id
                _activeTabId.value = nextId
                val nextWv = webViews[nextId]
                if (nextWv != null) {
                    touchWebViewOrder(nextId)
                    setWebViewActiveState(nextWv, isActive = true)
                }
                engine.attachWebView(nextWv)
            }
        }
    }

    fun reopenLastClosedTab() {
        val now = System.currentTimeMillis()
        val recent = _closedTabs.value.firstOrNull { now - it.closedAt <= THIRTY_MINUTES_MS } ?: return
        _closedTabs.value = _closedTabs.value.drop(1)
        val restored = recent.tab.copy(id = newTabId(), lastActiveAt = now)
        _tabs.value = listOf(restored) + _tabs.value
        _activeTabId.value = restored.id
        _destination.value = AppDestination.BROWSER
        viewModelScope.launch { repository.saveTab(restored) }
        if (restored.url.isNotBlank()) {
            val wv = getOrCreateWebView(restored.id)
            wv.loadUrl(restored.url)
        }
    }

    fun loadUrlInActiveTab(rawInput: String) {
        val resolved = UrlUtils.resolveInputToUrl(rawInput, activeSearchEngine())
        if (resolved.isBlank()) return
        _omniboxVisible.value = false
        _destination.value = AppDestination.BROWSER
        _addressBarVisible.value = true
        _browserAdVisible.value = false
        _aiSummaryState.value = AiSummaryState.Idle
        val tabId = _activeTabId.value
        dismissedAdTabs.remove(tabId)
        val domain = UrlUtils.extractDomain(resolved)
        engine.markDirectUserNavigation(resolved)

        // Kunjungan disengaja: tidak memblokir otomatis, hanya tampilkan peringatan max 1x/hari/domain
        val navDecision = repository.gamblingProtection.evaluateNavigation(
            targetUrl = resolved,
            sourceUrl = null,
            isRedirect = false,
            isUserDirectInput = true
        )
        if (navDecision.flagged && repository.gamblingProtection.shouldShowWarningToday(navDecision.host)) {
            handleGamblingDecision(resolved, navDecision)
        }

        _tabs.value = _tabs.value.map {
            if (it.id == tabId) {
                it.copy(
                    url = resolved,
                    title = domain.ifBlank { resolved },
                    errorMessage = null,
                    errorUrl = null,
                    blockedNavState = null,
                    loading = true,
                    progress = 10,
                    lastActiveAt = System.currentTimeMillis()
                )
            } else it
        }
        val wv = getOrCreateWebView(tabId)
        engine.attachWebView(wv)
        wv.loadUrl(resolved)
        viewModelScope.launch {
            _tabs.value.firstOrNull { it.id == tabId }?.let { repository.saveTab(it) }
        }
    }

    fun goBack(): Boolean {
        val wv = webViews[_activeTabId.value]
        return if (wv != null && wv.canGoBack()) {
            wv.goBack()
            true
        } else if (!activeTab().isNewTab) {
            returnToNewTab()
            true
        } else {
            false
        }
    }

    fun goForward() {
        webViews[_activeTabId.value]?.takeIf { it.canGoForward() }?.goForward()
    }

    fun reloadActiveTab() {
        val tab = activeTab()
        _tabs.value = _tabs.value.map {
            if (it.id == tab.id) it.copy(errorMessage = null, errorUrl = null, loading = true) else it
        }
        val wv = webViews[tab.id]
        if (wv != null) {
            wv.reload()
        } else if (tab.url.isNotBlank()) {
            loadUrlInActiveTab(tab.url)
        }
    }

    fun returnToNewTab() {
        val tabId = _activeTabId.value
        webViews[tabId]?.let { setWebViewActiveState(it, isActive = false) }
        _tabs.value = _tabs.value.map {
            if (it.id == tabId) {
                it.copy(
                    url = "",
                    title = "Tab Baru",
                    errorMessage = null,
                    blockedNavState = null,
                    loading = false,
                    progress = 0
                )
            } else it
        }
        _aiSummaryState.value = AiSummaryState.Idle
        _destination.value = AppDestination.BROWSER
        viewModelScope.launch {
            _tabs.value.firstOrNull { it.id == tabId }?.let { repository.saveTab(it) }
        }
    }

    private fun updateActiveTabState(url: String, title: String) {
        val tabId = _activeTabId.value
        val updated = _tabs.value.map { tab ->
            if (tab.id == tabId) {
                val newTab = tab.copy(
                    url = url,
                    title = title.ifBlank { UrlUtils.extractDomain(url) },
                    lastActiveAt = System.currentTimeMillis()
                )
                viewModelScope.launch { repository.saveTab(newTab) }
                newTab
            } else tab
        }
        _tabs.value = updated
    }

    // --- Omnibox & Suggestions ---
    fun openOmnibox() {
        val tab = activeTab()
        _omniboxQuery.value = tab.url
        _omniboxVisible.value = true
        updateSuggestions(tab.url)
    }

    fun closeOmnibox() {
        _omniboxVisible.value = false
    }

    fun onOmniboxQueryChanged(query: String) {
        _omniboxQuery.value = query
        updateSuggestions(query)
    }

    private fun updateSuggestions(query: String) {
        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            val trimmed = query.trim()
            val bmMatches = bookmarks.value
                .filter {
                    trimmed.isEmpty() ||
                        it.title.contains(trimmed, ignoreCase = true) ||
                        it.url.contains(trimmed, ignoreCase = true)
                }
                .take(3)
                .map { SuggestionItem(text = it.title, url = it.url, source = SuggestionSource.BOOKMARK) }

            val histMatches = if (trimmed.isEmpty()) {
                history.value.take(4)
            } else {
                repository.searchHistoryLocal(trimmed).take(4)
            }.map { SuggestionItem(text = it.title, url = it.url, source = SuggestionSource.RIWAYAT) }

            val localCombined = (bmMatches + histMatches).distinctBy { it.url ?: it.text }
            _suggestions.value = localCombined

            if (trimmed.length >= 2) {
                delay(120L)
                val webList = suggestionClient.fetchSuggestions(trimmed)
                    .map { SuggestionItem(text = it, url = null, source = SuggestionSource.WEB) }
                _suggestions.value = (localCombined + webList).distinctBy { it.url ?: it.text.lowercase() }.take(10)
            }
        }
    }

    // --- Ringkasan Pencarian Tanpa API Key (DOM AI Overview -> DuckDuckGo -> Sembunyikan) ---
    private fun maybeTriggerAiSummary(url: String) {
        val query = UrlUtils.extractSearchQuery(url) ?: return
        aiSummaryJob?.cancel()
        aiSummaryJob = viewModelScope.launch {
            val overview = engine.extractGoogleAiOverview()
            aiSummaryRepo.resolveSearchSummary(
                query = query,
                sourceUrl = url,
                extractedOverview = overview,
                forceRefresh = false
            ).collect { _aiSummaryState.value = it }
        }
    }

    fun refreshAiSummary() {
        val tab = activeTab()
        val query = UrlUtils.extractSearchQuery(tab.url) ?: return
        aiSummaryJob?.cancel()
        aiSummaryJob = viewModelScope.launch {
            val overview = engine.extractGoogleAiOverview()
            aiSummaryRepo.resolveSearchSummary(
                query = query,
                sourceUrl = tab.url,
                extractedOverview = overview,
                forceRefresh = true
            ).collect { _aiSummaryState.value = it }
        }
    }

    fun dismissAiSummary() {
        aiSummaryJob?.cancel()
        _aiSummaryState.value = AiSummaryState.Idle
    }

    fun openGoogleSearchSignIn() {
        val googleLoginUrl = "https://accounts.google.com/ServiceLogin?continue=https://www.google.com"
        loadUrlInActiveTab(googleLoginUrl)
    }

    fun openInExternalBrowser(context: Context, url: String) {
        val target = url.trim().ifBlank { "https://accounts.google.com/ServiceLogin?continue=https://www.google.com" }
        val result = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        if (result.isFailure) {
            showMessage("Tidak ada browser eksternal yang tersedia di perangkat ini.")
        }
    }

    fun dismissInlineBrowserAd() {
        dismissedAdTabs.add(_activeTabId.value)
        _browserAdVisible.value = false
    }

    // --- Proteksi Situs Judi (Level 1-3) ---
    private fun handleGamblingDecision(targetUrl: String, decision: GamblingDecision) {
        if (!decision.flagged) return
        val tabId = _activeTabId.value
        val host = decision.host
        if (decision.shouldBlock) {
            _tabs.value = _tabs.value.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        loading = false,
                        gamblingBlockedCount = tab.gamblingBlockedCount + 1,
                        blockedNavState = BlockedNavState(
                            url = targetUrl,
                            domain = host,
                            category = "Situs Judi",
                            rule = decision.rule,
                            reason = decision.reason
                        )
                    )
                } else tab
            }
            viewModelScope.launch {
                repository.logGamblingEvent(
                    domain = host,
                    url = targetUrl,
                    action = GamblingAction.BLOCKED_REDIRECT,
                    rule = decision.rule
                )
            }
        } else {
            val level = decision.level ?: return
            if (!repository.gamblingProtection.shouldShowWarningToday(host)) return
            _tabs.value = _tabs.value.map { tab ->
                if (tab.id == tabId) tab.copy(gamblingWarningDomain = host) else tab
            }
            _gamblingAlert.value = GamblingAlertState(
                url = targetUrl,
                domain = host,
                level = level,
                rule = decision.rule,
                reason = decision.reason
            )
            viewModelScope.launch {
                repository.markGamblingWarnedToday(host)
                repository.logGamblingEvent(
                    domain = host,
                    url = targetUrl,
                    action = GamblingAction.WARNED_DIRECT,
                    rule = decision.rule
                )
            }
        }
    }

    private suspend fun maybeScanPageForGambling(url: String) {
        if (!settings.value.gamblingProtectionEnabled) return
        val domain = UrlUtils.extractDomain(url)
        if (domain.isBlank() || !repository.gamblingProtection.shouldShowWarningToday(domain)) return
        val text = engine.extractPageTextForGamblingScan()
        val decision = repository.gamblingProtection.evaluatePageContent(url, text)
        if (decision.flagged) {
            handleGamblingDecision(url, decision)
        }
    }

    fun dismissBlockedNavBack() {
        val tabId = _activeTabId.value
        _tabs.value = _tabs.value.map {
            if (it.id == tabId) it.copy(blockedNavState = null) else it
        }
    }

    fun forceOpenBlockedDomain() {
        val tab = activeTab()
        val blocked = tab.blockedNavState ?: return
        repository.gamblingProtection.allowForSession(blocked.domain)
        viewModelScope.launch {
            repository.logGamblingEvent(
                domain = blocked.domain,
                url = blocked.url,
                action = GamblingAction.FORCE_OPENED,
                rule = blocked.rule
            )
        }
        _tabs.value = _tabs.value.map {
            if (it.id == tab.id) it.copy(blockedNavState = null) else it
        }
        engine.markDirectUserNavigation(blocked.url)
        loadUrlInActiveTab(blocked.url)
    }

    fun dismissGamblingWarning() {
        _gamblingAlert.value = null
    }

    fun returnHomeFromGamblingWarning() {
        _gamblingAlert.value = null
        returnToNewTab()
    }

    fun whitelistGamblingDomain(domain: String) {
        _gamblingAlert.value = null
        viewModelScope.launch {
            repository.setGamblingDomainWhitelisted(domain, true)
            _tabs.value = _tabs.value.map {
                if (it.gamblingWarningDomain.equals(domain, ignoreCase = true)) {
                    it.copy(gamblingWarningDomain = null)
                } else it
            }
            showMessage("$domain ditandai sebagai situs tepercaya.")
        }
    }

    fun removeGamblingWhitelistDomain(domain: String) {
        viewModelScope.launch {
            repository.setGamblingDomainWhitelisted(domain, false)
            showMessage("$domain dihapus dari whitelist situs tepercaya.")
        }
    }

    fun toggleGamblingProtection(enabled: Boolean) {
        viewModelScope.launch {
            repository.setGamblingProtectionEnabled(enabled)
            showMessage(if (enabled) "Proteksi situs judi aktif." else "Proteksi situs judi dinonaktifkan.")
        }
    }

    fun clearGamblingLogs() {
        viewModelScope.launch {
            repository.clearGamblingLog()
            showMessage("Log proteksi situs judi dibersihkan.")
        }
    }

    // --- Site Data & Cookie Manager (F-08, F-09, F-10) ---
    fun openSiteData() {
        val domain = UrlUtils.extractDomain(activeTab().url)
        if (domain.isBlank()) {
            showMessage("Buka situs web terlebih dahulu untuk memeriksa Site Data.")
            return
        }
        _pageMenuOpen.value = false
        _siteDataSheetOpen.value = true
        refreshSiteData(domain)
    }

    fun closeSiteData() {
        _siteDataSheetOpen.value = false
    }

    fun refreshSiteData(domain: String = UrlUtils.extractDomain(activeTab().url)) {
        if (domain.isBlank()) return
        viewModelScope.launch {
            _siteDataLoading.value = true
            _siteData.value = engine.siteData(domain)
            _siteDataLoading.value = false
        }
    }

    fun openCookiePasteSheet() {
        _cookiePasteSheetOpen.value = true
    }

    fun closeCookiePasteSheet() {
        _cookiePasteSheetOpen.value = false
    }

    fun saveOrUpdateCookie(domain: String, cookie: CookieItem) {
        viewModelScope.launch {
            val before = engine.cookiesFor(domain)
            saveUndoSnapshot(domain, before)
            val res = engine.setCookie(domain, cookie)
            if (res.isSuccess) {
                refreshSiteData(domain)
                showMessage("Cookie '${cookie.name}' diperbarui.")
            } else {
                showMessage("Gagal menyimpan cookie.")
            }
        }
    }

    fun deleteSingleCookie(domain: String, cookie: CookieItem) {
        viewModelScope.launch {
            val before = engine.cookiesFor(domain)
            saveUndoSnapshot(domain, before)
            engine.removeCookie(domain, cookie.name, cookie.path)
            refreshSiteData(domain)
            showMessage("Cookie '${cookie.name}' dihapus.")
        }
    }

    fun clearAllCookiesForDomain(domain: String) {
        viewModelScope.launch {
            val before = engine.cookiesFor(domain)
            saveUndoSnapshot(domain, before)
            engine.clearCookies(domain)
            refreshSiteData(domain)
            showMessage("Semua cookie $domain dihapus.")
        }
    }

    fun applyCookieDiff(
        domain: String,
        diff: CookieDiff,
        onComplete: (ApplyCookieResult) -> Unit
    ) {
        viewModelScope.launch {
            val before = engine.cookiesFor(domain)
            saveUndoSnapshot(domain, before)
            val (toWrite, toDelete) = CookieNormalizer.resolveCookiesToApply(diff)
            var success = 0
            var failed = 0
            for (c in toDelete) {
                val res = engine.removeCookie(domain, c.name, c.path)
                if (res.isFailure) failed += 1
            }
            for (c in toWrite) {
                val res = engine.setCookie(domain, c)
                if (res.isSuccess) success += 1 else failed += 1
            }
            // Baca ulang langsung dari WebView sesuai kriteria terima F-08 #5
            refreshSiteData(domain)
            onComplete(ApplyCookieResult(successCount = success, failedCount = failed))
            showMessage("Diterapkan: $success berhasil, $failed gagal.")
        }
    }

    private fun saveUndoSnapshot(domain: String, cookies: List<CookieItem>) {
        val snapshot = CookieUndoSnapshot(domain = domain, cookies = cookies)
        repository.cookieVault.saveUndoSnapshot(snapshot)
        _undoSnapshotAvailable.value = snapshot
    }

    fun undoLastCookieChange() {
        val snapshot = _undoSnapshotAvailable.value ?: repository.cookieVault.loadUndoSnapshot() ?: return
        viewModelScope.launch {
            engine.clearCookies(snapshot.domain)
            for (c in snapshot.cookies) {
                engine.setCookie(snapshot.domain, c)
            }
            repository.cookieVault.clearUndoSnapshot()
            _undoSnapshotAvailable.value = null
            refreshSiteData(snapshot.domain)
            showMessage("Perubahan cookie ${snapshot.domain} dibatalkan.")
        }
    }

    fun dismissUndoSnapshot() {
        _undoSnapshotAvailable.value = null
    }

    fun exportCookiesText(domain: String): String {
        val list = _siteData.value?.cookies.orEmpty()
        return CookieNormalizer.exportAsNetscapeText(domain, list)
    }

    fun deleteLocalStorageKey(domain: String, key: String) {
        viewModelScope.launch {
            engine.removeLocalStorageKey(key)
            refreshSiteData(domain)
            showMessage("Kunci '$key' dihapus.")
        }
    }

    fun clearAllSiteData(domain: String) {
        viewModelScope.launch {
            val before = engine.cookiesFor(domain)
            saveUndoSnapshot(domain, before)
            engine.clearSiteData(domain)
            refreshSiteData(domain)
            showMessage("Semua data situs $domain dibersihkan.")
        }
    }

    // --- Blocker (F-10) ---
    fun toggleDomainWhitelist(domain: String) {
        val clean = domain.lowercase().removePrefix("www.")
        val currentlyWhitelisted = clean in whitelistDomains.value
        viewModelScope.launch {
            repository.setDomainWhitelisted(clean, !currentlyWhitelisted)
            showMessage(
                if (!currentlyWhitelisted) "$clean dimasukkan ke whitelist." else "$clean kembali dilindungi."
            )
        }
    }

    fun toggleBlockRule(rule: BlockRule) {
        viewModelScope.launch { repository.toggleBlockRule(rule) }
    }

    fun addCustomBlockRule(pattern: String, category: BlockCategory) {
        if (pattern.trim().length < 3) {
            showMessage("Pola host minimal 3 karakter.")
            return
        }
        viewModelScope.launch {
            repository.addCustomBlockRule(pattern, category)
            showMessage("Aturan pemblokiran ditambahkan.")
        }
    }

    // --- Bookmarks (F-04) & History (F-05) ---
    fun bookmarkCurrentTab() {
        val tab = activeTab()
        if (tab.isNewTab) return
        viewModelScope.launch {
            repository.addBookmark(tab.url, tab.title)
            _pageMenuOpen.value = false
            showMessage("Bookmark disimpan.")
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun addFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.addFolder(name) }
    }

    fun importBookmarksHtml(html: String) {
        viewModelScope.launch {
            val summary = repository.importBookmarksHtml(html)
            _lastImportSummary.value = summary
            showMessage("Impor selesai: ${summary.addedCount} berhasil, ${summary.failedCount} gagal.")
        }
    }

    fun undoLastBookmarkImport() {
        val summary = _lastImportSummary.value ?: return
        viewModelScope.launch {
            repository.undoBookmarkImport(summary.addedIds)
            _lastImportSummary.value = null
            showMessage("Impor bookmark dibatalkan.")
        }
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun deleteHistoryForUrl(url: String) {
        viewModelScope.launch { repository.deleteHistoryForUrl(url) }
    }

    fun deleteHistoryPeriod(days: Int?) {
        viewModelScope.launch {
            repository.deleteHistoryPeriod(days)
            showMessage("Riwayat dibersihkan.")
        }
    }

    fun deleteDownload(id: String) {
        viewModelScope.launch { repository.deleteDownload(id) }
    }

    // --- Search Engines (F-03) ---
    fun openSearchEnginesSheet() {
        _searchEnginesSheetOpen.value = true
    }

    fun closeSearchEnginesSheet() {
        _searchEnginesSheetOpen.value = false
    }

    fun saveSearchEngine(engine: SearchEngine): Boolean {
        if (!UrlUtils.isValidEngineTemplate(engine.urlTemplate)) {
            showMessage("Template URL wajib diawali http/https dan memuat %s.")
            return false
        }
        viewModelScope.launch {
            repository.upsertSearchEngine(engine)
            showMessage("Mesin pencari '${engine.name}' disimpan.")
        }
        return true
    }

    fun deleteCustomSearchEngine(id: String) {
        viewModelScope.launch { repository.deleteCustomSearchEngine(id) }
    }

    fun setDefaultSearchEngine(engineId: String) {
        viewModelScope.launch {
            repository.setDefaultEngine(engineId)
            showMessage("Mesin pencari default diperbarui.")
        }
    }

    fun setSiteEngineOverride(domain: String, engineId: String?) {
        viewModelScope.launch {
            repository.setSiteEngineOverride(domain, engineId)
            showMessage("Override mesin pencari untuk $domain diperbarui.")
        }
    }

    // --- Appearance (F-07) ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setEffectiveDarkTheme(useDark: Boolean) {
        engine.applyTheme(webViews.values, useDark)
    }

    fun setFontScale(scale: Int) {
        viewModelScope.launch {
            repository.setFontScale(scale)
            webViews.values.forEach { engine.applyAppearance(it, settings.value.desktopMode, scale) }
        }
    }

    fun setDesktopMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDesktopMode(enabled)
            webViews.values.forEach { engine.applyAppearance(it, enabled, settings.value.fontScale) }
            showMessage(if (enabled) "Mode desktop aktif." else "Mode ponsel aktif.")
        }
    }

    fun setPerformanceMode(mode: PerformanceModePref) {
        viewModelScope.launch {
            repository.setPerformanceMode(mode.name)
            val updated = DevicePerformanceEngine.detectProfile(getApplication(), mode)
            applyPerformanceProfile(updated)
            showMessage("Mode performa: ${mode.label} (${updated.effectiveTier.label}).")
        }
    }

    fun refreshPerformanceProfile() {
        viewModelScope.launch {
            val prefName = settings.value.performanceMode
            val modePref = PerformanceModePref.entries.firstOrNull { it.name == prefName }
                ?: PerformanceModePref.AUTO
            val updated = DevicePerformanceEngine.detectProfile(getApplication(), modePref)
            applyPerformanceProfile(updated)
        }
    }

    fun runDeviceCalibration(
        showDialog: Boolean = true,
        modePrefOverride: PerformanceModePref? = null
    ) {
        viewModelScope.launch {
            if (showDialog) {
                _calibrationVisible.value = true
                _calibrationInProgress.value = true
                _calibrationStatus.value = "Mendeteksi chipset, RAM, dan refresh rate..."
            }
            val prefName = settings.value.performanceMode
            val modePref = modePrefOverride ?: PerformanceModePref.entries.firstOrNull { it.name == prefName }
                ?: PerformanceModePref.AUTO
            val detected = DevicePerformanceEngine.detectProfile(getApplication(), modePref)
            if (showDialog) {
                // Jeda singkat agar transisi pemeriksaan hardware terbaca halus & tidak berkedip
                delay(420L)
                _calibrationStatus.value = "Menyesuaikan WebView, animasi, & batas tab..."
                applyPerformanceProfile(detected)
                delay(480L)
                _calibrationStatus.value = "Siap — profil ${detected.effectiveTier.label} aktif."
                _calibrationInProgress.value = false
            } else {
                applyPerformanceProfile(detected)
            }
            repository.setHasCalibratedDevice(true)
        }
    }

    fun dismissCalibrationDialog() {
        _calibrationVisible.value = false
        _calibrationInProgress.value = false
    }

    private fun enqueueBlockedLog(log: BlockedLogItem) {
        pendingBlockedLogs.add(log)
        val queued = pendingBlockedCount.incrementAndGet()
        if (queued >= 12) {
            flushBlockedLogsNow()
            return
        }
        if (blockedFlushJob?.isActive == true) return
        blockedFlushJob = viewModelScope.launch {
            delay(700L)
            flushBlockedLogsNow()
        }
    }

    private fun flushBlockedLogsNow() {
        val batch = mutableListOf<BlockedLogItem>()
        while (true) {
            val item = pendingBlockedLogs.poll() ?: break
            batch.add(item)
        }
        pendingBlockedCount.set(0)
        if (batch.isEmpty()) return
        _sessionBlockedCount.value += batch.size
        viewModelScope.launch {
            repository.logBlockedRequestsBatch(batch)
        }
    }

    private fun applyPerformanceProfile(profile: DevicePerformanceProfile) {
        _performanceProfile.value = profile
        maxLiveWebViews = profile.maxLiveWebViews
        engine.updatePerformanceProfile(profile, webViews.values)
        evictOldestWebViews(keepTabId = _activeTabId.value)
    }

    // --- Page Actions & Tools ---
    fun togglePageMenu(open: Boolean) {
        _pageMenuOpen.value = open
    }

    fun toggleFindInPage(open: Boolean) {
        _findInPageVisible.value = open
        _pageMenuOpen.value = false
        if (!open) webViews[_activeTabId.value]?.clearMatches()
    }

    fun findInPage(query: String) {
        webViews[_activeTabId.value]?.findAllAsync(query)
    }

    fun findNextMatch(forward: Boolean) {
        webViews[_activeTabId.value]?.findNext(forward)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cb?.setPrimaryClip(ClipData.newPlainText(label, text))
        showMessage("$label disalin.")
    }

    fun shareCurrentPage(context: Context) {
        val tab = activeTab()
        if (tab.isNewTab) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, tab.title)
            putExtra(Intent.EXTRA_TEXT, tab.url)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan tautan"))
        _pageMenuOpen.value = false
    }

    fun printCurrentPage(context: Context) {
        val wv = webViews[_activeTabId.value] ?: return
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Nivora_${activeTab().title.take(24)}"
        val adapter = wv.createPrintDocumentAdapter(jobName)
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        _pageMenuOpen.value = false
    }

    // --- Firebase Sync Lifecycle (F-11) ---
    fun attachCloudSync(uid: String) {
        if (uid.isBlank() || FirebaseAvailability.currentUserOrNull()?.uid != uid) return
        activeSyncJob?.cancel()
        activeSyncJob = viewModelScope.launch {
            launch {
                try {
                    repository.syncRepository.observeBookmarks(uid).collect {
                        repository.mergeRemoteBookmarks(it)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _syncError.value = e.localizedMessage
                }
            }
            launch {
                try {
                    repository.syncRepository.observeFolders(uid).collect {
                        repository.mergeRemoteFolders(it)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _syncError.value = e.localizedMessage
                }
            }
            launch {
                try {
                    repository.syncRepository.observeHistory(uid).collect {
                        repository.mergeRemoteHistory(it)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _syncError.value = e.localizedMessage
                }
            }
            launch {
                try {
                    repository.syncRepository.observeBlockRules(uid).collect {
                        repository.mergeRemoteBlockRules(it)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _syncError.value = e.localizedMessage
                }
            }
        }
    }

    fun detachCloudSync() {
        activeSyncJob?.cancel()
        activeSyncJob = null
        partnerJob?.cancel()
        partnerJob = null
        _partnerItems.value = emptyList()
        _userRole.value = UserRole.USER
    }

    fun refreshUserRole() {
        val user = FirebaseAvailability.currentUserOrNull()
        val role = RoleHelper.resolveRole(user?.email, user?.isEmailVerified == true)
        _userRole.value = role
        observePartnerAndManagedAds(role)
    }

    private fun observePublicAds() {
        adsJob?.cancel()
        adsJob = viewModelScope.launch {
            try {
                adsPartnerRepo.observeActiveAds().collect { _activeAds.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _activeAds.value = emptyList()
            }
        }
    }

    private fun observePartnerAndManagedAds(role: UserRole) {
        partnerJob?.cancel()
        if (role == UserRole.USER) {
            _partnerItems.value = emptyList()
            _managedAds.value = emptyList()
            return
        }
        partnerJob = viewModelScope.launch {
            _partnerLoading.value = true
            _partnerError.value = null
            launch {
                try {
                    adsPartnerRepo.observePartnerContent(role).collect {
                        _partnerItems.value = it
                        _partnerLoading.value = false
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _partnerLoading.value = false
                    _partnerError.value = e.localizedMessage ?: "Gagal memuat konten partner."
                }
            }
            launch {
                try {
                    adsPartnerRepo.observeAllAds().collect { all ->
                        val uid = FirebaseAvailability.currentUserOrNull()?.uid.orEmpty()
                        _managedAds.value = if (role == UserRole.DEVELOPER) {
                            all
                        } else {
                            all.filter { it.ownerUid == uid }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Diabaikan agar UI tidak crash saat offline
                }
            }
        }
    }

    fun saveAdPlacement(
        existingId: String?,
        title: String,
        description: String,
        targetUrl: String,
        imageUrl: String?,
        size: AdSize,
        placement: AdPlacement = AdPlacement.HOME,
        enabled: Boolean,
        onDone: (Boolean, String) -> Unit
    ) {
        val user = FirebaseAvailability.currentUserOrNull()
        val uid = user?.uid.orEmpty()
        val role = _userRole.value
        viewModelScope.launch {
            val res = adsPartnerRepo.saveAd(
                existingId = existingId,
                title = title,
                description = description,
                targetUrl = targetUrl,
                imageUrl = imageUrl,
                requestedSize = size,
                placement = placement,
                enabled = enabled,
                ownerUid = uid,
                role = role
            )
            if (res.isSuccess) {
                showMessage("Iklan berhasil disimpan.")
                onDone(true, "Iklan berhasil disimpan.")
            } else {
                val msg = res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan iklan."
                showMessage(msg)
                onDone(false, msg)
            }
        }
    }

    fun deleteAdPlacement(adId: String) {
        viewModelScope.launch {
            val res = adsPartnerRepo.deleteAd(adId)
            showMessage(if (res.isSuccess) "Iklan dihapus." else "Gagal menghapus iklan.")
        }
    }

    fun createPartnerContentItem(
        title: String,
        body: String,
        category: String,
        linkUrl: String?,
        tier: UserRole,
        onDone: (Boolean, String) -> Unit
    ) {
        val author = FirebaseAvailability.currentUserOrNull()?.displayName ?: RoleHelper.DEVELOPER_NAME
        viewModelScope.launch {
            val res = adsPartnerRepo.savePartnerContent(
                title = title,
                body = body,
                category = category,
                linkUrl = linkUrl,
                tier = tier,
                authorName = author
            )
            if (res.isSuccess) {
                showMessage("Konten terkunci ditambahkan.")
                onDone(true, "Berhasil ditambahkan.")
            } else {
                val msg = res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan konten."
                showMessage(msg)
                onDone(false, msg)
            }
        }
    }

    fun deletePartnerContentItem(docId: String) {
        viewModelScope.launch {
            val res = adsPartnerRepo.deletePartnerContent(docId)
            showMessage(if (res.isSuccess) "Konten dihapus." else "Gagal menghapus konten.")
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            _syncInProgress.value = true
            _syncError.value = null
            val res = repository.syncAllNow()
            _syncInProgress.value = false
            if (res.isSuccess) {
                showMessage("Sinkronisasi selesai.")
            } else {
                _syncError.value = res.exceptionOrNull()?.localizedMessage ?: "Sinkronisasi gagal."
                showMessage("Sinkronisasi gagal. Coba lagi nanti.")
            }
        }
    }

    fun clearLocalDataOnSignOut() {
        viewModelScope.launch {
            repository.clearLocalSyncedData()
        }
    }

    // --- Update Checker (F-12) ---
    fun checkForUpdatesIfDue(force: Boolean = true) {
        viewModelScope.launch {
            val last = settings.first().lastUpdateCheckAt ?: 0L
            val now = System.currentTimeMillis()
            if (!force && (now - last) < TWENTY_FOUR_HOURS_MS) return@launch
            _updateChecking.value = true
            val res = releaseChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
            _updateChecking.value = false
            repository.setLastUpdateCheckAt(now)
            res.onSuccess { info ->
                _updateInfo.value = info
                if (force && !info.hasUpdate) {
                    showMessage("Nivora sudah versi terbaru (${BuildConfig.VERSION_NAME}).")
                }
            }.onFailure {
                if (force) {
                    showMessage("Tidak dapat memeriksa pembaruan saat ini.")
                }
            }
        }
    }

    fun downloadUpdateApk(context: Context, info: UpdateReleaseInfo) {
        val url = info.apkDownloadUrl ?: info.releaseUrl
        if (url.isBlank()) return
        val id = releaseChecker.enqueueApkDownload(context, url, info.latestVersion)
        showMessage(
            if (id != null) "Mengunduh Nivora v${info.latestVersion}" else "Gagal memulai unduhan APK."
        )
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    private fun newTabId(): String = "tab_${UUID.randomUUID().toString().replace("-", "").take(10)}"

    override fun onCleared() {
        super.onCleared()
        blockedFlushJob?.cancel()
        activeSyncJob?.cancel()
        adsJob?.cancel()
        partnerJob?.cancel()
        suggestionJob?.cancel()
        aiSummaryJob?.cancel()
        webViews.values.forEach { destroyWebViewSafely(it) }
        webViews.clear()
        liveWebViewOrder.clear()
    }
}
