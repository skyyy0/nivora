package com.example.feature.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.perf.ChipsetBrand
import com.example.core.perf.DevicePerformanceProfile
import com.example.core.perf.PerformanceTier
import java.util.Locale

@DrawableRes
fun chipsetBrandDrawable(brand: ChipsetBrand): Int = when (brand) {
    ChipsetBrand.SNAPDRAGON -> R.drawable.ic_chip_snapdragon
    ChipsetBrand.MEDIATEK -> R.drawable.ic_chip_mediatek
    ChipsetBrand.EXYNOS -> R.drawable.ic_chip_exynos
    ChipsetBrand.TENSOR -> R.drawable.ic_chip_tensor
    ChipsetBrand.UNISOC -> R.drawable.ic_chip_unisoc
    ChipsetBrand.GENERIC -> R.drawable.ic_chip_generic
}

/** Logo vektor ringkas sesuai merek chipset yang terdeteksi pada perangkat. */
@Composable
fun ChipsetLogoBadge(
    brand: ChipsetBrand,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = chipsetBrandDrawable(brand)),
        contentDescription = "Logo chipset ${brand.displayName}",
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(NivoraSpacing.Sm))
    )
}

/**
 * Dialog kalibrasi satu kali saat Nivora pertama kali dipasang (atau dipicu ulang dari Pengaturan)
 * untuk membaca chipset, RAM, CPU, refresh rate layar, dan OpenGL ES perangkat.
 */
@Composable
fun DeviceCalibrationDialog(
    profile: DevicePerformanceProfile,
    inProgress: Boolean,
    statusLabel: String,
    onContinue: () -> Unit
) {
    val ramText = remember(profile.specs.totalRamGb) {
        String.format(Locale.US, "%.1f GB", profile.specs.totalRamGb)
    }
    val hzText = remember(profile.specs.refreshRateHz, profile.specs.maxRefreshRateHz) {
        if (profile.specs.maxRefreshRateHz > profile.specs.refreshRateHz) {
            "${profile.specs.refreshRateHz} Hz (maks ${profile.specs.maxRefreshRateHz} Hz)"
        } else {
            "${profile.specs.maxRefreshRateHz} Hz"
        }
    }
    val tierColor = when (profile.effectiveTier) {
        PerformanceTier.HIGH -> NivoraColors.StatusSafe
        PerformanceTier.BALANCED -> MaterialTheme.colorScheme.primary
        PerformanceTier.LOW -> NivoraColors.StatusWarning
    }

    Dialog(
        onDismissRequest = { if (!inProgress) onContinue() },
        properties = DialogProperties(
            dismissOnBackPress = !inProgress,
            dismissOnClickOutside = !inProgress
        )
    ) {
        Surface(
            shape = RoundedCornerShape(NivoraRadius.Sheet),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(NivoraSpacing.Xl),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Md)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Md)
                ) {
                    ChipsetLogoBadge(brand = profile.specs.brand, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (inProgress) "Menyesuaikan Engine" else "Engine Siap Digunakan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (inProgress) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(NivoraRadius.Pill))
                    )
                }

                Surface(
                    shape = RoundedCornerShape(NivoraRadius.Card),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(NivoraSpacing.Md),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SpecRow(label = "Chipset", value = profile.specs.chipsetLabel)
                        SpecRow(label = "RAM & CPU", value = "$ramText • ${profile.specs.cpuCores} core")
                        SpecRow(label = "Layar", value = hzText)
                        SpecRow(label = "Grafis", value = "OpenGL ES ${profile.specs.glEsVersion}")
                        SpecRow(label = "Arsitektur", value = profile.specs.primaryAbi)
                    }
                }

                AnimatedVisibility(visible = !inProgress, enter = fadeIn()) {
                    Surface(
                        shape = RoundedCornerShape(NivoraRadius.Small),
                        color = tierColor.copy(alpha = 0.14f),
                        border = BorderStroke(0.5.dp, tierColor.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(NivoraSpacing.Md)
                        ) {
                            Text(
                                text = "Profil aktif: ${profile.effectiveTier.label}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = tierColor
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = profile.effectiveTier.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Button(
                    onClick = onContinue,
                    enabled = !inProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calibration_continue_button")
                ) {
                    Text(if (inProgress) "Mohon tunggu..." else "Mulai Nivora")
                }
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(NivoraSpacing.Sm))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
