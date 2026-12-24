package sd.potato.ews.fieldapp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.FarmDraft
import sd.potato.ews.fieldapp.domain.model.FarmValidator

class FarmValidatorTest {

    @Test
    fun `allows saving farm when optional fields are omitted`() {
        val draft = FarmDraft(
            farmNameOrCode = "حوض الباقير 1",
            state = "الجزيرة",
            locality = "الكاملين"
        )
        val errors = FarmValidator.validate(draft)
        assertFalse(errors.hasErrors)
    }

    @Test
    fun `rejects missing required fields`() {
        val draft = FarmDraft(
            farmNameOrCode = "",
            state = "",
            locality = ""
        )
        val errors = FarmValidator.validate(draft)
        assertTrue(errors.hasErrors)
        assertNotNull(errors.farmNameError)
        assertNotNull(errors.stateError)
        assertNotNull(errors.localityError)
    }

    @Test
    fun `rejects partial coordinates when only latitude is provided`() {
        val draft = FarmDraft(
            farmNameOrCode = "مزرعة 2",
            state = "نهر النيل",
            locality = "الدامر",
            latitudeInput = "17.59",
            longitudeInput = ""
        )
        val errors = FarmValidator.validate(draft)
        assertTrue(errors.hasErrors)
        assertNotNull(errors.coordinatesError)
        assertNull(errors.farmNameError)
    }
}
