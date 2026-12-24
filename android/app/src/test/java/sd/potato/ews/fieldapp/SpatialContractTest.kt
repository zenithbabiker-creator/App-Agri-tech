package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.GeometryType
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.LocationQualityPolicy
import sd.potato.ews.fieldapp.domain.model.SpatialValidator

class SpatialContractTest {

    @Test
    fun `LocationQualityPolicy never auto-promotes any GPS fix to EXACT`() {
        assertNotEquals(LocationQuality.EXACT, LocationQualityPolicy.suggestConservativeQuality(1.0f))
        assertNotEquals(LocationQuality.EXACT, LocationQualityPolicy.suggestConservativeQuality(3.0f))
        assertNotEquals(LocationQuality.EXACT, LocationQualityPolicy.suggestConservativeQuality(8.0f))
        assertEquals(LocationQuality.GOOD_APPROXIMATE, LocationQualityPolicy.suggestConservativeQuality(5.0f))
        assertEquals(LocationQuality.WEAK_APPROXIMATE, LocationQualityPolicy.suggestConservativeQuality(20.0f))
        assertEquals(LocationQuality.APPROXIMATE_ONLY, LocationQualityPolicy.suggestConservativeQuality(50.0f))
        assertEquals(LocationQuality.APPROXIMATE_ONLY, LocationQualityPolicy.suggestConservativeQuality(null))
    }

    @Test
    fun `SpatialValidator enforces at least 3 distinct points for polygons`() {
        val p1 = GeoPoint(15.5000, 32.5000)
        val p2 = GeoPoint(15.5010, 32.5000)
        val p3 = GeoPoint(15.5010, 32.5010)

        assertNotNull(SpatialValidator.validateVertices(GeometryType.POLYGON, emptyList()))
        assertNotNull(SpatialValidator.validateVertices(GeometryType.POLYGON, listOf(p1, p2)))
        assertNotNull(SpatialValidator.validateVertices(GeometryType.POLYGON, listOf(p1, p1, p2)))
        assertNull(SpatialValidator.validateVertices(GeometryType.POLYGON, listOf(p1, p2, p3)))
    }

    @Test
    fun `SpatialValidator allows single valid WGS84 point and rejects out-of-range coordinates`() {
        assertNull(SpatialValidator.validateVertices(GeometryType.POINT, listOf(GeoPoint(15.5, 32.5))))
        assertNotNull(SpatialValidator.validateVertices(GeometryType.POINT, listOf(GeoPoint(95.0, 32.5))))
        assertNotNull(SpatialValidator.validateVertices(GeometryType.POINT, listOf(GeoPoint(15.5, 200.0))))
    }
}
