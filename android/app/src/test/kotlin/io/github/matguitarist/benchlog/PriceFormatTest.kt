package io.github.matguitarist.benchlog

import io.github.matguitarist.benchlog.ui.formatCents
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** The symbol, its place and the separators follow the business's country and the app's language. */
class PriceFormatTest {
    private val before = Locale.getDefault()

    @After
    fun restore() = Locale.setDefault(before)

    private fun price(language: String, country: String): String {
        Locale.setDefault(Locale.forLanguageTag(language))
        return formatCents(123450, country).replace('\u00A0', ' ').replace('\u202F', ' ')
    }

    @Test
    fun canada() {
        assertEquals("$1,234.50", price("en", "CA"))
        assertEquals("1 234,50 $", price("fr", "CA"))
    }

    @Test
    fun unitedStates() {
        assertEquals("$1,234.50", price("en", "US"))
        assertEquals("$1,234.50", price("en-CA", "US"))
    }
}
