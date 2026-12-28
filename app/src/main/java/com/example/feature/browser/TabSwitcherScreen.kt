package com.example.feature.browser

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.design.AmbientWallpaperBackdrop
import com.example.core.design.FloatingGlassBottomBar
import com.example.core.design.GlassOmniboxPill
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.TabState
import com.example.core.util.UrlUtils

/** Layar Tab Switcher dengan grid 2 kolom adaptif yang rapi dari atas dan gestur swipe ke atas untuk menutup tab. */
@Composable
fun TabSwitcherScreen(
    tabs: List<TabState>,
    activeTabId: String,
    hasClosedTab: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onReopenClosedTab: () -> Unit,
    onOmniboxClick: () -> Unit,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    AmbientWallpaperBackdrop(blurred = true, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = NivoraSpacing.Lg)
        ) {
            Spacer(modifier = Modifier.height(NivoraSpacing.Lg))

            GlassOmniboxPill(
                text = "",
                placeholder = stringResource(R.string.omnibox_placeholder),
                onClick = onOmniboxClick,
                showWarmRightTint = true
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = NivoraSpacing.Md, bottom = NivoraSpacing.Sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tab Terbuka (${tabs.size})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = NivoraColors.GlassOnWallpaper
                    )
                    Text(
                        text = "Geser kartu ke atas untuk menutup tab",
                        style = MaterialTheme.typography.labelSmall,
                        color = NivoraColors.GlassOnWallpaperMuted
                    )
                }
                if (hasClosedTab) {
                    TextButton(
                        onClick = onReopenClosedTab,
                        modifier = Modifier.testTag("reopen_tab_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = null,
                            tint = NivoraColors.GlassOnWallpaper,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                        Text(
                            text = "Pulihkan",
                            color = NivoraColors.GlassOnWallpaper
                        )
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer {},
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Md),
                horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Md),
                contentPadding = PaddingValues(top = NivoraSpacing.Sm, bottom = 176.dp)
            ) {
                itemsIndexed(
                    items = tabs,
                    key = { _, tab -> tab.id },
                    contentType = { _, _ -> "tab_grid_card" }
                ) { index, tab ->
                    val isActive = tab.id == activeTabId
                    TabGridCard(
                        tab = tab,
                        isActive = isActive,
                        accentColor = tabAccentColor(tab.accentIndex + index),
                        onClick = { onSelectTab(tab.id) },
                        onClose = { onCloseTab(tab.id) }
                    )
                }
            }
        }

        // FAB bulat glass mengambang di kanan atas bilah bawah
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = NivoraSpacing.Lg, bottom = 100.dp)
                .size(56.dp)
                .clip(CircleShape)
                .clickable(onClick = onNewTab)
                .testTag("tab_switcher_fab_new"),
            shape = CircleShape,
            color = NivoraColors.GlassFabTint,
            border = BorderStroke(1.dp, NivoraColors.GlassSpecularBorder),
            shadowElevation = 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.action_new_tab),
                    tint = NivoraColors.GlassOnWallpaper,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        FloatingGlassBottomBar(
            tabCount = tabs.size,
            activeIndex = 1,
            onFirstAction = onBack,
            firstActionIsBack = true,
            firstActionEnabled = true,
            onTabsClick = onBack,
            onPlusClick = onNewTab,
            onPlusLongClick = onOmniboxClick,
            onLastAction = onSettingsClick,
            lastActionIsSettings = true,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun TabGridCard(
    tab: TabState,
    isActive: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    onClose: () -> Unit
) {
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tab_swipe_offset"
    )
    val cardAlpha = (1f + animatedOffset / 300f).coerceIn(0.25f, 1f)
    val borderWidth by animateDpAsState(
        targetValue = if (isActive) 2.dp else 1.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tab_card_border"
    )
    val domain = if (tab.isNewTab) "Tab Baru" else UrlUtils.extractDomain(tab.url).ifBlank { tab.title }
    val initial = domain.firstOrNull()?.uppercaseChar()?.toString() ?: "N"
    val hasGamblingBadge = tab.gamblingBlockedCount > 0 || tab.gamblingWarningDomain != null || tab.blockedNavState != null
    val cardShape = remember { RoundedCornerShape(NivoraRadius.Card) }
    val headerBrush = remember(accentColor) {
        Brush.horizontalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.92f),
                accentColor.copy(alpha = 0.72f)
            )
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = animatedOffset
                alpha = cardAlpha
            }
            .height(152.dp)
            .pointerInput(tab.id) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragOffsetY < -120f) {
                            onClose()
                        } else {
                            dragOffsetY = 0f
                        }
                    },
                    onDragCancel = { dragOffsetY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount < 0 || dragOffsetY < 0f) {
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtMost(0f)
                        }
                    }
                )
            }
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag("tab_card_${tab.id}"),
        shape = cardShape,
        color = NivoraColors.GlassDarkTint,
        border = BorderStroke(
            borderWidth,
            if (isActive) NivoraColors.GlassCardBorderActive else NivoraColors.GlassSpecularBorder
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header kartu tab: ikon inisial domain + nama host + tombol tutup 48dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(headerBrush)
                    .padding(start = NivoraSpacing.Md, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(NivoraColors.GlassDotLight),
                    contentAlignment = Alignment.Center
                ) {
                    if (tab.isNewTab) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = NivoraColors.GlassOnWallpaper,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = NivoraColors.GlassOnWallpaper
                        )
                    }
                }
                Spacer(modifier = Modifier.width(NivoraSpacing.Sm))
                Text(
                    text = domain,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = NivoraColors.GlassOnWallpaper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("tab_close_${tab.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup tab",
                        tint = NivoraColors.GlassOnWallpaper,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Area isi kartu preview tab yang rapi & konsisten
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(NivoraSpacing.Md),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (tab.isNewTab) "Halaman Beranda Nivora" else tab.title.ifBlank { domain },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 18.sp
                    ),
                    color = NivoraColors.GlassOnWallpaper,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isActive) {
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Pill),
                            color = NivoraColors.AmberGlow.copy(alpha = 0.24f)
                        ) {
                            Text(
                                text = "Aktif",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = NivoraColors.GlassOnWallpaper,
                                modifier = Modifier.padding(horizontal = NivoraSpacing.Sm, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = if (tab.isNewTab) "Beranda" else domain,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = NivoraColors.GlassOnWallpaperMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }

                    if (hasGamblingBadge) {
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Pill),
                            color = NivoraColors.StatusDanger.copy(alpha = 0.88f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = NivoraSpacing.Sm, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "Proteksi situs judi aktif",
                                    tint = NivoraColors.GlassOnWallpaper,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = if (tab.gamblingBlockedCount > 0) "${tab.gamblingBlockedCount}" else "!",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = NivoraColors.GlassOnWallpaper
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabAccentColor(index: Int): Color = when (index % 5) {
    0 -> NivoraColors.TabAccentViolet
    1 -> NivoraColors.TabAccentForest
    2 -> NivoraColors.TabAccentAmber
    3 -> NivoraColors.TabAccentSlate
    else -> NivoraColors.TabAccentPlum
}
