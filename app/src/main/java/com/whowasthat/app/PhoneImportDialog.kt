package com.whowasthat.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
internal fun PhoneImportDialog(
    state: PhoneImportState,
    changeRegion: (String) -> Unit,
    start: () -> Unit,
    close: (Boolean) -> Unit,
) {
    val summary = state.summary
    val invalidRegion = state.region.isNotEmpty() && !PhoneNumbers.supportsRegion(state.region)
    val hasPhoneContacts = summary != null && summary.added + summary.matched + summary.alreadyLinked > 0

    AlertDialog(
        onDismissRequest = { close(false) },
        title = { Text(if (summary == null) "Import phone contacts" else "Import complete") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    state.working -> {
                        CircularProgressIndicator()
                        Text("Reading and saving phone contacts…")
                    }
                    summary != null -> {
                        Text("Added ${summary.added} · Matched ${summary.matched} · Already imported ${summary.alreadyLinked}")
                        if (summary.conflictingNames > 0) {
                            Text("${summary.conflictingNames} existing entries kept their different names and verification status.")
                        }
                        if (summary.invalid > 0) Text("${summary.invalid} phone numbers could not be normalized.")
                        if (summary.duplicateRows > 0) Text("${summary.duplicateRows} duplicate phone rows were combined.")
                    }
                    else -> {
                        Text("Copy saved names and phone numbers from Android Contacts into this notebook. Entries from the address book will be marked Verified from contacts.")
                        OutlinedTextField(
                            value = state.region,
                            onValueChange = { input ->
                                changeRegion(input.filter(Char::isLetter).take(2).uppercase(Locale.ROOT))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Region for local numbers") },
                            supportingText = { Text("Use IN, US, GB, or another two-letter country code.") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            singleLine = true,
                            isError = invalidRegion,
                        )
                        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        },
        confirmButton = {
            if (summary == null) {
                TextButton(onClick = start, enabled = !state.working && !invalidRegion) { Text("Import") }
            } else {
                TextButton(onClick = { close(hasPhoneContacts) }) {
                    Text(if (hasPhoneContacts) "View phone contacts" else "Done")
                }
            }
        },
        dismissButton = {
            if (!state.working) {
                TextButton(onClick = { close(false) }) { Text(if (summary == null) "Cancel" else "Close") }
            }
        },
    )
}
