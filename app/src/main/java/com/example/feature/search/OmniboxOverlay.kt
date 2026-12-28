package com.example.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.NivoraRadius
import com.example.core.design.NivoraSpacing
import com.example.core.model.SearchEngine
import com.example.core.model.SuggestionItem
import com.example.core.model.SuggestionSource

/** Overlay Omnibox fokus dengan chip mesin pencari aktif & suggestion tiga sumber. */
@Composable
fun OmniboxOverlay(
    query: String,
    activeEngine: SearchEngine,
    engines: List<SearchEngine>,
    suggestions: List<SuggestionItem>,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onSelectEngine: (SearchEngine) -> Unit,
    onManageEngines: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .padding(horizontal = NivoraSpacing.Lg, vertical = NivoraSpacing.Md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("omnibox_close")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(stringResource(R.string.omnibox_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(NivoraRadius.Pill),
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Hapus teks")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit(query) }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("omnibox_input")
                )
            }

            Spacer(modifier = Modifier.height(NivoraSpacing.Md))

            // Chip mesin pencari aktif + override cepat (F-03)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(NivoraSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(engines.filter { it.enabled }, key = { it.id }) { engine ->
                    FilterChip(
                        selected = engine.id == activeEngine.id,
                        onClick = { onSelectEngine(engine) },
                        label = { Text(engine.name) },
                        modifier = Modifier.testTag("engine_chip_${engine.id}")
                    )
                }
                item {
                    IconButton(onClick = onManageEngines, modifier = Modifier.testTag("manage_engines_btn")) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Kelola mesin pencari",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(NivoraSpacing.Sm))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(NivoraSpacing.Xs)
            ) {
                items(suggestions, key = { "${it.source.name}_${it.url ?: it.text}" }) { item ->
                    SuggestionRow(
                        item = item,
                        onClick = { onSubmit(item.url ?: item.text) },
                        onFill = { onQueryChange(item.url ?: item.text) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    item: SuggestionItem,
    onClick: () -> Unit,
    onFill: () -> Unit
) {
    val icon = when (item.source) {
        SuggestionSource.BOOKMARK -> Icons.Rounded.Bookmark
        SuggestionSource.RIWAYAT -> Icons.Rounded.History
        SuggestionSource.WEB -> Icons.Rounded.Public
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(NivoraRadius.Small),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NivoraSpacing.Md, vertical = NivoraSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.source.label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(NivoraSpacing.Md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.text,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.source.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!item.url.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(NivoraSpacing.Sm))
                        Text(
                            text = item.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            IconButton(onClick = onFill) {
                Icon(
                    imageVector = Icons.Rounded.NorthWest,
                    contentDescription = "Masukkan ke kolom pencarian",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
