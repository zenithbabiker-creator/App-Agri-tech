package sd.potato.ews.fieldapp.domain.repository

import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.domain.model.FarmTreatmentsSummary
import sd.potato.ews.fieldapp.domain.model.FollowUpPhoto
import sd.potato.ews.fieldapp.domain.model.Treatment
import sd.potato.ews.fieldapp.domain.model.TreatmentDraft
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUp
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUpDraft

interface TreatmentRepository {

    fun observeTreatmentsForFarm(farmId: String): Flow<List<Treatment>>

    fun observeTreatmentsForVisit(visitId: String): Flow<List<Treatment>>

    fun observeTreatmentById(treatmentId: String): Flow<Treatment?>

    fun observeTreatmentsSummaryForFarm(farmId: String): Flow<FarmTreatmentsSummary>

    fun observeFollowUpsForTreatment(treatmentId: String): Flow<List<TreatmentFollowUp>>

    fun observeFollowUpPhotosForTreatment(treatmentId: String): Flow<List<FollowUpPhoto>>

    suspend fun saveTreatment(
        draft: TreatmentDraft,
        representativeName: String,
        installationId: String
    ): Result<Treatment>

    suspend fun addFollowUp(
        draft: TreatmentFollowUpDraft,
        representativeName: String,
        installationId: String
    ): Result<TreatmentFollowUp>

    suspend fun attachFollowUpPhoto(
        farmId: String,
        treatmentId: String,
        followUpId: String,
        localFilePath: String,
        compressedFilePath: String?,
        fileSizeBytes: Long,
        sha256Checksum: String,
        notes: String?,
        representativeName: String,
        installationId: String
    ): Result<FollowUpPhoto>
}
