package com.example.feature.partner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.AdItem
import com.example.core.model.AdSize
import com.example.core.model.UserRole
import com.example.core.util.UrlUtils

/**
 * Menampilkan slot iklan nyata dari Firestore.
 * Tidak pernah menampilkan iklan dummy bila koleksi kosong.
 */
@Composable
fun AdPlacementCard(
    ad: AdItem,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    darkBackdrop: Boolean = false
) {
    val bgColor = if (darkBackdrop) NivoraColors.GlassDarkTint else MaterialTheme.colorScheme.surface
    val titleColor = if (darkBackdrop) NivoraColors.GlassOnWallpaper else MaterialTheme.colorScheme.onSurface
    val bodyColor = if (darkBackdrop) NivoraColors.GlassOnWallpaperMuted else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (darkBackdrop) NivoraColors.GlassSpecularBorder else MaterialTheme.colorScheme.outline

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ad.size.heightDp.dp)
            .clip(RoundedCornerShape(NivoraRadius.Card))
            .clickable { onClick(ad.targetUrl) }
            .testTag("ad_card_${ad.id}"),
        shape = RoundedCornerShape(NivoraRadius.Card),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        if (ad.size == AdSize.SMALL || ad.size == AdSize.BANNER) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!ad.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ad.imageUrl,
                        contentDescription = ad.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(NivoraRadius.Small))
                    )
                    Spacer(modifier = Modifier.width(NivoraSpacing.Md))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
                    ) {
                        AdDisclosurePill(ad.ownerRole)
                        Text(
                            text = UrlUtils.extractDomain(ad.targetUrl),
                            style = MaterialTheme.typography.labelSmall,
                            color = bodyColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = ad.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (ad.description.isNotBlank() && ad.size == AdSize.BANNER) {
                        Text(
                            text = ad.description,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = bodyColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = "Buka tautan iklan",
                    tint = bodyColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(NivoraSpacing.Md)
            ) {
                if (!ad.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ad.imageUrl,
                        contentDescription = ad.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (ad.size == AdSize.FULL) 160.dp else 112.dp)
                            .clip(RoundedCornerShape(NivoraRadius.Small))
                    )
                    Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                ) {
                    AdDisclosurePill(ad.ownerRole)
                    Text(
                        text = UrlUtils.extractDomain(ad.targetUrl),
                        style = MaterialTheme.typography.labelSmall,
                        color = bodyColor
                    )
                }
                Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                Text(
                    text = ad.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (ad.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                    Text(
                        text = ad.description,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = bodyColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AdDisclosurePill(role: UserRole) {
    val label = if (role == UserRole.DEVELOPER) "Iklan Resmi" else "Iklan Partner"
    val tint = if (role == UserRole.DEVELOPER) NivoraColors.DeveloperBadgeRed else NivoraColors.PartnerBadgeGold
    Surface(
        shape = RoundedCornerShape(NivoraRadius.Pill),
        color = tint.copy(alpha = 0.16f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = NivoraSpacing.Sm, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
        ) {
            if (role == UserRole.DEVELOPER) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = tint
            )
        }
    }
}
