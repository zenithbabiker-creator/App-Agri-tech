package sd.potato.ews.fieldapp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.core.geo.FarmGeoJsonExporter
import sd.potato.ews.fieldapp.core.geo.GeoJsonCodec
import sd.potato.ews.fieldapp.domain.model.AffectedArea
import sd.potato.ews.fieldapp.domain.model.AffectedAreaType
import sd.potato.ews.fieldapp.domain.model.BoundarySource
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FarmBoundary
import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.GeometryType
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.SyncStatus

class FarmGeoJsonExporterTest {

    private fun sampleFarm(lat: Double?, lon: Double?) = Farm(
        farmId = "farm-uuid-1",
        shortCode = "SD-TEST-0001",
        farmNameOrCode = "حقل تجريبي",
        state = "نهر النيل",
        locality = "شندي",
        areaName = "البسابير",
        latitude = lat,
        longitude = lon,
        gpsAccuracyMeters = if (lat != null) 4.5f else null,
        locationQuality = if (lat != null) LocationQuality.EXACT else null,
        registeredAtEpochMs = 1_700_000_000_000L,
        registeredByName = "مندوب اختبار",
        createdAtEpochMs = 1_700_000_000_000L,
        updatedAtEpochMs = 1_700_000_000_000L,
        createdBy = "مندوب اختبار",
        updatedBy = "مندوب اختبار",
        installationId = "inst-1"
    )

    @Test
    fun buildFeatureCollection_excludesMissingCoordinatesNeverFabricatesZero() {
        val (jsonStr, count) = FarmGeoJsonExporter.buildFeatureCollectionJson(
            farm = sampleFarm(lat = null, lon = null),
            boundaries = emptyList(),
            affectedAreas = emptyList(),
            exportedAtEpochMs = 1_700_000_000_000L
        )
        assertEquals(0, count)
        val root = Json.parseToJsonElement(jsonStr).jsonObject
        assertEquals("FeatureCollection", root["type"]?.jsonPrimitive?.content)
        assertTrue(root["features"]?.jsonArray?.isEmpty() == true)
    }

    @Test
    fun buildFeatureCollection_includesFarmPointBoundaryAndAffectedArea() {
        val polyPoints = listOf(
            GeoPoint(16.690, 33.430),
            GeoPoint(16.691, 33.430),
            GeoPoint(16.691, 33.431),
            GeoPoint(16.690, 33.431)
        )
        val boundary = FarmBoundary(
            boundaryId = "bnd-1",
            farmId = "farm-uuid-1",
            label = "الحدود الحالية",
            geometryType = GeometryType.POLYGON,
            geometryGeoJson = GeoJsonCodec.encodeGeometry(GeometryType.POLYGON, polyPoints),
            centroidLat = 16.6905,
            centroidLon = 33.4305,
            computedAreaHectares = 1.18,
            source = BoundarySource.GPS_WALK,
            quality = LocationQuality.GOOD_APPROXIMATE,
            notes = null,
            isCurrent = true,
            installationId = "inst-1",
            createdAtEpochMs = 1_700_000_001_000L,
            updatedAtEpochMs = 1_700_000_001_000L,
            createdBy = "مندوب",
            updatedBy = "مندوب",
            syncStatus = SyncStatus.LOCAL_ONLY
        )
        val affected = AffectedArea(
            areaId = "area-1",
            farmId = "farm-uuid-1",
            visitId = "visit-1",
            areaType = AffectedAreaType.SYMPTOMATIC,
            geometryType = GeometryType.POINT,
            geometryGeoJson = GeoJsonCodec.encodeGeometry(
                GeometryType.POINT,
                listOf(GeoPoint(16.6904, 33.4304))
            ),
            centroidLat = 16.6904,
            centroidLon = 33.4304,
            computedAreaHectares = null,
            drawingQuality = LocationQuality.APPROXIMATE_ONLY,
            description = "أعراض ذبول",
            notes = null,
            recordedAtEpochMs = 1_700_000_002_000L,
            installationId = "inst-1",
            createdAtEpochMs = 1_700_000_002_000L,
            updatedAtEpochMs = 1_700_000_002_000L,
            createdBy = "مندوب",
            updatedBy = "مندوب",
            syncStatus = SyncStatus.LOCAL_ONLY
        )

        val (jsonStr, count) = FarmGeoJsonExporter.buildFeatureCollectionJson(
            farm = sampleFarm(lat = 16.6905, lon = 33.4305),
            boundaries = listOf(boundary),
            affectedAreas = listOf(affected),
            exportedAtEpochMs = 1_700_000_003_000L
        )
        assertEquals(3, count)
        val features = Json.parseToJsonElement(jsonStr).jsonObject["features"]?.jsonArray!!
        assertEquals(3, features.size)
        val roles = features.map {
            it.jsonObject["properties"]!!.jsonObject["feature_role"]!!.jsonPrimitive.content
        }
        assertEquals(listOf("farm_reference_point", "farm_boundary", "affected_area"), roles)
    }
}
