package sd.potato.ews.fieldapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import sd.potato.ews.fieldapp.domain.model.ExpertReviewWorkflowStatus
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import sd.potato.ews.fieldapp.domain.model.PotatoGrowthStage
import sd.potato.ews.fieldapp.domain.model.SymptomCategory
import sd.potato.ews.fieldapp.domain.model.SymptomSeverity
import sd.potato.ews.fieldapp.domain.model.SymptomStatus
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Entity(
    tableName = "visits",
    foreignKeys = [
        ForeignKey(
            entity = FarmEntity::class,
            parentColumns = ["farm_id"],
            childColumns = ["farm_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["farm_id"]),
        Index(value = ["visited_at"]),
        Index(value = ["sync_status"]),
        Index(value = ["expert_review_status"])
    ]
)
data class VisitEntity(
    @PrimaryKey
    @ColumnInfo(name = "visit_id")
    val visitId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visited_at")
    val visitedAt: Long,

    @ColumnInfo(name = "recorded_by_name")
    val recordedByName: String,

    @ColumnInfo(name = "latitude")
    val latitude: Double?,

    @ColumnInfo(name = "longitude")
    val longitude: Double?,

    @ColumnInfo(name = "gps_accuracy_meters")
    val gpsAccuracyMeters: Float?,

    @ColumnInfo(name = "location_quality")
    val locationQuality: LocationQuality?,

    @ColumnInfo(name = "location_captured_at")
    val locationCapturedAt: Long?,

    @ColumnInfo(name = "growth_stage")
    val growthStage: PotatoGrowthStage,

    @ColumnInfo(name = "symptom_status")
    val symptomStatus: SymptomStatus,

    @ColumnInfo(name = "symptom_severity")
    val symptomSeverity: SymptomSeverity?,

    @ColumnInfo(name = "first_symptom_observed_at")
    val firstSymptomObservedAt: Long?,

    @ColumnInfo(name = "notes")
    val notes: String?,

    @ColumnInfo(name = "expert_review_status")
    val expertReviewStatus: ExpertReviewWorkflowStatus,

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
    tableName = "visit_symptoms",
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
        Index(value = ["category"]),
        Index(value = ["sync_status"])
    ]
)
data class VisitSymptomEntity(
    @PrimaryKey
    @ColumnInfo(name = "symptom_id")
    val symptomId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visit_id")
    val visitId: String,

    @ColumnInfo(name = "category")
    val category: SymptomCategory,

    @ColumnInfo(name = "description")
    val description: String,

    @ColumnInfo(name = "affected_part")
    val affectedPart: String?,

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
    tableName = "visit_photos",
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
        Index(value = ["slot_type"]),
        Index(value = ["upload_status"]),
        Index(value = ["is_active"])
    ]
)
data class VisitPhotoEntity(
    @PrimaryKey
    @ColumnInfo(name = "photo_id")
    val photoId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visit_id")
    val visitId: String,

    @ColumnInfo(name = "slot_type")
    val slotType: PhotoSlotType,

    @ColumnInfo(name = "local_file_path")
    val localFilePath: String,

    @ColumnInfo(name = "compressed_file_path")
    val compressedFilePath: String?,

    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,

    @ColumnInfo(name = "sha256_checksum")
    val sha256Checksum: String,

    @ColumnInfo(name = "captured_at")
    val capturedAt: Long,

    @ColumnInfo(name = "latitude")
    val latitude: Double?,

    @ColumnInfo(name = "longitude")
    val longitude: Double?,

    @ColumnInfo(name = "gps_accuracy_meters")
    val gpsAccuracyMeters: Float?,

    @ColumnInfo(name = "notes")
    val notes: String?,

    @ColumnInfo(name = "captured_by")
    val capturedBy: String,

    @ColumnInfo(name = "upload_status")
    val uploadStatus: SyncStatus,

    @ColumnInfo(name = "remote_file_ref")
    val remoteFileRef: String?,

    @ColumnInfo(name = "is_active")
    val isActive: Boolean,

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
