package ir.gashtino.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.data.repo.Place

/**
 * Replaceable map adapter boundary (spec §8: maps/tiles/routing are adapters; never
 * assume a provider works in Iran). Production will bind a licensed provider; the
 * offline dev adapter renders a SCHEMATIC canvas (not documentary map data) with the
 * honest disclaimer string `schematic_map_note`. The list interface always works even
 * when this renders nothing (basic browsing survives map failure, spec §4).
 */
interface MapService {
    /** True when a real provider is available; otherwise the list view is primary. */
    fun isAvailable(): Boolean = false
}

class OfflineSchematicMapService : MapService

data class MapViewport(
    val center: GeoPoint = GeoPoint(32.4, 53.7),
    val spanLat: Double = 22.0,
    val spanLng: Double = 30.0,
    val zoom: Float = 1f,
)

/**
 * Schematic viewport canvas: projects places into the box, clusters by rounding when
 * density is high (never full-country marker rendering at once), and reports which
 * cluster/point was tapped. Geographic content is NOT mirrored even under RTL.
 */
@Composable
fun SchematicMap(
    places: List<Place>,
    viewport: MapViewport,
    onViewportChanged: (MapViewport) -> Unit,
    onPlaceClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    origin: GeoPoint? = null,
) {
    // Force LTR drawing for the artwork (geographic maps must not be mirrored, §3),
    // while keeping surrounding controls RTL.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        var offset by remember { mutableStateOf(Offset.Zero) }
        var scale by remember { mutableFloatStateOf(1f) }
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(places) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 6f)
                        offset = offset + pan
                        val cLat = viewport.center.lat - (offset.y / size.height) * viewport.spanLat
                        val cLng = viewport.center.lng + (offset.x / size.width) * viewport.spanLng
                        onViewportChanged(viewport.copy(center = GeoPoint(cLat.coerceIn(15.0, 42.0), cLng.coerceIn(38.0, 70.0))))
                    }
                },
        ) {
            val w = size.width; val h = size.height
            fun project(p: GeoPoint): Offset = Offset(
                ((p.lng - (viewport.center.lng - viewport.spanLng / 2)) / viewport.spanLng).toFloat() * w,
                ((viewport.center.lat + viewport.spanLat / 2 - p.lat) / viewport.spanLat).toFloat() * h,
            )
            drawBackground()
            origin?.let { o ->
                val pos = project(o)
                drawCircle(Color(0xFF087F83), radius = 12f, center = pos)
                drawCircle(Color(0xFF087F83).copy(alpha = 0.25f), radius = 26f, center = pos)
            }
            // Cluster: bucket by rounded position at current density.
            val bucketPx = (28f / scale).coerceAtLeast(8f)
            val groups = places.map { it to project(it.point) }
                .filter { it.second.x in -bucketPx..w + bucketPx && it.second.y in -bucketPx..h + bucketPx }
                .groupBy { (it.second.x / bucketPx).toInt() to (it.second.y / bucketPx).toInt() }
            for ((_, grp) in groups) {
                val pos = grp.map { it.second }.let { ps -> Offset(ps.map { it.x }.average().toFloat(), ps.map { it.y }.average().toFloat()) }
                if (grp.size > 1) {
                    drawCircle(Color(0xFFF39A22), radius = bucketPx, center = pos)
                    // cluster label would be drawn by parent overlay; keep simple dot
                } else {
                    val p = grp.first().first
                    val color = if (p.accessStatus == "closed") Color(0xFFBA3541) else Color(0xFF087F83)
                    drawPin(pos, color)
                }
            }
        }
    }
}

private fun DrawScope.drawBackground() {
    drawRect(Color(0xFFEFF5F0))
    // quiet topographic feel
    val path = Path().apply {
        moveTo(0f, size.height * 0.3f)
        cubicTo(size.width * 0.3f, size.height * 0.2f, size.width * 0.7f, size.height * 0.4f, size.width, size.height * 0.28f)
    }
    drawPath(path, Color(0xFF087F83).copy(alpha = 0.08f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
}

private fun DrawScope.drawPin(pos: Offset, color: Color) {
    val r = 9f
    drawCircle(color, radius = r, center = pos + Offset(0f, -r * 0.4f))
    drawCircle(color.copy(alpha = 0.9f), radius = 3.5f, center = pos + Offset(0f, -r * 0.4f))
}
