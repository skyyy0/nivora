package com.example.feature.privacy

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.core.model.BlockCategory
import com.example.core.model.BlockRule
import com.example.core.model.BlockedLogItem

/** Layar Pemblokir Tracker & Iklan lengkap (F-10). */
@Composable
fun BlockerScreen(
    blockedCount24h: Int,
    sessionBlockedCount: Int,
    rules: List<BlockRule>,
    logs: List<BlockedLogItem>,
    whitelistedDomains: Set<String>,
    onToggleRule: (BlockRule) -> Unit,
    onAddRule: (String, BlockCategory) -> Unit,
    onToggleWhitelist: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var newPattern by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(BlockCategory.PELACAK) }

    val countsByCategory = remember(logs) {
        BlockCategory.entries.associateWith { cat -> logs.count { it.category == cat } }
    }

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
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text("Pemblokir Tracker", style = MaterialTheme.typography.titleLarge)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = NivoraSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Md)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Md)
                    ) {
                        StatCard(
                            label = "24 jam terakhir",
                            value = blockedCount24h.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = "Sesi saat ini",
                            value = sessionBlockedCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Text("Kategori terblokir", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)) {
                        items(BlockCategory.entries) { cat ->
                            FilterChip(
                                selected = false,
                                onClick = {},
                                label = { Text("${cat.label}: ${countsByCategory[cat] ?: 0}") }
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(NivoraRadius.Card),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(NivoraSpacing.Lg)) {
                            Text("Tambah aturan domain", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                            OutlinedTextField(
                                value = newPattern,
                                onValueChange = { newPattern = it },
                                label = { Text("Host atau pola (misal tracker.contoh.com)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)) {
                                items(BlockCategory.entries) { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                            Button(
                                onClick = {
                                    onAddRule(newPattern, selectedCategory)
                                    newPattern = ""
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_block_rule_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                Text("Tambahkan aturan")
                            }
                        }
                    }
                }

                if (whitelistedDomains.isNotEmpty()) {
                    item {
                        Text("Whitelist domain (${whitelistedDomains.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    items(whitelistedDomains.toList(), key = { "wl_$it" }) { domain ->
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
                                Text(domain, style = MaterialTheme.typography.bodyLarge)
                                IconButton(onClick = { onToggleWhitelist(domain) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus dari whitelist")
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Aturan aktif (${rules.size})", style = MaterialTheme.typography.titleMedium)
                }

                items(rules, key = { it.id }) { rule ->
                    Surface(
                        shape = RoundedCornerShape(NivoraRadius.Small),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.pattern, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    rule.category.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule) })
                        }
                    }
                }

                if (logs.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                        Text("Log blokir terbaru", style = MaterialTheme.typography.titleMedium)
                    }
                    items(logs.take(30), key = { it.id }) { log ->
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Small),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Md)
                            ) {
                                Text(log.blockedHost, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${log.category.label} di ${log.pageDomain} • ${log.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(NivoraSpacing.Xxl)) }
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(NivoraRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(NivoraSpacing.Lg)) {
            Icon(
                Icons.Rounded.Shield,
                contentDescription = null,
                tint = NivoraColors.StatusSafe
            )
            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
