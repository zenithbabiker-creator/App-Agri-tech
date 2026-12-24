package sd.potato.ews.fieldapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import sd.potato.ews.fieldapp.domain.model.ConditionCategory
import sd.potato.ews.fieldapp.domain.model.ConfidenceLevel
import sd.potato.ews.fieldapp.domain.model.DiagnosisMethod
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.ExpertReviewWorkflowStatus
import sd.potato.ews.fieldapp.domain.model.ReviewRequestStatus
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Entity(
    tableName = "diagnoses",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["farm_id"],
            childColumns = ["farm_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = VisitEntity::class,
            parentColumns = ["visit_id"],
            childColumns = ["visit_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["farm_id"]),
        Index(value = ["visit_id"]),
        Index(value = ["diagnosis_status"]),
        Index(value = ["condition_category"])
    ]
)
data class DiagnosisEntity(
    @PrimaryKey
    @ColumnInfo(name = "diagnosis_id")
    val diagnosisId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visit_id")
    val visitId: String,

    @ColumnInfo(name = "diagnosis_status")
    val diagnosisStatus: DiagnosisStatus,

    @ColumnInfo(name = "disease_or_stress_name")
    val diseaseOrStressName: String?,

    @ColumnInfo(name = "condition_category")
    val conditionCategory: ConditionCategory,

    @ColumnInfo(name = "expert_name")
    val expertName: String?,

    @ColumnInfo(name = "expert_examined_at")
    val expertExaminedAt: Long?,

    @ColumnInfo(name = "diagnosis_confirmed_at")
    val diagnosisConfirmedAt: Long?,

    @ColumnInfo(name = "diagnosis_method")
    val diagnosisMethod: DiagnosisMethod,

    @ColumnInfo(name = "confidence_level")
    val confidenceLevel: ConfidenceLevel,

    @ColumnInfo(name = "expert_notes")
    val expertNotes: String?,

    @ColumnInfo(name = "installation_id")
    val installationId: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "created_by")
    val createdBy: String,

    @ColumnInfo(name = "updated_by")
    val updatedBy: String,

    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus
)

@Entity(
    tableName = "expert_reviews",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["farm_id"],
            childColumns = ["farm_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = VisitEntity::class,
            parentColumns = ["visit_id"],
            childColumns = ["visit_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["farm_id"]),
        Index(value = ["visit_id"]),
        Index(value = ["workflow_status"]),
        Index(value = ["reviewed_at"])
    ]
)
data class ExpertReviewEntity(
    @PrimaryKey
    @ColumnInfo(name = "review_id")
    val reviewId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visit_id")
    val visitId: String,

    @ColumnInfo(name = "workflow_status")
    val workflowStatus: ExpertReviewWorkflowStatus,

    @ColumnInfo(name = "expert_name")
    val expertName: String?,

    @ColumnInfo(name = "reviewed_at")
    val reviewedAt: Long,

    @ColumnInfo(name = "summary_notes")
    val summaryNotes: String?,

    @ColumnInfo(name = "installation_id")
    val installationId: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "created_by")
    val createdBy: String,

    @ColumnInfo(name = "updated_by")
    val updatedBy: String,

    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus
)

@Entity(
    tableName = "review_requests",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["farm_id"],
            childColumns = ["farm_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = VisitEntity::class,
            parentColumns = ["visit_id"],
            childColumns = ["visit_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["farm_id"]),
        Index(value = ["visit_id"]),
        Index(value = ["status"]),
        Index(value = ["requested_at"])
    ]
)
data class ReviewRequestEntity(
    @PrimaryKey
    @ColumnInfo(name = "request_id")
    val requestId: String,

    @ColumnInfo(name = "request_number")
    val requestNumber: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visit_id")
    val visitId: String,

    @ColumnInfo(name = "expert_name")
    val expertName: String?,

    @ColumnInfo(name = "requested_at")
    val requestedAt: Long,

    @ColumnInfo(name = "requested_details")
    val requestedDetails: String,

    @ColumnInfo(name = "status")
    val status: ReviewRequestStatus,

    @ColumnInfo(name = "rep_response_text")
    val repResponseText: String?,

    @ColumnInfo(name = "responded_at")
    val respondedAt: Long?,

    @ColumnInfo(name = "responded_by")
    val respondedBy: String?,

    @ColumnInfo(name = "installation_id")
    val installationId: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "created_by")
    val createdBy: String,

    @ColumnInfo(name = "updated_by")
    val updatedBy: String,

    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus
)

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["farm_id"],
            childColumns = ["farm_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = VisitEntity::class,
            parentColumns = ["visit_id"],
            childColumns = ["visit_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ReviewRequestEntity::class,
            parentColumns = ["request_id"],
            childColumns = ["request_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["farm_id"]),
        Index(value = ["visit_id"]),
        Index(value = ["request_id"]),
        Index(value = ["upload_status"])
    ]
)
data class AttachmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "attachment_id")
    val attachmentId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visit_id")
    val visitId: String,

    @ColumnInfo(name = "request_id")
    val requestId: String?,

    @ColumnInfo(name = "local_file_path")
    val localFilePath: String,

    @ColumnInfo(name = "compressed_file_path")
    val compressedFilePath: String?,

    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,

    @ColumnInfo(name = "sha256_checksum")
    val sha256Checksum: String,

    @ColumnInfo(name = "mime_type")
    val mimeType: String,

    @ColumnInfo(name = "notes")
    val notes: String?,

    @ColumnInfo(name = "captured_at")
    val capturedAt: Long,

    @ColumnInfo(name = "captured_by")
    val capturedBy: String,

    @ColumnInfo(name = "upload_status")
    val uploadStatus: SyncStatus,

    @ColumnInfo(name = "remote_file_ref")
    val remoteFileRef: String?,

    @ColumnInfo(name = "installation_id")
    val installationId: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "created_by")
    val createdBy: String,

    @ColumnInfo(name = "updated_by")
    val updatedBy: String
)
