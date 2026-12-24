package sd.potato.ews.fieldapp.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.core.geo.GeoJsonCodec
import sd.potato.ews.fieldapp.core.location.GeoFix
import sd.potato.ews.fieldapp.domain.model.AffectedArea
import sd.potato.ews.fieldapp.domain.model.AffectedAreaType
import sd.potato.ews.fieldapp.domain.model.FarmBoundary
import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.GeometryType
import sd.potato.ews.fieldapp.ui.theme.AlertRed
import sd.potato.ews.fieldapp.ui.theme.BorderOutline
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.theme.InfoBlue
import sd.potato.ews.fieldapp.ui.theme.MutedInk
import sd.potato.ews.fieldapp.ui.theme.SoilBrownSecondary
import sd.potato.ews.fieldapp.ui.theme.WarningAmber
import kotlin.math.max
import kotlin.math.min

/**
 * Pluggable map provider descriptor.
 *
 * The default implementation renders offline on a local North-up meter coordinate grid
 * with zero dependency on Google Maps or paid tile servers. Future providers (e.g.,
 * OSMDroid or MapLibre with offline MBTiles) can implement the same data contract.
 */
enum class MapProviderType(val arabicLabel: String) {
    OFFLINE_GRID_CANVAS("لوحة إحداثيات محلية (دون إنترنت)")
}

data class MapLayerData(
    val referenceOrigin: GeoPoint,
    val farmPrimaryPoint: GeoPoint? = null,
    val farmPrimaryAccuracyMeters: Float? = null,
    val latestGpsFix: GeoFix? = null,
    val savedBoundaries: List<FarmBoundary> = emptyList(),
    val savedAffectedAreas: List<AffectedArea> = emptyList(),
    val draftVertices: List<GeoPoint> = emptyList(),
    val draftGeometryType: GeometryType = GeometryType.POLYGON,
    val isDraftForAffectedArea: Boolean = false
)

fun affectedAreaColor(type: AffectedAreaType): Color = when (type) {
    AffectedAreaType.SYMPTOMATIC -> AlertRed
    AffectedAreaType.SUSPECTED -> WarningAmber
    AffectedAreaType.APPARENTLY_IMPROVED -> FieldGreenPrimary
    AffectedAreaType.NEEDS_FOLLOWUP -> InfoBlue
}

