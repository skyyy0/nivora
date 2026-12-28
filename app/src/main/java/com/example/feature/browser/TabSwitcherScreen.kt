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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.roundToInt

/** Layar Tab Switcher v1.0.1 dengan gestur swipe ke atas untuk menutup tab dan lencana proteksi judi. */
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
                    .padding(top = NivoraSpacing.Md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${tabs.size} tab • Geser ke atas untuk tutup",
                    style = MaterialTheme.typography.labelSmall,
                    color = NivoraColors.GlassOnWallpaperMuted
                )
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
                            text = "Buka tab tertutup",
                            color = NivoraColors.GlassOnWallpaper
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(2.2f),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Md, Alignment.Bottom),
                contentPadding = PaddingValues(bottom = 116.dp)
            ) {
                itemsIndexed(tabs, key = { _, tab -> tab.id }) { index, tab ->
                    val isActive = tab.id == activeTabId
                    TabCarouselCard(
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
                .padding(end = NivoraSpacing.Lg, bottom = 96.dp)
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
private fun TabCarouselCard(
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
    val cardAlpha = (1f + animatedOffset / 340f).coerceIn(0.25f, 1f)
    val borderWidth by animateDpAsState(
        targetValue = if (isActive) 2.dp else 1.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tab_card_border"
    )
    val domain = if (tab.isNewTab) "Tab Baru" else UrlUtils.extractDomain(tab.url).ifBlank { tab.title }
    val hasGamblingBadge = tab.gamblingBlockedCount > 0 || tab.gamblingWarningDomain != null || tab.blockedNavState != null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, animatedOffset.roundToInt()) }
            .alpha(cardAlpha)
            .height(108.dp)
            .clip(RoundedCornerShape(NivoraRadius.Card))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.88f),
                        accentColor.copy(alpha = 0.62f)
                    )
                )
            )
            .pointerInput(tab.id) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragOffsetY < -140f) {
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
            .clickable(onClick = onClick)
            .testTag("tab_card_${tab.id}")
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(NivoraRadius.Card),
            color = Color.Transparent,
            border = BorderStroke(
                borderWidth,
                if (isActive) NivoraColors.GlassCardBorderActive else NivoraColors.GlassBorderSubtle
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Md),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(NivoraColors.GlassDotLight)
                                )
                            }
                        }
                        if (hasGamblingBadge) {
                            Surface(
                                shape = RoundedCornerShape(NivoraRadius.Pill),
                                color = NivoraColors.StatusDanger.copy(alpha = 0.85f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = NivoraSpacing.Sm, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = "Proteksi situs judi aktif di tab ini",
                                        tint = NivoraColors.GlassOnWallpaper,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (tab.gamblingBlockedCount > 0) "${tab.gamblingBlockedCount} diblokir" else "Peringatan",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = NivoraColors.GlassOnWallpaper
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("tab_close_${tab.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup tab",
                            tint = NivoraColors.GlassOnWallpaper,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = domain,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                        color = NivoraColors.GlassOnWallpaper,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!tab.isNewTab && tab.title.isNotBlank() && tab.title != domain) {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = NivoraColors.GlassOnWallpaperMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
