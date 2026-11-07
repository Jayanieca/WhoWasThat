package com.whowasthat.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Locale

private enum class EditorDialog { Discard, Delete, Truecaller }

@Composable
internal fun EntryEditor(
    editor: Editor,
    model: NotebookViewModel,
    openLink: (String) -> Boolean,
    searchTruecaller: (String) -> Boolean,
    openTruecallerApp: () -> Boolean,
    pickContact: () -> Unit,
    dial: (String) -> Boolean,
) {
    val draft = editor.draft
    val number = remember(draft.number, draft.region) {
        PhoneNumbers.normalize(draft.number, draft.region)
    }
    val editable = !editor.busy
    val verified = draft.verified || draft.verifiedFromContacts
    val verifiedLabel = if (draft.verifiedFromContacts && !draft.verified) "Verified from contacts"
        else "Verified by me"
    var dialog by remember { mutableStateOf<EditorDialog?>(null) }
    val leave: () -> Unit = {
        if (editable) {
            if (draft != editor.original) dialog = EditorDialog.Discard else model.closeEditor()
        }
    }
    BackHandler(onBack = leave)

    Scaffold(modifier = Modifier.imePadding()) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = leave, enabled = editable) { Text("Back to notebook") }
            Eyebrow("NUMBER DETAILS")
            Text(
                if (draft.id == null) "New entry" else "Edit entry",
                style = MaterialTheme.typography.headlineMedium,
            )
            OutlinedTextField(
                value = draft.number,
                onValueChange = { input ->
                    model.edit { it.copy(number = input.take(PhoneNumbers.maxNumberLength)) }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = editable,
                label = { Text("Phone number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                isError = draft.number.isNotBlank() && number == null,
                supportingText = {
                    Text(
                        when {
                            number != null -> "Saves as $number"
                            draft.number.isBlank() -> "Use + and the country code, or enter a local number."
                            else -> "Check the number and region. Use a full number without an extension."
                        },
                    )
                },
            )
            if (!draft.number.trimStart().startsWith('+')) {
                OutlinedTextField(
                    value = draft.region,
                    onValueChange = { input ->
                        val region = input.filter(Char::isLetter).take(2).uppercase(Locale.ROOT)
                        model.edit { it.copy(region = region) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = editable,
                    label = { Text("Region for local numbers") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    supportingText = { Text("Two-letter country code, for example IN, US or GB.") },
                    isError = draft.region.length == 2 && !PhoneNumbers.supportsRegion(draft.region),
                )
            }
            OutlinedButton(onClick = pickContact, enabled = editable) {
                Text(if (draft.number.isBlank()) "Pick a phone contact" else "Match a phone contact")
            }
            HorizontalDivider()
            Eyebrow("YOUR CONTEXT")
            OutlinedTextField(
                value = draft.name,
                onValueChange = { value -> model.edit { it.copy(name = value.take(80)) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = editable,
                label = { Text("Name or label") },
                singleLine = true,
            )
            OutlinedTextField(
                value = draft.note,
                onValueChange = { value -> model.edit { it.copy(note = value.take(2_000)) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = editable,
                label = { Text("Context or notes") },
                minLines = 2,
                maxLines = 5,
            )
            OutlinedTextField(
                value = draft.tags,
                onValueChange = { value -> model.edit { it.copy(tags = value.take(180)) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = editable,
                label = { Text("Tags") },
                supportingText = { Text("Separate tags with commas, for example Work, Events.") },
                singleLine = true,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(verifiedLabel, style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (draft.verifiedFromContacts && !draft.verified) {
                            "This entry was imported from your phone contacts."
                        } else {
                            "Turn on after confirming who this number belongs to. A valid number and a name are required."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = verified,
                    onCheckedChange = { checked ->
                        model.edit { it.copy(verified = checked, verifiedFromContacts = false) }
                    },
                    enabled = editable && (verified || (number != null && draft.name.isNotBlank())),
                    modifier = Modifier.semantics { contentDescription = verifiedLabel },
                )
            }
            editor.message?.let {
                Text(it, color = MaterialTheme.colorScheme.primary)
            }
            Button(
                onClick = model::save,
                enabled = editable && number != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (editor.busy) "Working…" else "Save entry")
            }
            HorizontalDivider()
            Eyebrow("OPEN IN ANOTHER APP")
            OutlinedButton(
                onClick = {
                    if (number != null && !dial(number)) model.report("No phone dialer is available.")
                },
                enabled = editable && number != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Call")
            }
            OutlinedButton(
                onClick = {
                    if (number != null && !openLink(LookupLinks.whatsapp(number))) {
                        model.report("No app can open the WhatsApp link. Install WhatsApp or a browser.")
                    }
                },
                enabled = editable && number != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Open WhatsApp chat")
            }
            OutlinedButton(
                onClick = {
                    if (number != null && !searchTruecaller(number)) {
                        dialog = EditorDialog.Truecaller
                    }
                },
                enabled = editable && number != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Look up on Truecaller")
            }
            Text(
                "Each shortcut opens the other app with the number. Your saved notes stay in WhoWasThat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (draft.id != null) {
                TextButton(onClick = { dialog = EditorDialog.Delete }, enabled = editable) {
                    Text("Delete entry", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    when (dialog) {
        EditorDialog.Discard -> ConfirmDialog(
            title = "Discard changes?",
            text = "Any unsaved edits to this entry will be lost.",
            action = "Discard",
            confirm = model::closeEditor,
            dismiss = { dialog = null },
        )
        EditorDialog.Delete -> ConfirmDialog(
            title = "Delete entry?",
            text = "This permanently removes the number and context from your notebook.",
            action = "Delete",
            confirm = model::delete,
            dismiss = { dialog = null },
        )
        EditorDialog.Truecaller -> if (number != null) {
            TruecallerDialog(number, openLink, openTruecallerApp, dismiss = { dialog = null })
        }
        null -> Unit
    }
    editor.duplicate?.let { existing ->
        ConfirmDialog(
            title = "Number already saved",
            text = "You can open the existing entry. This will discard the current draft.",
            action = "Open saved entry",
            confirm = { model.open(existing) },
            dismiss = model::dismissDuplicate,
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    action: String,
    confirm: () -> Unit,
    dismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { dismiss(); confirm() }) { Text(action) }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TruecallerDialog(
    number: String,
    openLink: (String) -> Boolean,
    openTruecallerApp: () -> Boolean,
    dismiss: () -> Unit,
) {
    val clipboard = LocalContext.current.getSystemService(ClipboardManager::class.java)
    var message by remember { mutableStateOf("") }

    fun copyNumber(): Boolean {
        val manager = clipboard ?: return false
        val clip = ClipData.newPlainText("Phone number", number)
        if (Build.VERSION.SDK_INT >= 33) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        manager.setPrimaryClip(clip)
        return true
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Truecaller lookup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(number, style = MaterialTheme.typography.titleMedium)
                Text("Direct search is unavailable. Copy the number and paste it into Truecaller’s app or lookup page.")
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = {
                    if (openLink(LookupLinks.truecaller)) dismiss()
                    else message = "No browser could open the page. You can still copy the number."
                }) { Text("Open website") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    !copyNumber() -> message = "Clipboard unavailable."
                    openTruecallerApp() -> dismiss()
                    else -> message = "Number copied. Use the website if the Truecaller app is unavailable."
                }
            }) { Text("Copy & open app") }
        },
        dismissButton = {
            TextButton(onClick = {
                message = if (copyNumber()) "Number copied." else "Clipboard unavailable."
            }) { Text("Copy number") }
        },
    )
}
