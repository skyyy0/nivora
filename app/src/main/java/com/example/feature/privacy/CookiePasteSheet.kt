package com.example.feature.privacy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.ApplyCookieResult
import com.example.core.model.ConflictResolution
import com.example.core.model.CookieDiff
import com.example.core.model.CookieItem
import com.example.core.util.CookieNormalizer

/** Layar B — Paste & Normalisasi Cookie (F-08): tempel -> parse -> normalisasi -> pratinjau -> terapkan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookiePasteSheet(
    domain: String,
    existingCookies: List<CookieItem>,
    onApplyDiff: (CookieDiff, (ApplyCookieResult) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    var replaceMode by remember { mutableStateOf(false) }
    var previewDiff by remember { mutableStateOf<CookieDiff?>(null) }
    var applying by remember { mutableStateOf(false) }
    var applyResult by remember { mutableStateOf<ApplyCookieResult?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = NivoraRadius.Sheet, topEnd = NivoraRadius.Sheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NivoraSpacing.Lg)
                .padding(bottom = NivoraSpacing.Xxl)
        ) {
            Text(
                text = "Paste & Normalisasi Cookie",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = domain,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(NivoraSpacing.Md))

            if (applyResult != null) {
                val res = applyResult
                Surface(
                    shape = RoundedCornerShape(NivoraRadius.Card),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(NivoraSpacing.Lg)
                    ) {
                        Text(
                            text = "Penerapan selesai",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                        Text(
                            text = "${res?.successCount ?: 0} berhasil diterapkan • ${res?.failedCount ?: 0} gagal",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                        Text(
                            text = "Snapshot sebelum penerapan tersimpan terenkripsi. Tombol Urungkan tersedia di panel Site Data.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Spacer(modifier = Modifier.height(NivoraSpacing.Lg))
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_close))
                }
            } else if (previewDiff == null) {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Tempel cookie mentah (a=1; b=2 atau Set-Cookie)") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cookie_paste_input")
                )

                Spacer(modifier = Modifier.height(NivoraSpacing.Sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mode ganti total", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Hapus cookie lama yang tidak ada dalam daftar tempelan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = replaceMode, onCheckedChange = { replaceMode = it })
                }

                Spacer(modifier = Modifier.height(NivoraSpacing.Md))

                Button(
                    onClick = {
                        val normalized = CookieNormalizer.parseAndNormalize(rawText, domain)
                        previewDiff = CookieNormalizer.buildDiff(existingCookies, normalized, replaceMode)
                    },
                    enabled = rawText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cookie_preview_button")
                ) {
                    Text("Normalisasi & Pratinjau Diff")
                }
            } else {
                val diff = previewDiff ?: return@Column
                val unresolvedConflicts = diff.conflicts.any { it.resolution == null }

                // Peringatan risiko cookie sesi
                if (diff.sessionCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(NivoraRadius.Small),
                        color = NivoraColors.StatusWarning.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, NivoraColors.StatusWarning.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(NivoraSpacing.Md),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = NivoraColors.StatusWarning
                            )
                            Spacer(modifier = Modifier.width(NivoraSpacing.Sm))
                            Text(
                                text = "${diff.sessionCount} cookie sesi terdeteksi. ${stringResource(R.string.cookie_paste_warning)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                ) {
                    item {
                        Text(
                            text = "Tambah: ${diff.toAdd.size} • Ganti: ${diff.toReplace.size} • Hapus: ${diff.toRemove.size} • Bentrok: ${diff.conflicts.size} • Kedaluwarsa dibuang: ${diff.expiredDropped.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (diff.duplicateNotes.isNotEmpty()) {
                        item {
                            Text(
                                text = diff.duplicateNotes.joinToString("\n"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Resolusi bentrok nama sama, path berbeda (tidak pernah ditimpa diam-diam!)
                    itemsIndexed(diff.conflicts) { index, conflict ->
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Small),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        ) {
                            Column(modifier = Modifier.padding(NivoraSpacing.Md)) {
                                Text(
                                    text = "Bentrok: '${conflict.incoming.name}' — nama sama, path berbeda (${conflict.existing.path} vs ${conflict.incoming.path})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(NivoraSpacing.Xs))
                                Row(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)) {
                                    FilterChip(
                                        selected = conflict.resolution == ConflictResolution.REPLACE,
                                        onClick = {
                                            previewDiff = diff.copy(
                                                conflicts = diff.conflicts.mapIndexed { i, c ->
                                                    if (i == index) c.copy(resolution = ConflictResolution.REPLACE) else c
                                                }
                                            )
                                        },
                                        label = { Text("Ganti") }
                                    )
                                    FilterChip(
                                        selected = conflict.resolution == ConflictResolution.KEEP_SEPARATE,
                                        onClick = {
                                            previewDiff = diff.copy(
                                                conflicts = diff.conflicts.mapIndexed { i, c ->
                                                    if (i == index) c.copy(resolution = ConflictResolution.KEEP_SEPARATE) else c
                                                }
                                            )
                                        },
                                        label = { Text("Simpan terpisah") }
                                    )
                                    FilterChip(
                                        selected = conflict.resolution == ConflictResolution.CANCEL,
                                        onClick = {
                                            previewDiff = diff.copy(
                                                conflicts = diff.conflicts.mapIndexed { i, c ->
                                                    if (i == index) c.copy(resolution = ConflictResolution.CANCEL) else c
                                                }
                                            )
                                        },
                                        label = { Text("Batalkan") }
                                    )
                                }
                            }
                        }
                    }

                    itemsIndexed(diff.toAdd) { _, c ->
                        DiffRow(prefix = "TAMBAH", cookie = c)
                    }
                    itemsIndexed(diff.toReplace) { _, pair ->
                        DiffRow(prefix = "GANTI", cookie = pair.second)
                    }
                    itemsIndexed(diff.toRemove) { _, c ->
                        DiffRow(prefix = "HAPUS", cookie = c)
                    }
                }

                Spacer(modifier = Modifier.height(NivoraSpacing.Md))

                Row(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)) {
                    OutlinedButton(
                        onClick = { previewDiff = null },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Edit teks")
                    }
                    Button(
                        onClick = {
                            applying = true
                            onApplyDiff(diff) { result ->
                                applying = false
                                applyResult = result
                            }
                        },
                        enabled = !applying && !unresolvedConflicts,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cookie_apply_button")
                    ) {
                        if (applying) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                        } else {
                            Text(stringResource(R.string.action_apply))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiffRow(prefix: String, cookie: CookieItem) {
    Surface(
        shape = RoundedCornerShape(NivoraRadius.Small),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "[$prefix] ${cookie.name} (${cookie.path})",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "${CookieNormalizer.maskValue(cookie.value)} • ${CookieNormalizer.formatExpiryLabel(cookie.expiresAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
