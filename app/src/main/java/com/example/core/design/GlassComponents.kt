package com.example.core.design

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay

/** Latar wallpaper ambien Liquid Glass (hanya dipakai pada New Tab dan Tab Switcher). */
@Composable
fun AmbientWallpaperBackdrop(
    blurred: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val config = LocalNivoraConfig.current
    val useRealBlur = blurred && config.enableGlassBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NivoraColors.TwilightDeep)
    ) {
        Image(
            painter = painterResource(R.drawable.img_nivora_wallpaper_1798442883269),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (useRealBlur) {
                        Modifier
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .blur(10.dp)
                    } else {
                        Modifier.graphicsLayer {}
                    }
                )
        )
        val overlayColor = if (blurred) {
            NivoraColors.TwilightDeep.copy(alpha = 0.28f)
        } else if (config.isDark) {
            NivoraColors.TwilightDeep.copy(alpha = 0.18f)
        } else {
            NivoraColors.GlassLightTint
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(overlayColor)
        )
        content()
    }
}

/**
 * Permukaan Liquid Glass sesuai token v1.0.1:
 * border 1dp putih 28% dan pantulan specular tipis di sisi atas.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(NivoraRadius.Card),
    fillColor: Color = NivoraColors.GlassDarkTint,
    borderColor: Color = NivoraColors.GlassSpecularBorder,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val config = LocalNivoraConfig.current
    val useLightDraw = config.compactCardDraw || !config.useHeavyShadows
    val fillBrush = remember(fillColor, useLightDraw) {
        if (useLightDraw) {
            null
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    fillColor.copy(alpha = (fillColor.alpha + 0.08f).coerceAtMost(0.95f)),
                    fillColor
                )
            )
        }
    }
    val borderStroke = remember(borderWidth, borderColor) { BorderStroke(borderWidth, borderColor) }
    val bgModifier = if (fillBrush != null) {
        Modifier.background(fillBrush)
    } else {
        Modifier.background(fillColor)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .border(borderStroke, shape),
        content = {
            if (!useLightDraw) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.86f)
                        .height(1.dp)
                        .background(NivoraColors.GlassSpecularHighlight)
                )
            }
            content()
        }
    )
}

/** Pill omnibox glass utama beridentitas mandiri Nivora. */
@Composable
fun GlassOmniboxPill(
    text: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showWarmRightTint: Boolean = true,
    leadingShield: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "omnibox_scale"
    )

    val pillBrush = remember(showWarmRightTint) {
        if (showWarmRightTint) {
            Brush.horizontalGradient(
                colors = listOf(
                    NivoraColors.GlassOmniboxStart,
                    NivoraColors.GlassOmniboxMid,
                    NivoraColors.GlassOmniboxEnd
                )
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(
                    NivoraColors.GlassLightBarFill,
                    NivoraColors.GlassLightBarFill
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(52.dp)
            .clip(RoundedCornerShape(NivoraRadius.Pill))
            .background(pillBrush)
            .border(
                width = 1.dp,
                color = NivoraColors.GlassSpecularBorder,
                shape = RoundedCornerShape(NivoraRadius.Pill)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .testTag("omnibox_pill"),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NivoraSpacing.Lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (leadingShield) Icons.Rounded.Shield else Icons.Rounded.Search,
                contentDescription = null,
                tint = NivoraColors.GlassOnWallpaper,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(NivoraSpacing.Md))
            Text(
                text = text.ifBlank { placeholder },
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = if (text.isBlank()) NivoraColors.GlassOnWallpaperMuted else NivoraColors.GlassOnWallpaper,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Nivora",
                style = MaterialTheme.typography.labelSmall,
                color = NivoraColors.GlassOnWallpaperMuted
            )
        }
    }
}

/**
 * Bilah bawah mengambang v1.0.1:
 * tinggi 64dp, empat tombol ikon bulat 48dp (target sentuh), indikator kapsul aktif di bawah ikon,
 * dan label singkat muncul saat ikon ditekan lama.
 */
@Composable
fun FloatingGlassBottomBar(
    tabCount: Int,
    activeIndex: Int = 1,
    onFirstAction: () -> Unit,
    firstActionIsBack: Boolean,
    firstActionEnabled: Boolean,
    onTabsClick: () -> Unit,
    onPlusClick: () -> Unit,
    onPlusLongClick: (() -> Unit)? = null,
    onLastAction: () -> Unit,
    lastActionIsSettings: Boolean,
    modifier: Modifier = Modifier,
    lightSurface: Boolean = false
) {
    val barFill = if (lightSurface) NivoraColors.GlassBarLightOverlay else NivoraColors.GlassBarDarkOverlay
    val iconTint = if (lightSurface) NivoraColors.LightOnSurface else NivoraColors.GlassOnWallpaper
    val indicatorColor = if (lightSurface) NivoraColors.LightPrimary else NivoraColors.AmberGlow
    val disabledTint = iconTint.copy(alpha = 0.42f)

    var tooltipText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(tooltipText) {
        if (tooltipText != null) {
            delay(1800L)
            tooltipText = null
        }
    }

    Column(
        modifier = modifier
            .graphicsLayer {}
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Md),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = tooltipText != null,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium))
        ) {
            tooltipText?.let { label ->
                Surface(
                    shape = RoundedCornerShape(NivoraRadius.Pill),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    modifier = Modifier.padding(bottom = NivoraSpacing.Sm)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Xs)
                    )
                }
            }
        }

        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(NivoraRadius.Pill),
            fillColor = barFill,
            borderColor = NivoraColors.GlassSpecularBorder
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = NivoraSpacing.Sm),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val firstLabel = stringResource(if (firstActionIsBack) R.string.action_back else R.string.action_history)
                BottomBarCircleItem(
                    icon = if (firstActionIsBack) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.History,
                    label = firstLabel,
                    active = activeIndex == 0,
                    enabled = firstActionEnabled,
                    tint = if (firstActionEnabled) iconTint else disabledTint,
                    indicatorColor = indicatorColor,
                    onClick = onFirstAction,
                    onLongClick = { tooltipText = firstLabel },
                    testTag = "bottom_bar_first"
                )

                val tabsLabel = stringResource(R.string.action_tabs)
                BottomBarTabsItem(
                    tabCount = tabCount,
                    label = tabsLabel,
                    active = activeIndex == 1,
                    tint = iconTint,
                    indicatorColor = indicatorColor,
                    onClick = onTabsClick,
                    onLongClick = { tooltipText = tabsLabel },
                    testTag = "bottom_bar_tabs"
                )

                val newTabLabel = stringResource(R.string.action_new_tab)
                BottomBarCircleItem(
                    icon = Icons.Rounded.Add,
                    label = newTabLabel,
                    active = activeIndex == 2,
                    enabled = true,
                    tint = iconTint,
                    indicatorColor = indicatorColor,
                    onClick = onPlusClick,
                    onLongClick = {
                        tooltipText = "Cari cepat"
                        onPlusLongClick?.invoke()
                    },
                    testTag = "bottom_bar_plus"
                )

                val lastLabel = stringResource(if (lastActionIsSettings) R.string.action_settings else R.string.action_menu)
                BottomBarCircleItem(
                    icon = if (lastActionIsSettings) Icons.Rounded.Settings else Icons.Rounded.MoreHoriz,
                    label = lastLabel,
                    active = activeIndex == 3,
                    enabled = true,
                    tint = iconTint,
                    indicatorColor = indicatorColor,
                    onClick = onLastAction,
                    onLongClick = { tooltipText = lastLabel },
                    testTag = "bottom_bar_last"
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomBarCircleItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    tint: Color,
    indicatorColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    testTag: String
) {
    val indicatorWidth by animateDpAsState(
        targetValue = if (active) 16.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "nav_circle_indicator"
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { contentDescription = label }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
            Box(
                modifier = Modifier
                    .width(indicatorWidth)
                    .height(3.dp)
                    .clip(RoundedCornerShape(NivoraRadius.Pill))
                    .background(if (indicatorWidth > 0.dp) indicatorColor else Color.Transparent)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomBarTabsItem(
    tabCount: Int,
    label: String,
    active: Boolean,
    tint: Color,
    indicatorColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    testTag: String
) {
    val indicatorWidth by animateDpAsState(
        targetValue = if (active) 16.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "nav_tabs_indicator"
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { contentDescription = "$label ($tabCount)" }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.FilterNone,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = tabCount.coerceAtMost(99).toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = tint
                )
            }
            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
            Box(
                modifier = Modifier
                    .width(indicatorWidth)
                    .height(3.dp)
                    .clip(RoundedCornerShape(NivoraRadius.Pill))
                    .background(if (indicatorWidth > 0.dp) indicatorColor else Color.Transparent)
            )
        }
    }
}

