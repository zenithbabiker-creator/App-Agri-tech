package sd.potato.ews.fieldapp.core.geo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.GeometryType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin RFC 7946 GeoJSON (WGS84 / EPSG:4326) codec and spherical geometry utilities.
 *
 * Uses [longitude, latitude] coordinate ordering inside GeoJSON so geometries can be
 * imported directly into PostgreSQL/PostGIS via `ST_GeomFromGeoJSON`.
 */
object GeoJsonCodec {

    private const val EARTH_RADIUS_METERS = 6_378_137.0
    private val json = Json { ignoreUnknownKeys = true }

    fun encodeGeometry(geometryType: GeometryType, points: List<GeoPoint>): String {
        require(points.isNotEmpty()) { "Cannot encode empty geometry" }
        require(points.all { it.isValidWgs84 }) { "Geometry contains invalid WGS84 coordinates" }

        return when (geometryType) {
            GeometryType.POINT -> {
                val p = points.first()
                buildJsonObject {
                    put("type", "Point")
                    put("coordinates", buildJsonArray {
                        add(JsonPrimitive(p.longitude))
                        add(JsonPrimitive(p.latitude))
                    })
                }.toString()
            }
            GeometryType.POLYGON -> {
                require(points.size >= 3) { "Polygon requires at least 3 vertices" }
                val ring = points.toMutableList()
                val first = ring.first()
                val last = ring.last()
                if (first.latitude != last.latitude || first.longitude != last.longitude) {
                    ring.add(first)
                }
                buildJsonObject {
                    put("type", "Polygon")
                    put("coordinates", buildJsonArray {
                        add(buildJsonArray {
                            ring.forEach { pt ->
                                add(buildJsonArray {
                                    add(JsonPrimitive(pt.longitude))
                                    add(JsonPrimitive(pt.latitude))
                                })
                            }
                        })
                    })
                }.toString()
            }
        }
    }

    /**
     * Decodes an RFC 7946 GeoJSON Point or Polygon string into a list of [GeoPoint] vertices.
     * For Polygons, strips the closing duplicate vertex so UI renderers receive unique vertices.
     */
    fun decodeVertices(geoJson: String): Pair<GeometryType, List<GeoPoint>> {
        val root = json.parseToJsonElement(geoJson).jsonObject
        val type = root["type"]?.jsonPrimitive?.content
            ?: throw IllegalArgumentException("Missing GeoJSON type")

        return when (type) {
            "Point" -> {
                val coords = root["coordinates"]?.jsonArray
                    ?: throw IllegalArgumentException("Missing Point coordinates")
                val point = parseCoordinatePair(coords)
                GeometryType.POINT to listOf(point)
            }
            "Polygon" -> {
                val rings = root["coordinates"]?.jsonArray
                    ?: throw IllegalArgumentException("Missing Polygon coordinates")
                val outerRing = rings.firstOrNull()?.jsonArray
                    ?: throw IllegalArgumentException("Polygon missing outer ring")
                val points = outerRing.map { parseCoordinatePair(it.jsonArray) }.toMutableList()
                if (points.size > 1 &&
                    points.first().latitude == points.last().latitude &&
                    points.first().longitude == points.last().longitude
                ) {
                    points.removeAt(points.lastIndex)
                }
                GeometryType.POLYGON to points
            }
            else -> throw IllegalArgumentException("Unsupported GeoJSON geometry type: $type")
        }
    }

    private fun parseCoordinatePair(array: JsonArray): GeoPoint {
        val lon = array.getOrNull(0)?.jsonPrimitive?.doubleOrNull
            ?: throw IllegalArgumentException("Invalid GeoJSON longitude")
        val lat = array.getOrNull(1)?.jsonPrimitive?.doubleOrNull
            ?: throw IllegalArgumentException("Invalid GeoJSON latitude")
        return GeoPoint(latitude = lat, longitude = lon)
    }

