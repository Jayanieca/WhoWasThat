package com.whowasthat.app

import android.content.ContentResolver
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class PhoneContact(val number: String, val name: String)

internal data class PhoneContactScan(
    val contacts: List<PhoneContact>,
    val invalid: Int = 0,
    val duplicateRows: Int = 0,
)

internal data class PhoneImportSummary(
    val added: Int,
    val matched: Int,
    val alreadyLinked: Int,
    val conflictingNames: Int,
    val invalid: Int,
    val duplicateRows: Int,
)

internal suspend fun readPhoneContacts(resolver: ContentResolver, region: String): PhoneContactScan? =
    withContext(Dispatchers.IO) {
        val projection = arrayOf(Phone.NUMBER, Phone.NORMALIZED_NUMBER, Phone.DISPLAY_NAME_PRIMARY)
        resolver.query(Phone.CONTENT_URI, projection, null, null, "${Phone._ID} ASC")?.use { cursor ->
            val contacts = linkedMapOf<String, PhoneContact>()
            var invalid = 0
            var duplicateRows = 0
            while (cursor.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val number = PhoneNumbers.normalize(cursor.getString(1).orEmpty(), "")
                    ?: PhoneNumbers.normalize(cursor.getString(0).orEmpty(), region)
                if (number == null) {
                    invalid++
                    continue
                }
                val name = cursor.getString(2).orEmpty().trim().take(80)
                val previous = contacts[number]
                if (previous != null) duplicateRows++
                if (previous == null || previous.name.isBlank()) {
                    contacts[number] = PhoneContact(number, name)
                }
            }
            PhoneContactScan(contacts.values.toList(), invalid, duplicateRows)
        }
    }

internal suspend fun NumberDatabase.mergePhoneContacts(scan: PhoneContactScan): PhoneImportSummary =
    withTransaction {
        val dao = numbers()
        val existing = dao.all().associateBy(NumberRecord::number)
        val now = System.currentTimeMillis()
        var added = 0
        var matched = 0
        var alreadyLinked = 0
        var conflictingNames = 0
        val changes = scan.contacts.mapNotNull { contact ->
            val record = existing[contact.number]
            when {
                record == null -> {
                    added++
                    NumberRecord(
                        number = contact.number,
                        name = contact.name,
                        note = "",
                        tags = "",
                        verifiedByUser = false,
                        updatedAt = now,
                        verifiedFromContacts = true,
                    )
                }
                record.name.isNotBlank() && !record.name.equals(contact.name, ignoreCase = true) -> {
                    conflictingNames++
                    null
                }
                record.verifiedFromContacts && (record.name.isNotBlank() || contact.name.isBlank()) -> {
                    alreadyLinked++
                    null
                }
                else -> {
                    matched++
                    record.copy(name = record.name.ifBlank { contact.name }, verifiedFromContacts = true)
                }
            }
        }
        if (changes.isNotEmpty()) dao.upsertImported(changes)
        PhoneImportSummary(added, matched, alreadyLinked, conflictingNames, scan.invalid, scan.duplicateRows)
    }
