package sd.potato.ews.fieldapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import sd.potato.ews.fieldapp.domain.model.BoundarySource
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.PlantingDatePrecision
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Entity(
    tableName = "farms",
    indices = [
        Index(value = ["short_code"]),
        Index(value = ["state"]),
        Index(value = ["sync_status"]),
        Index(value = ["created_at"])
    ]
)
data class FarmEntity(
    @PrimaryKey
    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "short_code")
    val shortCode: String,

    @ColumnInfo(name = "farm_name_or_code")
    val farmNameOrCode: String,

    @ColumnInfo(name = "farmer_name_or_identifier")
    val farmerNameOrIdentifier: String?,

    @ColumnInfo(name = "state")
    val state: String,

    @ColumnInfo(name = "locality")
    val locality: String,

    @ColumnInfo(name = "area_name")
    val areaName: String,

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

    @ColumnInfo(name = "registered_at")
    val registeredAt: Long,

    @ColumnInfo(name = "registered_by_name")
    val registeredByName: String,

    @ColumnInfo(name = "farm_area_hectares")
    val farmAreaHectares: Double?,

    @ColumnInfo(name = "boundary_geojson")
    val boundaryGeoJson: String?,

    @ColumnInfo(name = "boundary_source")
    val boundarySource: BoundarySource?,

    @ColumnInfo(name = "boundary_quality")
    val boundaryQuality: LocationQuality?,

    @ColumnInfo(name = "planting_date")
    val plantingDate: Long?,

    @ColumnInfo(name = "planting_date_precision")
    val plantingDatePrecision: PlantingDatePrecision?,

    @ColumnInfo(name = "planting_date_source")
    val plantingDateSource: String?,

    @ColumnInfo(name = "crop_type")
    val cropType: String,

    @ColumnInfo(name = "potato_variety")
    val potatoVariety: String?,

    @ColumnInfo(name = "notes")
    val notes: String?,

    @ColumnInfo(name = "diagnosis_summary_status")
    val diagnosisSummaryStatus: DiagnosisStatus,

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
