package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.core.geo.GeoJsonCodec
import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.GeometryType

class GeoJsonCodecTest {

    @Test
    fun `encode and decode Point preserves WGS84 lon-lat ordering`() {
        val point = GeoPoint(latitude = 15.5007, longitude = 32.5599)
        val geoJson = GeoJsonCodec.encodeGeometry(GeometryType.POINT, listOf(point))

        assertTrue(geoJson.contains("\"type\":\"Point\""))
        assertTrue(geoJson.contains("32.5599,15.5007"))

        val (decodedType, decodedPoints) = GeoJsonCodec.decodeVertices(geoJson)
        assertEquals(GeometryType.POINT, decodedType)
        assertEquals(1, decodedPoints.size)
        assertEquals(point.latitude, decodedPoints.first().latitude, 1e-6)
        assertEquals(point.longitude, decodedPoints.first().longitude, 1e-6)
    }

    @Test
    fun `encode and decode Polygon auto-closes ring and strips duplicate closing vertex on decode`() {
        val origin = GeoPoint(latitude = 17.5900, longitude = 33.9600)
        val p1 = origin
        val p2 = GeoJsonCodec.fromLocalMeters(origin, eastMeters = 100.0, northMeters = 0.0)
        val p3 = GeoJsonCodec.fromLocalMeters(origin, eastMeters = 100.0, northMeters = 100.0)
        val p4 = GeoJsonCodec.fromLocalMeters(origin, eastMeters = 0.0, northMeters = 100.0)

        val geoJson = GeoJsonCodec.encodeGeometry(GeometryType.POLYGON, listOf(p1, p2, p3, p4))
        assertTrue(geoJson.contains("\"type\":\"Polygon\""))

        val (decodedType, decodedVertices) = GeoJsonCodec.decodeVertices(geoJson)
        assertEquals(GeometryType.POLYGON, decodedType)
        assertEquals(4, decodedVertices.size)

        val areaHectares = GeoJsonCodec.computePolygonAreaHectares(decodedVertices)
        assertNotNull(areaHectares)
        // 100m x 100m square = 1.0 hectare
        assertEquals(1.0, areaHectares!!, 0.05)
    }

    @Test
    fun `computePolygonAreaHectares returns null for fewer than 3 vertices`() {
        val p1 = GeoPoint(15.5, 32.5)
        val p2 = GeoPoint(15.501, 32.501)
        assertNull(GeoJsonCodec.computePolygonAreaHectares(listOf(p1, p2)))
    }

    @Test
    fun `distanceMeters matches local meter projection within tolerance`() {
        val origin = GeoPoint(latitude = 15.5007, longitude = 32.5599)
        val east100 = GeoJsonCodec.fromLocalMeters(origin, eastMeters = 100.0, northMeters = 0.0)
        val dist = GeoJsonCodec.distanceMeters(origin, east100)
        assertEquals(100.0, dist, 1.0)
    }
}
