package io.github.matguitarist.benchlog.model

/** What a person types for a part, read the way the Mac reads it. */
object PartInput {
    private const val SPACES = " \u00A0\u202F"
    private val amount = Regex("([0-9]{0,7})(?:[.,]([0-9]{0,2}))?")

    /** "12.50", "12,50" or "1 234,50 $" in cents; null when it isn't an amount. */
    fun cents(text: String): Int? {
        var clean = text.filter { it !in SPACES && it != '$' }
        // With both marks, the last one is the decimal: 1,234.50 or 1.234,50
        if ('.' in clean && ',' in clean) {
            val grouping = if (clean.lastIndexOf('.') > clean.lastIndexOf(',')) "," else "."
            clean = clean.replace(grouping, "")
        }
        val match = amount.matchEntire(clean) ?: return null
        val (whole, fraction) = match.destructured
        if (whole.isEmpty() && fraction.isEmpty()) return null
        return (whole.ifEmpty { "0" }.toInt() * 100) + fraction.padEnd(2, '0').toInt()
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
