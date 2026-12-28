package com.example.feature.partner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.AdItem
import com.example.core.model.AdPlacement
import com.example.core.model.AdSize
import com.example.core.model.PartnerLockedItem
import com.example.core.model.UserRole
import com.example.core.util.RoleHelper

/**
 * Ruang Terkunci khusus Partner (ap8607345@gmail.com) dan Developer (sekay77771@gmail.com).
 * - Partner: lihat konten terkunci tier PARTNER + pasang iklan ukuran SMALL saja.
 * - Developer (centang merah): akses penuh semua yang dikunci + pasang iklan ukuran bebas, foto, situs, dll.
 */
@Composable
fun PartnerHubScreen(
    role: UserRole,
    currentEmail: String?,
    partnerItems: List<PartnerLockedItem>,
    managedAds: List<AdItem>,
    loading: Boolean,
    errorMessage: String?,
    onSaveAd: (
        existingId: String?,
        title: String,
        description: String,
        targetUrl: String,
        imageUrl: String?,
        size: AdSize,
        placement: AdPlacement,
        enabled: Boolean,
        onDone: (Boolean, String) -> Unit
    ) -> Unit,
    onDeleteAd: (String) -> Unit,
    onCreatePartnerContent: (
        title: String,
        body: String,
        category: String,
        linkUrl: String?,
        tier: UserRole,
        onDone: (Boolean, String) -> Unit
    ) -> Unit,
    onDeletePartnerContent: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSettingsForLogin: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var adTitle by remember { mutableStateOf("") }
    var adDescription by remember { mutableStateOf("") }
    var adTargetUrl by remember { mutableStateOf("https://") }
    var adImageUrl by remember { mutableStateOf("") }
    var adSize by remember(role) { mutableStateOf(AdSize.SMALL) }
    var adPlacement by remember { mutableStateOf(AdPlacement.HOME) }
    var adEnabled by remember { mutableStateOf(true) }
    var adFeedback by remember { mutableStateOf<String?>(null) }

    var contentTitle by remember { mutableStateOf("") }
    var contentBody by remember { mutableStateOf("") }
    var contentCategory by remember { mutableStateOf("Info Partner") }
    var contentLinkUrl by remember { mutableStateOf("") }
    var contentTier by remember { mutableStateOf(UserRole.PARTNER) }
    var contentFeedback by remember { mutableStateOf<String?>(null) }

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("partner_hub_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)) {
                        Text(
                            text = if (role == UserRole.DEVELOPER) "Panel Developer" else "Ruang Partner",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        )
                        if (role == UserRole.DEVELOPER) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Developer terverifikasi centang merah",
                                tint = NivoraColors.DeveloperBadgeRed,
                                modifier = Modifier.size(20.dp)
                            )
                        } else if (role == UserRole.PARTNER) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Partner terverifikasi",
                                tint = NivoraColors.PartnerBadgeGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = when (role) {
                            UserRole.DEVELOPER -> "Akses penuh • ${RoleHelper.DEVELOPER_NAME}"
                            UserRole.PARTNER -> "Partner aktif • Iklan kecil"
                            UserRole.USER -> "Akses terkunci"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (role == UserRole.USER) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(NivoraSpacing.Xxl),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(NivoraSpacing.Lg))
                        Text(
                            text = "Area terkunci untuk Partner & Developer",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                        Text(
                            text = "Masuk menggunakan akun Google terverifikasi yang terdaftar sebagai Partner (akses konten terkunci + iklan kecil) atau Developer (akses penuh + iklan bebas ukuran, foto, dan situs).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!currentEmail.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                            Text(
                                text = "Saat ini masuk sebagai: $currentEmail",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(NivoraSpacing.Xxl))
                        Button(
                            onClick = onOpenSettingsForLogin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("partner_hub_login_cta")
                        ) {
                            Text("Buka Pengaturan Akun")
                        }
                    }
                }
                return@Column
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = NivoraSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Md)
            ) {
                // Konten Terkunci dari Firestore
                item {
                    Text(
                        text = "Konten Terkunci",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (loading) {
                    item {
                        Row(
                            modifier = Modifier.padding(vertical = NivoraSpacing.Md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(NivoraSpacing.Sm))
                            Text("Memuat data terkunci...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else if (!errorMessage.isNullOrBlank()) {
                    item {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else if (partnerItems.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Card),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "Belum ada konten terkunci yang diterbitkan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Lg)
                            )
                        }
                    }
                } else {
                    items(partnerItems, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Card),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Lg)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${item.category} • ${item.tier.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.tier == UserRole.DEVELOPER) NivoraColors.DeveloperBadgeRed else NivoraColors.PartnerBadgeGold
                                    )
                                    if (role == UserRole.DEVELOPER) {
                                        IconButton(onClick = { onDeletePartnerContent(item.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus konten", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!item.linkUrl.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                                    OutlinedButton(onClick = { onOpenUrl(item.linkUrl) }) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                        Text("Buka tautan")
                                    }
                                }
                            }
                        }
                    }
                }

                // Composer Konten Terkunci (khusus Developer)
                if (role == UserRole.DEVELOPER) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Card),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Lg),
                                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                Text(
                                    text = "Terbitkan Konten Terkunci",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                OutlinedTextField(
                                    value = contentTitle,
                                    onValueChange = { contentTitle = it },
                                    label = { Text("Judul") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = contentBody,
                                    onValueChange = { contentBody = it },
                                    label = { Text("Isi catatan / akses khusus") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = contentCategory,
                                    onValueChange = { contentCategory = it },
                                    label = { Text("Kategori") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = contentLinkUrl,
                                    onValueChange = { contentLinkUrl = it },
                                    label = { Text("Tautan opsional (https://...)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)) {
                                    FilterChip(
                                        selected = contentTier == UserRole.PARTNER,
                                        onClick = { contentTier = UserRole.PARTNER },
                                        label = { Text("Partner & Dev") }
                                    )
                                    FilterChip(
                                        selected = contentTier == UserRole.DEVELOPER,
                                        onClick = { contentTier = UserRole.DEVELOPER },
                                        label = { Text("Khusus Dev") }
                                    )
                                }
                                contentFeedback?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Button(
                                    onClick = {
                                        onCreatePartnerContent(
                                            contentTitle,
                                            contentBody,
                                            contentCategory,
                                            contentLinkUrl.ifBlank { null },
                                            contentTier
                                        ) { ok, msg ->
                                            contentFeedback = msg
                                            if (ok) {
                                                contentTitle = ""
                                                contentBody = ""
                                                contentLinkUrl = ""
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                    Text("Simpan ke Vault")
                                }
                            }
                        }
                    }
                }

                // Composer Iklan (Partner = SMALL saja, Developer = ukuran bebas)
                item {
                    Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                    Text(
                        text = "Pasang Iklan Nivora",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(NivoraRadius.Card),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.padding(top = NivoraSpacing.Sm)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(NivoraSpacing.Lg),
                            verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)) {
                                Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = if (role == UserRole.DEVELOPER) {
                                        "Mode Developer: ukuran bebas, foto, & situs"
                                    } else {
                                        "Mode Partner: khusus ukuran kecil (64dp)"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            OutlinedTextField(
                                value = adTitle,
                                onValueChange = { adTitle = it },
                                label = { Text("Judul iklan") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ad_title_input")
                            )
                            OutlinedTextField(
                                value = adDescription,
                                onValueChange = { adDescription = it },
                                label = { Text("Deskripsi singkat (opsional)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = adTargetUrl,
                                onValueChange = { adTargetUrl = it },
                                label = { Text("Tautan situs (https://...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = adImageUrl,
                                onValueChange = { adImageUrl = it },
                                label = { Text("URL foto iklan opsional (https://...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text("Ukuran iklan", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                val availableSizes = if (role == UserRole.DEVELOPER) {
                                    AdSize.entries
                                } else {
                                    listOf(AdSize.SMALL)
                                }
                                availableSizes.forEach { sz ->
                                    FilterChip(
                                        selected = adSize == sz,
                                        onClick = { adSize = sz },
                                        label = { Text(sz.label) }
                                    )
                                }
                            }

                            Text("Lokasi tampil iklan", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                AdPlacement.entries.forEach { place ->
                                    FilterChip(
                                        selected = adPlacement == place,
                                        onClick = { adPlacement = place },
                                        label = { Text(place.label) },
                                        modifier = Modifier.testTag("ad_placement_${place.name.lowercase()}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Aktifkan iklan sekarang", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = adEnabled, onCheckedChange = { adEnabled = it })
                            }

                            adFeedback?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }

                            Button(
                                onClick = {
                                    onSaveAd(
                                        null,
                                        adTitle,
                                        adDescription,
                                        adTargetUrl,
                                        adImageUrl.ifBlank { null },
                                        if (role == UserRole.DEVELOPER) adSize else AdSize.SMALL,
                                        adPlacement,
                                        adEnabled
                                    ) { ok, msg ->
                                        adFeedback = msg
                                        if (ok) {
                                            adTitle = ""
                                            adDescription = ""
                                            adImageUrl = ""
                                            adTargetUrl = "https://"
                                            adPlacement = AdPlacement.HOME
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ad_publish_button")
                            ) {
                                Text("Terbitkan Iklan")
                            }
                        }
                    }
                }

                // Daftar Iklan Terkelola
                if (managedAds.isNotEmpty()) {
                    item {
                        Text(
                            text = "Iklan Aktif & Terkelola (${managedAds.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    items(managedAds, key = { it.id }) { ad ->
                        val ownerLabel = if (ad.ownerRole == UserRole.DEVELOPER) "Milik Developer" else "Milik Partner"
                        val canDelete = role == UserRole.DEVELOPER || ad.ownerRole != UserRole.DEVELOPER
                        Column(verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)) {
                            AdPlacementCard(ad = ad, onClick = onOpenUrl)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$ownerLabel • ${ad.placement.label}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (ad.ownerRole == UserRole.DEVELOPER) {
                                            NivoraColors.DeveloperBadgeRed
                                        } else {
                                            NivoraColors.PartnerBadgeGold
                                        }
                                    )
                                    Text(
                                        text = "${ad.size.label} • ${if (ad.enabled) "Aktif" else "Nonaktif"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canDelete) {
                                    OutlinedButton(
                                        onClick = { onDeleteAd(ad.id) },
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                        modifier = Modifier.testTag("delete_ad_${ad.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Hapus iklan",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(NivoraSpacing.Xxl)) }
            }
        }
    }
}
