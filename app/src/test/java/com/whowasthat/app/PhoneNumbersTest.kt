package com.whowasthat.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PhoneNumbersTest {
    @Test
    fun localAndInternationalFormatsHaveOneCanonicalNumber() {
        assertEquals("+919876543210", PhoneNumbers.normalize("098765 43210", "in"))
        assertEquals("+919876543210", PhoneNumbers.normalize("+91 98765 43210", "US"))
        assertEquals("+442079460958", PhoneNumbers.normalize("020 7946 0958", "GB"))
        assertEquals("+442079460958", PhoneNumbers.normalize("0044 20 7946 0958", "GB"))
        assertEquals("+12025550101", PhoneNumbers.normalize("٢٠٢ ٥٥٥ ٠١٠١", "US"))
        assertEquals("+12025550101", PhoneNumbers.normalize("+1 (202) 555-0101", ""))
    }

    @Test
    fun invalidOrAmbiguousInputNeedsCorrection() {
        assertNull(PhoneNumbers.normalize("2025550101", "ZZ"))
        assertNull(PhoneNumbers.normalize("123", "US"))
        assertNull(PhoneNumbers.normalize("+999 123 4567", "IN"))
        assertNull(PhoneNumbers.normalize("Phone +12025550101", "US"))
        assertNull(PhoneNumbers.normalize("+1 202 555 0101 ext. 2", "US"))
        assertNull(PhoneNumbers.normalize("+1 202+555 0101", "US"))
        assertEquals("IN", PhoneNumbers.defaultRegion(Locale.forLanguageTag("en-IN")))
        assertEquals("", PhoneNumbers.defaultRegion(Locale.ENGLISH))
    }

    @Test
    fun findsDistinctNumbersInProseAndWhatsAppLinks() {
        val input = """
            Office +44 20 7946 0958. Text (202) 555-0101.
            Repeat +1 202 555 0101 or see https://wa.me/33142345678?text=Hi
        """.trimIndent()
        assertEquals(
            listOf("+442079460958", "+12025550101", "+33142345678"),
            PhoneNumbers.fromSharedText(input, "US"),
        )
        assertEquals(emptyList<String>(), PhoneNumbers.fromSharedText("See you on 2025-01-02.", "US"))
        assertEquals(emptyList<String>(), PhoneNumbers.fromSharedText(
            "a".repeat(PhoneNumbers.maxSharedLength) + " +1 202 555 0101", "US",
        ))
    }

    @Test
    fun urlsAreConstrainedToTheIntendedDestinations() {
        assertEquals("https://wa.me/12025550101", LookupLinks.whatsapp("+12025550101"))
        assertEquals("https://wa.me/390236618300", LookupLinks.whatsapp("+390236618300"))
        assertFalse(LookupLinks.truecaller.contains("12025550101"))
        assertTrue(LookupLinks.truecaller.startsWith("https://www.truecaller.com/"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun whatsappRejectsNonCanonicalInput() {
        LookupLinks.whatsapp("+12025550101?text=hello")
    }
}
