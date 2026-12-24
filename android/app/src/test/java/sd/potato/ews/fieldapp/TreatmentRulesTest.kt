package sd.potato.ews.fieldapp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.FollowUpOutcome
import sd.potato.ews.fieldapp.domain.model.TreatmentDraft
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUpDraft
import sd.potato.ews.fieldapp.domain.model.TreatmentRules
import sd.potato.ews.fieldapp.domain.model.TreatmentStatus

class TreatmentRulesTest {

    private val dayMs = 86_400_000L

    @Test
    fun appliedTreatmentRequiresAppliedDateAndPositiveValues() {
        val missingDate = TreatmentDraft(
            farmId = "farm-1",
            status = TreatmentStatus.APPLIED,
            appliedAtEpochMs = null
        )
        assertNotNull(TreatmentRules.validateTreatmentDraft(missingDate))

        val badDosage = TreatmentDraft(
            farmId = "farm-1",
            status = TreatmentStatus.PLANNED,
            dosage = 0.0
        )
        assertNotNull(TreatmentRules.validateTreatmentDraft(badDosage))

        val badCost = TreatmentDraft(
            farmId = "farm-1",
            status = TreatmentStatus.PLANNED,
            costSdg = -5.0
        )
        assertNotNull(TreatmentRules.validateTreatmentDraft(badCost))

        val valid = TreatmentDraft(
            farmId = "farm-1",
            status = TreatmentStatus.APPLIED,
            appliedAtEpochMs = 100 * dayMs,
            dosage = 2.5,
            waterVolumeLiters = 200.0,
            costSdg = 15000.0
        )
        assertNull(TreatmentRules.validateTreatmentDraft(valid))
    }

    @Test
    fun treatmentDateCannotPrecedeLinkedVisitOrPlannedDate() {
        val visitedAt = 100 * dayMs
        val tooEarly = TreatmentDraft(
            farmId = "farm-1",
            visitId = "visit-1",
            status = TreatmentStatus.APPLIED,
            appliedAtEpochMs = visitedAt - 2 * dayMs
        )
        assertNotNull(TreatmentRules.validateTreatmentDraft(tooEarly, linkedVisitAtEpochMs = visitedAt))

        val beforePlanned = TreatmentDraft(
            farmId = "farm-1",
            status = TreatmentStatus.APPLIED,
            plannedAtEpochMs = 105 * dayMs,
            appliedAtEpochMs = 102 * dayMs
        )
        assertNotNull(TreatmentRules.validateTreatmentDraft(beforePlanned))
    }

    @Test
    fun followUpValidatesChronologyAndRequiresObservations() {
        val appliedAt = 100 * dayMs

        val blankObs = TreatmentFollowUpDraft(
            farmId = "farm-1",
            treatmentId = "t-1",
            followedUpAtEpochMs = appliedAt + 3 * dayMs,
            observations = "   "
        )
        assertNotNull(TreatmentRules.validateFollowUpDraft(blankObs, treatmentAppliedAtEpochMs = appliedAt))

        val beforeTreatment = TreatmentFollowUpDraft(
            farmId = "farm-1",
            treatmentId = "t-1",
            followedUpAtEpochMs = appliedAt - 3 * dayMs,
            observations = "فحص مبكر"
        )
        assertNotNull(TreatmentRules.validateFollowUpDraft(beforeTreatment, treatmentAppliedAtEpochMs = appliedAt))

        val badNextDue = TreatmentFollowUpDraft(
            farmId = "farm-1",
            treatmentId = "t-1",
            followedUpAtEpochMs = appliedAt + 5 * dayMs,
            nextFollowUpDueAtEpochMs = appliedAt + 4 * dayMs,
            observations = "متابعة سليمة"
        )
        assertNotNull(TreatmentRules.validateFollowUpDraft(badNextDue, treatmentAppliedAtEpochMs = appliedAt))

        val valid = TreatmentFollowUpDraft(
            farmId = "farm-1",
            treatmentId = "t-1",
            followedUpAtEpochMs = appliedAt + 5 * dayMs,
            nextFollowUpDueAtEpochMs = appliedAt + 12 * dayMs,
            observations = "تحسن ظاهري في الأوراق العلوية",
            outcome = FollowUpOutcome.APPARENT_IMPROVEMENT
        )
        assertNull(TreatmentRules.validateFollowUpDraft(valid, treatmentAppliedAtEpochMs = appliedAt))
    }

    @Test
    fun apparentImprovementNeverImpliesConfirmedRecovery() {
        FollowUpOutcome.entries.forEach { outcome ->
            assertFalse(TreatmentRules.impliesConfirmedDiseaseRecovery(outcome))
        }
    }
}
