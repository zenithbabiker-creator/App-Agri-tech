package sd.potato.ews.fieldapp.core.geo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import sd.potato.ews.fieldapp.domain.model.AffectedArea
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FarmBoundary
import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.GeometryType
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class GeoJsonExportResult(
    val fileName: String,
    val absolutePath: String,
    val featureCount: Int,
    val fileSizeBytes: Long,
    val sha256Checksum: String
)

/**
 * Pure Kotlin RFC 7946 GeoJSON FeatureCollection builder for a single farm's GIS record
 * (farm reference point if known, boundaries, and historical affected areas).
 *
 * Scientific integrity rule: NEVER fabricates `[0, 0]` coordinates for farms without GPS.
 */
object FarmGeoJsonExporter {

    private val json = Json { prettyPrint = true }

    fun buildFeatureCollectionJson(
        farm: Farm,
        boundaries: List<FarmBoundary>,
        affectedAreas: List<AffectedArea>,
        exportedAtEpochMs: Long
    ): Pair<String, Int> {
        var featureCount = 0
        val featuresArray = buildJsonArray {
            val lat = farm.latitude
            val lon = farm.longitude
            if (lat != null && lon != null && GeoPoint(lat, lon).isValidWgs84) {
                val pointGeom = json.parseToJsonElement(
                    GeoJsonCodec.encodeGeometry(GeometryType.POINT, listOf(GeoPoint(lat, lon)))
                )
                add(
                    buildJsonObject {
                        put("type", "Feature")
                        put("id", farm.farmId)
                        put("geometry", pointGeom)
                        put(
                            "properties",
                            buildJsonObject {
                                put("feature_role", "farm_reference_point")
                                put("farm_id", farm.farmId)
                                put("short_code", farm.shortCode)
                                put("farm_name", farm.farmNameOrCode)
                                put("state", farm.state)
                                put("locality", farm.locality)
                                farm.areaName.takeIf { it.isNotBlank() }?.let { put("area_name", it) }
                                farm.locationQuality?.let { put("location_quality", it.name) }
                                farm.gpsAccuracyMeters?.let { put("gps_accuracy_meters", it) }
                                put("diagnosis_summary_status", farm.diagnosisSummaryStatus.name)
                                put("exported_at_epoch_ms", exportedAtEpochMs)
                            }
                        )
                    }
                )
                featureCount++
            }

            boundaries.forEach { boundary ->
                val geom = runCatching { json.parseToJsonElement(boundary.geometryGeoJson) }.getOrNull()
                    ?: return@forEach
                add(
                    buildJsonObject {
                        put("type", "Feature")
                        put("id", boundary.boundaryId)
                        put("geometry", geom)
                        put(
                            "properties",
                            buildJsonObject {
                                put("feature_role", "farm_boundary")
                                put("boundary_id", boundary.boundaryId)
                                put("farm_id", boundary.farmId)
                                put("is_current", boundary.isCurrent)
                                put("source", boundary.source.name)
                                put("quality", boundary.quality.name)
                                boundary.computedAreaHectares?.let { put("computed_area_hectares", it) }
                                boundary.label?.takeIf { it.isNotBlank() }?.let { put("label", it) }
                                put("created_at_epoch_ms", boundary.createdAtEpochMs)
                            }
                        )
                    }
                )
                featureCount++
            }

            affectedAreas.forEach { area ->
                val geom = runCatching { json.parseToJsonElement(area.geometryGeoJson) }.getOrNull()
                    ?: return@forEach
                add(
                    buildJsonObject {
                        put("type", "Feature")
                        put("id", area.areaId)
                        put("geometry", geom)
                        put(
                            "properties",
                            buildJsonObject {
                                put("feature_role", "affected_area")
                                put("area_id", area.areaId)
                                put("farm_id", area.farmId)
                                area.visitId?.let { put("visit_id", it) }
                                put("area_type", area.areaType.name)
                                put("drawing_quality", area.drawingQuality.name)
                                area.computedAreaHectares?.let { put("computed_area_hectares", it) }
                                area.description?.takeIf { it.isNotBlank() }?.let { put("description", it) }
                                put("recorded_at_epoch_ms", area.recordedAtEpochMs)
                            }
                        )
                    }
                )
                featureCount++
            }
        }

        val collection = buildJsonObject {
            put("type", "FeatureCollection")
            put("name", farm.shortCode)
            put("features", featuresArray)
        }
        return json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), collection) to featureCount
    }

    fun writeToExportsDir(
        exportsDir: File,
        farm: Farm,
        boundaries: List<FarmBoundary>,
        affectedAreas: List<AffectedArea>,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): GeoJsonExportResult {
        exportsDir.mkdirs()
        val (geoJsonString, count) = buildFeatureCollectionJson(
            farm = farm,
            boundaries = boundaries,
            affectedAreas = affectedAreas,
            exportedAtEpochMs = exportedAtEpochMs
        )
        val safeCode = farm.shortCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Africa/Khartoum")
        }.format(Date(exportedAtEpochMs))
        val fileName = "farm_${safeCode}_${stamp}.geojson"
        val outFile = File(exportsDir, fileName)
        val bytes = geoJsonString.toByteArray(Charsets.UTF_8)
        outFile.writeBytes(bytes)
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { String.format(Locale.US, "%02x", it) }

        return GeoJsonExportResult(
            fileName = fileName,
            absolutePath = outFile.absolutePath,
            featureCount = count,
            fileSizeBytes = outFile.length(),
            sha256Checksum = sha256
        )
    }
}
