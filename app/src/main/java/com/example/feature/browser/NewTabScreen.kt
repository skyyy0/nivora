package com.example.feature.browser

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.example.core.design.LiquidGlassSurface
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.AdItem
import com.example.core.model.AdPlacement
import com.example.core.model.BookmarkItem
import com.example.core.model.UserRole
import com.example.core.util.RoleHelper
import com.example.core.util.UrlUtils
import com.example.data.remote.onGoogleSignInClicked
import com.example.feature.partner.AdPlacementCard
import com.google.firebase.auth.FirebaseUser

private data class ShortcutChipData(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/**
 * Layar New Tab Nivora:
 * Menggunakan LazyColumn dengan key stabil agar scroll di beranda halus dan ringan.
 */
@Composable
fun NewTabScreen(
    tabCount: Int,
    blockedCountWeek: Int,
    gamblingProtectionEnabled: Boolean,
    bookmarks: List<BookmarkItem>,
    activeAds: List<AdItem>,
    currentUser: FirebaseUser?,
    userRole: UserRole,
    onOmniboxClick: () -> Unit,
    onTabsClick: () -> Unit,
    onBookmarksClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    onBlockerClick: () -> Unit,
    onPartnerHubClick: () -> Unit,
    onSearchEnginesClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenGoogleSearchLogin: () -> Unit,
    onAuthChanged: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var signInLoading by remember { mutableStateOf(false) }
    var loginPromptDismissed by rememberSaveable { mutableStateOf(false) }

    val shortcuts = remember(
        userRole,
        onBookmarksClick,
        onHistoryClick,
        onDownloadsClick,
        onSettingsClick,
        onBlockerClick,
        onPartnerHubClick
    ) {
        listOf(
            ShortcutChipData("bm", "Bookmark", Icons.Rounded.Bookmark, onBookmarksClick),
            ShortcutChipData("hist", "Riwayat", Icons.Rounded.History, onHistoryClick),
            ShortcutChipData("dl", "Unduhan", Icons.Rounded.Download, onDownloadsClick),
            ShortcutChipData("set", "Setelan", Icons.Rounded.Settings, onSettingsClick),
            ShortcutChipData("prot", "Proteksi", Icons.Rounded.Shield, onBlockerClick),
            ShortcutChipData(
                id = "partner",
                label = if (userRole == UserRole.DEVELOPER) "Developer" else "Partner",
                icon = when (userRole) {
                    UserRole.DEVELOPER -> Icons.Rounded.Verified
                    UserRole.PARTNER -> Icons.Rounded.WorkspacePremium
                    UserRole.USER -> Icons.Rounded.LockOpen
                },
                onClick = onPartnerHubClick
            )
        )
    }
    val quickLinks = remember(bookmarks) { bookmarks.take(6) }
    val homeAds = remember(activeAds) {
        activeAds.filter { it.placement == AdPlacement.HOME || it.placement == AdPlacement.BOTH }.take(2)
    }
    val pillShape = remember { RoundedCornerShape(NivoraRadius.Pill) }
    val cardShape = remember { RoundedCornerShape(NivoraRadius.Card) }

    AmbientWallpaperBackdrop(blurred = false, modifier = modifier) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {}
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(
                start = NivoraSpacing.Lg,
                end = NivoraSpacing.Lg,
                top = NivoraSpacing.Lg,
                bottom = 128.dp
            )
        ) {
            // Identitas mandiri Nivora
            item(key = "header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Nivora",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = NivoraColors.GlassOnWallpaper
                    )
                    if (userRole == UserRole.DEVELOPER) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Developer terverifikasi centang merah",
                                tint = NivoraColors.DeveloperBadgeRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Developer",
                                style = MaterialTheme.typography.labelSmall,
                                color = NivoraColors.GlassOnWallpaper
                            )
                        }
                    } else if (userRole == UserRole.PARTNER) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Partner",
                                tint = NivoraColors.PartnerBadgeGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Partner",
                                style = MaterialTheme.typography.labelSmall,
                                color = NivoraColors.GlassOnWallpaper
                            )
                        }
                    }
                }
            }

            item(key = "omnibox", contentType = "omnibox") {
                Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                GlassOmniboxPill(
                    text = "",
                    placeholder = stringResource(R.string.omnibox_placeholder),
                    onClick = onOmniboxClick,
                    showWarmRightTint = true
                )
            }

            item(key = "greeting", contentType = "greeting") {
                Spacer(modifier = Modifier.height(NivoraSpacing.Xl))
                Text(
                    text = stringResource(R.string.welcome_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = NivoraColors.GlassOnWallpaper
                )
                Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                Text(
                    text = stringResource(R.string.welcome_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = NivoraColors.GlassOnWallpaperMuted
                )
                Spacer(modifier = Modifier.height(NivoraSpacing.Lg))
            }

            // Satu baris horizontal chip bulat 44dp
            item(key = "shortcuts_row", contentType = "shortcuts") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_chips_row")
                ) {
                    items(shortcuts, key = { it.id }) { chip ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(pillShape)
                                .clickable(onClick = chip.onClick)
                                .testTag("shortcut_chip_${chip.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidGlassSurface(
                                shape = pillShape,
                                fillColor = NivoraColors.GlassChipDarkFill,
                                borderColor = NivoraColors.GlassSpecularBorder,
                                modifier = Modifier.height(44.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(horizontal = NivoraSpacing.Lg)
                                        .height(44.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                                ) {
                                    Icon(
                                        imageVector = chip.icon,
                                        contentDescription = chip.label,
                                        tint = when {
                                            chip.id == "partner" && userRole == UserRole.DEVELOPER -> NivoraColors.DeveloperBadgeRed
                                            chip.id == "partner" && userRole == UserRole.PARTNER -> NivoraColors.PartnerBadgeGold
                                            else -> NivoraColors.GlassOnWallpaper
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = chip.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = NivoraColors.GlassOnWallpaper,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(NivoraSpacing.Lg))
            }

            // Saran masuk Google saat belum login, atau pintasan sesi Google Search saat sudah login
            if (currentUser == null && !loginPromptDismissed) {
                item(key = "google_signin_prompt", contentType = "account_card") {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("newtab_google_signin_card"),
                        shape = cardShape,
                        fillColor = NivoraColors.GlassWarmTint,
                        borderColor = NivoraColors.GlassSpecularBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(NivoraSpacing.Lg)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = NivoraColors.GlassOnWallpaper,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Masuk dengan Google",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = NivoraColors.GlassOnWallpaper
                                )
                            }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                            Text(
                                text = "Sinkronkan bookmark, riwayat, dan pengaturan lintas perangkat. Cookie situs tetap aman tersimpan lokal.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                color = NivoraColors.GlassOnWallpaperMuted
                            )
                            Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                Button(
                                    onClick = {
                                        signInLoading = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = null,
                                            onAuthSuccess = {
                                                signInLoading = false
                                                onAuthChanged()
                                                onShowMessage("Berhasil masuk. Kamu juga bisa masuk Google Search dari beranda atau Pengaturan.")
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
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NivoraColors.GlassOnWallpaper,
                                        contentColor = NivoraColors.TwilightDeep
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("newtab_google_signin_button")
                                ) {
                                    if (signInLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = NivoraColors.TwilightDeep
                                        )
                                    } else {
                                        Text(
                                            text = "Masuk Google",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { loginPromptDismissed = true },
                                    modifier = Modifier.testTag("newtab_google_signin_dismiss")
                                ) {
                                    Text(
                                        text = "Nanti",
                                        color = NivoraColors.GlassOnWallpaperMuted
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                }
            } else if (currentUser != null) {
                item(key = "google_account_strip", contentType = "account_card") {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("newtab_account_strip"),
                        shape = cardShape,
                        fillColor = NivoraColors.GlassDarkTint,
                        borderColor = NivoraColors.GlassSpecularBorder
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = NivoraColors.GlassOnWallpaper,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "Akun Google",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    color = NivoraColors.GlassOnWallpaper,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentUser.email.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = NivoraColors.GlassOnWallpaperMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(pillShape)
                                    .clickable(onClick = onOpenGoogleSearchLogin)
                                    .testTag("newtab_google_web_login_chip"),
                                contentAlignment = Alignment.Center
                            ) {
                                LiquidGlassSurface(
                                    shape = pillShape,
                                    fillColor = NivoraColors.GlassChipDarkFill,
                                    borderColor = NivoraColors.GlassSpecularBorder
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInBrowser,
                                            contentDescription = "Masuk sesi Google Search di browser",
                                            tint = NivoraColors.GlassOnWallpaper,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Google Search",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = NivoraColors.GlassOnWallpaper
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                }
            }

            // Status perlindungan ringkas (data asli dari Room)
            item(key = "tracker_status", contentType = "status_card") {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .clickable(onClick = onBlockerClick)
                        .testTag("tracker_status_card"),
                    shape = cardShape,
                    fillColor = NivoraColors.GlassCardTrackerTint,
                    borderColor = NivoraColors.GlassSpecularBorder
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (gamblingProtectionEnabled) NivoraColors.StatusSafe else NivoraColors.StatusWarning,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(NivoraSpacing.Md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (gamblingProtectionEnabled) {
                                    "Proteksi tracker & situs judi aktif"
                                } else {
                                    "Proteksi tracker aktif • Anti-judi nonaktif"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                color = NivoraColors.GlassOnWallpaper
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (blockedCountWeek > 0) {
                                    "$blockedCountWeek pelacak diblokir minggu ini"
                                } else {
                                    "Menjaga navigasi tetap bersih & aman"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = NivoraColors.GlassOnWallpaperMuted
                            )
                        }
                    }
                }
            }

            // Slot iklan beranda nyata dari Firestore (khusus HOME / BOTH)
            if (homeAds.isNotEmpty()) {
                item(key = "ads_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(NivoraSpacing.Lg))
                }
                items(homeAds, key = { "ad_${it.id}" }, contentType = { "ad_card" }) { ad ->
                    AdPlacementCard(
                        ad = ad,
                        onClick = onOpenUrl,
                        darkBackdrop = true
                    )
                    Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                }
            }

            item(key = "quick_links_header", contentType = "section_header") {
                Spacer(modifier = Modifier.height(NivoraSpacing.Xl))
                Text(
                    text = if (bookmarks.isNotEmpty()) "Tautan cepat" else "Mulai cepat",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = NivoraColors.GlassOnWallpaperMuted,
                    modifier = Modifier.padding(bottom = NivoraSpacing.Sm)
                )
            }

            if (quickLinks.isNotEmpty()) {
                itemsIndexed(quickLinks, key = { _, bm -> "ql_${bm.id}" }, contentType = { _, _ -> "quick_link" }) { idx, bm ->
                    QuickLinkRow(
                        icon = Icons.Rounded.Language,
                        title = bm.title.ifBlank { UrlUtils.extractDomain(bm.url) },
                        subtitle = UrlUtils.extractDomain(bm.url).ifBlank { bm.url },
                        onClick = { onOpenUrl(bm.url) }
                    )
                    if (idx < quickLinks.lastIndex) {
                        HorizontalDivider(
                            color = NivoraColors.GlassBorderSubtle,
                            thickness = 1.dp,
                            modifier = Modifier.padding(start = 38.dp)
                        )
                    }
                }
            } else {
                item(key = "starter_search", contentType = "quick_link") {
                    QuickLinkRow(
                        icon = Icons.Rounded.Search,
                        title = "Cari di web",
                        subtitle = "Ketik kata kunci atau alamat situs",
                        onClick = onOmniboxClick
                    )
                    HorizontalDivider(
                        color = NivoraColors.GlassBorderSubtle,
                        thickness = 1.dp,
                        modifier = Modifier.padding(start = 38.dp)
                    )
                }
                item(key = "starter_import", contentType = "quick_link") {
                    QuickLinkRow(
                        icon = Icons.Rounded.UploadFile,
                        title = "Impor bookmark Chrome",
                        subtitle = "Tambahkan daftar situs favorit dari file HTML",
                        onClick = onBookmarksClick
                    )
                    HorizontalDivider(
                        color = NivoraColors.GlassBorderSubtle,
                        thickness = 1.dp,
                        modifier = Modifier.padding(start = 38.dp)
                    )
                }
                item(key = "starter_engines", contentType = "quick_link") {
                    QuickLinkRow(
                        icon = Icons.Rounded.Tune,
                        title = "Kelola mesin pencari",
                        subtitle = "Atur mesin default dan override per situs",
                        onClick = onSearchEnginesClick
                    )
                }
            }

            item(key = "footer_credit", contentType = "footer") {
                Spacer(modifier = Modifier.height(NivoraSpacing.Xxl))
                Text(
                    text = "Dikembangkan oleh ${RoleHelper.DEVELOPER_NAME}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = NivoraColors.GlassOnWallpaperMuted,
                    modifier = Modifier
                        .clickable { onOpenUrl(RoleHelper.DEVELOPER_WEBSITE) }
                        .padding(vertical = NivoraSpacing.Xs)
                )
            }
        }

        FloatingGlassBottomBar(
            tabCount = tabCount,
            activeIndex = 1,
            onFirstAction = onHistoryClick,
            firstActionIsBack = false,
            firstActionEnabled = true,
            onTabsClick = onTabsClick,
            onPlusClick = onOmniboxClick,
            onPlusLongClick = onOmniboxClick,
            onLastAction = onSettingsClick,
            lastActionIsSettings = true,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun QuickLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NivoraRadius.Card))
            .clickable(onClick = onClick)
            .padding(vertical = NivoraSpacing.Md, horizontal = NivoraSpacing.Xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NivoraColors.GlassOnWallpaper,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(NivoraSpacing.Md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = NivoraColors.GlassOnWallpaper,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = NivoraColors.GlassOnWallpaperMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
