package dev.meloda.fast.domain.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class BirthdayTest {

    private val today = GregorianCalendar(2026, Calendar.DECEMBER, 24)

    @Test
    fun `matches with and without the year`() {
        assertTrue(isBirthdayOn("24.12.1990", today))
        assertTrue(isBirthdayOn("24.12", today))
        assertTrue(isBirthdayOn("1.2", GregorianCalendar(2026, Calendar.FEBRUARY, 1)))
    }

    @Test
    fun `other dates do not match`() {
        assertFalse(isBirthdayOn("24.11.1990", today))
        assertFalse(isBirthdayOn("12.24", today))
        // Must not roll over to March 1.
        assertFalse(isBirthdayOn("29.2", GregorianCalendar(2026, Calendar.MARCH, 1)))
    }

    @Test
    fun `missing or malformed dates do not match`() {
        listOf(null, "", "24", "a.b").forEach { assertFalse(isBirthdayOn(it, today)) }
    }
}
