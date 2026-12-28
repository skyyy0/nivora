package com.example.feature.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.BookmarkItem
import com.example.core.model.FolderItem
import com.example.core.model.HistoryItem
import com.example.core.model.ImportSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Layar Bookmark (F-04) dengan folder tingkat tunggal & impor HTML Chrome. */
@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkItem>,
    folders: List<FolderItem>,
    lastImportSummary: ImportSummary?,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onAddFolder: (String) -> Unit,
    onImportHtml: (String) -> Unit,
    onUndoImport: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var showAddFolder by remember { mutableStateOf(false) }

    val htmlPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val html = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!html.isNullOrBlank()) {
                    onImportHtml(html)
                }
            } catch (_: Exception) {
                // Abaikan bila berkas tidak dapat dibaca
            }
        }
    }

    val filtered = remember(bookmarks, selectedFolderId) {
        if (selectedFolderId == null) bookmarks else bookmarks.filter { it.folderId == selectedFolderId }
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    Text("Bookmark", style = MaterialTheme.typography.titleLarge)
                }
                Row {
                    IconButton(onClick = { showAddFolder = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Tambah folder")
                    }
                    IconButton(
                        onClick = { htmlPicker.launch(arrayOf("text/html", "application/xhtml+xml")) },
                        modifier = Modifier.testTag("import_bookmarks_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = "Impor HTML Chrome")
                    }
                }
            }

            if (lastImportSummary != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Xs),
                    shape = RoundedCornerShape(NivoraRadius.Small),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Impor: ${lastImportSummary.addedCount} berhasil, ${lastImportSummary.failedCount} gagal",
                            style = MaterialTheme.typography.labelLarge
                        )
                        TextButton(onClick = onUndoImport) {
                            Icon(Icons.Rounded.Undo, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_undo))
                        }
                    }
                }
            }

            if (folders.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Sm),
                    horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                ) {
                    item {
                        FilterChip(
                            selected = selectedFolderId == null,
                            onClick = { selectedFolderId = null },
                            label = { Text("Semua") }
                        )
                    }
                    items(folders, key = { it.id }) { folder ->
                        FilterChip(
                            selected = selectedFolderId == folder.id,
                            onClick = { selectedFolderId = folder.id },
                            label = { Text(folder.name) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(NivoraSpacing.Xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                    Text("Belum ada bookmark", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Simpan halaman favorit dari menu situs atau impor HTML dari Chrome.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = NivoraSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                ) {
                    items(filtered, key = { it.id }) { bm ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(bm.url) },
                            shape = RoundedCornerShape(NivoraRadius.Card),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NivoraSpacing.Md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(NivoraSpacing.Md))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(bm.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus bookmark", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(NivoraSpacing.Xxl)) }
                }
            }
        }
    }

    if (showAddFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFolder = false },
            title = { Text("Folder baru") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama folder") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddFolder(name)
                    showAddFolder = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddFolder = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

/** Layar Riwayat (F-05) dikelompokkan Hari ini / Kemarin / tanggal. */
@Composable
fun HistoryScreen(
    history: List<HistoryItem>,
    onOpenUrl: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onDeletePeriod: (Int?) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var search by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }

    val grouped = remember(history, search) {
        history.filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.url.contains(search, ignoreCase = true)
        }.groupBy { dayGroupLabel(it.visitedAt) }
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    Text("Riwayat", style = MaterialTheme.typography.titleLarge)
                }
                TextButton(onClick = { showClearDialog = true }) {
                    Text("Bersihkan", color = MaterialTheme.colorScheme.error)
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Cari judul atau URL riwayat") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NivoraSpacing.Lg)
            )
            Spacer(modifier = Modifier.height(NivoraSpacing.Md))

            if (grouped.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(NivoraSpacing.Xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(NivoraSpacing.Md))
                    Text("Riwayat masih kosong", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = NivoraSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
                ) {
                    grouped.forEach { (label, items) ->
                        item(key = "hdr_$label") {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = NivoraSpacing.Sm)
                            )
                        }
                        items(items, key = { it.id }) { entry ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenUrl(entry.url) },
                                shape = RoundedCornerShape(NivoraRadius.Card),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(NivoraSpacing.Md),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(entry.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onDeleteItem(entry.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus riwayat")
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

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Hapus riwayat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)) {
                    Text("Pilih periode riwayat yang ingin dihapus:")
                    TextButton(onClick = { onDeletePeriod(7); showClearDialog = false }) { Text("7 hari terakhir") }
                    TextButton(onClick = { onDeletePeriod(30); showClearDialog = false }) { Text("30 hari terakhir") }
                    TextButton(onClick = { onDeletePeriod(90); showClearDialog = false }) { Text("90 hari terakhir") }
                    TextButton(onClick = { onDeletePeriod(null); showClearDialog = false }) {
                        Text("Hapus semua riwayat", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

private fun dayGroupLabel(epochMillis: Long): String {
    val calNow = Calendar.getInstance()
    val calTarget = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val sameYear = calNow.get(Calendar.YEAR) == calTarget.get(Calendar.YEAR)
    return when {
        sameYear && calNow.get(Calendar.DAY_OF_YEAR) == calTarget.get(Calendar.DAY_OF_YEAR) -> "Hari ini"
        sameYear && calNow.get(Calendar.DAY_OF_YEAR) - calTarget.get(Calendar.DAY_OF_YEAR) == 1 -> "Kemarin"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(epochMillis))
    }
}
