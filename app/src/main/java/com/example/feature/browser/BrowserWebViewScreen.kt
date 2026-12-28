package com.example.feature.browser

import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.core.design.FloatingCompactAddressBar
import com.example.core.design.FloatingGlassBottomBar
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.AdItem
import com.example.core.model.BlockedNavState
import com.example.core.model.GamblingAlertState
import com.example.core.model.TabState
import com.example.core.model.UserRole
import com.example.core.util.UrlUtils
import com.example.data.remote.AiSummaryState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Layar konten web solid dengan address bar glass ringkas, proteksi situs judi, dan ringkasan web gratis. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserWebViewScreen(
    tab: TabState,
    tabCount: Int,
    blockedCountForDomain: Int,
    addressBarVisible: Boolean,
    findInPageVisible: Boolean,
    aiSummaryState: AiSummaryState,
    gamblingAlert: GamblingAlertState?,
    useDark: Boolean = false,
    inlineAd: AdItem? = null,
    inlineAdVisible: Boolean = false,
    provideWebView: (String) -> WebView,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onTabsClick: () -> Unit,
    onNewTabClick: () -> Unit,
    onMenuClick: () -> Unit,
    onShieldClick: () -> Unit,
    onAddressClick: () -> Unit,
    onReload: () -> Unit,
    onGoHome: () -> Unit,
    onCopyError: (String) -> Unit,
    onFindQueryChange: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onCloseFind: () -> Unit,
    onRefreshAiSummary: () -> Unit,
    onDismissAiSummary: () -> Unit,
    onOpenAiSource: (String) -> Unit,
    onCopyAiSummary: (String) -> Unit,
    onDismissInlineAd: () -> Unit = {},
    onOpenInlineAd: (String) -> Unit = {},
    onDismissBlockedNav: () -> Unit,
    onForceOpenBlockedNav: () -> Unit,
    onDismissGamblingWarning: () -> Unit,
    onHomeFromGamblingWarning: () -> Unit,
    onWhitelistGamblingDomain: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val domain = UrlUtils.extractDomain(tab.url)
    var findQuery by remember { mutableStateOf("") }
    val isSearchResult = UrlUtils.extractSearchQuery(tab.url) != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Identitas pencarian mandiri Nivora (meskipun ditenagai mesin pencari Google)
            if (isSearchResult && tab.blockedNavState == null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Pencarian Nivora",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = UrlUtils.extractSearchQuery(tab.url).orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Find-in-page bar
            AnimatedVisibility(visible = findInPageVisible) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = findQuery,
                            onValueChange = {
                                findQuery = it
                                onFindQueryChange(it)
                            },
                            placeholder = { Text("Cari di halaman") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("find_in_page_input")
                        )
                        IconButton(onClick = { onFindNext(false) }) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Sebelumnya")
                        }
                        IconButton(onClick = { onFindNext(true) }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Berikutnya")
                        }
                        IconButton(onClick = onCloseFind) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup pencarian")
                        }
                    }
                }
            }

            // Panel Ringkasan ringkas (default terlipat 2 baris, dapat diperluas atau ditutup)
            AnimatedVisibility(
                visible = aiSummaryState is AiSummaryState.Ready && tab.blockedNavState == null,
                enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) + fadeOut()
            ) {
                (aiSummaryState as? AiSummaryState.Ready)?.let { ready ->
                    AiSummaryPanelCard(
                        state = ready,
                        onRefresh = onRefreshAiSummary,
                        onDismiss = onDismissAiSummary,
                        onOpenSource = onOpenAiSource,
                        onCopy = onCopyAiSummary,
                        modifier = Modifier.padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Xs)
                    )
                }
            }

            // Viewport konten web (WAJIB solid, menyesuaikan tema aktif agar tidak flash putih)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val blocked = tab.blockedNavState
                when {
                    blocked != null -> {
                        BlockedSiteScreen(
                            state = blocked,
                            onBack = onDismissBlockedNav,
                            onForceOpen = onForceOpenBlockedNav
                        )
                    }
                    tab.errorMessage != null -> {
                        ErrorStateCard(
                            url = tab.errorUrl ?: tab.url,
                            message = tab.errorMessage,
                            onRetry = onReload,
                            onGoHome = onGoHome,
                            onCopyError = { onCopyError("${tab.errorUrl ?: tab.url}: ${tab.errorMessage}") }
                        )
                    }
                    else -> {
                        key(tab.id) {
                            AndroidView(
                                factory = {
                                    provideWebView(tab.id).also { wv ->
                                        (wv.parent as? ViewGroup)?.removeView(wv)
                                    }
                                },
                                update = { view ->
                                    if (view.parent == null) {
                                        view.layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Strip iklan bersponsor (muncul setelah pengguna scroll) & address bar ringkas glass melayang di atas bilah bawah
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            AnimatedVisibility(
                visible = inlineAd != null && inlineAdVisible && tab.blockedNavState == null,
                enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 2 } +
                    fadeIn(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                exit = slideOutVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) { it / 2 } +
                    fadeOut(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium))
            ) {
                inlineAd?.let { ad ->
                    InlineBrowserAdStrip(
                        ad = ad,
                        darkSurface = useDark,
                        onOpen = { onOpenInlineAd(ad.targetUrl) },
                        onDismiss = onDismissInlineAd,
                        modifier = Modifier.padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Xs)
                    )
                }
            }

            AnimatedVisibility(
                visible = addressBarVisible,
                enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 2 } +
                    fadeIn(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                exit = slideOutVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) { it / 2 } +
                    fadeOut(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium))
            ) {
                FloatingCompactAddressBar(
                    domain = domain.ifBlank { tab.title },
                    loading = tab.loading,
                    progress = tab.progress,
                    canGoForward = tab.canGoForward,
                    blockedCountForDomain = blockedCountForDomain,
                    hasGamblingAlert = tab.gamblingBlockedCount > 0 || tab.gamblingWarningDomain != null,
                    darkSurface = useDark,
                    onShieldClick = onShieldClick,
                    onAddressClick = onAddressClick,
                    onForwardClick = onForward,
                    onNewTabClick = onNewTabClick
                )
            }

            FloatingGlassBottomBar(
                tabCount = tabCount,
                activeIndex = 0,
                onFirstAction = onBack,
                firstActionIsBack = true,
                firstActionEnabled = true,
                onTabsClick = onTabsClick,
                onPlusClick = onNewTabClick,
                onPlusLongClick = onAddressClick,
                onLastAction = onMenuClick,
                lastActionIsSettings = false,
                lightSurface = !useDark
            )
        }
    }

    // Sheet peringatan kunjungan disengaja situs judi (tidak memaksa, bisa ditutup tap luar)
    gamblingAlert?.let { alert ->
        ModalBottomSheet(
            onDismissRequest = onDismissGamblingWarning,
            shape = RoundedCornerShape(topStart = NivoraRadius.Sheet, topEnd = NivoraRadius.Sheet)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NivoraSpacing.Lg)
                    .padding(bottom = NivoraSpacing.Xxl),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Md)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = NivoraColors.StatusWarning,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Peringatan risiko situs judi",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    )
                }
                Text(
                    text = alert.domain,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${alert.reason}\n\nRisiko meliputi penipuan, pencurian data pribadi, dan setoran ilegal. Keputusan sepenuhnya di tanganmu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Aturan cocok: ${alert.level.label} (${alert.rule})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onDismissGamblingWarning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gambling_warn_stay_button")
                ) {
                    Text("Tetap buka")
                }
                OutlinedButton(
                    onClick = onHomeFromGamblingWarning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gambling_warn_home_button")
                ) {
                    Text("Kembali ke Beranda")
                }
                TextButton(
                    onClick = { onWhitelistGamblingDomain(alert.domain) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gambling_warn_trust_button")
                ) {
                    Text("Tandai sebagai situs tepercaya")
                }
            }
        }
    }
}

