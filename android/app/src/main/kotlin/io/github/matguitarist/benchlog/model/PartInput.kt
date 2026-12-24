package io.github.matguitarist.benchlog.model

/** What a person types for a part, read the way the Mac reads it. */
object PartInput {
    /** Spaces, and the marks the Swiss put between thousands. */
    private const val SPACES = " \u00A0\u202F'\u2019"
    private val amount = Regex("([0-9]{0,7})(?:[.,]([0-9]{0,2}))?")
    private val wholeAmount = Regex("[0-9]{1,12}|[0-9]{1,3}(?:[.,][0-9]{3}){1,3}")

    /**
     * "12.50", "12,50" or "1 234,50 $" in cents; null when it isn't an amount. A currency with
     * no cents takes "1500" or "1,500", still in hundredths, and no decimals.
     */
    fun cents(text: String, wholeUnits: Boolean = false): Long? {
        var clean = text.filter { it !in SPACES && Character.getType(it) != Character.CURRENCY_SYMBOL.toInt() }
        if (wholeUnits) {
            if (!wholeAmount.matches(clean)) return null
            return clean.filter { it in '0'..'9' }.toLong() * 100
        }
        // With both marks, the last one is the decimal: 1,234.50 or 1.234,50
        if ('.' in clean && ',' in clean) {
            val grouping = if (clean.lastIndexOf('.') > clean.lastIndexOf(',')) "," else "."
            clean = clean.replace(grouping, "")
        }
        val match = amount.matchEntire(clean) ?: return null
        val (whole, fraction) = match.destructured
        if (whole.isEmpty() && fraction.isEmpty()) return null
        return (whole.ifEmpty { "0" }.toLong() * 100) + fraction.padEnd(2, '0').toLong()
    }

    /** A UPC or EAN with a right check digit, digits only, as BarcodeLookup.normalized does; else null. */
    fun barcode(text: String): String? {
        val code = text.filter { it in '0'..'9' }
        if (code.length !in setOf(8, 12, 13, 14)) return null
        val sum = code.dropLast(1).reversed()
            .mapIndexed { i, c -> (c - '0') * (if (i % 2 == 0) 3 else 1) }
            .sum()
        if ((10 - sum % 10) % 10 != code.last() - '0') return null
        return if (code.length == 13 && code.startsWith("0")) code.drop(1) else code
    }
}
