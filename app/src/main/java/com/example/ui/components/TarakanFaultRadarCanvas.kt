package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.QuakeEventEntity
import com.example.domain.GeoPoint
import com.example.domain.TarakanFaultGeo
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan
import kotlin.math.hypot

@Composable
fun TarakanFaultRadarCanvas(
    userPoint: GeoPoint,
    liveQuakes: List<QuakeEventEntity>,
    showHistorical: Boolean,
    radiusKm: Double,
    onQuakeTap: (QuakeEventEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val landFill = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val landStroke = SignalCyan.copy(alpha = 0.35f)
    val labelColor = MaterialTheme.colorScheme.onSurface

    val labelStyle = remember(labelColor) {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = labelColor
        )
    }

    val visibleQuakes = remember(liveQuakes) {
        liveQuakes.filter {
            it.latitude in (TarakanFaultGeo.MIN_LAT - 0.3)..(TarakanFaultGeo.MAX_LAT + 0.3) &&
                it.longitude in (TarakanFaultGeo.MIN_LON - 0.3)..(TarakanFaultGeo.MAX_LON + 0.3)
        }
    }

    // Simplified coastline polygons for Kalimantan Utara mainland, Pulau Tarakan, Pulau Bunyu
    val mainlandKalimantan = remember {
        listOf(
            GeoPoint(4.55, 116.20),
            GeoPoint(4.55, 117.35),
            GeoPoint(4.15, 117.42),
            GeoPoint(3.85, 117.36),
            GeoPoint(3.52, 117.35),
            GeoPoint(3.25, 117.34),
            GeoPoint(2.90, 117.45),
            GeoPoint(2.55, 117.65),
            GeoPoint(2.15, 117.90),
            GeoPoint(1.80, 118.10),
            GeoPoint(1.80, 116.20)
        )
    }
    val tarakanIsland = remember {
        listOf(
            GeoPoint(3.43, 117.52),
            GeoPoint(3.41, 117.62),
            GeoPoint(3.31, 117.66),
            GeoPoint(3.23, 117.62),
            GeoPoint(3.26, 117.53),
            GeoPoint(3.35, 117.49)
        )
    }
    val bunyuIsland = remember {
        listOf(
            GeoPoint(3.54, 117.78),
            GeoPoint(3.52, 117.89),
            GeoPoint(3.42, 117.91),
            GeoPoint(3.40, 117.81),
            GeoPoint(3.46, 117.76)
        )
    }

    fun project(lat: Double, lon: Double, w: Float, h: Float): Offset {
        val xNorm = ((lon - TarakanFaultGeo.MIN_LON) / (TarakanFaultGeo.MAX_LON - TarakanFaultGeo.MIN_LON)).toFloat()
        val yNorm = ((TarakanFaultGeo.MAX_LAT - lat) / (TarakanFaultGeo.MAX_LAT - TarakanFaultGeo.MIN_LAT)).toFloat()
        return Offset(x = xNorm * w, y = yNorm * h)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(visibleQuakes) {
                detectTapGestures { tapOffset ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    var closest: QuakeEventEntity? = null
                    var bestDist = 48.dp.toPx()
                    for (quake in visibleQuakes) {
                        val pos = project(quake.latitude, quake.longitude, w, h)
                        val d = hypot(pos.x - tapOffset.x, pos.y - tapOffset.y)
                        if (d < bestDist) {
                            bestDist = d
                            closest = quake
                        }
                    }
                    closest?.let(onQuakeTap)
                }
            }
    ) {
        val w = size.width
        val h = size.height

        // Deep sea radar backdrop
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    SignalCyan.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = project(TarakanFaultGeo.TARAKAN_CENTER.latitude, TarakanFaultGeo.TARAKAN_CENTER.longitude, w, h),
                radius = w * 0.7f
            )
        )

        // Lat/Lon grid lines
        for (i in 1..5) {
            val gx = w * i / 6f
            val gy = h * i / 6f
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.dp.toPx())
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.dp.toPx())
        }

        // Draw landmasses
        fun drawLandPolygon(points: List<GeoPoint>) {
            val path = Path()
            points.forEachIndexed { idx, pt ->
                val o = project(pt.latitude, pt.longitude, w, h)
                if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            }
            path.close()
            drawPath(path, color = landFill)
            drawPath(path, color = landStroke, style = Stroke(width = 1.2.dp.toPx()))
        }
        drawLandPolygon(mainlandKalimantan)
        drawLandPolygon(tarakanIsland)
        drawLandPolygon(bunyuIsland)

        // Radar distance rings centered on Tarakan
        val tarakanCenterPx = project(
            TarakanFaultGeo.TARAKAN_CENTER.latitude,
            TarakanFaultGeo.TARAKAN_CENTER.longitude,
            w,
            h
        )
        val pxPerKm = w / ((TarakanFaultGeo.MAX_LON - TarakanFaultGeo.MIN_LON).toFloat() * 111.0f)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        listOf(50.0, 100.0, radiusKm).distinct().forEach { km ->
            val rPx = (km * pxPerKm).toFloat()
            drawCircle(
                color = if (km == radiusKm) SignalCyan.copy(alpha = 0.55f) else gridColor,
                radius = rPx,
                center = tarakanCenterPx,
                style = Stroke(
                    width = if (km == radiusKm) 1.5.dp.toPx() else 1.dp.toPx(),
                    pathEffect = dashEffect
                )
            )
        }

        // Draw Tarakan Fault Zone segments
        TarakanFaultGeo.TARAKAN_FAULT_SEGMENTS.forEach { segment ->
            val faultPath = Path()
            segment.points.forEachIndexed { idx, pt ->
                val o = project(pt.latitude, pt.longitude, w, h)
                if (idx == 0) faultPath.moveTo(o.x, o.y) else faultPath.lineTo(o.x, o.y)
            }
            val isPrimary = segment.id.contains("tarakan")
            drawPath(
                path = faultPath,
                color = (if (isPrimary) CrimsonSiren else AmberAlert).copy(alpha = 0.26f),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = faultPath,
                color = if (isPrimary) AmberAlert else AmberAlert.copy(alpha = 0.7f),
                style = Stroke(
                    width = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = if (isPrimary) null else dashEffect
                )
            )
        }

        // Historical reference Tarakan quakes
        if (showHistorical) {
            TarakanFaultGeo.HISTORICAL_QUAKES.forEach { hq ->
                val pt = project(hq.latitude, hq.longitude, w, h)
                drawCircle(
                    color = AmberAlert.copy(alpha = 0.75f),
                    radius = (4f + hq.magnitude.toFloat()).dp.toPx(),
                    center = pt,
                    style = Stroke(width = 1.8.dp.toPx())
                )
                drawCircle(
                    color = AmberAlert,
                    radius = 3.dp.toPx(),
                    center = pt
                )
            }
        }

        // Live BMKG & USGS quakes
        visibleQuakes.forEachIndexed { idx, q ->
            val pt = project(q.latitude, q.longitude, w, h)
            val pinColor = when {
                q.magnitude >= 5.0 -> CrimsonSiren
                q.magnitude >= 3.8 -> AmberAlert
                else -> SignalCyan
            }
            val baseRadius = (4.5f + q.magnitude.toFloat() * 1.4f).dp.toPx()

            if (idx < 3) {
                drawCircle(
                    color = pinColor.copy(alpha = (1f - pulseProgress) * 0.65f),
                    radius = baseRadius + pulseProgress * 18.dp.toPx(),
                    center = pt,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            drawCircle(
                color = pinColor.copy(alpha = 0.30f),
                radius = baseRadius + 4.dp.toPx(),
                center = pt
            )
            drawCircle(
                color = pinColor,
                radius = baseRadius,
                center = pt
            )
        }

        // City reference labels
        val cityRefs = listOf(
            TarakanFaultGeo.TARAKAN_CENTER,
            TarakanFaultGeo.BUNYU_CENTER,
            TarakanFaultGeo.TANJUNG_SELOR,
            TarakanFaultGeo.NUNUKAN_CENTER
        )
        cityRefs.forEach { city ->
            val p = project(city.latitude, city.longitude, w, h)
            drawCircle(color = SafeEmerald, radius = 3.5.dp.toPx(), center = p)
            drawText(
                textMeasurer = textMeasurer,
                text = city.label,
                topLeft = Offset(
                    x = (p.x + 6.dp.toPx()).coerceAtMost(w - 90.dp.toPx()),
                    y = (p.y - 8.dp.toPx()).coerceIn(4f, h - 20.dp.toPx())
                ),
                style = labelStyle
            )
        }

        // User location marker
        val userPx = project(userPoint.latitude, userPoint.longitude, w, h)
        drawCircle(
            color = SignalCyan.copy(alpha = 0.25f),
            radius = 11.dp.toPx(),
            center = userPx
        )
        drawCircle(
            color = SignalCyan,
            radius = 5.dp.toPx(),
            center = userPx
        )
    }
}
