package com.whowasthat.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
internal fun NotebookApp(
    model: NotebookViewModel,
    openLink: (String) -> Boolean,
    searchTruecaller: (String) -> Boolean,
    openTruecallerApp: () -> Boolean,
    pickContact: () -> Unit,
    importContacts: () -> Unit,
    dial: (String) -> Boolean,
) {
    val notebook by model.notebook.collectAsStateWithLifecycle()
    val query by model.query.collectAsStateWithLifecycle()
    val editor by model.editor.collectAsStateWithLifecycle()
    val share by model.share.collectAsStateWithLifecycle()
    val phoneImport by model.phoneImport.collectAsStateWithLifecycle()
    val phoneContactsOnly by model.phoneContactsOnly.collectAsStateWithLifecycle()

    val current = editor
    if (current == null) {
        NotebookHome(
            data = notebook,
            query = query,
            onQuery = { model.query.value = it },
            phoneContactsOnly = phoneContactsOnly,
            togglePhoneContacts = { model.phoneContactsOnly.value = !phoneContactsOnly },
            importContacts = model::openPhoneImport,
            add = { model.openNew() },
            open = model::open,
            dial = dial,
        )
    } else {
        key(current.original) {
            EntryEditor(current, model, openLink, searchTruecaller, openTruecallerApp, pickContact, dial)
        }
    }
    val importState = phoneImport
    if (importState != null) {
        PhoneImportDialog(importState, model::setPhoneImportRegion, importContacts, model::closePhoneImport)
    } else {
        share?.let { review ->
            ShareDialog(review, current, model::useSharedNumber, model::dismissShare)
        }
    }
}

@Composable
private fun NotebookHome(
    data: NotebookList,
    query: String,
    onQuery: (String) -> Unit,
    phoneContactsOnly: Boolean,
    togglePhoneContacts: () -> Unit,
    importContacts: () -> Unit,
    add: () -> Unit,
    open: (NumberRecord) -> Unit,
    dial: (String) -> Boolean,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Scaffold(
        modifier = Modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = add) { Text("+  New entry") }
        },
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Eyebrow("PRIVATE NUMBER NOTEBOOK")
                    Text(
                        "WhoWasThat",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Keep the context behind unfamiliar numbers.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { onQuery(it.take(120)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search entries") },
                    placeholder = { Text("Number, name, note or tag") },
                    singleLine = true,
                    trailingIcon = if (query.isNotEmpty()) {
                        { TextButton(onClick = { onQuery("") }) { Text("Clear") } }
                    } else null,
                )
            }
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = importContacts) { Text("Import contacts") }
                    FilterChip(
                        selected = phoneContactsOnly,
                        onClick = togglePhoneContacts,
                        label = { Text("Phone contacts") },
                    )
                }
            }
            when {
                data.loading -> item { CircularProgressIndicator() }
                data.unavailable -> item {
                    EmptyCard("Notebook unavailable", "Close and reopen the app to retry.")
                }
                data.records.isEmpty() -> item {
                    if (phoneContactsOnly && query.isBlank()) {
                        EmptyCard("No phone contacts yet", "Use Import contacts to add them to your notebook.")
                    } else if (query.isBlank()) {
                        EmptyCard("Your notebook is empty", "Add a number or share text from another app.")
                    } else {
                        EmptyCard("No matches", "Try a different number, name, note or tag.")
                    }
                }
                else -> {
                    item {
                        Eyebrow(when {
                            phoneContactsOnly -> "PHONE CONTACTS"
                            query.isBlank() -> "RECENT ENTRIES"
                            else -> "SEARCH RESULTS"
                        })
                    }
                    items(data.records, key = { it.id }) { record ->
                        EntryCard(
                            record,
                            onClick = { open(record) },
                            onCall = {
                                if (!dial(record.number)) {
                                    scope.launch { snackbar.showSnackbar("No phone dialer is available.") }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCard(title: String, detail: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EntryCard(record: NumberRecord, onClick: () -> Unit, onCall: () -> Unit) {
    val verified = record.verifiedByUser || record.verifiedFromContacts
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                record.name.ifBlank { "Unknown number" },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(PhoneNumbers.international(record.number), style = MaterialTheme.typography.bodyMedium)
            if (record.note.isNotBlank()) {
                Text(record.note, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (record.tags.isNotBlank()) {
                Text(record.tags, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (verified) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (verified) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    when {
                        record.verifiedByUser -> "Verified by me"
                        record.verifiedFromContacts -> "Verified from contacts"
                        else -> "Unverified"
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            TextButton(onClick = onCall) { Text("Call") }
        }
    }
}

@Composable
internal fun Eyebrow(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = 1.4.sp,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun ShareDialog(
    review: ShareReview,
    editor: Editor?,
    select: (String) -> Unit,
    dismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (review.numbers.isEmpty()) "No phone number found" else "Review shared numbers") },
        text = {
            if (review.numbers.isEmpty()) {
                Text("Try sharing a full number with its country code, or enter it manually.")
            } else {
                LazyColumn {
                    item {
                        Text(
                            if (editor != null) "Choose a number to replace your current draft."
                            else "Choose a number to start a new entry.",
                        )
                    }
                    items(review.numbers) { number ->
                        TextButton(onClick = { select(number) }, enabled = editor?.busy != true) {
                            Text(PhoneNumbers.international(number))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Close") } },
    )
}
