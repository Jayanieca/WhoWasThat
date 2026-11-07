package com.whowasthat.app

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.util.Locale

@Entity(tableName = "numbers", indices = [Index(value = ["number"], unique = true)])
internal data class NumberRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val name: String,
    val note: String,
    val tags: String,
    val verifiedByUser: Boolean,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val verifiedFromContacts: Boolean = false,
)

@Dao
internal interface NumberDao {
    @Query("SELECT * FROM numbers ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<NumberRecord>>

    @Query("SELECT * FROM numbers")
    suspend fun all(): List<NumberRecord>

    @Query("SELECT * FROM numbers WHERE number = :number")
    suspend fun findByNumber(number: String): NumberRecord?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(record: NumberRecord): Long

    @Update(onConflict = OnConflictStrategy.IGNORE)
    suspend fun update(record: NumberRecord): Int

    @Upsert
    suspend fun upsertImported(records: List<NumberRecord>)

    @Query("DELETE FROM numbers WHERE id = :id")
    suspend fun delete(id: Long): Int
}

@Database(
    entities = [NumberRecord::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
internal abstract class NumberDatabase : RoomDatabase() {
    abstract fun numbers(): NumberDao
}

internal fun cleanTags(input: String): String = input
    .split(',')
    .map(String::trim)
    .filter(String::isNotEmpty)
    .distinctBy { it.lowercase(Locale.ROOT) }
    .joinToString(", ")

internal fun searchRecords(
    records: List<NumberRecord>,
    query: String,
    region: String,
): List<NumberRecord> {
    val term = query.trim()
    if (term.isEmpty()) return records
    val digits = PhoneNumbers.searchDigits(term)
    val canonical = if (digits != null) PhoneNumbers.normalize(term, region) else null
    return records.filter { record ->
        record.name.contains(term, ignoreCase = true) ||
            record.note.contains(term, ignoreCase = true) ||
            record.tags.contains(term, ignoreCase = true) ||
            (digits != null && record.number.contains(digits)) ||
            record.number == canonical
    }
}
