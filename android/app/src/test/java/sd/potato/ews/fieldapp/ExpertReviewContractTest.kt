package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.ConditionCategory
import sd.potato.ews.fieldapp.domain.model.ConfidenceLevel
import sd.potato.ews.fieldapp.domain.model.Diagnosis
import sd.potato.ews.fieldapp.domain.model.DiagnosisMethod
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.RolePermissionPolicy
import sd.potato.ews.fieldapp.domain.model.UserRole

class ExpertReviewContractTest {

    @Test
    fun fieldRepresentativeCannotAuthorOrConfirmDiagnosis() {
        assertFalse(RolePermissionPolicy.canAuthorOrConfirmDiagnosis(UserRole.FIELD_REPRESENTATIVE))
        assertFalse(RolePermissionPolicy.canAuthorOrConfirmDiagnosis(UserRole.ADMINISTRATOR))
        assertTrue(RolePermissionPolicy.canAuthorOrConfirmDiagnosis(UserRole.AGRICULTURAL_EXPERT))
    }

    @Test
    fun fieldRepresentativeCanRespondToExpertRequest() {
        assertTrue(RolePermissionPolicy.canRespondToExpertRequest(UserRole.FIELD_REPRESENTATIVE))
        assertTrue(RolePermissionPolicy.canRespondToExpertRequest(UserRole.ADMINISTRATOR))
        assertFalse(RolePermissionPolicy.canRespondToExpertRequest(UserRole.AGRICULTURAL_EXPERT))
    }

    @Test
    fun onlyAdministratorCanManageUsers() {
        assertTrue(RolePermissionPolicy.canManageSystemUsers(UserRole.ADMINISTRATOR))
        assertFalse(RolePermissionPolicy.canManageSystemUsers(UserRole.FIELD_REPRESENTATIVE))
        assertFalse(RolePermissionPolicy.canManageSystemUsers(UserRole.AGRICULTURAL_EXPERT))
    }

    @Test
    fun diagnosisDateValidationRejectsInvertedTimestamps() {
        val dayMs = 86_400_000L
        val visitedAt = 100 * dayMs

        assertNotNull(
            RolePermissionPolicy.validateDiagnosisDates(
                visitedAtEpochMs = visitedAt,
                expertExaminedAtEpochMs = visitedAt - 2 * dayMs,
                diagnosisConfirmedAtEpochMs = null
            )
        )

        assertNotNull(
            RolePermissionPolicy.validateDiagnosisDates(
                visitedAtEpochMs = visitedAt,
                expertExaminedAtEpochMs = visitedAt + dayMs,
                diagnosisConfirmedAtEpochMs = visitedAt
            )
        )

        assertNull(
            RolePermissionPolicy.validateDiagnosisDates(
                visitedAtEpochMs = visitedAt,
                expertExaminedAtEpochMs = visitedAt + dayMs,
                diagnosisConfirmedAtEpochMs = visitedAt + 2 * dayMs
            )
        )
    }

    @Test
    fun visitSupportsMultipleDiagnosesIncludingAbioticStresses() {
        val now = 1_760_000_000_000L
        val list = listOf(
            Diagnosis(
                diagnosisId = "dx-1",
                farmId = "farm-1",
                visitId = "visit-1",
                diagnosisStatus = DiagnosisStatus.SUSPECTED,
                diseaseOrStressName = "نقص النيتروجين",
                conditionCategory = ConditionCategory.NUTRIENT_DEFICIENCY,
                diagnosisMethod = DiagnosisMethod.IMAGE_AND_FIELD_REVIEW,
                confidenceLevel = ConfidenceLevel.MEDIUM,
                installationId = "inst-1",
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                createdBy = "expert",
                updatedBy = "expert"
            ),
            Diagnosis(
                diagnosisId = "dx-2",
                farmId = "farm-1",
                visitId = "visit-1",
                diagnosisStatus = DiagnosisStatus.CONFIRMED,
                diseaseOrStressName = "إجهاد مائي",
                conditionCategory = ConditionCategory.WATER_STRESS,
                diagnosisMethod = DiagnosisMethod.FIELD_INSPECTION,
                confidenceLevel = ConfidenceLevel.HIGH,
                installationId = "inst-1",
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                createdBy = "expert",
                updatedBy = "expert"
            )
        )

        assertEquals(2, list.size)
        assertEquals(listOf("dx-1", "dx-2"), list.map { it.diagnosisId })
        assertTrue(list.all { it.conditionCategory != ConditionCategory.DISEASE })
    }
}
