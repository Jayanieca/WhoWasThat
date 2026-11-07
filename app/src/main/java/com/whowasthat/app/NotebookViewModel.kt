package com.whowasthat.app

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class Draft(
    val id: Long? = null,
    val number: String = "",
    val region: String = "",
    val name: String = "",
    val note: String = "",
    val tags: String = "",
    val verified: Boolean = false,
    val verifiedFromContacts: Boolean = false,
)

internal data class Editor(
    val original: Draft,
    val draft: Draft = original,
    val busy: Boolean = false,
    val message: String? = null,
    val duplicate: NumberRecord? = null,
)

internal data class ShareReview(val numbers: List<String>)
internal data class PickedPhone(val number: String, val name: String)
internal data class PhoneImportState(
    val region: String,
    val working: Boolean = false,
    val summary: PhoneImportSummary? = null,
    val message: String? = null,
)

internal data class NotebookList(
    val records: List<NumberRecord> = emptyList(),
    val loading: Boolean = true,
    val unavailable: Boolean = false,
)

internal class NotebookViewModel(application: Application) : AndroidViewModel(application) {
    private val database = (application as WhoWasThatApplication).database
    private val dao = database.numbers()

    val defaultRegion = PhoneNumbers.defaultRegion()
    val query = MutableStateFlow("")
    val phoneContactsOnly = MutableStateFlow(false)
    private val storedNotebook = dao.observeAll()
        .map { NotebookList(records = it, loading = false) }
        .catch { error ->
            if (error !is SQLiteException) throw error
            emit(NotebookList(loading = false, unavailable = true))
        }

    val notebook = combine(storedNotebook, query, phoneContactsOnly) { data, term, contactsOnly ->
        val records = if (contactsOnly) data.records.filter(NumberRecord::verifiedFromContacts)
            else data.records
        data.copy(records = searchRecords(records, term, defaultRegion))
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotebookList())

    private val mutableEditor = MutableStateFlow<Editor?>(null)
    val editor = mutableEditor.asStateFlow()
    private val mutableShare = MutableStateFlow<ShareReview?>(null)
    val share = mutableShare.asStateFlow()
    private val mutablePhoneImport = MutableStateFlow<PhoneImportState?>(null)
    val phoneImport = mutablePhoneImport.asStateFlow()
    private var shareJob: Job? = null
    private var pickerEditor: Editor? = null

    fun openNew(number: String = "") {
        mutableEditor.value = Editor(Draft(number = number, region = defaultRegion))
    }

    fun open(record: NumberRecord) {
        mutableEditor.value = Editor(
            Draft(
                id = record.id,
                number = record.number,
                region = defaultRegion,
                name = record.name,
                note = record.note,
                tags = record.tags,
                verified = record.verifiedByUser,
                verifiedFromContacts = record.verifiedFromContacts,
            ),
        )
    }

    fun closeEditor() {
        if (editor.value?.busy != true) mutableEditor.value = null
    }

    fun edit(transform: (Draft) -> Draft) {
        val current = editor.value ?: return
        if (current.busy) return
        val updated = transform(current.draft)
        val identityChanged = current.draft.name != updated.name ||
            current.draft.number != updated.number || current.draft.region != updated.region
        mutableEditor.value = current.copy(
            draft = if (identityChanged) {
                updated.copy(verified = false, verifiedFromContacts = false)
            } else {
                updated
            },
            message = null,
            duplicate = null,
        )
    }

    fun dismissDuplicate() {
        val current = editor.value ?: return
        mutableEditor.value = current.copy(duplicate = null)
    }

    fun save() {
        val current = editor.value ?: return
        if (current.busy) return
        val draft = current.draft
        val number = PhoneNumbers.normalize(draft.number, draft.region)
        if (number == null) {
            report("Enter a valid phone number before saving.")
            return
        }
        val record = NumberRecord(
            id = draft.id ?: 0,
            number = number,
            name = draft.name.trim(),
            note = draft.note.trim(),
            tags = cleanTags(draft.tags),
            verifiedByUser = draft.verified && draft.name.isNotBlank(),
            updatedAt = System.currentTimeMillis(),
            verifiedFromContacts = draft.verifiedFromContacts,
        )
        changeDatabase(current) {
            val saved = if (draft.id == null) dao.insert(record) != -1L else dao.update(record) == 1
            if (saved) {
                mutableEditor.value = null
            } else {
                val duplicate = dao.findByNumber(number)?.takeUnless { it.id == draft.id }
                mutableEditor.value = current.copy(
                    duplicate = duplicate,
                    message = if (duplicate != null) "This number is already saved."
                    else "This entry is no longer available. Go back and reopen the list.",
                )
            }
        }
    }