    fun computeCentroid(points: List<GeoPoint>): GeoPoint {
        require(points.isNotEmpty()) { "Cannot compute centroid of empty point list" }
        val avgLat = points.map { it.latitude }.average()
        val avgLon = points.map { it.longitude }.average()
        return GeoPoint(latitude = avgLat, longitude = avgLon)
    }

    /**
     * Computes polygon area in hectares using the spherical excess shoelace approximation
     * (accurate for field-scale polygons in Sudan with zero external GIS dependency).
     * Returns null for fewer than 3 distinct points or degenerate zero-area polygons.
     */
    fun computePolygonAreaHectares(points: List<GeoPoint>): Double? {
        if (points.size < 3) return null
        val ring = points.toMutableList()
        if (ring.first().latitude != ring.last().latitude ||
            ring.first().longitude != ring.last().longitude
        ) {
            ring.add(ring.first())
        }
        var sum = 0.0
        for (i in 0 until ring.size - 1) {
            val p1 = ring[i]
            val p2 = ring[i + 1]
            val lon1 = toRadians(p1.longitude)
            val lon2 = toRadians(p2.longitude)
            val lat1 = toRadians(p1.latitude)
            val lat2 = toRadians(p2.latitude)
            sum += (lon2 - lon1) * (2.0 + sin(lat1) + sin(lat2))
        }
        val areaSqMeters = abs(sum * EARTH_RADIUS_METERS * EARTH_RADIUS_METERS / 2.0)
        if (!areaSqMeters.isFinite() || areaSqMeters < 0.01) return null
        return areaSqMeters / 10_000.0
    }

    /**
     * Computes great-circle Haversine distance in meters between two WGS84 points.
     */
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = toRadians(b.latitude - a.latitude)
        val dLon = toRadians(b.longitude - a.longitude)
        val lat1 = toRadians(a.latitude)
        val lat2 = toRadians(b.latitude)
        val sinLat = sin(dLat / 2.0)
        val sinLon = sin(dLon / 2.0)
        val h = sinLat * sinLat + cos(lat1) * cos(lat2) * sinLon * sinLon
        val c = 2.0 * asin(min(1.0, sqrt(max(0.0, h))))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Equirectangular local meter projection centered on [origin] for offline canvas sketching.
     */
    fun toLocalMeters(origin: GeoPoint, target: GeoPoint): Pair<Double, Double> {
        val originLatRad = toRadians(origin.latitude)
        val eastMeters = toRadians(target.longitude - origin.longitude) * EARTH_RADIUS_METERS * cos(originLatRad)
        val northMeters = toRadians(target.latitude - origin.latitude) * EARTH_RADIUS_METERS
        return eastMeters to northMeters
    }

    /**
     * Inverse equirectangular projection from local meter offsets back to WGS84 coordinates.
     */
    fun fromLocalMeters(origin: GeoPoint, eastMeters: Double, northMeters: Double): GeoPoint {
        val originLatRad = toRadians(origin.latitude)
        val cosLat = max(0.01, cos(originLatRad))
        val lat = origin.latitude + toDegrees(northMeters / EARTH_RADIUS_METERS)
        val lon = origin.longitude + toDegrees(eastMeters / (EARTH_RADIUS_METERS * cosLat))
        return GeoPoint(
            latitude = lat.coerceIn(-90.0, 90.0),
            longitude = lon.coerceIn(-180.0, 180.0)
        )
    }

    private fun toRadians(deg: Double): Double = deg * PI / 180.0
    private fun toDegrees(rad: Double): Double = rad * 180.0 / PI

    fun formatMeters(meters: Double): String {
        return if (meters >= 1000.0) {
            String.format(java.util.Locale.US, "%.2f كم", meters / 1000.0)
        } else {
            String.format(java.util.Locale.US, "%.0f م", meters)
        }
    }

    fun formatHectares(hectares: Double): String {
        val feddans = hectares / 0.42 // 1 Sudanese feddan ≈ 0.42 hectare
        return String.format(java.util.Locale.US, "%.3f هكتار (≈ %.2f فدان)", hectares, feddans)
    }

    fun formatCoord(value: Double): String = String.format(java.util.Locale.US, "%.6f", value)
}
