package sd.potato.ews.fieldapp.domain.model

/**
 * Pure WGS84 geographic point with optional capture accuracy and timestamp.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
    val capturedAtEpochMs: Long? = null
) {
    val isValidWgs84: Boolean
        get() = latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
}

/**
 * Represents a farm boundary geometry (polygon or approximate point).
 * Supports multiple polygons per farm and preserves historical entries without overwriting.
 */
data class FarmBoundary(
    val boundaryId: String,
    val farmId: String,
    val label: String?,
    val geometryType: GeometryType,
    val geometryGeoJson: String,
    val centroidLat: Double,
    val centroidLon: Double,
    val computedAreaHectares: Double?,
    val source: BoundarySource,
    val quality: LocationQuality,
    val notes: String?,
    val isCurrent: Boolean,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus
)

/**
 * Represents a recorded affected/monitored zone within a farm.
 *
 * Scientific & contract rules:
 * - Never treated as a confirmed disease diagnosis or exact boundary unless verified.
 * - [visitId] is nullable in Phase 2 and will link to Phase 3 Visit records seamlessly.
 * - Stored append-only so historical maps across visits remain intact for temporal comparison.
 */
data class AffectedArea(
    val areaId: String,
    val farmId: String,
    val visitId: String?,
    val areaType: AffectedAreaType,
    val geometryType: GeometryType,
    val geometryGeoJson: String,
    val centroidLat: Double,
    val centroidLon: Double,
    val computedAreaHectares: Double?,
    val drawingQuality: LocationQuality,
    val description: String?,
    val notes: String?,
    val recordedAtEpochMs: Long,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus
)

data class FarmBoundaryDraft(
    val farmId: String,
    val label: String? = null,
    val geometryType: GeometryType,
    val vertices: List<GeoPoint>,
    val source: BoundarySource,
    val quality: LocationQuality,
    val notes: String? = null,
    val updateFarmPrimaryLocation: Boolean = false
)

data class AffectedAreaDraft(
    val farmId: String,
    val visitId: String? = null,
    val areaType: AffectedAreaType,
    val geometryType: GeometryType,
    val vertices: List<GeoPoint>,
    val drawingQuality: LocationQuality,
    val description: String? = null,
    val notes: String? = null
)

data class FarmSpatialSummary(
    val boundaryCount: Int = 0,
    val affectedAreaCount: Int = 0,
    val latestBoundaryAreaHectares: Double? = null
)

object SpatialValidator {

    fun validateVertices(
        geometryType: GeometryType,
        vertices: List<GeoPoint>
    ): String? {
        if (vertices.isEmpty()) {
            return "يرجى التقاط أو تحديد نقطة واحدة على الأقل قبل الحفظ"
        }
        if (vertices.any { !it.isValidWgs84 }) {
            return "توجد إحداثيات خارج النطاق الجغرافي الصحيح (WGS84)"
        }
        return when (geometryType) {
            GeometryType.POINT -> null
            GeometryType.POLYGON -> {
                val distinctPoints = vertices
                    .map { "${it.latitude},${it.longitude}" }
                    .distinct()
                if (distinctPoints.size < 3) {
                    "يتطلب المضلع 3 نقاط جغرافية مختلفة على الأقل"
                } else null
            }
        }
    }
}

/**
 * Policy preventing automatic promotion of approximate GPS fixes to [LocationQuality.EXACT].
 */
object LocationQualityPolicy {

    /**
     * Suggests a conservative quality label from GPS accuracy in meters.
     * Deliberately NEVER returns [LocationQuality.EXACT] automatically;
     * the representative must explicitly inspect and confirm exact quality.
     */
    fun suggestConservativeQuality(accuracyMeters: Float?): LocationQuality {
        if (accuracyMeters == null || !accuracyMeters.isFinite() || accuracyMeters < 0f) {
            return LocationQuality.APPROXIMATE_ONLY
        }
        return when {
            accuracyMeters <= 12f -> LocationQuality.GOOD_APPROXIMATE
            accuracyMeters <= 35f -> LocationQuality.WEAK_APPROXIMATE
            else -> LocationQuality.APPROXIMATE_ONLY
        }
    }
}
