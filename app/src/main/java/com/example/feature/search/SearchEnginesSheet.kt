package com.example.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.SearchEngine
import com.example.core.util.UrlUtils
import java.util.UUID

/** Modal manajemen mesin pencari (F-03) dengan validasi wajib `%s`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchEnginesSheet(
    engines: List<SearchEngine>,
    defaultEngineId: String,
    onSetDefault: (String) -> Unit,
    onSaveEngine: (SearchEngine) -> Boolean,
    onDeleteEngine: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newTemplate by remember { mutableStateOf("") }
    var templateError by remember { mutableStateOf<String?>(null) }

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
                text = "Mesin Pencari",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm)
            ) {
                items(engines, key = { it.id }) { engine ->
                    val isDefault = engine.id == defaultEngineId
                    Surface(
                        shape = RoundedCornerShape(NivoraRadius.Card),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(NivoraSpacing.Md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = engine.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (isDefault) {
                                        Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Default",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    text = engine.urlTemplate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            if (!isDefault) {
                                TextButton(onClick = { onSetDefault(engine.id) }) {
                                    Text("Jadikan default")
                                }
                            }
                            Switch(
                                checked = engine.enabled,
                                onCheckedChange = { checked ->
                                    onSaveEngine(engine.copy(enabled = checked))
                                }
                            )
                            if (!engine.isBuiltIn) {
                                IconButton(onClick = { onDeleteEngine(engine.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus engine")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(NivoraSpacing.Lg))
            Text(
                text = "Tambah mesin kustom",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))

            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Nama mesin") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
            OutlinedTextField(
                value = newTemplate,
                onValueChange = {
                    newTemplate = it
                    templateError = null
                },
                label = { Text("URL template (wajib mengandung %s)") },
                placeholder = { Text("https://contoh.com/search?q=%s") },
                isError = templateError != null,
                supportingText = templateError?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_engine_template_input")
            )
            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))
            Button(
                onClick = {
                    when {
                        newName.isBlank() -> templateError = "Nama mesin pencari wajib diisi."
                        !UrlUtils.isValidEngineTemplate(newTemplate) ->
                            templateError = "URL harus diawali http:// atau https:// dan memuat %s."
                        else -> {
                            val ok = onSaveEngine(
                                SearchEngine(
                                    id = "eng_${UUID.randomUUID().toString().replace("-", "").take(8)}",
                                    name = newName.trim(),
                                    urlTemplate = newTemplate.trim(),
                                    enabled = true,
                                    isBuiltIn = false
                                )
                            )
                            if (ok) {
                                newName = ""
                                newTemplate = ""
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_engine_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(NivoraSpacing.Xs))
                Text("Tambah mesin pencari")
            }
        }
    }
}
