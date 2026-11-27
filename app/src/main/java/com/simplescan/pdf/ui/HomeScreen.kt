package com.simplescan.pdf.ui

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simplescan.pdf.R
import com.simplescan.pdf.ScanDoc
import com.simplescan.pdf.SortOrder
import java.text.DateFormat
import java.util.Date

/** Onglet 0 = documents, onglet 1 = cartes d'identité. */
const val TAB_DOCUMENTS = 0
const val TAB_IDS = 1

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    docs: List<ScanDoc>,
    totalCount: Int,
    tab: Int,
    onTabChange: (Int) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    sort: SortOrder,
    onSortChange: (SortOrder) -> Unit,
    selection: List<String>,
    onToggleSelect: (ScanDoc) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: () -> Unit,
    onMergeSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onScan: () -> Unit,
    onScanId: () -> Unit,
    onOpen: (ScanDoc) -> Unit,
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val selecting = selection.isNotEmpty()
    val isDocuments = tab == TAB_DOCUMENTS

    if (showAbout) AboutDialog(onDismiss = { showAbout = false })

    BackHandler(enabled = searching && !selecting) {
        searching = false
        onQueryChange("")
    }

    Scaffold(
        topBar = {
            Column {
                when {
                    selecting -> SelectionTopBar(
                        count = selection.size,
                        canMerge = isDocuments,
                        onClear = onClearSelection,
                        onShare = onShareSelected,
                        onMerge = onMergeSelected,
                        onDelete = onDeleteSelected,
                    )

                    searching -> SearchTopBar(
                        query = query,
                        onQueryChange = onQueryChange,
                        onClose = {
                            searching = false
                            onQueryChange("")
                        },
                    )

                    else -> MainTopBar(
                        showSearch = totalCount > 0,
                        showSort = totalCount > 1,
                        sort = sort,
                        onSortChange = onSortChange,
                        onSearch = { searching = true },
                        onAbout = { showAbout = true },
                    )
                }
                if (!selecting) {
                    TabRow(selectedTabIndex = tab) {
                        Tab(
                            selected = isDocuments,
                            onClick = { onTabChange(TAB_DOCUMENTS) },
                            text = { Text(stringResource(R.string.tab_documents)) },
                        )
                        Tab(
                            selected = !isDocuments,
                            onClick = { onTabChange(TAB_IDS) },
                            text = { Text(stringResource(R.string.tab_ids)) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (!selecting) {
                ExtendedFloatingActionButton(
                    onClick = if (isDocuments) onScan else onScanId,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = {
                        Text(
                            stringResource(if (isDocuments) R.string.scan else R.string.scan_id),
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                )
            }
        },
    ) { padding ->
        when {
            totalCount == 0 -> EmptyMessage(
                title = stringResource(if (isDocuments) R.string.empty_title else R.string.empty_ids_title),
                hint = stringResource(if (isDocuments) R.string.empty_hint else R.string.empty_ids_hint),
                modifier = Modifier.padding(padding),
            )

            docs.isEmpty() -> EmptyMessage(
                title = stringResource(R.string.no_results),
                hint = stringResource(R.string.no_results_hint),
                modifier = Modifier.padding(padding),
            )

            else -> {
                val context = LocalContext.current
                val haptics = LocalHapticFeedback.current
                val dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    // marge en bas pour que le bouton Scanner ne cache pas le dernier document
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(docs, key = { it.file.absolutePath }) { doc ->
                        val position = selection.indexOf(doc.file.absolutePath)
                        val isSelected = position >= 0
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { if (selecting) onToggleSelect(doc) else onOpen(doc) },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleSelect(doc)
                                    },
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PdfThumbnail(
                                    file = doc.file,
                                    modifier = Modifier.size(width = 56.dp, height = 78.dp),
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        doc.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        dateFormat.format(Date(doc.modified)) + "\n" +
                                            context.resources.getQuantityString(
                                                R.plurals.pages, doc.pages, doc.pages
                                            ) + " · " + Formatter.formatShortFileSize(context, doc.size),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                if (selecting) {
                                    SelectionBadge(selected = isSelected, order = position + 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainTopBar(
    showSearch: Boolean,
    showSort: Boolean,
    sort: SortOrder,
    onSortChange: (SortOrder) -> Unit,
    onSearch: () -> Unit,
    onAbout: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    CenterAlignedTopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        actions = {
            if (showSearch) {
                IconButton(onClick = onSearch) {
                    Icon(Icons.Default.Search, stringResource(R.string.search))
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, stringResource(R.string.more))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (showSort) {
                        SortItem(R.string.sort_newest, SortOrder.NEWEST, sort) {
                            menuOpen = false
                            onSortChange(it)
                        }
                        SortItem(R.string.sort_oldest, SortOrder.OLDEST, sort) {
                            menuOpen = false
                            onSortChange(it)
                        }
                        SortItem(R.string.sort_name, SortOrder.NAME, sort) {
                            menuOpen = false
                            onSortChange(it)
                        }
                        HorizontalDivider()
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.about)) },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onAbout()
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun SortItem(
    label: Int,
    value: SortOrder,
    current: SortOrder,
    onPick: (SortOrder) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = {
            if (value == current) Icon(Icons.Default.Check, contentDescription = null)
        },
        onClick = { onPick(value) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TopAppBar(
        title = {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
            }
        },
        actions = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, stringResource(R.string.clear))
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    count: Int,
    canMerge: Boolean,
    onClear: () -> Unit,
    onShare: () -> Unit,
    onMerge: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    TopAppBar(
        title = {
            Text(context.resources.getQuantityString(R.plurals.selected_count, count, count))
        },
        navigationIcon = {
            IconButton(onClick = onClear) {
                Icon(Icons.Default.Close, stringResource(R.string.cancel_selection))
            }
        },
        actions = {
            if (canMerge && count >= 2) {
                TextButton(onClick = onMerge) { Text(stringResource(R.string.merge)) }
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Default.Share, stringResource(R.string.share))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, stringResource(R.string.delete))
            }
        },
    )
}

/** Pastille ronde : vide si non sélectionné, avec le numéro d'ordre si sélectionné. */
@Composable
private fun SelectionBadge(selected: Boolean, order: Int) {
    val modifier = Modifier
        .size(28.dp)
        .clip(CircleShape)
        .then(
            if (selected) {
                Modifier.background(MaterialTheme.colorScheme.primary)
            } else {
                Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
            }
        )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (selected) {
            Text(
                order.toString(),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun EmptyMessage(title: String, hint: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                hint,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
