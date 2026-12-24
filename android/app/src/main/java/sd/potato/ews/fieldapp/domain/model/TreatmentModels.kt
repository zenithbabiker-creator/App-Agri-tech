package sd.potato.ews.fieldapp.domain.model

/**
 * Domain models for Phase 5 — Treatments & Follow-up (Field Representative app only).
 *
 * Scientific & architectural invariants:
 * - A treatment may optionally link to a [visitId] and/or [diagnosisId] without forcing fake links.
 * - Optional fields remain explicitly null when unknown (dosage, active ingredient, water volume, cost).
 * - Actual treatment date ([appliedAtEpochMs]) is strictly separated from record creation ([createdAtEpochMs]).
 * - Follow-up outcome reflects VISUAL field observation only; apparent improvement NEVER equals
 *   confirmed pathogen eradication.
 */
data class Treatment(
    val treatmentId: String,
    val farmId: String,
    val visitId: String? = null,
    val diagnosisId: String? = null,
    val treatmentType: TreatmentType,
    val status: TreatmentStatus,
    val source: TreatmentSource = TreatmentSource.UNKNOWN,
    val productName: String? = null,
    val activeIngredient: String? = null,
    val dosage: Double? = null,
    val dosageUnit: String? = null,
    val applicationMethod: String? = null,
    val waterVolumeLiters: Double? = null,
    val targetAreaDescription: String? = null,
    val appliedByName: String? = null,
    val costSdg: Double? = null,
    val weatherCondition: String? = null,
    val plannedAtEpochMs: Long? = null,
    val appliedAtEpochMs: Long? = null,
    val notes: String? = null,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD
)

data class TreatmentDraft(
    val existingTreatmentId: String? = null,
    val farmId: String,
    val visitId: String? = null,
    val diagnosisId: String? = null,
    val treatmentType: TreatmentType = TreatmentType.FUNGICIDE,
    val status: TreatmentStatus = TreatmentStatus.APPLIED,
    val source: TreatmentSource = TreatmentSource.UNKNOWN,
    val productName: String? = null,
    val activeIngredient: String? = null,
    val dosage: Double? = null,
    val dosageUnit: String? = null,
    val applicationMethod: String? = null,
    val waterVolumeLiters: Double? = null,
    val targetAreaDescription: String? = null,
    val appliedByName: String? = null,
    val costSdg: Double? = null,
    val weatherCondition: String? = null,
    val plannedAtEpochMs: Long? = null,
    val appliedAtEpochMs: Long? = null,
    val notes: String? = null
)

data class TreatmentFollowUp(
    val followUpId: String,
    val farmId: String,
    val treatmentId: String,
    val followedUpAtEpochMs: Long,
    val outcome: FollowUpOutcome,
    val symptomStatusAfter: SymptomStatus = SymptomStatus.UNKNOWN,
    val symptomSeverityAfter: SymptomSeverity? = null,
    val observations: String,
    val sideEffectsObserved: String? = null,
    val nextFollowUpDueAtEpochMs: Long? = null,
    val recordedByName: String,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD
)

data class TreatmentFollowUpDraft(
    val farmId: String,
    val treatmentId: String,
    val followedUpAtEpochMs: Long = System.currentTimeMillis(),
    val outcome: FollowUpOutcome = FollowUpOutcome.UNKNOWN,
    val symptomStatusAfter: SymptomStatus = SymptomStatus.UNKNOWN,
    val symptomSeverityAfter: SymptomSeverity? = null,
    val observations: String,
    val sideEffectsObserved: String? = null,
    val nextFollowUpDueAtEpochMs: Long? = null
)

data class FollowUpPhoto(
    val photoId: String,
    val farmId: String,
    val treatmentId: String,
    val followUpId: String,
    val localFilePath: String,
    val compressedFilePath: String? = null,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val notes: String? = null,
    val capturedAtEpochMs: Long,
    val capturedBy: String,
    val uploadStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val remoteFileRef: String? = null,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

data class FarmTreatmentsSummary(
    val treatmentCount: Int = 0,
    val followUpCount: Int = 0,
    val latestAppliedAtEpochMs: Long? = null
)

object TreatmentRules {

    private const val DAY_MS = 86_400_000L

    /**
     * Validates treatment dates and optional positive numeric quantities.
     */
    fun validateTreatmentDraft(
        draft: TreatmentDraft,
        linkedVisitAtEpochMs: Long? = null
    ): String? {
        if (draft.dosage != null && (!draft.dosage.isFinite() || draft.dosage <= 0.0)) {
            return "الجرعة يجب أن تكون رقماً أكبر من الصفر"
        }
        if (draft.waterVolumeLiters != null && (!draft.waterVolumeLiters.isFinite() || draft.waterVolumeLiters <= 0.0)) {
            return "كمية المياه باللتر يجب أن تكون رقماً أكبر من الصفر"
        }
        if (draft.costSdg != null && (!draft.costSdg.isFinite() || draft.costSdg < 0.0)) {
            return "التكلفة يجب أن تكون صفراً أو أكبر"
        }
        if (draft.status == TreatmentStatus.APPLIED && draft.appliedAtEpochMs == null) {
            return "يرجى تحديد تاريخ تطبيق العلاج"
        }
        if (linkedVisitAtEpochMs != null && draft.appliedAtEpochMs != null &&
            draft.appliedAtEpochMs < linkedVisitAtEpochMs - DAY_MS
        ) {
            return "تاريخ تطبيق العلاج لا يمكن أن يسبق تاريخ الزيارة المرتبطة"
        }
        if (draft.plannedAtEpochMs != null && draft.appliedAtEpochMs != null &&
            draft.appliedAtEpochMs < draft.plannedAtEpochMs - DAY_MS
        ) {
            return "تاريخ التطبيق لا يمكن أن يسبق تاريخ التخطيط للعلاج"
        }
        return null
    }

    /**
     * Validates follow-up chronology relative to treatment application and next scheduled check.
     */
    fun validateFollowUpDraft(
        draft: TreatmentFollowUpDraft,
        treatmentAppliedAtEpochMs: Long?
    ): String? {
        if (draft.observations.isBlank()) {
            return "يرجى كتابة ملاحظات المتابعة الميدانية"
        }
        if (treatmentAppliedAtEpochMs != null &&
            draft.followedUpAtEpochMs < treatmentAppliedAtEpochMs - DAY_MS
        ) {
            return "تاريخ المتابعة لا يمكن أن يسبق تاريخ تطبيق العلاج"
        }
        if (draft.nextFollowUpDueAtEpochMs != null &&
            draft.nextFollowUpDueAtEpochMs < draft.followedUpAtEpochMs
        ) {
            return "تاريخ المتابعة القادمة لا يمكن أن يسبق تاريخ المتابعة الحالية"
        }
        return null
    }

    /**
     * Apparent visual improvement in the field must NEVER be treated as confirmed pathogen eradication.
     */
    fun impliesConfirmedDiseaseRecovery(outcome: FollowUpOutcome): Boolean = false
}
