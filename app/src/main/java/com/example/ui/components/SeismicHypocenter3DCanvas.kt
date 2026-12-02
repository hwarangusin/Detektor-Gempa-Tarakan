package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.QuakeEventEntity
import com.example.domain.TarakanFaultGeo
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Hypocenter3DSection(
    selectedOrLatestQuake: QuakeEventEntity?,
    modifier: Modifier = Modifier
) {
    var useLiveQuake by remember(selectedOrLatestQuake?.id) {
        mutableStateOf(selectedOrLatestQuake != null)
    }
    var customDepthKm by remember { mutableFloatStateOf(10f) }
    var yawDeg by remember { mutableFloatStateOf(-32f) }
    var pitchDeg by remember { mutableFloatStateOf(24f) }

    val activeDepthKm = if (useLiveQuake && selectedOrLatestQuake != null) {
        selectedOrLatestQuake.depthKm.toFloat().coerceIn(2f, 80f)
    } else {
        customDepthKm
    }
    val activeMag = if (useLiveQuake && selectedOrLatestQuake != null) {
        selectedOrLatestQuake.magnitude
    } else {
        4.8
    }
    val activeLat = if (useLiveQuake && selectedOrLatestQuake != null) {
        selectedOrLatestQuake.latitude
    } else {
        3.33
    }
    val activeLon = if (useLiveQuake && selectedOrLatestQuake != null) {
        selectedOrLatestQuake.longitude
    } else {
        117.82
    }
    val activeLabel = if (useLiveQuake && selectedOrLatestQuake != null) {
        selectedOrLatestQuake.region
    } else {
        "Simulasi Sesar Tarakan (Tenggara Tarakan)"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewInAr,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "MODEL 3D HIPOSENTRUM & EPISENTRUM",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Geografi & Seismologi Kerak Sesar Tarakan (Seret untuk putar 3D)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        yawDeg = -32f
                        pitchDeg = 24f
                    },
                    modifier = Modifier.testTag("reset_3d_view_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Reset sudut kamera 3D"
                    )
                }
            }

            // Preset chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedOrLatestQuake != null) {
                    FilterChip(
                        selected = useLiveQuake,
                        onClick = { useLiveQuake = true },
                        label = { Text("Gempa Aktif (${String.format(Locale.US, "%.0f", selectedOrLatestQuake.depthKm)} km)") },
                        modifier = Modifier.testTag("3d_preset_live")
                    )
                }
                FilterChip(
                    selected = !useLiveQuake && customDepthKm <= 12f,
                    onClick = {
                        useLiveQuake = false
                        customDepthKm = 10f
                    },
                    label = { Text("Sesar Tarakan (10 km)") },
                    modifier = Modifier.testTag("3d_preset_tarakan_10km")
                )
                FilterChip(
                    selected = !useLiveQuake && customDepthKm > 12f,
                    onClick = {
                        useLiveQuake = false
                        customDepthKm = 45f
                    },
                    label = { Text("Kerak Dalam (45 km)") },
                    modifier = Modifier.testTag("3d_preset_deep_45km")
                )
            }

            // Interactive 3D Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(275.dp)
                    .testTag("hypocenter_3d_canvas")
            ) {
                SeismicHypocenter3DCanvas(
                    depthKm = activeDepthKm,
                    magnitude = activeMag,
                    yawDeg = yawDeg,
                    pitchDeg = pitchDeg,
                    onRotate = { dx, dy ->
                        yawDeg = (yawDeg + dx * 0.35f).coerceIn(-85f, 85f)
                        pitchDeg = (pitchDeg + dy * 0.25f).coerceIn(8f, 65f)
                    }
                )
            }

            if (!useLiveQuake) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Uji Kedalaman Hiposentrum",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${activeDepthKm.toInt()} km (${if (activeDepthKm <= 20f) "Kerak Dangkal" else "Menengah"})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeDepthKm <= 20f) CrimsonSiren else AmberAlert
                        )
                    }
                    Slider(
                        value = customDepthKm,
                        onValueChange = { customDepthKm = it },
                        valueRange = 5f..60f,
                        modifier = Modifier.testTag("3d_depth_slider")
                    )
                }
            }

            // Geographic & Seismological Telemetry Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = activeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = SignalCyan
                    )
                    Text(
                        text = "Episentrum (Permukaan): ${String.format(Locale.US, "%.2f° LU, %.2f° BT", activeLat, activeLon)} • M ${String.format(Locale.US, "%.1f", activeMag)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Hiposentrum (Fokus 3D): Kedalaman ${String.format(Locale.US, "%.1f", activeDepthKm)} km di bawah permukaan Cekungan Tarakan • Jarak ke Sesar Tarakan: ${String.format(Locale.US, "%.1f", TarakanFaultGeo.distanceToTarakanFaultKm(activeLat, activeLon))} km",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAlert
                    )
                    Text(
                        text = "• Episentrum = titik proyeksi tegak lurus di permukaan bumi tempat guncangan pertama dirasakan.\n• Hiposentrum = titik pecahnya batuan di dalam bumi pada bidang sesar. Karena Sesar Tarakan berhiposenter dangkal (~10 km), gelombang S langsung menghantam permukaan Pulau Tarakan dengan energi tinggi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class Vec3(val x: Float, val y: Float, val z: Float)

@Composable
fun SeismicHypocenter3DCanvas(
    depthKm: Float,
    magnitude: Double,
    yawDeg: Float,
    pitchDeg: Float,
    onRotate: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val infiniteTransition = rememberInfiniteTransition(label = "3d_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val labelColor = MaterialTheme.colorScheme.onSurface
    val monoStyle = remember(labelColor) {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = labelColor
        )
    }
    val epiStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = SignalCyan
        )
    }
    val hypoStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = CrimsonSiren
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onRotate(dragAmount.x, dragAmount.y)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.48f
        val scale = minOf(w, h) * 0.34f

        val yawRad = yawDeg * PI.toFloat() / 180f
        val pitchRad = pitchDeg * PI.toFloat() / 180f
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)

        fun project(v: Vec3): Offset {
            // Rotate around Y (yaw)
            val x1 = v.x * cosY - v.z * sinY
            val z1 = v.x * sinY + v.z * cosY
            // Rotate around X (pitch)
            val y2 = v.y * cosP - z1 * sinP
            val z2 = v.y * sinP + z1 * cosP
            // Gentle perspective foreshortening
            val perspective = 3.6f / (3.6f + z2 * 0.45f)
            return Offset(
                x = cx + x1 * scale * perspective,
                y = cy + y2 * scale * perspective
            )
        }

        // Background glow
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(SignalCyan.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(cx, cy),
                radius = w * 0.65f
            )
        )

        // 3D Crust Block corners: x in [-1, 1], y in [-0.65 (top), +0.75 (bottom)], z in [-1, 1]
        val topY = -0.60f
        val midY = 0.08f
        val botY = 0.78f

        val tfl = Vec3(-1.05f, topY, 0.9f)
        val tfr = Vec3(1.05f, topY, 0.9f)
        val tbr = Vec3(1.05f, topY, -0.9f)
        val tbl = Vec3(-1.05f, topY, -0.9f)

        val bfl = Vec3(-1.05f, botY, 0.9f)
        val bfr = Vec3(1.05f, botY, 0.9f)
        val bbr = Vec3(1.05f, botY, -0.9f)
        val bbl = Vec3(-1.05f, botY, -0.9f)

        // Top Earth Surface Face
        val topFace = Path().apply {
            val p1 = project(tfl)
            val p2 = project(tfr)
            val p3 = project(tbr)
            val p4 = project(tbl)
            moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close()
        }
        drawPath(topFace, color = SafeEmerald.copy(alpha = 0.14f))
        drawPath(topFace, color = SignalCyan.copy(alpha = 0.55f), style = Stroke(width = 1.5.dp.toPx()))

        // Mid Crust Strata Outline
        val midFace = Path().apply {
            val p1 = project(Vec3(-1.05f, midY, 0.9f))
            val p2 = project(Vec3(1.05f, midY, 0.9f))
            val p3 = project(Vec3(1.05f, midY, -0.9f))
            val p4 = project(Vec3(-1.05f, midY, -0.9f))
            moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close()
        }
        drawPath(midFace, color = AmberAlert.copy(alpha = 0.18f), style = Stroke(width = 1.dp.toPx()))

        // Bottom Crust Outline
        val botFace = Path().apply {
            val p1 = project(bfl)
            val p2 = project(bfr)
            val p3 = project(bbr)
            val p4 = project(bbl)
            moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close()
        }
        drawPath(botFace, color = CrimsonSiren.copy(alpha = 0.08f))
        drawPath(botFace, color = Color.White.copy(alpha = 0.22f), style = Stroke(width = 1.dp.toPx()))

        // Vertical Cube Edges
        listOf(tfl to bfl, tfr to bfr, tbr to bbr, tbl to bbl).forEach { (topP, botP) ->
            drawLine(
                color = Color.White.copy(alpha = 0.25f),
                start = project(topP),
                end = project(botP),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Tilted 3D Sesar Tarakan Strike-Slip Fault Plane slicing diagonally
        val faultTop1 = Vec3(-0.75f, topY, -0.75f)
        val faultTop2 = Vec3(0.75f, topY, 0.75f)
        val faultBot2 = Vec3(0.88f, botY, 0.62f)
        val faultBot1 = Vec3(-0.62f, botY, -0.88f)
        val faultPlane = Path().apply {
            val p1 = project(faultTop1)
            val p2 = project(faultTop2)
            val p3 = project(faultBot2)
            val p4 = project(faultBot1)
            moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close()
        }
        drawPath(faultPlane, color = AmberAlert.copy(alpha = 0.16f))
        drawPath(faultPlane, color = AmberAlert.copy(alpha = 0.65f), style = Stroke(width = 1.6.dp.toPx()))

        // Compute normalized hypocenter depth Y inside crust [topY + 0.12 .. botY - 0.06]
        val depthRatio = ((depthKm - 2f) / 58f).coerceIn(0.08f, 0.96f)
        val hypoY = topY + depthRatio * (botY - topY)
        val epiWorld = Vec3(0.08f, topY, 0.05f)
        val hypoWorld = Vec3(0.08f, hypoY, 0.05f)

        val epiPx = project(epiWorld)
        val hypoPx = project(hypoWorld)

        // Vertical Focal Depth Line connecting Hypocenter -> Epicenter
        val dash = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
        drawLine(
            color = CrimsonSiren,
            start = hypoPx,
            end = epiPx,
            strokeWidth = 2.dp.toPx(),
            pathEffect = dash
        )

        // 3D Expanding Spherical P/S Wavefronts from Hypocenter
        for (ringIdx in 0..2) {
            val phase = (wavePhase + ringIdx * 0.33f) % 1f
            val radius3d = 0.14f + phase * 0.72f
            val alpha = (1f - phase) * 0.65f
            val waveColor = if (ringIdx % 2 == 0) CrimsonSiren else AmberAlert

            val ptsCount = 24
            val hRing = Path()
            val vRing = Path()
            for (i in 0..ptsCount) {
                val a = (i.toFloat() / ptsCount) * 2f * PI.toFloat()
                val pHoriz = project(Vec3(hypoWorld.x + cos(a) * radius3d, hypoWorld.y, hypoWorld.z + sin(a) * radius3d))
                val pVert = project(Vec3(hypoWorld.x + cos(a) * radius3d, hypoWorld.y + sin(a) * radius3d * 0.65f, hypoWorld.z))
                if (i == 0) {
                    hRing.moveTo(pHoriz.x, pHoriz.y)
                    vRing.moveTo(pVert.x, pVert.y)
                } else {
                    hRing.lineTo(pHoriz.x, pHoriz.y)
                    vRing.lineTo(pVert.x, pVert.y)
                }
            }
            drawPath(hRing, color = waveColor.copy(alpha = alpha), style = Stroke(width = 1.5.dp.toPx()))
            drawPath(vRing, color = waveColor.copy(alpha = alpha * 0.7f), style = Stroke(width = 1.2.dp.toPx()))
        }

        // Surface Epicenter Shockwave Ring on Top Plane
        val epiWaveRadius = 0.08f + wavePhase * 0.55f
        val epiSurfacePath = Path()
        for (i in 0..24) {
            val a = (i.toFloat() / 24f) * 2f * PI.toFloat()
            val pt = project(Vec3(epiWorld.x + cos(a) * epiWaveRadius, topY, epiWorld.z + sin(a) * epiWaveRadius))
            if (i == 0) epiSurfacePath.moveTo(pt.x, pt.y) else epiSurfacePath.lineTo(pt.x, pt.y)
        }
        drawPath(
            path = epiSurfacePath,
            color = SignalCyan.copy(alpha = (1f - wavePhase) * 0.85f),
            style = Stroke(width = 2.dp.toPx())
        )

        // Draw Epicenter Pin (Surface)
        drawCircle(color = SignalCyan.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = epiPx)
        drawCircle(color = SignalCyan, radius = 5.5.dp.toPx(), center = epiPx)

        // Draw Hypocenter Focus Core (Subsurface)
        val coreSize = (6f + magnitude.toFloat() * 0.9f).coerceIn(7f, 13f).dp.toPx()
        drawCircle(color = CrimsonSiren.copy(alpha = 0.35f), radius = coreSize + 6.dp.toPx(), center = hypoPx)
        drawCircle(color = CrimsonSiren, radius = coreSize, center = hypoPx)

        // Labels
        drawText(
            textMeasurer = textMeasurer,
            text = "EPISENTRUM (0 km)",
            topLeft = Offset((epiPx.x + 10.dp.toPx()).coerceAtMost(w - 130.dp.toPx()), (epiPx.y - 18.dp.toPx()).coerceAtLeast(4f)),
            style = epiStyle
        )
        drawText(
            textMeasurer = textMeasurer,
            text = "HIPOSENTRUM (${depthKm.toInt()} km)",
            topLeft = Offset((hypoPx.x + 12.dp.toPx()).coerceAtMost(w - 145.dp.toPx()), (hypoPx.y - 6.dp.toPx()).coerceIn(20f, h - 24.dp.toPx())),
            style = hypoStyle
        )
        val surfaceCorner = project(tfl)
        drawText(
            textMeasurer = textMeasurer,
            text = "Permukaan Pulau Tarakan",
            topLeft = Offset(8.dp.toPx(), (surfaceCorner.y + 4.dp.toPx()).coerceAtLeast(4f)),
            style = monoStyle
        )
    }
}
