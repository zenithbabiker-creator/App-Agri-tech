package sd.potato.ews.fieldapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import sd.potato.ews.fieldapp.domain.model.FollowUpOutcome
import sd.potato.ews.fieldapp.domain.model.SymptomSeverity
import sd.potato.ews.fieldapp.domain.model.SymptomStatus
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.TreatmentSource
import sd.potato.ews.fieldapp.domain.model.TreatmentStatus
import sd.potato.ews.fieldapp.domain.model.TreatmentType

@Entity(
    tableName = "treatments",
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
            entity = DiagnosisEntity::class,
            parentColumns = ["diagnosis_id"],
            childColumns = ["diagnosis_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["farm_id"]),
        Index(value = ["visit_id"]),
        Index(value = ["diagnosis_id"]),
        Index(value = ["status"]),
        Index(value = ["treatment_type"]),
        Index(value = ["applied_at"]),
        Index(value = ["sync_status"])
    ]
)
data class TreatmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "treatment_id")
    val treatmentId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visit_id")
    val visitId: String?,

    @ColumnInfo(name = "diagnosis_id")
    val diagnosisId: String?,

    @ColumnInfo(name = "treatment_type")
    val treatmentType: TreatmentType,

    @ColumnInfo(name = "status")
    val status: TreatmentStatus,

    @ColumnInfo(name = "source")
    val source: TreatmentSource,

    @ColumnInfo(name = "product_name")
    val productName: String?,

    @ColumnInfo(name = "active_ingredient")
    val activeIngredient: String?,

    @ColumnInfo(name = "dosage")
    val dosage: Double?,

    @ColumnInfo(name = "dosage_unit")
    val dosageUnit: String?,

    @ColumnInfo(name = "application_method")
    val applicationMethod: String?,

    @ColumnInfo(name = "water_volume_liters")
    val waterVolumeLiters: Double?,

    @ColumnInfo(name = "target_area_description")
    val targetAreaDescription: String?,

    @ColumnInfo(name = "applied_by_name")
    val appliedByName: String?,

    @ColumnInfo(name = "cost_sdg")
    val costSdg: Double?,

    @ColumnInfo(name = "weather_condition")
    val weatherCondition: String?,

    @ColumnInfo(name = "planned_at")
    val plannedAt: Long?,

    @ColumnInfo(name = "applied_at")
    val appliedAt: Long?,

    @ColumnInfo(name = "notes")
    val notes: String?,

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
    tableName = "treatment_followups",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["farm_id"],
            childColumns = ["farm_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TreatmentEntity::class,
            parentColumns = ["treatment_id"],
            childColumns = ["treatment_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["farm_id"]),
        Index(value = ["treatment_id"]),
        Index(value = ["followed_up_at"]),
        Index(value = ["outcome"]),
        Index(value = ["sync_status"])
    ]
)
data class TreatmentFollowUpEntity(
    @PrimaryKey
    @ColumnInfo(name = "followup_id")
    val followUpId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "treatment_id")
    val treatmentId: String,

    @ColumnInfo(name = "followed_up_at")
    val followedUpAt: Long,

    @ColumnInfo(name = "outcome")
    val outcome: FollowUpOutcome,

    @ColumnInfo(name = "symptom_status_after")
    val symptomStatusAfter: SymptomStatus,

    @ColumnInfo(name = "symptom_severity_after")
    val symptomSeverityAfter: SymptomSeverity?,

    @ColumnInfo(name = "observations")
    val observations: String,

    @ColumnInfo(name = "side_effects_observed")
    val sideEffectsObserved: String?,

    @ColumnInfo(name = "next_followup_due_at")
    val nextFollowUpDueAt: Long?,

    @ColumnInfo(name = "recorded_by_name")
    val recordedByName: String,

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
    tableName = "followup_photos",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["farm_id"],
            childColumns = ["farm_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TreatmentEntity::class,
            parentColumns = ["treatment_id"],
            childColumns = ["treatment_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TreatmentFollowUpEntity::class,
            parentColumns = ["followup_id"],
            childColumns = ["followup_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["farm_id"]),
        Index(value = ["treatment_id"]),
        Index(value = ["followup_id"]),
        Index(value = ["upload_status"])
    ]
)
data class FollowUpPhotoEntity(
    @PrimaryKey
    @ColumnInfo(name = "photo_id")
    val photoId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "treatment_id")
    val treatmentId: String,

    @ColumnInfo(name = "followup_id")
    val followUpId: String,

    @ColumnInfo(name = "local_file_path")
    val localFilePath: String,

    @ColumnInfo(name = "compressed_file_path")
    val compressedFilePath: String?,

    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,

    @ColumnInfo(name = "sha256_checksum")
    val sha256Checksum: String,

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
