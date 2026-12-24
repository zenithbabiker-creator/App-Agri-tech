package sd.potato.ews.fieldapp.core.export

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.mapper.AffectedAreaSyncPayload
import sd.potato.ews.fieldapp.data.mapper.AttachmentSyncPayload
import sd.potato.ews.fieldapp.data.mapper.FarmBoundarySyncPayload
import sd.potato.ews.fieldapp.data.mapper.FarmSyncPayload
import sd.potato.ews.fieldapp.data.mapper.FollowUpPhotoSyncPayload
import sd.potato.ews.fieldapp.data.mapper.ReviewRequestResponseSyncPayload
import sd.potato.ews.fieldapp.data.mapper.TreatmentFollowUpSyncPayload
import sd.potato.ews.fieldapp.data.mapper.TreatmentSyncPayload
import sd.potato.ews.fieldapp.data.mapper.VisitPhotoSyncPayload
import sd.potato.ews.fieldapp.data.mapper.VisitSymptomSyncPayload
import sd.potato.ews.fieldapp.data.mapper.VisitSyncPayload
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.data.mapper.toResponseSyncPayload
import sd.potato.ews.fieldapp.data.mapper.toSyncPayload
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Serializable
data class ExportedDiagnosisRecord(
    val diagnosisId: String,
    val farmId: String,
    val visitId: String,
    val diagnosisStatus: String,
    val diseaseOrStressName: String?,
    val conditionCategory: String,
    val expertName: String?,
    val expertExaminedAtEpochMs: Long?,
    val diagnosisConfirmedAtEpochMs: Long?,
    val diagnosisMethod: String,
    val confidenceLevel: String,
    val expertNotes: String?,
    val updatedAtEpochMs: Long
)

@Serializable
data class ExportedExpertReviewRecord(
    val reviewId: String,
    val farmId: String,
    val visitId: String,
    val workflowStatus: String,
    val expertName: String?,
    val reviewedAtEpochMs: Long,
    val summaryNotes: String?,
    val updatedAtEpochMs: Long
)

@Serializable
data class ExportedAuditEntry(
    val auditId: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val actorName: String,
    val actorRole: String,
    val installationId: String,
    val detailsJson: String,
    val createdAtEpochMs: Long
)

@Serializable
data class LocalResearchBackupSnapshot(
    val schemaVersion: Int = 5,
    val exportedAtEpochMs: Long,
    val installationId: String,
    val farms: List<FarmSyncPayload>,
    val farmBoundaries: List<FarmBoundarySyncPayload>,
    val affectedAreas: List<AffectedAreaSyncPayload>,
    val visits: List<VisitSyncPayload>,
    val visitSymptoms: List<VisitSymptomSyncPayload>,
    val visitPhotos: List<VisitPhotoSyncPayload>,
    val diagnoses: List<ExportedDiagnosisRecord>,
    val expertReviews: List<ExportedExpertReviewRecord>,
    val reviewRequests: List<ReviewRequestResponseSyncPayload>,
    val attachments: List<AttachmentSyncPayload>,
    val treatments: List<TreatmentSyncPayload>,
    val treatmentFollowUps: List<TreatmentFollowUpSyncPayload>,
    val followUpPhotos: List<FollowUpPhotoSyncPayload>,
    val auditLog: List<ExportedAuditEntry>
)

data class LocalBackupExportResult(
    val fileName: String,
    val absolutePath: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val totalRecords: Int
)

/**
 * Exports all structured offline research records (metadata + SHA-256 media references)
 * to a timestamped JSON snapshot in app-private `filesDir/exports/` with zero network access.
 * Original photos remain untouched in their isolated private folders.
 */
