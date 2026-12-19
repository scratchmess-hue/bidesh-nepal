package np.org.bidesh.ui.components

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import np.org.bidesh.data.CountryInfo
import np.org.bidesh.ui.theme.BideshColors
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class GeoPoly(val points: List<Pair<Double, Double>>)

private fun loadOfflineGeoPolygons(context: Context): List<GeoPoly> {
    return try {
        val raw = context.assets.open("geo/ne_countries_110m.geojson").bufferedReader().readText()
        val features = JSONObject(raw).getJSONArray("features")
        val polys = mutableListOf<GeoPoly>()
        for (i in 0 until features.length()) {
            val ring = features.getJSONObject(i)
                .getJSONObject("geometry")
                .getJSONArray("coordinates")
                .getJSONArray(0)
            val pts = ArrayList<Pair<Double, Double>>(ring.length())
            for (j in 0 until ring.length()) {
                val coord = ring.getJSONArray(j)
                pts.add(coord.getDouble(1) to coord.getDouble(0)) // lat, lon
            }
            polys.add(GeoPoly(pts))
        }
        polys
    } catch (_: Exception) {
        emptyList()
    }
}

@Composable
fun OfflineGlobe3D(
    topCorridors: List<CountryInfo>,
    enableFancyShaders: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val polygons = remember { loadOfflineGeoPolygons(context) }

    // Center initially on Kathmandu (27.7172° N, 85.3240° E)
    var centerLon by remember { mutableFloatStateOf(65f) }
    var centerLat by remember { mutableFloatStateOf(24f) }

    val pulseTransition = rememberInfiniteTransition(label = "flightArc")
    val arcProgress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arcProgress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(225.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    centerLon = (centerLon - dragAmount.x * 0.35f).coerceIn(-180f, 180f)
                    centerLat = (centerLat + dragAmount.y * 0.25f).coerceIn(-55f, 65f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = (minOf(size.width, size.height) * 0.44f)

            // Atmospheric outer glow
            if (enableFancyShaders) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BideshColors.BrushedGold.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = radius * 1.24f
                    ),
                    radius = radius * 1.24f,
                    center = Offset(cx, cy)
                )
            }

            // Ocean sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1E3A5F), Color(0xFF0F172A)),
                    center = Offset(cx - radius * 0.25f, cy - radius * 0.25f),
                    radius = radius * 1.3f
                ),
                radius = radius,
                center = Offset(cx, cy)
            )

            // Landmass polygons (orthographic projection)
            val lat0 = centerLat * PI / 180.0
            val lon0 = centerLon * PI / 180.0

            fun project(latDeg: Double, lonDeg: Double): Pair<Offset, Boolean> {
                val lat = latDeg * PI / 180.0
                val lon = lonDeg * PI / 180.0
                val cosC = sin(lat0) * sin(lat) + cos(lat0) * cos(lat) * cos(lon - lon0)
                val x = radius * cos(lat) * sin(lon - lon0)
                val y = -radius * (cos(lat0) * sin(lat) - sin(lat0) * cos(lat) * cos(lon - lon0))
                return Offset(cx + x.toFloat(), cy + y.toFloat()) to (cosC >= 0.0)
            }

            for (poly in polygons) {
                val path = Path()
                var started = false
                for ((lat, lon) in poly.points) {
                    val (pt, visible) = project(lat, lon)
                    if (visible) {
                        if (!started) {
                            path.moveTo(pt.x, pt.y)
                            started = true
                        } else {
                            path.lineTo(pt.x, pt.y)
                        }
                    }
                }
                if (started) {
                    drawPath(path, color = Color(0xFF2B4C3F))
                    drawPath(path, color = BideshColors.BrushedGold.copy(alpha = 0.45f), style = Stroke(width = 1.2f))
                }
            }

            // Kathmandu Home Beacon (27.7172° N, 85.3240° E)
            val (ktmPt, ktmVisible) = project(27.7172, 85.3240)
            if (ktmVisible) {
                // Flight arcs to top corridors
                for (corridor in topCorridors.take(8)) {
                    val (destPt, destVisible) = project(corridor.lat, corridor.lon)
                    if (destVisible) {
                        val mid = Offset((ktmPt.x + destPt.x) / 2f, minOf(ktmPt.y, destPt.y) - 24f)
                        val arcPath = Path().apply {
                            moveTo(ktmPt.x, ktmPt.y)
                            quadraticTo(mid.x, mid.y, destPt.x, destPt.y)
                        }
                        drawPath(
                            path = arcPath,
                            color = BideshColors.BrushedGold.copy(alpha = 0.6f),
                            style = Stroke(
                                width = 1.6f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), phase = -arcProgress * 60f)
                            )
                        )
                        drawCircle(color = BideshColors.SoftGold, radius = 3.5f, center = destPt)
                    }
                }
                drawCircle(color = BideshColors.CrimsonAlert, radius = 6f, center = ktmPt)
                drawCircle(color = Color.White, radius = 2.5f, center = ktmPt)
            }

            // Sphere rim highlight
            drawCircle(
                color = BideshColors.BrushedGold.copy(alpha = 0.55f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.8f)
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp),
            color = BideshColors.HimalayanSlate.copy(alpha = 0.78f),
            shape = MaterialTheme.shapes.small
        ) {
            Text(
                text = "अफलाइन ३डी ग्लोब • काठमाडौँ (KTM) बाट उडान मार्ग • घुमाउन सार्नुहोस्",
                color = BideshColors.SoftGold,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