/** Address bar ringkas glass yang melayang di atas bilah bawah pada halaman web. */
@Composable
fun FloatingCompactAddressBar(
    domain: String,
    loading: Boolean,
    progress: Int,
    canGoForward: Boolean,
    blockedCountForDomain: Int,
    hasGamblingAlert: Boolean = false,
    darkSurface: Boolean = false,
    onShieldClick: () -> Unit,
    onAddressClick: () -> Unit,
    onForwardClick: () -> Unit,
    onNewTabClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val useHeavyShadows = LocalNivoraConfig.current.useHeavyShadows
    val barColor = if (darkSurface) NivoraColors.GlassBarDarkOverlay else NivoraColors.GlassBarLightOverlay
    val borderColor = if (darkSurface) NivoraColors.GlassSpecularBorder else NivoraColors.GlassSpecularHighlight
    val primaryTextColor = if (darkSurface) NivoraColors.GlassOnWallpaper else NivoraColors.LightOnSurface
    val mutedTextColor = if (darkSurface) NivoraColors.GlassOnWallpaperMuted else NivoraColors.LightOnSurfaceMuted
    val accentColor = if (darkSurface) NivoraColors.AmberGlow else NivoraColors.LightPrimary
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NivoraSpacing.Lg)
            .height(52.dp)
            .testTag("compact_address_bar"),
        shape = RoundedCornerShape(NivoraRadius.Card),
        color = barColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (useHeavyShadows) 4.dp else 1.dp
    ) {
        val animatedProgress by animateFloatAsState(
            targetValue = if (loading && progress in 1..99) (progress / 100f).coerceIn(0f, 1f) else 0f,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            label = "address_bar_progress"
        )
        Box(modifier = Modifier.fillMaxSize()) {
            if (animatedProgress > 0.005f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .graphicsLayer {
                            scaleX = animatedProgress
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .background(accentColor)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = NivoraSpacing.Xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onShieldClick,
                    modifier = Modifier.testTag("address_bar_shield")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = stringResource(R.string.action_site_data),
                        tint = when {
                            hasGamblingAlert -> NivoraColors.StatusWarning
                            blockedCountForDomain > 0 -> NivoraColors.StatusSafe
                            else -> accentColor
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable(onClick = onAddressClick)
                        .padding(horizontal = NivoraSpacing.Xs)
                        .testTag("address_bar_domain"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = domain.ifBlank { "halaman web" },
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (canGoForward) {
                        Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                        IconButton(
                            onClick = onForwardClick,
                            modifier = Modifier.testTag("address_bar_forward")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(R.string.action_forward),
                                tint = mutedTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onNewTabClick,
                    modifier = Modifier.testTag("address_bar_plus")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_new_tab),
                        tint = primaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
