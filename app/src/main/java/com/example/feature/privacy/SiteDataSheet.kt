package com.example.feature.privacy

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.design.NivoraColors
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.BlockedLogItem
import com.example.core.model.CookieItem
import com.example.core.model.CookieUndoSnapshot
import com.example.core.model.GamblingLogItem
import com.example.core.model.SiteDataSnapshot
import com.example.core.model.SiteDataTab
import com.example.core.util.CookieNormalizer
import com.example.core.util.UrlUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Panel Site Data per domain (Cookies, Storage, Diblokir, Navigasi diblokir). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteDataSheet(
    domain: String,
    snapshot: SiteDataSnapshot?,
    loading: Boolean,
    blockedLogsForDomain: List<BlockedLogItem>,
    gamblingLogsForDomain: List<GamblingLogItem>,
    isWhitelisted: Boolean,
    undoSnapshot: CookieUndoSnapshot?,
    onRefresh: () -> Unit,
    onOpenPasteSheet: () -> Unit,
    onUpdateCookie: (CookieItem) -> Unit,
    onDeleteCookie: (CookieItem) -> Unit,
    onClearCookies: () -> Unit,
    onDeleteStorageKey: (String) -> Unit,
    onClearAllSiteData: () -> Unit,
    onToggleWhitelist: () -> Unit,
    onUndo: () -> Unit,
    onExportText: () -> String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(SiteDataTab.COOKIES) }
    var searchQuery by remember { mutableStateOf("") }
    var editingCookie by remember { mutableStateOf<CookieItem?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    val revealedKeys = remember { mutableStateMapOf<String, Boolean>() }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Site Data",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "$domain • ${UrlUtils.formatBytes(snapshot?.approxBytes ?: 0L)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan Site Data")
                }
            }

            if (undoSnapshot != null && undoSnapshot.domain == domain) {
                Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                Surface(
                    shape = RoundedCornerShape(NivoraRadius.Small),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Snapshot sebelumnya tersedia",
                            style = MaterialTheme.typography.labelLarge
                        )
                        TextButton(onClick = onUndo, modifier = Modifier.testTag("cookie_undo_button")) {
                            Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_undo))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(NivoraSpacing.Md))

            PrimaryTabRow(selectedTabIndex = activeTab.ordinal) {
                SiteDataTab.entries.forEach { tab ->
                    val count = when (tab) {
                        SiteDataTab.COOKIES -> snapshot?.cookies?.size ?: 0
                        SiteDataTab.STORAGE -> (snapshot?.localStorage?.size ?: 0) + (snapshot?.sessionStorage?.size ?: 0)
                        SiteDataTab.BLOCKED -> blockedLogsForDomain.size
                        SiteDataTab.GAMBLING -> gamblingLogsForDomain.size
                    }
                    Tab(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        text = { Text("${tab.label} ($count)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("site_data_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(NivoraSpacing.Md))

            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                when (activeTab) {
                    SiteDataTab.COOKIES -> {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Filter nama cookie") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                        ) {
                            Button(
                                onClick = onOpenPasteSheet,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cookie_paste_replace_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                Text("Paste Cookie")
                            }
                            OutlinedButton(onClick = { showExportDialog = true }) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                Text("Ekspor")
                            }
                        }

                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))

                        val filteredCookies = snapshot?.cookies.orEmpty()
                            .filter { searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true) }
                            .sortedBy { it.name.lowercase() }

                        if (filteredCookies.isEmpty()) {
                            Text(
                                text = "Tidak ada cookie aktif untuk $domain.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = NivoraSpacing.Lg)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp),
                                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                items(filteredCookies, key = { "${it.name}_${it.path}" }) { cookie ->
                                    val keyId = "${cookie.name}_${cookie.path}"
                                    val revealed = revealedKeys[keyId] == true
                                    CookieCard(
                                        cookie = cookie,
                                        revealed = revealed,
                                        onToggleReveal = { revealedKeys[keyId] = !revealed },
                                        onEdit = { editingCookie = cookie },
                                        onDelete = { onDeleteCookie(cookie) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                            TextButton(onClick = onClearCookies) {
                                Text("Hapus semua cookie situs ini", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    SiteDataTab.STORAGE -> {
                        val ls = snapshot?.localStorage.orEmpty()
                        val ss = snapshot?.sessionStorage.orEmpty()
                        if (ls.isEmpty() && ss.isEmpty()) {
                            Text(
                                text = "localStorage dan sessionStorage kosong untuk $domain.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = NivoraSpacing.Lg)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp),
                                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                if (ls.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "localStorage (${ls.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    items(ls, key = { "ls_${it.key}" }) { entry ->
                                        StorageEntryRow(
                                            keyName = entry.key,
                                            value = entry.value,
                                            onDelete = { onDeleteStorageKey(entry.key) }
                                        )
                                    }
                                }
                                if (ss.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "sessionStorage (${ss.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    items(ss, key = { "ss_${it.key}" }) { entry ->
                                        StorageEntryRow(
                                            keyName = entry.key,
                                            value = entry.value,
                                            onDelete = null
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                        OutlinedButton(
                            onClick = { showClearAllDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Hapus semua data situs $domain", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    SiteDataTab.BLOCKED -> {
                        Surface(
                            shape = RoundedCornerShape(NivoraRadius.Card),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (isWhitelisted) NivoraColors.StatusWarning else NivoraColors.StatusSafe
                                    )
                                    Spacer(modifier = Modifier.width(NivoraSpacing.Sm))
                                    Column {
                                        Text("Whitelist domain", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            if (isWhitelisted) "Pemblokiran dinonaktifkan untuk situs ini"
                                            else "Iklan & tracker diblokir otomatis",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(checked = isWhitelisted, onCheckedChange = { onToggleWhitelist() })
                            }
                        }

                        Spacer(modifier = Modifier.height(NivoraSpacing.Md))

                        if (blockedLogsForDomain.isEmpty()) {
                            Text(
                                text = "Belum ada tracker yang diblokir pada $domain.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = NivoraSpacing.Md)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                items(blockedLogsForDomain, key = { it.id }) { log ->
                                    Surface(
                                        shape = RoundedCornerShape(NivoraRadius.Small),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(NivoraSpacing.Md)
                                        ) {
                                            Text(log.blockedHost, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "${log.category.label} • ${log.reason}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SiteDataTab.GAMBLING -> {
                        if (gamblingLogsForDomain.isEmpty()) {
                            Text(
                                text = "Belum ada pengalihan atau peringatan situs judi yang tercatat untuk $domain.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = NivoraSpacing.Md)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                            ) {
                                items(gamblingLogsForDomain, key = { it.id }) { log ->
                                    val timeStr = SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID"))
                                        .format(Date(log.timestamp))
                                    Surface(
                                        shape = RoundedCornerShape(NivoraRadius.Small),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(NivoraSpacing.Md)
                                        ) {
                                            Text(
                                                text = "${log.action.label} • ${log.domain}",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "${log.category} • ${log.rule} • $timeStr",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingCookie?.let { cookie ->
        var valueText by remember(cookie) { mutableStateOf(cookie.value) }
        AlertDialog(
            onDismissRequest = { editingCookie = null },
            title = { Text("Edit cookie: ${cookie.name}") },
            text = {
                Column {
                    Text("Path: ${cookie.path}", style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = { Text("Nilai cookie") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateCookie(cookie.copy(value = valueText.trim()))
                    editingCookie = null
                }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCookie = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Ekspor Cookie $domain?") },
            text = { Text(stringResource(R.string.cookie_export_warning)) },
            confirmButton = {
                Button(onClick = {
                    showExportDialog = false
                    val content = onExportText()
                    try {
                        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                        val safeDomain = domain.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        val file = File(exportDir, "cookies_$safeDomain.txt")
                        file.writeText(content)
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Ekspor cookie"))
                    } catch (_: Exception) {
                        // Gagal menulis file export
                    }
                }) {
                    Text("Ekspor")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Hapus semua data $domain?") },
            text = { Text("Tindakan ini menghapus cookie, storage lokal, dan cache domain ini.") },
            confirmButton = {
                Button(onClick = {
                    showClearAllDialog = false
                    onClearAllSiteData()
                }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun CookieCard(
    cookie: CookieItem,
    revealed: Boolean,
    onToggleReveal: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(NivoraRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NivoraSpacing.Md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = cookie.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(onClick = onToggleReveal) {
                        Icon(
                            imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (revealed) "Sembunyikan nilai" else "Tampilkan nilai",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit cookie", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Hapus cookie",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = if (revealed) cookie.value else CookieNormalizer.maskValue(cookie.value),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(NivoraSpacing.Xs))

            Row(horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)) {
                FilterChip(
                    selected = cookie.isSession,
                    onClick = {},
                    enabled = false,
                    label = { Text(CookieNormalizer.formatExpiryLabel(cookie.expiresAt)) }
                )
                FilterChip(
                    selected = false,
                    onClick = {},
                    enabled = false,
                    label = { Text(cookie.path) }
                )
                if (cookie.secure) {
                    FilterChip(
                        selected = false,
                        onClick = {},
                        enabled = false,
                        label = { Text("Secure") }
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageEntryRow(
    keyName: String,
    value: String,
    onDelete: (() -> Unit)?
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(NivoraRadius.Small),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NivoraSpacing.Md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = keyName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Hapus kunci",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) 12 else 2,
                overflow = TextOverflow.Ellipsis
            )
            if (value.length > 80) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Ringkas" else "Perluas")
                }
            }
        }
    }
}
