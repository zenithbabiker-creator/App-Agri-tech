package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.DueFollowUpFilterMode
import sd.potato.ews.fieldapp.domain.model.DueFollowUpPolicy
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FollowUpOutcome
import sd.potato.ews.fieldapp.domain.model.FollowUpUrgency
import sd.potato.ews.fieldapp.domain.model.Treatment
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUp
import sd.potato.ews.fieldapp.domain.model.TreatmentStatus
import sd.potato.ews.fieldapp.domain.model.TreatmentType

class DueFollowUpPolicyTest {

    private val now = 1_735_000_000_000L
    private val hourMs = 60L * 60L * 1000L

    private fun farm(id: String) = Farm(
        farmId = id,
        shortCode = "SD-0001-0001",
        farmNameOrCode = "حقل $id",
        state = "الجزيرة",
        locality = "ود مدني",
        areaName = "",
        registeredAtEpochMs = now,
        registeredByName = "أحمد",
        createdAtEpochMs = now,
        updatedAtEpochMs = now,
        createdBy = "أحمد",
        updatedBy = "أحمد",
        installationId = "inst-1"
    )

    private fun treatment(id: String, farmId: String, status: TreatmentStatus) = Treatment(
        treatmentId = id,
        farmId = farmId,
        treatmentType = TreatmentType.FUNGICIDE,
        status = status,
        productName = "علاج $id",
        installationId = "inst-1",
        createdAtEpochMs = now,
        updatedAtEpochMs = now,
        createdBy = "أحمد",
        updatedBy = "أحمد"
    )

    private fun followUp(
        id: String,
        treatmentId: String,
        farmId: String,
        followedUpAt: Long,
        dueAt: Long?
    ) = TreatmentFollowUp(
        followUpId = id,
        farmId = farmId,
        treatmentId = treatmentId,
        followedUpAtEpochMs = followedUpAt,
        outcome = FollowUpOutcome.APPARENT_IMPROVEMENT,
        observations = "ملاحظة",
        nextFollowUpDueAtEpochMs = dueAt,
        recordedByName = "أحمد",
        installationId = "inst-1",
        createdAtEpochMs = followedUpAt,
        updatedAtEpochMs = followedUpAt,
        createdBy = "أحمد",
        updatedBy = "أحمد"
    )

    @Test
    fun classifyUrgency_distinguishesOverdueDueSoonAndUpcoming() {
        assertEquals(FollowUpUrgency.OVERDUE, DueFollowUpPolicy.classifyUrgency(now - 1000L, now))
        assertEquals(FollowUpUrgency.DUE_SOON, DueFollowUpPolicy.classifyUrgency(now + 24 * hourMs, now))
        assertEquals(FollowUpUrgency.DUE_SOON, DueFollowUpPolicy.classifyUrgency(now + 48 * hourMs, now))
        assertEquals(FollowUpUrgency.UPCOMING, DueFollowUpPolicy.classifyUrgency(now + 72 * hourMs, now))
    }

    @Test
    fun computeScheduledFollowUps_usesOnlyLatestRoundPerTreatment() {
        val farms = listOf(farm("f1"))
        val treatments = listOf(
            treatment("t-cleared", "f1", TreatmentStatus.IN_PROGRESS),
            treatment("t-rescheduled", "f1", TreatmentStatus.APPLIED)
        )
        val followUps = listOf(
            followUp("fu-old-1", "t-cleared", "f1", now - 72 * hourMs, now - 24 * hourMs),
            followUp("fu-new-1", "t-cleared", "f1", now - 1 * hourMs, null),
            followUp("fu-old-2", "t-rescheduled", "f1", now - 72 * hourMs, now - 12 * hourMs),
            followUp("fu-new-2", "t-rescheduled", "f1", now - 2 * hourMs, now + 96 * hourMs)
        )

        val result = DueFollowUpPolicy.computeScheduledFollowUps(farms, treatments, followUps, now)
        assertEquals(1, result.size)
        assertEquals("t-rescheduled", result.single().treatmentId)
        assertEquals(FollowUpUrgency.UPCOMING, result.single().urgency)
        assertEquals(0, DueFollowUpPolicy.countActionableDue(result))
    }

    @Test
    fun computeScheduledFollowUps_excludesCompletedAndCancelledTreatments() {
        val farms = listOf(farm("f1"))
        val treatments = listOf(
            treatment("t-done", "f1", TreatmentStatus.COMPLETED),
            treatment("t-cancel", "f1", TreatmentStatus.CANCELLED),
            treatment("t-active", "f1", TreatmentStatus.IN_PROGRESS)
        )
        val followUps = listOf(
            followUp("fu-1", "t-done", "f1", now - 10 * hourMs, now + 2 * hourMs),
            followUp("fu-2", "t-cancel", "f1", now - 10 * hourMs, now + 2 * hourMs),
            followUp("fu-3", "t-active", "f1", now - 10 * hourMs, now - 2 * hourMs)
        )

        val result = DueFollowUpPolicy.computeScheduledFollowUps(farms, treatments, followUps, now)
        assertEquals(1, result.size)
        assertEquals("t-active", result.single().treatmentId)
        assertEquals(FollowUpUrgency.OVERDUE, result.single().urgency)
        assertEquals(1, DueFollowUpPolicy.countActionableDue(result))
    }

    @Test
    fun filter_returnsMatchingUrgenciesAndSortsEarliestFirst() {
        val farms = listOf(farm("f1"))
        val treatments = listOf(
            treatment("t-upcoming", "f1", TreatmentStatus.APPLIED),
            treatment("t-overdue", "f1", TreatmentStatus.APPLIED),
            treatment("t-soon", "f1", TreatmentStatus.APPLIED)
        )
        val followUps = listOf(
            followUp("fu-1", "t-upcoming", "f1", now - 5 * hourMs, now + 90 * hourMs),
            followUp("fu-2", "t-overdue", "f1", now - 5 * hourMs, now - 5 * hourMs),
            followUp("fu-3", "t-soon", "f1", now - 5 * hourMs, now + 10 * hourMs)
        )

        val all = DueFollowUpPolicy.computeScheduledFollowUps(farms, treatments, followUps, now)
        assertEquals(listOf("t-overdue", "t-soon", "t-upcoming"), all.map { it.treatmentId })
        assertEquals(1, DueFollowUpPolicy.filter(all, DueFollowUpFilterMode.OVERDUE).size)
        assertEquals(1, DueFollowUpPolicy.filter(all, DueFollowUpFilterMode.DUE_SOON).size)
        assertTrue(DueFollowUpPolicy.filter(all, DueFollowUpFilterMode.UPCOMING).all { it.treatmentId == "t-upcoming" })
    }
}
