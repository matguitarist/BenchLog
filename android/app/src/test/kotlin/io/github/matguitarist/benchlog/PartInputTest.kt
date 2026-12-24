package io.github.matguitarist.benchlog

import io.github.matguitarist.benchlog.model.PartInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PartInputTest {

    @Test
    fun amountsInBothLanguages() {
        assertEquals(1250, PartInput.cents("12.50"))
        assertEquals(1250, PartInput.cents("12,50"))
        assertEquals(1250, PartInput.cents("12,5"))
        assertEquals(1200, PartInput.cents("12"))
        assertEquals(50, PartInput.cents(".50"))
        assertEquals(123450, PartInput.cents("1\u00A0234,50\u00A0$"))
        assertEquals(123450, PartInput.cents("$1,234.50"))
        assertEquals(123450, PartInput.cents("1.234,50"))
        assertEquals(0, PartInput.cents("0"))
    }

    @Test
    fun whatIsNotAnAmount() {
        for (text in listOf("", ".", "abc", "-5", "1,234", "12.505", "123456789")) {
            assertNull(text, PartInput.cents(text))
        }
    }

    @Test
    fun barcodesAsTheMacKeepsThem() {
        assertEquals("036000291452", PartInput.barcode("0 36000 29145 2"))
        assertEquals("036000291452", PartInput.barcode("0036000291452"))
        assertEquals("4006381333931", PartInput.barcode("4006381333931"))
        assertNull(PartInput.barcode("036000291453"))
        assertNull(PartInput.barcode("12345"))
        assertNull(PartInput.barcode(""))
    }
}
