package io.github.matguitarist.benchlog.model

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Amounts in the business's currency. They are hundredths everywhere, so 1500 yen is 150 000. */
object Money {
    /** Where bills are in whole units, as `Country.usesWholeUnits` on the Mac. */
    private val wholeUnits = setOf("HUF", "IDR", "ISK", "JPY", "KRW", "TWD", "VND")

    /** Signs for the currencies a phone writes as a code in another language. */
    private val signs = mapOf(
        "CNY" to "¥", "CZK" to "Kč", "DKK" to "kr", "HUF" to "Ft", "IDR" to "Rp", "ISK" to "kr", "JPY" to "¥",
        "KRW" to "₩", "MYR" to "RM", "NOK" to "kr", "PHP" to "₱", "PLN" to "zł", "SEK" to "kr", "THB" to "฿", "TRY" to "₺"
    )

    fun currencyCode(country: String): String = when (country) {
        // Older phones still have the kuna and the lev.
        "HR", "BG" -> "EUR"
        else -> runCatching { Currency.getInstance(Locale.Builder().setRegion(country).build())?.currencyCode }.getOrNull() ?: "CAD"
    }

    fun usesWholeUnits(country: String): Boolean = currencyCode(country) in wholeUnits

    /** "$1,234.50", "1 234,50 €", "¥1,500": the country's currency in the app's language. */
    fun format(cents: Long, country: String): String {
        val locale = Locale.Builder().setLanguage(Locale.getDefault().language).setRegion(country).build()
        val code = currencyCode(country)
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = Currency.getInstance(code)
        val digits = if (code in wholeUnits) 0 else 2
        format.minimumFractionDigits = digits
        format.maximumFractionDigits = digits
        signs[code]?.let { sign ->
            (format as? DecimalFormat)?.let { it.decimalFormatSymbols = it.decimalFormatSymbols.apply { currencySymbol = sign } }
        }
        return format.format(cents.toBigDecimal().movePointLeft(2))
    }
}
