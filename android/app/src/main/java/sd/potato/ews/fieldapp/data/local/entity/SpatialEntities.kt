package sd.potato.ews.fieldapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import sd.potato.ews.fieldapp.domain.model.AffectedAreaType
import sd.potato.ews.fieldapp.domain.model.BoundarySource
import sd.potato.ews.fieldapp.domain.model.GeometryType
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Entity(
    tableName = "farm_boundaries",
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
        Index(value = ["is_current"]),
        Index(value = ["sync_status"]),
        Index(value = ["created_at"])
    ]
)
data class FarmBoundaryEntity(
    @PrimaryKey
    @ColumnInfo(name = "boundary_id")
    val boundaryId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "label")
    val label: String?,

    @ColumnInfo(name = "geometry_type")
    val geometryType: GeometryType,

    @ColumnInfo(name = "geometry_geojson")
    val geometryGeoJson: String,

    @ColumnInfo(name = "centroid_lat")
    val centroidLat: Double,

    @ColumnInfo(name = "centroid_lon")
    val centroidLon: Double,

    @ColumnInfo(name = "computed_area_hectares")
    val computedAreaHectares: Double?,

    @ColumnInfo(name = "source")
    val source: BoundarySource,

    @ColumnInfo(name = "quality")
    val quality: LocationQuality,

    @ColumnInfo(name = "notes")
    val notes: String?,

    @ColumnInfo(name = "is_current")
    val isCurrent: Boolean,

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
    tableName = "affected_areas",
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
        Index(value = ["visit_id"]),
        Index(value = ["area_type"]),
        Index(value = ["sync_status"]),
        Index(value = ["recorded_at"])
    ]
)
data class AffectedAreaEntity(
    @PrimaryKey
    @ColumnInfo(name = "area_id")
    val areaId: String,

    @ColumnInfo(name = "farm_id")
    val farmId: String,

    @ColumnInfo(name = "visit_id")
    val visitId: String?,

    @ColumnInfo(name = "area_type")
    val areaType: AffectedAreaType,

    @ColumnInfo(name = "geometry_type")
    val geometryType: GeometryType,

    @ColumnInfo(name = "geometry_geojson")
    val geometryGeoJson: String,

    @ColumnInfo(name = "centroid_lat")
    val centroidLat: Double,

    @ColumnInfo(name = "centroid_lon")
    val centroidLon: Double,

    @ColumnInfo(name = "computed_area_hectares")
    val computedAreaHectares: Double?,

    @ColumnInfo(name = "drawing_quality")
    val drawingQuality: LocationQuality,

    @ColumnInfo(name = "description")
    val description: String?,

    @ColumnInfo(name = "notes")
    val notes: String?,

    @ColumnInfo(name = "recorded_at")
    val recordedAt: Long,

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
