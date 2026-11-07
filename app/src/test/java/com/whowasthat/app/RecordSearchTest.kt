package com.whowasthat.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordSearchTest {
    private val alex = NumberRecord(
        id = 1,
        number = "+442079460958",
        name = "Alex",
        note = "Met at the repair café",
        tags = "Community, Events",
        verifiedByUser = false,
        updatedAt = 0,
    )
    private val records = listOf(
        alex,
        alex.copy(id = 2, number = "+12025550101", name = "Sam", note = "", tags = "Work"),
    )

    @Test
    fun searchesContextCaseInsensitively() {
        for (term in listOf("aLEX", "repair CAFÉ", "EVENTS", "  community ")) {
            assertEquals(listOf(alex), searchRecords(records, term, "GB"))
        }
        assertEquals(emptyList<NumberRecord>(), searchRecords(records, "missing", "GB"))
        assertEquals(records, searchRecords(records, "   ", "GB"))
    }

    @Test
    fun searchesFormattedPartialAndNationalNumbers() {
        for (term in listOf("+44 (20) 7946-0958", "7946-0958", "020 7946 0958", "٧٩٤٦")) {
            assertEquals(listOf(alex), searchRecords(records, term, "GB"))
        }
    }

    @Test
    fun cleansCommaSeparatedTagsAndKeepsFirstSpelling() {
        assertEquals("Work, Events, Coffee", cleanTags(" Work, ,work, Events , Coffee, EVENTS,"))
    }
}
