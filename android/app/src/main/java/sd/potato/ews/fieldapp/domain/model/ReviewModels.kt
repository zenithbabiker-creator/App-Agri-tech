package sd.potato.ews.fieldapp.domain.model

/**
 * Domain models representing expert review outputs and requests RECEIVED by the Field Representative app.
 *
 * IMPORTANT ARCHITECTURE BOUNDARY:
 * - This Android app belongs strictly to the Field Representative role.
 * - The Agricultural Expert app will be built separately later.
 * - Field Representatives have READ-ONLY access to [Diagnosis] and [ExpertReview].
 * - Field Representatives may respond to [ReviewRequest] and attach supplemental [Attachment]
 *   files WITHOUT replacing or deleting original [VisitPhoto] records.
 */
data class Diagnosis(
    val diagnosisId: String,
    val farmId: String,
    val visitId: String,
    val diagnosisStatus: DiagnosisStatus,
    val diseaseOrStressName: String? = null,
    val conditionCategory: ConditionCategory = ConditionCategory.UNKNOWN,
    val expertName: String? = null,
    val expertExaminedAtEpochMs: Long? = null,
    val diagnosisConfirmedAtEpochMs: Long? = null,
    val diagnosisMethod: DiagnosisMethod = DiagnosisMethod.UNKNOWN,
    val confidenceLevel: ConfidenceLevel = ConfidenceLevel.UNKNOWN,
    val expertNotes: String? = null,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus = SyncStatus.UPLOADED
)

data class ExpertReview(
    val reviewId: String,
    val farmId: String,
    val visitId: String,
    val workflowStatus: ExpertReviewWorkflowStatus,
    val expertName: String? = null,
    val reviewedAtEpochMs: Long,
    val summaryNotes: String? = null,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus = SyncStatus.UPLOADED
)

data class ReviewRequest(
    val requestId: String,
    val requestNumber: String,
    val farmId: String,
    val visitId: String,
    val expertName: String? = null,
    val requestedAtEpochMs: Long,
    val requestedDetails: String,
    val status: ReviewRequestStatus,
    val repResponseText: String? = null,
    val respondedAtEpochMs: Long? = null,
    val respondedBy: String? = null,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus = SyncStatus.UPLOADED
)

data class Attachment(
    val attachmentId: String,
    val farmId: String,
    val visitId: String,
    val requestId: String? = null,
    val localFilePath: String,
    val compressedFilePath: String? = null,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val mimeType: String = "image/jpeg",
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

/**
 * Enforces role boundaries from Specification Sections 4 & 22.
 */
object RolePermissionPolicy {

    fun canAuthorOrConfirmDiagnosis(role: UserRole): Boolean {
        return role == UserRole.AGRICULTURAL_EXPERT
    }

    fun canRespondToExpertRequest(role: UserRole): Boolean {
        return role == UserRole.FIELD_REPRESENTATIVE || role == UserRole.ADMINISTRATOR
    }

    fun canManageSystemUsers(role: UserRole): Boolean {
        return role == UserRole.ADMINISTRATOR
    }

    /**
     * Validates separation of expert examination and confirmation dates when both are present.
     */
    fun validateDiagnosisDates(
        visitedAtEpochMs: Long?,
        expertExaminedAtEpochMs: Long?,
        diagnosisConfirmedAtEpochMs: Long?
    ): String? {
        if (visitedAtEpochMs != null && expertExaminedAtEpochMs != null &&
            expertExaminedAtEpochMs < visitedAtEpochMs - 86_400_000L
        ) {
            return "تاريخ فحص الخبير لا يمكن أن يسبق تاريخ الزيارة الميدانية"
        }
        if (expertExaminedAtEpochMs != null && diagnosisConfirmedAtEpochMs != null &&
            diagnosisConfirmedAtEpochMs < expertExaminedAtEpochMs
        ) {
            return "تاريخ تأكيد التشخيص لا يمكن أن يسبق تاريخ فحص الخبير"
        }
        return null
    }
}