class LocalBackupExporter(
    private val context: Context,
    private val database: AppDatabase,
    private val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        prettyPrint = true
    }
) {
    suspend fun exportSnapshot(installationId: String): LocalBackupExportResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val farms = database.farmDao().getAllFarmsOnce().map { it.toDomain().toSyncPayload() }
        val boundaries = database.farmBoundaryDao().getAllBoundariesOnce().map { it.toDomain().toSyncPayload() }
        val affectedAreas = database.affectedAreaDao().getAllAffectedAreasOnce().map { it.toDomain().toSyncPayload() }
        val visits = database.visitDao().getAllVisitsOnce().map { it.toDomain().toSyncPayload() }
        val symptoms = database.visitSymptomDao().getAllSymptomsOnce().map { it.toDomain().toSyncPayload() }
        val visitPhotos = database.visitPhotoDao().getAllPhotosOnce().map { it.toDomain().toSyncPayload() }
        val diagnoses = database.diagnosisDao().getAllDiagnosesOnce().map { row ->
            ExportedDiagnosisRecord(
                diagnosisId = row.diagnosisId,
                farmId = row.farmId,
                visitId = row.visitId,
                diagnosisStatus = row.diagnosisStatus.name,
                diseaseOrStressName = row.diseaseOrStressName,
                conditionCategory = row.conditionCategory.name,
                expertName = row.expertName,
                expertExaminedAtEpochMs = row.expertExaminedAt,
                diagnosisConfirmedAtEpochMs = row.diagnosisConfirmedAt,
                diagnosisMethod = row.diagnosisMethod.name,
                confidenceLevel = row.confidenceLevel.name,
                expertNotes = row.expertNotes,
                updatedAtEpochMs = row.updatedAt
            )
        }
        val reviews = database.expertReviewDao().getAllReviewsOnce().map { row ->
            ExportedExpertReviewRecord(
                reviewId = row.reviewId,
                farmId = row.farmId,
                visitId = row.visitId,
                workflowStatus = row.workflowStatus.name,
                expertName = row.expertName,
                reviewedAtEpochMs = row.reviewedAt,
                summaryNotes = row.summaryNotes,
                updatedAtEpochMs = row.updatedAt
            )
        }
        val requests = database.reviewRequestDao().getAllRequestsOnce().map { it.toDomain().toResponseSyncPayload() }
        val attachments = database.attachmentDao().getAllAttachmentsOnce().map { it.toDomain().toSyncPayload() }
        val treatments = database.treatmentDao().getAllTreatmentsOnce().map { it.toDomain().toSyncPayload() }
        val followUps = database.treatmentFollowUpDao().getAllFollowUpsOnce().map { it.toDomain().toSyncPayload() }
        val followUpPhotos = database.followUpPhotoDao().getAllPhotosOnce().map { it.toDomain().toSyncPayload() }
        val auditEntries = database.auditLogDao().getAllAuditLogsOnce().map { row ->
            ExportedAuditEntry(
                auditId = row.auditId,
                entityType = row.entityType,
                entityId = row.entityId,
                action = row.action,
                actorName = row.actorName,
                actorRole = row.actorRole.name,
                installationId = row.installationId,
                detailsJson = row.detailsJson,
                createdAtEpochMs = row.createdAt
            )
        }

        val snapshot = LocalResearchBackupSnapshot(
            exportedAtEpochMs = now,
            installationId = installationId,
            farms = farms,
            farmBoundaries = boundaries,
            affectedAreas = affectedAreas,
            visits = visits,
            visitSymptoms = symptoms,
            visitPhotos = visitPhotos,
            diagnoses = diagnoses,
            expertReviews = reviews,
            reviewRequests = requests,
            attachments = attachments,
            treatments = treatments,
            treatmentFollowUps = followUps,
            followUpPhotos = followUpPhotos,
            auditLog = auditEntries
        )

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val formatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Africa/Khartoum")
        }
        val fileName = "potato_ews_backup_${formatter.format(Date(now))}.json"
        val outFile = File(exportsDir, fileName)
        val encoded = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        outFile.writeBytes(encoded)

        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(encoded)
            .joinToString("") { String.format(Locale.US, "%02x", it) }

        val totalRecords = farms.size + boundaries.size + affectedAreas.size + visits.size +
            symptoms.size + visitPhotos.size + diagnoses.size + reviews.size +
            requests.size + attachments.size + treatments.size + followUps.size +
            followUpPhotos.size + auditEntries.size

        LocalBackupExportResult(
            fileName = fileName,
            absolutePath = outFile.absolutePath,
            fileSizeBytes = outFile.length(),
            sha256Checksum = sha256,
            totalRecords = totalRecords
        )
    }
}