@Composable
fun OfflineFieldMapCanvas(
    data: MapLayerData,
    tapToSketchEnabled: Boolean,
    onCanvasTapAddPoint: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val allPoints = buildList {
        data.farmPrimaryPoint?.let { add(it) }
        data.latestGpsFix?.let { add(it.toGeoPoint()) }
        data.savedBoundaries.forEach { b ->
            runCatching { GeoJsonCodec.decodeVertices(b.geometryGeoJson).second }.getOrNull()?.let {
                addAll(it)
            }
        }
        data.savedAffectedAreas.forEach { a ->
            runCatching { GeoJsonCodec.decodeVertices(a.geometryGeoJson).second }.getOrNull()?.let {
                addAll(it)
            }
        }
        addAll(data.draftVertices)
    }

    val origin = data.referenceOrigin
    val localCoords = allPoints.map { GeoJsonCodec.toLocalMeters(origin, it) }
    val maxExtentMeters = if (localCoords.isEmpty()) {
        120.0
    } else {
        val maxAbsX = localCoords.maxOf { kotlin.math.abs(it.first) }
        val maxAbsY = localCoords.maxOf { kotlin.math.abs(it.second) }
        val raw = max(maxAbsX, maxAbsY) * 1.45
        raw.coerceIn(60.0, 50_000.0)
    }
    val halfSpanMeters = maxExtentMeters

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF1EFE7))
                .border(1.5.dp, BorderOutline, RoundedCornerShape(16.dp))
                .pointerInput(origin, halfSpanMeters, tapToSketchEnabled) {
                    if (tapToSketchEnabled) {
                        detectTapGestures { tapOffset ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val metersPerPixel = (halfSpanMeters * 2.0) / max(1f, min(w, h))
                            val eastMeters = (tapOffset.x - w / 2f) * metersPerPixel
                            val northMeters = (h / 2f - tapOffset.y) * metersPerPixel
                            val geoPoint = GeoJsonCodec.fromLocalMeters(origin, eastMeters, northMeters)
                            onCanvasTapAddPoint(geoPoint)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val minDim = max(1f, min(w, h))
                val metersPerPixel = (halfSpanMeters * 2.0) / minDim

                fun toOffset(point: GeoPoint): Offset {
                    val (east, north) = GeoJsonCodec.toLocalMeters(origin, point)
                    val x = (w / 2f) + (east / metersPerPixel).toFloat()
                    val y = (h / 2f) - (north / metersPerPixel).toFloat()
                    return Offset(x, y)
                }

                // Draw subtle meter grid
                drawGrid(width = w, height = h)

                // Draw saved farm boundaries
                data.savedBoundaries.forEach { boundary ->
                    val decoded = runCatching { GeoJsonCodec.decodeVertices(boundary.geometryGeoJson) }
                        .getOrNull() ?: return@forEach
                    val (type, pts) = decoded
                    drawSavedGeometry(
                        type = type,
                        points = pts.map(::toOffset),
                        strokeColor = FieldGreenPrimary,
                        fillColor = FieldGreenPrimary.copy(alpha = 0.16f)
                    )
                }

                // Draw saved affected areas
                data.savedAffectedAreas.forEach { area ->
                    val decoded = runCatching { GeoJsonCodec.decodeVertices(area.geometryGeoJson) }
                        .getOrNull() ?: return@forEach
                    val (type, pts) = decoded
                    val color = affectedAreaColor(area.areaType)
                    drawSavedGeometry(
                        type = type,
                        points = pts.map(::toOffset),
                        strokeColor = color,
                        fillColor = color.copy(alpha = 0.22f)
                    )
                }

                // Draw farm reference point & accuracy circle
                data.farmPrimaryPoint?.let { primary ->
                    val center = toOffset(primary)
                    data.farmPrimaryAccuracyMeters?.let { accMeters ->
                        val radiusPx = (accMeters / metersPerPixel).toFloat().coerceAtLeast(8f)
                        drawCircle(
                            color = SoilBrownSecondary.copy(alpha = 0.12f),
                            radius = radiusPx,
                            center = center
                        )
                        drawCircle(
                            color = SoilBrownSecondary.copy(alpha = 0.45f),
                            radius = radiusPx,
                            center = center,
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                            )
                        )
                    }
                    drawCircle(
                        color = SoilBrownSecondary,
                        radius = 6.dp.toPx(),
                        center = center
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.5.dp.toPx(),
                        center = center
                    )
                }

                // Draw latest live GPS fix marker
                data.latestGpsFix?.let { fix ->
                    val center = toOffset(fix.toGeoPoint())
                    fix.accuracyMeters?.let { accMeters ->
                        val radiusPx = (accMeters / metersPerPixel).toFloat().coerceAtLeast(10f)
                        drawCircle(
                            color = InfoBlue.copy(alpha = 0.13f),
                            radius = radiusPx,
                            center = center
                        )
                    }
                    drawCircle(
                        color = InfoBlue,
                        radius = 7.dp.toPx(),
                        center = center
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.dp.toPx(),
                        center = center
                    )
                }

                // Draw active draft vertices & polygon/point preview
                if (data.draftVertices.isNotEmpty()) {
                    val draftColor = if (data.isDraftForAffectedArea) AlertRed else FieldGreenPrimary
                    val offsets = data.draftVertices.map(::toOffset)
                    if (data.draftGeometryType == GeometryType.POLYGON && offsets.size >= 2) {
                        val path = Path().apply {
                            moveTo(offsets.first().x, offsets.first().y)
                            offsets.drop(1).forEach { lineTo(it.x, it.y) }
                            if (offsets.size >= 3) close()
                        }
                        if (offsets.size >= 3) {
                            drawPath(path = path, color = draftColor.copy(alpha = 0.2f))
                        }
                        drawPath(
                            path = path,
                            color = draftColor,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
                            )
                        )
                    }
                    offsets.forEach { offset ->
                        drawCircle(color = Color.White, radius = 7.dp.toPx(), center = offset)
                        drawCircle(color = draftColor, radius = 5.dp.toPx(), center = offset)
                    }
                }
            }

            // North indicator badge
            Surface(
                color = Color.White.copy(alpha = 0.92f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = "شمال ↑",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MutedInk,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Provider + scale bar overlay
            Surface(
                color = Color.White.copy(alpha = 0.92f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(
                        text = MapProviderType.OFFLINE_GRID_CANVAS.arabicLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedInk
                    )
                    Text(
                        text = "عرض اللوحة ≈ ${GeoJsonCodec.formatMeters(halfSpanMeters * 2.0)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = FieldGreenPrimary
                    )
                }
            }
        }

        // Color Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LegendItem(label = "حدود", color = FieldGreenPrimary)
            LegendItem(label = "أعراض", color = AlertRed)
            LegendItem(label = "مشتبهة", color = WarningAmber)
            LegendItem(label = "متابعة", color = InfoBlue)
        }
    }
}

private fun DrawScope.drawGrid(width: Float, height: Float) {
    val gridColor = Color(0xFFDAD5C8)
    val divisions = 6
    for (i in 1 until divisions) {
        val x = width * i / divisions
        val y = height * i / divisions
        drawLine(gridColor, Offset(x, 0f), Offset(x, height), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, y), Offset(width, y), strokeWidth = 1f)
    }
}

private fun DrawScope.drawSavedGeometry(
    type: GeometryType,
    points: List<Offset>,
    strokeColor: Color,
    fillColor: Color
) {
    if (points.isEmpty()) return
    when (type) {
        GeometryType.POINT -> {
            val pt = points.first()
            drawCircle(color = fillColor, radius = 14.dp.toPx(), center = pt)
            drawCircle(color = strokeColor, radius = 6.dp.toPx(), center = pt)
        }
        GeometryType.POLYGON -> {
            if (points.size < 3) {
                points.forEach { pt -> drawCircle(color = strokeColor, radius = 5.dp.toPx(), center = pt) }
                return
            }
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            drawPath(path = path, color = fillColor)
            drawPath(path = path, color = strokeColor, style = Stroke(width = 2.5.dp.toPx()))
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .height(10.dp)
                .border(0.dp, Color.Transparent)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
                .padding(horizontal = 5.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MutedInk
        )
    }
}
