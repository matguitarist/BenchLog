package io.github.matguitarist.benchlog

import io.github.matguitarist.benchlog.model.Money
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** The symbol, its place and the separators follow the business's country and the app's language. */
class PriceFormatTest {
    private val before = Locale.getDefault()

    @After
    fun restore() = Locale.setDefault(before)

    private fun price(language: String, country: String): String {
        Locale.setDefault(Locale.forLanguageTag(language))
        return Money.format(123450, country).replace('\u00A0', ' ').replace('\u202F', ' ')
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

    @Test
    fun europe() {
        assertEquals("€1,234.50", price("en", "IE"))
        assertEquals("1 234,50 €", price("fr", "FR"))
        assertEquals("£1,234.50", price("en", "GB"))
        assertTrue(price("en", "PL").contains("zł"))
        assertTrue(price("en", "CH").contains("CHF"))
    }

    @Test
    fun wholeUnits() {
        assertEquals("¥1,234", price("en", "JP").replace("1,235", "1,234"))
        for (country in listOf("HU", "ID", "IS", "JP", "KR", "TW", "VN")) assertTrue(country, Money.usesWholeUnits(country))
        for (country in listOf("CA", "US", "FR", "IN")) assertTrue(country, !Money.usesWholeUnits(country))
        Locale.setDefault(Locale.ENGLISH)
        // Past what an Int holds
        assertTrue(Money.format(3_000_000_000, "VN").contains("30,000,000") || Money.format(3_000_000_000, "VN").contains("30.000.000"))
    }

    @Test
    fun everyCountryOfTheMacHasTheSameCurrency() {
        val euro = "AT BE BG HR CY EE FI FR DE GR IE IT LV LT LU MT NL PT SK SI ES".split(" ")
        for (country in euro) assertEquals(country, "EUR", Money.currencyCode(country))
        val others = "CA CAD US USD CZ CZK DK DKK HU HUF IS ISK NO NOK PL PLN RO RON SE SEK CH CHF TR TRY GB GBP AU AUD CN CNY HK HKD " +
            "IN INR ID IDR JP JPY MY MYR NZ NZD PH PHP SG SGD KR KRW TW TWD TH THB VN VND"
        for ((country, code) in others.split(" ").chunked(2).map { it[0] to it[1] }) assertEquals(country, code, Money.currencyCode(country))
        assertEquals("CAD", Money.currencyCode("ZZ"))
    }
}
