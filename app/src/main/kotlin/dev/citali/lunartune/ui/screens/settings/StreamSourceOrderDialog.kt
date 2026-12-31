/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package dev.citali.lunartune.ui.screens.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.PreferredStreamSource
import dev.citali.lunartune.modules.MonochromeDefaultServer
import dev.citali.lunartune.modules.MonochromeServerKey
import dev.citali.lunartune.modules.StreamSourceCheck
import dev.citali.lunartune.modules.checkStreamSource
import dev.citali.lunartune.modules.currentMonochromeServer
import dev.citali.lunartune.ui.component.DefaultDialog
import dev.citali.lunartune.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

// mirrors the queue row's trailing affordances: a 48dp touch box holding a 24dp icon
private val TrailingIconBoxSize = 48.dp
private val TrailingIconSize = 24.dp

/**
 * The stream priority dialog — the same reorderable-list pattern as the lyrics provider
 * order: numbered rows, drag handles, first row highlighted. YouTube Music included.
 *
 * The trailing three dots open the per-source menu the old modules page had: probe the
 * source, and for a self-hostable one (Monochrome) point it at a different server.
 */
@Composable
fun StreamSourceOrderDialog(
    initialOrder: List<PreferredStreamSource>,
    onDismiss: () -> Unit,
    onConfirm: (List<PreferredStreamSource>) -> Unit,
) {
    val sources = remember { mutableStateListOf(*initialOrder.toTypedArray()) }
    val lazyListState = rememberLazyListState()
    val reorderableState =
        rememberReorderableLazyListState(lazyListState) { from, to ->
            val item = sources.removeAt(from.index)
            sources.add(to.index, item)
        }

    var menuSource by remember { mutableStateOf<PreferredStreamSource?>(null) }
    var serverSource by remember { mutableStateOf<PreferredStreamSource?>(null) }
    // keyed by source so a check survives scrolling the row out of the composition, and
    // survives being re-run: the last answer is simply replaced
    val checks = remember { mutableStateMapOf<PreferredStreamSource, StreamSourceCheck>() }
    var checkingSource by remember { mutableStateOf<PreferredStreamSource?>(null) }
    val scope = rememberCoroutineScope()

    fun runCheck(source: PreferredStreamSource) {
        checkingSource = source
        scope.launch {
            val result = withContext(Dispatchers.IO) { checkStreamSource(source) }
            checks[source] = result
            checkingSource = null
        }
    }

    DefaultDialog(
        onDismiss = onDismiss,
        constrainContentHeight = true,
        buttons = {
            TextButton(
                onClick = onDismiss,
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            ) {
                Text(stringResource(android.R.string.cancel))
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { onConfirm(sources.toList()) },
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
    ) {
        Column(modifier = Modifier.padding(top = 4.dp)) {
            Text(
                text = stringResource(R.string.stream_priority_order),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            LazyColumn(
                state = lazyListState,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp),
            ) {
                itemsIndexed(sources, key = { _, item -> item.name }) { index, source ->
                    ReorderableItem(reorderableState, key = source.name) {
                        val isFirst = index == 0
                        val containerColor =
                            if (isFirst) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        val contentColor =
                            if (isFirst) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        val check = checks[source]

                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = if (index < sources.size - 1) 6.dp else 0.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(containerColor)
                                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor.copy(alpha = 0.7f),
                                modifier = Modifier.size(24.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = source.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor,
                                )
                                val label =
                                    when {
                                        checkingSource == source -> stringResource(R.string.stream_source_checking)
                                        check == null -> null
                                        check.reachable ->
                                            stringResource(R.string.stream_source_answering, check.latencyMs)
                                        else ->
                                            stringResource(
                                                R.string.stream_source_not_answering,
                                                check.detail ?: check.host,
                                            )
                                    }
                                if (label != null) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color =
                                            when {
                                                checkingSource == source -> contentColor.copy(alpha = 0.7f)
                                                check?.reachable == true -> MaterialTheme.colorScheme.tertiary
                                                else -> MaterialTheme.colorScheme.error
                                            },
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            // the pair mirrors the queue row: a 48dp touch target each, 24dp icons
                            Box {
                                IconButton(
                                    onClick = { menuSource = source },
                                    modifier = Modifier.size(TrailingIconBoxSize),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_vert),
                                        contentDescription = stringResource(R.string.source),
                                        tint = contentColor.copy(alpha = 0.6f),
                                        modifier = Modifier.size(TrailingIconSize),
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuSource == source,
                                    onDismissRequest = { menuSource = null },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.stream_source_check_status)) },
                                        onClick = {
                                            menuSource = null
                                            runCheck(source)
                                        },
                                    )
                                    if (sourceHasCustomServer(source)) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.stream_source_custom_server)) },
                                            onClick = {
                                                menuSource = null
                                                serverSource = source
                                            },
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { },
                                modifier =
                                    Modifier
                                        .size(TrailingIconBoxSize)
                                        .draggableHandle(),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.drag_handle),
                                    contentDescription = null,
                                    tint = contentColor.copy(alpha = 0.6f),
                                    modifier = Modifier.size(TrailingIconSize),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    serverSource?.let { editing ->
        StreamSourceServerDialog(
            source = editing,
            onDismiss = { serverSource = null },
        )
    }
}

/** Only self-hostable sources get a server field; today that is Monochrome alone. */
private fun sourceHasCustomServer(source: PreferredStreamSource?): Boolean =
    source == PreferredStreamSource.MONOCHROME

/**
 * Points Monochrome at another host. Writing [MonochromeServerKey] is what
 * `MonochromeStreamResolver` reads, and blank restores the built-in address.
 */
@Composable
private fun StreamSourceServerDialog(
    source: PreferredStreamSource,
    onDismiss: () -> Unit,
) {
    val stored = rememberPreference(MonochromeServerKey, "")
    var draft by remember(source) { mutableStateOf(stored.value) }
    val trimmed = draft.trim().trimEnd('/')
    val changed = trimmed != stored.value.trim()
    val looksLikeUrl = trimmed.isEmpty() || trimmed.startsWith("http://") || trimmed.startsWith("https://")

    DefaultDialog(
        onDismiss = onDismiss,
        buttons = {
            TextButton(
                onClick = {
                    stored.value = ""
                    onDismiss()
                },
                enabled = trimmed.isNotEmpty(),
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.stream_source_reset_server))
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = {
                    stored.value = trimmed
                    onDismiss()
                },
                enabled = changed && looksLikeUrl,
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.module_field_save))
            }
        },
    ) {
        Column(
            modifier = Modifier.padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stream_source_server_title, source.displayName),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.stream_source_server_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                placeholder = { Text(MonochromeDefaultServer) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                isError = !looksLikeUrl,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.stream_source_current_server, currentMonochromeServer()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