/** Halaman internal Nivora ketika pengalihan lintas domain menuju situs judi diblokir. */
@Composable
private fun BlockedSiteScreen(
    state: BlockedNavState,
    onBack: () -> Unit,
    onForceOpen: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(NivoraSpacing.Xxl)
            .testTag("gambling_blocked_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Block,
            contentDescription = null,
            tint = NivoraColors.StatusDanger,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(NivoraSpacing.Lg))
        Text(
            text = "Situs diblokir",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
        Text(
            text = state.domain,
            style = MaterialTheme.typography.titleMedium,
            color = NivoraColors.StatusDanger
        )
        Spacer(modifier = Modifier.height(NivoraSpacing.Md))
        Surface(
            shape = RoundedCornerShape(NivoraRadius.Card),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(NivoraSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
            ) {
                Text(
                    text = "Kategori: ${state.category}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Aturan cocok: ${state.rule}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                Text(
                    text = state.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(NivoraSpacing.Xxl))
        Button(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gambling_blocked_back")
        ) {
            Text(stringResource(R.string.action_back))
        }
        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
        OutlinedButton(
            onClick = onForceOpen,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gambling_blocked_force_open")
        ) {
            Text("Buka paksa")
        }
    }
}

@Composable
private fun AiSummaryPanelCard(
    state: AiSummaryState.Ready,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSource: (String) -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(state.summary.cacheKey) { mutableStateOf(false) }
    val timeLabel = remember(state.summary.createdAt) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID")).format(Date(state.summary.createdAt))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring())
            .testTag("ai_summary_panel"),
        shape = RoundedCornerShape(NivoraRadius.Small),
        color = NivoraColors.LightSurface,
        border = BorderStroke(1.dp, NivoraColors.LightOutline),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = NivoraColors.LightPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(NivoraSpacing.Sm))
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                ) {
                    Text(
                        text = state.summary.sourceTitle.ifBlank { "Ringkasan Nivora" },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = NivoraColors.LightOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(NivoraRadius.Pill),
                        color = NivoraColors.LightSurfaceVariant
                    ) {
                        Text(
                            text = state.summary.providerLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = NivoraColors.LightOnSurfaceMuted,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = NivoraSpacing.Sm, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("ai_summary_toggle_button")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Ciutkan ringkasan" else "Perluas ringkasan",
                        tint = NivoraColors.LightOnSurfaceMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ai_summary_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup ringkasan",
                        tint = NivoraColors.LightOnSurfaceMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (state.summary.summary.isNotBlank()) {
                if (!expanded) {
                    Text(
                        text = state.summary.summary,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        ),
                        color = NivoraColors.LightOnSurfaceMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(top = NivoraSpacing.Xs)
                    ) {
                        SelectionContainer {
                            Text(
                                text = state.summary.summary,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                ),
                                color = NivoraColors.LightOnSurface
                            )
                        }

                        if (state.summary.bullets.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                            state.summary.bullets.take(2).forEach { bullet ->
                                Text(
                                    text = "• $bullet",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = NivoraColors.LightOnSurfaceMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 1.dp)
                                )
                            }
                        }

                        if (state.summary.sourceLinks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                            ) {
                                state.summary.sourceLinks.take(2).forEach { (label, url) ->
                                    Surface(
                                        shape = RoundedCornerShape(NivoraRadius.Pill),
                                        color = NivoraColors.LightSurfaceVariant,
                                        modifier = Modifier.clickable { onOpenSource(url) }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = NivoraColors.LightPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = NivoraSpacing.Sm, vertical = NivoraSpacing.Xs)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = NivoraSpacing.Xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.fromCache) "$timeLabel • Cache 24j" else timeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = NivoraColors.LightOnSurfaceMuted
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onRefresh) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.ai_summary_refresh),
                                    tint = NivoraColors.LightOnSurfaceMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(onClick = { onCopy(state.summary.summary) }) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin ringkasan",
                                    tint = NivoraColors.LightOnSurfaceMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            TextButton(onClick = { onOpenSource(state.summary.sourceUrl) }) {
                                Text(
                                    text = stringResource(R.string.ai_open_result),
                                    color = NivoraColors.LightPrimary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorStateCard(
    url: String,
    message: String,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
    onCopyError: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(NivoraSpacing.Xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(NivoraSpacing.Lg))
        Text(
            text = "Halaman gagal dimuat",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
        Text(
            text = url,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(NivoraSpacing.Xxl))
        Button(
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("error_retry_button")
        ) {
            Text(stringResource(R.string.action_retry))
        }
        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
        OutlinedButton(
            onClick = onGoHome,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("error_home_button")
        ) {
            Text(stringResource(R.string.action_home))
        }
        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
        TextButton(onClick = onCopyError) {
            Text(stringResource(R.string.action_copy_error))
        }
    }
}

@Composable
private fun InlineBrowserAdStrip(
    ad: AdItem,
    darkSurface: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (darkSurface) NivoraColors.GlassBarDarkOverlay else MaterialTheme.colorScheme.surface
    val borderColor = if (darkSurface) NivoraColors.GlassSpecularBorder else MaterialTheme.colorScheme.outline
    val titleColor = if (darkSurface) NivoraColors.GlassOnWallpaper else MaterialTheme.colorScheme.onSurface
    val metaColor = if (darkSurface) NivoraColors.GlassOnWallpaperMuted else MaterialTheme.colorScheme.onSurfaceVariant
    val pillTint = if (ad.ownerRole == UserRole.DEVELOPER) NivoraColors.DeveloperBadgeRed else NivoraColors.PartnerBadgeGold
    val pillLabel = if (ad.ownerRole == UserRole.DEVELOPER) "Iklan Resmi" else "Iklan Partner"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_browser_ad_strip"),
        shape = RoundedCornerShape(NivoraRadius.Small),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(start = NivoraSpacing.Md, end = 2.dp, top = NivoraSpacing.Xs, bottom = NivoraSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                ) {
                    Surface(
                        shape = RoundedCornerShape(NivoraRadius.Pill),
                        color = pillTint.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = pillLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = pillTint,
                            modifier = Modifier.padding(horizontal = NivoraSpacing.Sm, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = UrlUtils.extractDomain(ad.targetUrl),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = metaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = ad.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("inline_browser_ad_dismiss")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup iklan",
                    tint = metaColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
