package sd.potato.ews.fieldapp.domain.model

/**
 * Domain model for a single immutable-identity field visit.
 *
 * Scientific & contract rules:
 * - Each visit has its own globally unique [visitId] (UUID v7).
 * - Multiple visits can exist for the same [farmId]; never overwrites earlier visits.
 * - [symptomStatus] is strictly separated from [diagnosisStatus] and [expertReviewStatus].
 * - [firstSymptomObservedAtEpochMs] (farmer-reported onset) is kept separate from [visitedAtEpochMs].
 */
data class Visit(
    val visitId: String,
    val farmId: String,
    val visitedAtEpochMs: Long,
    val recordedByName: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val locationQuality: LocationQuality? = null,
    val locationCapturedAtEpochMs: Long? = null,
    val growthStage: PotatoGrowthStage = PotatoGrowthStage.UNKNOWN,
    val symptomStatus: SymptomStatus = SymptomStatus.UNKNOWN,
    val symptomSeverity: SymptomSeverity? = null,
    val firstSymptomObservedAtEpochMs: Long? = null,
    val notes: String? = null,
    val expertReviewStatus: ExpertReviewWorkflowStatus = ExpertReviewWorkflowStatus.LOCAL_DRAFT,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

data class VisitSymptom(
    val symptomId: String,
    val farmId: String,
    val visitId: String,
    val category: SymptomCategory,
    val description: String,
    val affectedPart: String? = null,
    val notes: String? = null,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

/**
 * Metadata for a single captured photo belonging to one of the 6 standardized visit slots.
 *
 * Photo integrity contract:
 * - Original full-res image lives at [localFilePath] in app-private storage (survives reboot).
 * - Original file MUST NOT be deleted before remote upload completes and [sha256Checksum] is verified.
 * - A photo is NEVER treated as a confirmed disease diagnosis.
 */
data class VisitPhoto(
    val photoId: String,
    val farmId: String,
    val visitId: String,
    val slotType: PhotoSlotType,
    val localFilePath: String,
    val compressedFilePath: String? = null,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val capturedAtEpochMs: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val notes: String? = null,
    val capturedBy: String,
    val uploadStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val remoteFileRef: String? = null,
    val isActive: Boolean = true,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

data class VisitDraft(
    val existingVisitId: String? = null,
    val farmId: String,
    val visitedAtEpochMs: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val locationQuality: LocationQuality? = null,
    val locationCapturedAtEpochMs: Long? = null,
    val growthStage: PotatoGrowthStage = PotatoGrowthStage.UNKNOWN,
    val symptomStatus: SymptomStatus = SymptomStatus.UNKNOWN,
    val symptomSeverity: SymptomSeverity? = null,
    val firstSymptomObservedAtEpochMs: Long? = null,
    val notes: String? = null,
    val markReadyForExpert: Boolean = false
)

data class VisitSymptomDraft(
    val farmId: String,
    val visitId: String,
    val category: SymptomCategory,
    val description: String,
    val affectedPart: String? = null,
    val notes: String? = null
)

data class FarmVisitsSummary(
    val visitCount: Int = 0,
    val totalActivePhotos: Int = 0,
    val latestVisitAtEpochMs: Long? = null
)

data class VisitWithCounts(
    val visit: Visit,
    val activePhotoCount: Int = 0,
    val symptomCount: Int = 0
)

object VisitRules {
    const val MAX_PHOTOS_PER_VISIT = 6

    /**
     * Validates that deleting a local photo is allowed only BEFORE remote upload succeeds.
     */
    fun canDeleteLocalPhoto(uploadStatus: SyncStatus, remoteFileRef: String?): Boolean {
        return remoteFileRef.isNullOrBlank() &&
            uploadStatus != SyncStatus.UPLOADING &&
            uploadStatus != SyncStatus.UPLOADED
    }

    /**
     * Validates that onset date (if provided) is not after the visit date.
     */
    fun validateVisitDates(
        visitedAtEpochMs: Long,
        firstSymptomObservedAtEpochMs: Long?
    ): String? {
        if (firstSymptomObservedAtEpochMs != null && firstSymptomObservedAtEpochMs > visitedAtEpochMs + 86_400_000L) {
            return "تاريخ أول ملاحظة للأعراض لا يمكن أن يكون بعد تاريخ الزيارة"
        }
        return null
    }
}
