package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import sd.potato.ews.fieldapp.core.util.NumericInputNormalizer

class NumericInputNormalizerTest {

    @Test
    fun normalizeDecimal_convertsArabicIndicAndPersianDigitsAndSeparators() {
        assertEquals("15.5007", NumericInputNormalizer.normalizeDecimal(" ١٥٫٥٠٠٧ "))
        assertEquals("32.5599", NumericInputNormalizer.normalizeDecimal("۳۲,۵۵۹۹"))
        assertEquals("-12.4", NumericInputNormalizer.normalizeDecimal("−١٢٫٤"))
        assertEquals("", NumericInputNormalizer.normalizeDecimal("   "))
    }

    @Test
    fun parseDoubleAndFloat_handleArabicInputsAndRejectGarbage() {
        assertEquals(15.5007, NumericInputNormalizer.parseDoubleOrNull("١٥٫٥٠٠٧")!!, 0.00001)
        assertEquals(4.5f, NumericInputNormalizer.parseFloatOrNull("٤٫٥")!!, 0.001f)
        assertNull(NumericInputNormalizer.parseDoubleOrNull(""))
        assertNull(NumericInputNormalizer.parseDoubleOrNull("abc"))
    }
}
