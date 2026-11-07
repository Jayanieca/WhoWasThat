package com.whowasthat.app

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class NumberDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val filename = "room-test-${UUID.randomUUID()}.db"

    private fun database() = Room.databaseBuilder(context, NumberDatabase::class.java, filename).build()

    @Test
    fun persistsEditsAndVerificationAcrossDatabaseReopen() = runBlocking {
        try {
            val original = sample("+12025550101")
            val edited = withDatabase(database()) { dao ->
                val id = dao.insert(original)
                assertNotEquals(-1L, id)
                original.copy(id = id, name = "Alex", note = "Met at demo day",
                    tags = "Events", verifiedByUser = true).also {
                    assertEquals(1, dao.update(it))
                }
            }
            withDatabase(database()) { dao ->
                assertEquals(listOf(edited), withTimeout(5_000) { dao.observeAll().first() })
                assertEquals(1, dao.delete(edited.id))
                assertNull(dao.findByNumber(edited.number))
            }
        } finally {
            context.deleteDatabase(filename)
        }
        Unit
    }

    @Test
    fun duplicateInsertsAndEditsCannotOverwriteAnExistingRecord() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NumberDatabase::class.java).build()
        withDatabase(db) { dao ->
            val original = sample("+12025550101")
            val other = sample("+12025550102")
            val originalId = dao.insert(original)
            val otherId = dao.insert(other)
            assertEquals(-1L, dao.insert(original.copy(note = "Should not replace")))
            assertEquals(0, dao.update(other.copy(id = otherId, number = original.number)))
            assertEquals(original.copy(id = originalId), dao.findByNumber(original.number))
            assertEquals(other.copy(id = otherId), dao.findByNumber(other.number))
        }
    }

    @Test
    fun importsAndReimportsWithoutOverwritingExistingContext() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NumberDatabase::class.java).build()
        withDatabase(db) { dao ->
            val match = sample("+12025550101").copy(name = "Alex", note = "Old note", tags = "Work")
            val conflict = sample("+12025550102").copy(name = "My existing label")
            val anonymous = sample("+12025550103").copy(note = "Keep this")
            val matchId = dao.insert(match)
            val conflictId = dao.insert(conflict)
            val anonymousId = dao.insert(anonymous)
            val scan = PhoneContactScan(
                contacts = listOf(
                    PhoneContact(match.number, "alex"),
                    PhoneContact(conflict.number, "Different name"),
                    PhoneContact(anonymous.number, "Sam"),
                    PhoneContact("+12025550104", "Taylor"),
                ),
                invalid = 1,
                duplicateRows = 1,
            )

            assertEquals(PhoneImportSummary(1, 2, 0, 1, 1, 1), db.mergePhoneContacts(scan))
            assertEquals(match.copy(id = matchId, verifiedFromContacts = true), dao.findByNumber(match.number))
            assertEquals(conflict.copy(id = conflictId), dao.findByNumber(conflict.number))
            assertEquals(anonymous.copy(id = anonymousId, name = "Sam", verifiedFromContacts = true),
                dao.findByNumber(anonymous.number))
            val imported = requireNotNull(dao.findByNumber("+12025550104"))
            assertEquals("Taylor", imported.name)
            assertEquals(true, imported.verifiedFromContacts)
            assertEquals(false, imported.verifiedByUser)
            assertEquals(PhoneImportSummary(0, 0, 3, 1, 1, 1), db.mergePhoneContacts(scan))
            assertEquals(4, dao.all().size)
            assertEquals(imported, dao.findByNumber(imported.number))
        }
    }

    @Test
    fun upgradesVersionOneWithoutChangingManualVerificationOrNotes() = runBlocking {
        try {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val schema = instrumentation.context.assets
                .open("com.whowasthat.app.NumberDatabase/1.json")
                .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
            val entity = schema.getJSONArray("entities").getJSONObject(0)
            val setup = schema.getJSONArray("setupQueries")
            val original = sample("+12025550101").copy(
                id = 7, name = "Alex", note = "Original note", tags = "Work", verifiedByUser = true,
            )
            context.openOrCreateDatabase(filename, Context.MODE_PRIVATE, null).use { old ->
                old.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", "numbers"))
                old.execSQL(entity.getJSONArray("indices").getJSONObject(0).getString("createSql")
                    .replace("\${TABLE_NAME}", "numbers"))
                for (index in 0 until setup.length()) old.execSQL(setup.getString(index))
                old.execSQL(
                    "INSERT INTO numbers (id, number, name, note, tags, verifiedByUser, updatedAt) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?)",
                    arrayOf<Any>(
                        original.id, original.number, original.name, original.note, original.tags, 1, original.updatedAt,
                    ),
                )
                old.version = 1
            }
            withDatabase(database()) { dao ->
                assertEquals(original, dao.findByNumber(original.number))
            }
        } finally {
            context.deleteDatabase(filename)
        }
        Unit
    }

    private suspend fun <T> withDatabase(
        db: NumberDatabase,
        action: suspend (NumberDao) -> T,
    ): T = try {
        action(db.numbers())
    } finally {
        db.close()
    }

    private fun sample(number: String) = NumberRecord(
        number = number, name = "", note = "", tags = "", verifiedByUser = false, updatedAt = 1,
    )
}
