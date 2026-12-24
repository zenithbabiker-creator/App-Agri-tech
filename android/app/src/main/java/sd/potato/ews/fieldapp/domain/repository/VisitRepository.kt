package sd.potato.ews.fieldapp.domain.repository

import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.domain.model.FarmVisitsSummary
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import sd.potato.ews.fieldapp.domain.model.Visit
import sd.potato.ews.fieldapp.domain.model.VisitDraft
import sd.potato.ews.fieldapp.domain.model.VisitPhoto
import sd.potato.ews.fieldapp.domain.model.VisitSymptom
import sd.potato.ews.fieldapp.domain.model.VisitSymptomDraft

/**
 * Provider-agnostic offline-first repository contract for field visits, symptoms, and 6-slot photos.
 */
interface VisitRepository {

    fun observeVisitsForFarm(farmId: String): Flow<List<Visit>>

    fun observeVisitById(visitId: String): Flow<Visit?>

    fun observeVisitsSummaryForFarm(farmId: String): Flow<FarmVisitsSummary>

    fun observeSymptomsForVisit(visitId: String): Flow<List<VisitSymptom>>

    fun observeActivePhotosForVisit(visitId: String): Flow<List<VisitPhoto>>

    suspend fun saveVisit(
        draft: VisitDraft,
        representativeName: String,
        installationId: String
    ): Result<Visit>

    suspend fun addSymptomObservation(
        draft: VisitSymptomDraft,
        representativeName: String,
        installationId: String
    ): Result<VisitSymptom>

    suspend fun attachCapturedPhoto(
        farmId: String,
        visitId: String,
        slotType: PhotoSlotType,
        originalFilePath: String,
        compressedFilePath: String?,
        fileSizeBytes: Long,
        sha256Checksum: String,
        latitude: Double?,
        longitude: Double?,
        gpsAccuracyMeters: Float?,
        notes: String?,
        representativeName: String,
        installationId: String
    ): Result<VisitPhoto>

    suspend fun deleteLocalPhotoBeforeUpload(
        photoId: String,
        representativeName: String,
        installationId: String
    ): Result<Unit>
}
