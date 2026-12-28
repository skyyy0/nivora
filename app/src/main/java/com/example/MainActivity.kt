package com.example

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.LocalNivoraConfig
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.design.NivoraTheme
import com.example.core.model.AdPlacement
import com.example.core.model.AppDestination
import com.example.core.model.ThemeMode
import com.example.core.util.UrlUtils
import com.example.data.remote.FirebaseAvailability
import com.example.data.remote.configureAppCheck
import com.example.feature.browser.BrowserViewModel
import com.example.feature.browser.BrowserWebViewScreen
import com.example.feature.browser.NewTabScreen
import com.example.feature.browser.TabSwitcherScreen
import com.example.feature.downloads.DownloadsScreen
import com.example.feature.library.BookmarksScreen
import com.example.feature.library.HistoryScreen
import com.example.feature.partner.PartnerHubScreen
import com.example.feature.privacy.BlockerScreen
import com.example.feature.privacy.CookiePasteSheet
import com.example.feature.privacy.SiteDataSheet
import com.example.feature.search.OmniboxOverlay
import com.example.feature.search.SearchEnginesSheet
import com.example.feature.settings.DeviceCalibrationDialog
import com.example.feature.settings.SettingsScreen
import com.example.core.perf.PerformanceTier
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity() {

    private val vm: BrowserViewModel by viewModels()
    private var pendingDeepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Wajib: Konfigurasi App Check dengan launch Intent sebelum UI/ViewModel/Firebase berjalan
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        pendingDeepLink = extractDeepLink(intent)

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val perfProfile by vm.performanceProfile.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(pendingDeepLink) {
                val url = pendingDeepLink
                if (!url.isNullOrBlank()) {
                    vm.openNewTab(url)
                    pendingDeepLink = null
                }
            }

            LaunchedEffect(perfProfile.effectiveTier, perfProfile.specs.powerSaveActive, perfProfile.specs.thermalThrottled) {
                val allowHighRefresh = perfProfile.effectiveTier != PerformanceTier.LOW &&
                    !perfProfile.specs.powerSaveActive &&
                    !perfProfile.specs.thermalThrottled
                applyHighRefreshRatePreference(allowHighRefresh)
            }

            LaunchedEffect(useDark) {
                vm.setEffectiveDarkTheme(useDark)
            }

            NivoraTheme(
                darkTheme = useDark,
                enableGlassBlur = perfProfile.enableGlassBlur,
                useHeavyShadows = perfProfile.useHeavyShadows,
                useScaleTransitions = perfProfile.useScaleTransitions,
                compactCardDraw = perfProfile.compactCardDraw,
                transitionDurationMs = perfProfile.transitionDurationMs,
                refreshRateHz = perfProfile.specs.maxRefreshRateHz
            ) {
                NivoraAppRoot(vm = vm, useDark = useDark)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.refreshPerformanceProfile()
        vm.resumeActiveWebView()
    }

    override fun onStop() {
        super.onStop()
        vm.pauseAllWebViews()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            vm.trimWebViewMemory(aggressive = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink = extractDeepLink(intent)
    }

    private fun applyHighRefreshRatePreference(allowHighRefresh: Boolean) {
        runCatching {
            val dm = getSystemService(DisplayManager::class.java)
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
            val lp = window.attributes
            if (!allowHighRefresh) {
                if (lp.preferredDisplayModeId != 0 || lp.preferredRefreshRate != 0f) {
                    lp.preferredDisplayModeId = 0
                    lp.preferredRefreshRate = 0f
                    window.attributes = lp
                }
                return
            }
            val activeMode = display.mode
            val bestMode = display.supportedModes
                .filter { activeMode == null || (it.physicalWidth == activeMode.physicalWidth && it.physicalHeight == activeMode.physicalHeight) }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.refreshRate > 60f) {
                if (lp.preferredDisplayModeId != bestMode.modeId || lp.preferredRefreshRate != bestMode.refreshRate) {
                    lp.preferredDisplayModeId = bestMode.modeId
                    lp.preferredRefreshRate = bestMode.refreshRate
                    window.attributes = lp
                }
            }
        }
    }

    private fun extractDeepLink(intent: Intent?): String? {
        val data = intent?.dataString ?: return null
        return if (data.startsWith("http://") || data.startsWith("https://")) data else null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NivoraAppRoot(vm: BrowserViewModel, useDark: Boolean) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val tabs by vm.tabs.collectAsStateWithLifecycle()
    val activeTabId by vm.activeTabId.collectAsStateWithLifecycle()
    val closedTabs by vm.closedTabs.collectAsStateWithLifecycle()
    val destination by vm.destination.collectAsStateWithLifecycle()
    val searchEngines by vm.searchEngines.collectAsStateWithLifecycle()
    val omniboxVisible by vm.omniboxVisible.collectAsStateWithLifecycle()
    val siteDataOpen by vm.siteDataSheetOpen.collectAsStateWithLifecycle()
    val cookiePasteOpen by vm.cookiePasteSheetOpen.collectAsStateWithLifecycle()
    val pageMenuOpen by vm.pageMenuOpen.collectAsStateWithLifecycle()
    val searchEnginesOpen by vm.searchEnginesSheetOpen.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()
    val userRole by vm.userRole.collectAsStateWithLifecycle()
    val perfProfile by vm.performanceProfile.collectAsStateWithLifecycle()
    val calibrationVisible by vm.calibrationVisible.collectAsStateWithLifecycle()
    val calibrationInProgress by vm.calibrationInProgress.collectAsStateWithLifecycle()
    val calibrationStatus by vm.calibrationStatus.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentUser by remember { mutableStateOf(FirebaseAvailability.currentUserOrNull()) }

    // Izin notifikasi opsional untuk progres unduhan pada Android 13+
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Auth state listener strictly gating Firestore sync (aman saat FirebaseApp tidak diinisialisasi)
    DisposableEffect(Unit) {
        val authInstance = FirebaseAvailability.authOrNull()
        if (authInstance != null) {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                val user = auth.currentUser
                currentUser = user
                vm.refreshUserRole()
                val uid = user?.uid
                if (!uid.isNullOrBlank()) {
                    vm.attachCloudSync(uid)
                } else {
                    vm.detachCloudSync()
                }
            }
            authInstance.addAuthStateListener(listener)
            onDispose { authInstance.removeAuthStateListener(listener) }
        } else {
            currentUser = null
            vm.refreshUserRole()
            vm.detachCloudSync()
            onDispose { }
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val activeDomain = remember(activeTab.url) { UrlUtils.extractDomain(activeTab.url) }

    LaunchedEffect(destination, activeTab.isNewTab) {
        if (destination == AppDestination.BROWSER && !activeTab.isNewTab) {
            vm.resumeActiveWebView()
        } else {
            vm.pauseAllWebViews()
        }
    }

    if (destination == AppDestination.BROWSER && !activeTab.isNewTab) {
        BackHandler {
            vm.goBack()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val visualConfig = LocalNivoraConfig.current
        val animDuration = visualConfig.transitionDurationMs
        val useScale = visualConfig.useScaleTransitions
        val emphasizedDecel = remember { CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f) }
        val emphasizedAccel = remember { CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f) }
        AnimatedContent(
            targetState = destination,
            modifier = Modifier.graphicsLayer {},
            transitionSpec = {
                val enteringTabSwitcher = targetState == AppDestination.TAB_SWITCHER
                val leavingTabSwitcher = initialState == AppDestination.TAB_SWITCHER
                val goingBackToBrowser = targetState == AppDestination.BROWSER && initialState != AppDestination.BROWSER

                val transform = when {
                    enteringTabSwitcher -> {
                        val enter = if (useScale) {
                            fadeIn(tween(animDuration, easing = emphasizedDecel)) +
                                scaleIn(
                                    initialScale = 0.95f,
                                    animationSpec = tween(animDuration + 30, easing = emphasizedDecel)
                                )
                        } else {
                            fadeIn(tween(animDuration, easing = emphasizedDecel))
                        }
                        val exit = fadeOut(tween((animDuration * 0.75f).toInt(), easing = emphasizedAccel))
                        enter togetherWith exit
                    }
                    leavingTabSwitcher && targetState == AppDestination.BROWSER -> {
                        val enter = if (useScale) {
                            fadeIn(tween(animDuration, easing = emphasizedDecel)) +
                                scaleIn(
                                    initialScale = 1.025f,
                                    animationSpec = tween(animDuration + 20, easing = emphasizedDecel)
                                )
                        } else {
                            fadeIn(tween(animDuration, easing = emphasizedDecel))
                        }
                        val exit = fadeOut(tween((animDuration * 0.7f).toInt(), easing = emphasizedAccel))
                        enter togetherWith exit
                    }
                    goingBackToBrowser -> {
                        (slideInHorizontally(
                            animationSpec = tween(animDuration + 30, easing = emphasizedDecel),
                            initialOffsetX = { fullWidth -> -(fullWidth * 0.10f).toInt() }
                        ) + fadeIn(tween(animDuration, easing = emphasizedDecel))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(animDuration, easing = emphasizedAccel),
                                targetOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() }
                            ) + fadeOut(tween((animDuration * 0.75f).toInt(), easing = emphasizedAccel)))
                    }
                    else -> {
                        (slideInHorizontally(
                            animationSpec = tween(animDuration + 40, easing = emphasizedDecel),
                            initialOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() }
                        ) + fadeIn(tween(animDuration, easing = emphasizedDecel))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(animDuration, easing = emphasizedAccel),
                                targetOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() }
                            ) + fadeOut(tween((animDuration * 0.7f).toInt(), easing = emphasizedAccel)))
                    }
                }
                transform.using(SizeTransform(clip = false))
            },
            label = "screen_transition"
        ) { currentDestination ->
            when (currentDestination) {
            AppDestination.BROWSER -> {
                if (activeTab.isNewTab) {
                    val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
                    val blockedCountWeek by vm.blockedCountWeek.collectAsStateWithLifecycle()
                    val activeAds by vm.activeAds.collectAsStateWithLifecycle()
                    NewTabScreen(
                        tabCount = tabs.size,
                        blockedCountWeek = blockedCountWeek,
                        gamblingProtectionEnabled = settings.gamblingProtectionEnabled,
                        bookmarks = bookmarks,
                        activeAds = activeAds,
                        currentUser = currentUser,
                        userRole = userRole,
                        onOmniboxClick = vm::openOmnibox,
                        onTabsClick = { vm.navigateTo(AppDestination.TAB_SWITCHER) },
                        onBookmarksClick = { vm.navigateTo(AppDestination.BOOKMARKS) },
                        onHistoryClick = { vm.navigateTo(AppDestination.HISTORY) },
                        onDownloadsClick = { vm.navigateTo(AppDestination.DOWNLOADS) },
                        onBlockerClick = { vm.navigateTo(AppDestination.BLOCKER) },
                        onPartnerHubClick = { vm.navigateTo(AppDestination.PARTNER_HUB) },
                        onSearchEnginesClick = vm::openSearchEnginesSheet,
                        onSettingsClick = { vm.navigateTo(AppDestination.SETTINGS) },
                        onOpenGoogleSearchLogin = vm::openGoogleSearchSignIn,
                        onAuthChanged = {
                            currentUser = FirebaseAvailability.currentUserOrNull()
                            vm.refreshUserRole()
                        },
                        onShowMessage = vm::showMessage,
                        onOpenUrl = vm::loadUrlInActiveTab
                    )
                } else {
                    val blockedLog by vm.blockedLog.collectAsStateWithLifecycle()
                    val blockedCountForDomain = remember(blockedLog, activeDomain) {
                        blockedLog.count { it.pageDomain.equals(activeDomain, ignoreCase = true) }
                    }
                    val addressBarVisible by vm.addressBarVisible.collectAsStateWithLifecycle()
                    val findInPageVisible by vm.findInPageVisible.collectAsStateWithLifecycle()
                    val aiSummaryState by vm.aiSummaryState.collectAsStateWithLifecycle()
                    val gamblingAlert by vm.gamblingAlert.collectAsStateWithLifecycle()
                    val activeAds by vm.activeAds.collectAsStateWithLifecycle()
                    val browserAdVisible by vm.browserAdVisible.collectAsStateWithLifecycle()
                    val inlineAd = remember(activeAds) {
                        activeAds.firstOrNull {
                            it.placement == AdPlacement.BROWSER || it.placement == AdPlacement.BOTH
                        }
                    }
                    BrowserWebViewScreen(
                        tab = activeTab,
                        tabCount = tabs.size,
                        blockedCountForDomain = blockedCountForDomain,
                        addressBarVisible = addressBarVisible,
                        findInPageVisible = findInPageVisible,
                        aiSummaryState = aiSummaryState,
                        gamblingAlert = gamblingAlert,
                        useDark = useDark,
                        inlineAd = inlineAd,
                        inlineAdVisible = browserAdVisible,
                        provideWebView = vm::getOrCreateWebView,
                        onBack = { vm.goBack() },
                        onForward = vm::goForward,
                        onTabsClick = { vm.navigateTo(AppDestination.TAB_SWITCHER) },
                        onNewTabClick = { vm.openNewTab() },
                        onMenuClick = { vm.togglePageMenu(true) },
                        onShieldClick = vm::openSiteData,
                        onAddressClick = vm::openOmnibox,
                        onReload = vm::reloadActiveTab,
                        onGoHome = vm::returnToNewTab,
                        onCopyError = { err -> vm.copyToClipboard(context, "Pesan error", err) },
                        onFindQueryChange = vm::findInPage,
                        onFindNext = vm::findNextMatch,
                        onCloseFind = { vm.toggleFindInPage(false) },
                        onRefreshAiSummary = vm::refreshAiSummary,
                        onDismissAiSummary = vm::dismissAiSummary,
                        onOpenAiSource = vm::loadUrlInActiveTab,
                        onCopyAiSummary = { text -> vm.copyToClipboard(context, "Ringkasan", text) },
                        onDismissInlineAd = vm::dismissInlineBrowserAd,
                        onOpenInlineAd = vm::loadUrlInActiveTab,
                        onDismissBlockedNav = vm::dismissBlockedNavBack,
                        onForceOpenBlockedNav = vm::forceOpenBlockedDomain,
                        onDismissGamblingWarning = vm::dismissGamblingWarning,
                        onHomeFromGamblingWarning = vm::returnHomeFromGamblingWarning,
                        onWhitelistGamblingDomain = vm::whitelistGamblingDomain
                    )
                }
            }

            AppDestination.TAB_SWITCHER -> {
                val closedTabs by vm.closedTabs.collectAsStateWithLifecycle()
                TabSwitcherScreen(
                    tabs = tabs,
                    activeTabId = activeTabId,
                    hasClosedTab = closedTabs.isNotEmpty(),
                    onSelectTab = vm::selectTab,
                    onCloseTab = vm::closeTab,
                    onNewTab = { vm.openNewTab() },
                    onReopenClosedTab = vm::reopenLastClosedTab,
                    onOmniboxClick = vm::openOmnibox,
                    onBack = { vm.navigateTo(AppDestination.BROWSER) },
                    onSettingsClick = { vm.navigateTo(AppDestination.SETTINGS) }
                )
            }

            AppDestination.BOOKMARKS -> {
                val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
                val folders by vm.folders.collectAsStateWithLifecycle()
                val lastImportSummary by vm.lastImportSummary.collectAsStateWithLifecycle()
                BookmarksScreen(
                    bookmarks = bookmarks,
                    folders = folders,
                    lastImportSummary = lastImportSummary,
                    onOpenUrl = { url -> vm.loadUrlInActiveTab(url) },
                    onDeleteBookmark = vm::deleteBookmark,
                    onAddFolder = vm::addFolder,
                    onImportHtml = vm::importBookmarksHtml,
                    onUndoImport = vm::undoLastBookmarkImport,
                    onBack = { vm.navigateTo(AppDestination.BROWSER) }
                )
            }

            AppDestination.HISTORY -> {
                val history by vm.history.collectAsStateWithLifecycle()
                HistoryScreen(
                    history = history,
                    onOpenUrl = { url -> vm.loadUrlInActiveTab(url) },
                    onDeleteItem = vm::deleteHistoryItem,
                    onDeletePeriod = vm::deleteHistoryPeriod,
                    onBack = { vm.navigateTo(AppDestination.BROWSER) }
                )
            }

            AppDestination.DOWNLOADS -> {
                val downloads by vm.downloads.collectAsStateWithLifecycle()
                DownloadsScreen(
                    downloads = downloads,
                    onDeleteDownload = vm::deleteDownload,
                    onOpenInBrowser = { url -> vm.loadUrlInActiveTab(url) },
                    onBack = { vm.navigateTo(AppDestination.BROWSER) }
                )
            }

            AppDestination.BLOCKER -> {
                val blockedCount24h by vm.blockedCount24h.collectAsStateWithLifecycle()
                val sessionBlockedCount by vm.sessionBlockedCount.collectAsStateWithLifecycle()
                val blockRules by vm.blockRules.collectAsStateWithLifecycle()
                val blockedLog by vm.blockedLog.collectAsStateWithLifecycle()
                val whitelist by vm.whitelistDomains.collectAsStateWithLifecycle()
                BlockerScreen(
                    blockedCount24h = blockedCount24h,
                    sessionBlockedCount = sessionBlockedCount,
                    rules = blockRules,
                    logs = blockedLog,
                    whitelistedDomains = whitelist,
                    onToggleRule = vm::toggleBlockRule,
                    onAddRule = vm::addCustomBlockRule,
                    onToggleWhitelist = vm::toggleDomainWhitelist,
                    onBack = { vm.navigateTo(AppDestination.BROWSER) }
                )
            }

            AppDestination.PARTNER_HUB -> {
                val partnerItems by vm.partnerItems.collectAsStateWithLifecycle()
                val managedAds by vm.managedAds.collectAsStateWithLifecycle()
                val partnerLoading by vm.partnerLoading.collectAsStateWithLifecycle()
                val partnerError by vm.partnerError.collectAsStateWithLifecycle()
                PartnerHubScreen(
                    role = userRole,
                    currentEmail = currentUser?.email,
                    partnerItems = partnerItems,
                    managedAds = managedAds,
                    loading = partnerLoading,
                    errorMessage = partnerError,
                    onSaveAd = vm::saveAdPlacement,
                    onDeleteAd = vm::deleteAdPlacement,
                    onCreatePartnerContent = vm::createPartnerContentItem,
                    onDeletePartnerContent = vm::deletePartnerContentItem,
                    onOpenUrl = vm::loadUrlInActiveTab,
                    onOpenSettingsForLogin = { vm.navigateTo(AppDestination.SETTINGS) },
                    onBack = { vm.navigateTo(AppDestination.BROWSER) }
                )
            }

            AppDestination.SETTINGS -> {
                val gamblingWhitelist by vm.gamblingWhitelist.collectAsStateWithLifecycle()
                val gamblingLog by vm.gamblingLog.collectAsStateWithLifecycle()
                val syncInProgress by vm.syncInProgress.collectAsStateWithLifecycle()
                val syncError by vm.syncError.collectAsStateWithLifecycle()
                val updateInfo by vm.updateInfo.collectAsStateWithLifecycle()
                val updateChecking by vm.updateChecking.collectAsStateWithLifecycle()
                SettingsScreen(
                    settings = settings,
                    perfProfile = perfProfile,
                    currentUser = currentUser,
                    userRole = userRole,
                    gamblingWhitelist = gamblingWhitelist,
                    gamblingLogs = gamblingLog,
                    syncInProgress = syncInProgress,
                    syncError = syncError,
                    updateInfo = updateInfo,
                    updateChecking = updateChecking,
                    onSetThemeMode = vm::setThemeMode,
                    onSetFontScale = vm::setFontScale,
                    onSetDesktopMode = vm::setDesktopMode,
                    onSetPerformanceMode = vm::setPerformanceMode,
                    onRunCalibration = { vm.runDeviceCalibration(showDialog = true) },
                    onToggleGamblingProtection = vm::toggleGamblingProtection,
                    onRemoveGamblingWhitelist = vm::removeGamblingWhitelistDomain,
                    onClearGamblingLogs = vm::clearGamblingLogs,
                    onOpenSearchEngines = vm::openSearchEnginesSheet,
                    onOpenBlocker = { vm.navigateTo(AppDestination.BLOCKER) },
                    onOpenPartnerHub = { vm.navigateTo(AppDestination.PARTNER_HUB) },
                    onOpenBookmarks = { vm.navigateTo(AppDestination.BOOKMARKS) },
                    onOpenHistory = { vm.navigateTo(AppDestination.HISTORY) },
                    onOpenDownloads = { vm.navigateTo(AppDestination.DOWNLOADS) },
                    onOpenUrl = vm::loadUrlInActiveTab,
                    onOpenGoogleSearchLogin = vm::openGoogleSearchSignIn,
                    onOpenInExternalBrowser = { url -> vm.openInExternalBrowser(context, url) },
                    onSyncNow = vm::triggerManualSync,
                    onBeforeSignOut = { vm.detachCloudSync() },
                    onClearLocalOnSignOut = vm::clearLocalDataOnSignOut,
                    onAuthChanged = {
                        currentUser = FirebaseAvailability.currentUserOrNull()
                        vm.refreshUserRole()
                    },
                    onCheckUpdates = { vm.checkForUpdatesIfDue(force = true) },
                    onDownloadUpdate = { info -> vm.downloadUpdateApk(context, info) },
                    onShowMessage = vm::showMessage,
                    onBack = { vm.navigateTo(AppDestination.BROWSER) }
                )
            }
            }
        }

        AnimatedVisibility(
            visible = omniboxVisible,
            enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(240, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)),
                    initialOffsetY = { -it / 10 }
                ),
            exit = fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                slideOutVertically(
                    animationSpec = tween(180, easing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)),
                    targetOffsetY = { -it / 12 }
                )
        ) {
            val omniboxQuery by vm.omniboxQuery.collectAsStateWithLifecycle()
            val suggestions by vm.suggestions.collectAsStateWithLifecycle()
            OmniboxOverlay(
                query = omniboxQuery,
                activeEngine = vm.activeSearchEngine(),
                engines = searchEngines,
                suggestions = suggestions,
                onQueryChange = vm::onOmniboxQueryChanged,
                onSubmit = vm::loadUrlInActiveTab,
                onSelectEngine = { engine ->
                    if (activeDomain.isNotBlank()) {
                        vm.setSiteEngineOverride(activeDomain, engine.id)
                    } else {
                        vm.setDefaultSearchEngine(engine.id)
                    }
                },
                onManageEngines = vm::openSearchEnginesSheet,
                onClose = vm::closeOmnibox
            )
        }

        if (siteDataOpen) {
            val siteData by vm.siteData.collectAsStateWithLifecycle()
            val siteDataLoading by vm.siteDataLoading.collectAsStateWithLifecycle()
            val blockedLog by vm.blockedLog.collectAsStateWithLifecycle()
            val gamblingLog by vm.gamblingLog.collectAsStateWithLifecycle()
            val whitelist by vm.whitelistDomains.collectAsStateWithLifecycle()
            val undoSnapshot by vm.undoSnapshotAvailable.collectAsStateWithLifecycle()
            val blockedForDomain = remember(blockedLog, activeDomain) {
                blockedLog.filter { it.pageDomain.equals(activeDomain, ignoreCase = true) }
            }
            val gamblingForDomain = remember(gamblingLog, activeDomain) {
                gamblingLog.filter { it.domain.equals(activeDomain, ignoreCase = true) }
            }
            SiteDataSheet(
                domain = activeDomain,
                snapshot = siteData,
                loading = siteDataLoading,
                blockedLogsForDomain = blockedForDomain,
                gamblingLogsForDomain = gamblingForDomain,
                isWhitelisted = activeDomain in whitelist,
                undoSnapshot = undoSnapshot,
                onRefresh = { vm.refreshSiteData(activeDomain) },
                onOpenPasteSheet = vm::openCookiePasteSheet,
                onUpdateCookie = { c -> vm.saveOrUpdateCookie(activeDomain, c) },
                onDeleteCookie = { c -> vm.deleteSingleCookie(activeDomain, c) },
                onClearCookies = { vm.clearAllCookiesForDomain(activeDomain) },
                onDeleteStorageKey = { key -> vm.deleteLocalStorageKey(activeDomain, key) },
                onClearAllSiteData = { vm.clearAllSiteData(activeDomain) },
                onToggleWhitelist = { vm.toggleDomainWhitelist(activeDomain) },
                onUndo = vm::undoLastCookieChange,
                onExportText = { vm.exportCookiesText(activeDomain) },
                onDismiss = vm::closeSiteData
            )
        }

        if (cookiePasteOpen) {
            val siteData by vm.siteData.collectAsStateWithLifecycle()
            CookiePasteSheet(
                domain = activeDomain,
                existingCookies = siteData?.cookies.orEmpty(),
                onApplyDiff = { diff, done -> vm.applyCookieDiff(activeDomain, diff, done) },
                onDismiss = vm::closeCookiePasteSheet
            )
        }

        if (searchEnginesOpen) {
            SearchEnginesSheet(
                engines = searchEngines,
                defaultEngineId = settings.defaultEngineId,
                onSetDefault = vm::setDefaultSearchEngine,
                onSaveEngine = vm::saveSearchEngine,
                onDeleteEngine = vm::deleteCustomSearchEngine,
                onDismiss = vm::closeSearchEnginesSheet
            )
        }

        if (pageMenuOpen) {
            ModalBottomSheet(
                onDismissRequest = { vm.togglePageMenu(false) },
                shape = RoundedCornerShape(topStart = NivoraRadius.Sheet, topEnd = NivoraRadius.Sheet)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NivoraSpacing.Lg)
                        .padding(bottom = NivoraSpacing.Xxl)
                ) {
                    Text("Menu Halaman", style = MaterialTheme.typography.titleLarge)
                    MenuSheetRow(Icons.Rounded.Shield, "Site Data & Cookie ($activeDomain)") {
                        vm.openSiteData()
                    }
                    MenuSheetRow(Icons.Rounded.Refresh, "Muat ulang") {
                        vm.togglePageMenu(false)
                        vm.reloadActiveTab()
                    }
                    MenuSheetRow(Icons.Rounded.BookmarkAdd, "Simpan ke Bookmark") {
                        vm.bookmarkCurrentTab()
                    }
                    MenuSheetRow(Icons.Rounded.FindInPage, "Cari di halaman") {
                        vm.toggleFindInPage(true)
                    }
                    MenuSheetRow(Icons.Rounded.ContentCopy, "Salin tautan") {
                        vm.copyToClipboard(context, "Tautan", activeTab.url)
                        vm.togglePageMenu(false)
                    }
                    MenuSheetRow(Icons.Rounded.Share, "Bagikan") {
                        vm.shareCurrentPage(context)
                    }
                    MenuSheetRow(Icons.Rounded.Print, "Cetak ke PDF") {
                        vm.printCurrentPage(context)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = NivoraSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.DesktopWindows, contentDescription = null)
                        Spacer(modifier = Modifier.width(NivoraSpacing.Md))
                        Text("Mode Desktop", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = settings.desktopMode, onCheckedChange = vm::setDesktopMode)
                    }
                    MenuSheetRow(Icons.Rounded.BookmarkBorder, "Bookmark") {
                        vm.navigateTo(AppDestination.BOOKMARKS)
                    }
                    MenuSheetRow(Icons.Rounded.History, "Riwayat") {
                        vm.navigateTo(AppDestination.HISTORY)
                    }
                    MenuSheetRow(Icons.Rounded.Download, "Unduhan") {
                        vm.navigateTo(AppDestination.DOWNLOADS)
                    }
                    MenuSheetRow(Icons.Rounded.Settings, "Pengaturan") {
                        vm.navigateTo(AppDestination.SETTINGS)
                    }
                }
            }
        }

        if (calibrationVisible) {
            DeviceCalibrationDialog(
                profile = perfProfile,
                inProgress = calibrationInProgress,
                statusLabel = calibrationStatus,
                onContinue = vm::dismissCalibrationDialog
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 128.dp, start = NivoraSpacing.Lg, end = NivoraSpacing.Lg)
        )
    }
}

@Composable
private fun MenuSheetRow(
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
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