    fun delete() {
        val current = editor.value ?: return
        val id = current.draft.id ?: return
        if (current.busy) return
        changeDatabase(current) {
            dao.delete(id)
            mutableEditor.value = null
        }
    }

    private fun changeDatabase(current: Editor, action: suspend () -> Unit) {
        mutableEditor.value = current.copy(busy = true, message = null, duplicate = null)
        viewModelScope.launch {
            try {
                action()
            } catch (_: SQLiteException) {
                mutableEditor.value = current.copy(
                    message = "The device could not write the change. Try again.",
                )
            }
        }
    }

    fun receiveShare(text: CharSequence) {
        val bounded = text.take(PhoneNumbers.maxSharedLength).toString()
        val region = editor.value?.draft?.region ?: defaultRegion
        shareJob?.cancel()
        shareJob = viewModelScope.launch {
            val numbers = withContext(Dispatchers.Default) {
                PhoneNumbers.fromSharedText(bounded, region)
            }
            mutableShare.value = ShareReview(numbers)
        }
    }

    fun dismissShare() {
        mutableShare.value = null
    }

    fun openPhoneImport() {
        mutablePhoneImport.value = PhoneImportState(region = defaultRegion)
    }

    fun setPhoneImportRegion(region: String) {
        val state = phoneImport.value ?: return
        if (!state.working) mutablePhoneImport.value = state.copy(region = region, message = null)
    }

    fun closePhoneImport(viewContacts: Boolean = false) {
        if (phoneImport.value?.working == true) return
        if (viewContacts) {
            query.value = ""
            phoneContactsOnly.value = true
        }
        mutablePhoneImport.value = null
    }

    fun contactsPermissionDenied() {
        val state = phoneImport.value ?: return
        mutablePhoneImport.value = state.copy(
            working = false,
            message = "Allow Contacts access to import. You can change it in Android settings.",
        )
    }

    fun importPhoneContacts() {
        val state = phoneImport.value ?: return
        if (state.working || state.summary != null) return
        mutablePhoneImport.value = state.copy(working = true, message = null)
        viewModelScope.launch {
            try {
                val resolver = getApplication<Application>().contentResolver
                val scan = readPhoneContacts(resolver, state.region)
                mutablePhoneImport.value = if (scan == null) {
                    state.copy(message = "The phone’s contacts are unavailable. Try again.")
                } else {
                    state.copy(summary = database.mergePhoneContacts(scan))
                }
            } catch (_: SecurityException) {
                contactsPermissionDenied()
            } catch (_: IllegalArgumentException) {
                mutablePhoneImport.value = state.copy(message = "The phone’s contacts could not be read.")
            } catch (_: SQLiteException) {
                mutablePhoneImport.value = state.copy(message = "Import could not finish. Try again.")
            }
        }
    }

    fun useSharedNumber(number: String) {
        if (editor.value?.busy == true) return
        dismissShare()
        openNew(number)
    }

    fun beginContactPick() {
        pickerEditor = editor.value
    }

    fun finishContactPick(read: (suspend () -> PickedPhone?)?) {
        val current = pickerEditor ?: return
        pickerEditor = null
        if (editor.value !== current || read == null) return
        viewModelScope.launch {
            val picked = read()
            if (editor.value !== current) return@launch
            val draft = current.draft
            val pickedNumber = picked?.let { PhoneNumbers.normalize(it.number, draft.region) }
            val pickedName = picked?.name.orEmpty().take(80)
            val currentNumber = PhoneNumbers.normalize(draft.number, draft.region)
            when {
                pickedNumber == null -> report("The selected contact has no readable, valid number.")
                draft.number.isBlank() -> edit {
                    it.copy(number = pickedNumber, name = it.name.ifBlank { pickedName })
                }
                pickedNumber != currentNumber -> report("The selected contact has a different number.")
                draft.name.isBlank() && pickedName.isNotBlank() -> {
                    edit { it.copy(name = pickedName) }
                    report("Matched a phone contact. Check its name before marking it verified.")
                }
                else -> report("The number matches the selected phone contact.")
            }
        }
    }

    fun report(message: String) {
        val current = editor.value ?: return
        mutableEditor.value = current.copy(message = message)
    }
}
