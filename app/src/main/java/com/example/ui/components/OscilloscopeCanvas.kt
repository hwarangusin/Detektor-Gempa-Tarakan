package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.sensor.MonitorStatus
import com.example.sensor.WaveformSample
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonSiren
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan

@Composable
fun OscilloscopeCanvas(
    waveform: List<WaveformSample>,
    status: MonitorStatus,
    baselineNoiseMps2: Float,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    val traceColor = when (status) {
        is MonitorStatus.AlertTriggered -> CrimsonSiren
        is MonitorStatus.Calibrating -> AmberAlert
        MonitorStatus.Monitoring -> SignalCyan
        MonitorStatus.Idle -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val centerY = h * 0.5f

        // Background radial glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    traceColor.copy(alpha = 0.08f),
                    Color.Transparent,
                    traceColor.copy(alpha = 0.05f)
                )
            )
        )

        // Horizontal and vertical instrument grid
        val cols = 8
        val rows = 4
        for (i in 1 until cols) {
            val x = (w / cols) * i
            drawLine(
                color = gridColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1.dp.toPx()
            )
        }
        for (j in 1 until rows) {
            val y = (h / rows) * j
            drawLine(
                color = if (j == rows / 2) zeroLineColor else gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (j == rows / 2) 1.2.dp.toPx() else 1.dp.toPx()
            )
        }

        if (waveform.size < 2) {
            // Flatline standby trace
            drawLine(
                color = traceColor,
                start = Offset(0f, centerY),
                end = Offset(w, centerY),
                strokeWidth = 2.dp.toPx()
            )
            return@Canvas
        }

        // Dynamic auto-scaling range (min 0.25 m/s^2 for high sensitivity micro-tremors)
        val peakVal = waveform.maxOf { maxOf(it.resultant, kotlin.math.abs(it.z)) }
        val maxScale = maxOf(0.25f, peakVal * 1.25f)

        // Baseline threshold indicator band
        val baselineOffsetPx = ((baselineNoiseMps2 * 2.4f) / maxScale).coerceIn(0f, 0.45f) * (h * 0.45f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        drawLine(
            color = SafeEmerald.copy(alpha = 0.45f),
            start = Offset(0f, centerY - baselineOffsetPx),
            end = Offset(w, centerY - baselineOffsetPx),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash
        )
        drawLine(
            color = SafeEmerald.copy(alpha = 0.45f),
            start = Offset(0f, centerY + baselineOffsetPx),
            end = Offset(w, centerY + baselineOffsetPx),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash
        )

        val stepX = w / (waveform.size - 1).coerceAtLeast(1)

        // Subtle X/Y secondary harmonic wave
        val xyPath = Path()
        waveform.forEachIndexed { index, sample ->
            val x = index * stepX
            val normalized = ((sample.x + sample.y) * 0.5f / maxScale).coerceIn(-1f, 1f)
            val y = centerY - normalized * (h * 0.40f)
            if (index == 0) xyPath.moveTo(x, y) else xyPath.lineTo(x, y)
        }
        drawPath(
            path = xyPath,
            color = AmberAlert.copy(alpha = 0.35f),
            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Primary Z + Resultant seismic pulse trace
        val mainPath = Path()
        waveform.forEachIndexed { index, sample ->
            val x = index * stepX
            val sign = if (sample.z >= 0f) 1f else -1f
            val signedAmp = if (kotlin.math.abs(sample.z) > 0.004f) sign * sample.resultant else sample.z
            val normalized = (signedAmp / maxScale).coerceIn(-1f, 1f)
            val y = centerY - normalized * (h * 0.44f)
            if (index == 0) mainPath.moveTo(x, y) else mainPath.lineTo(x, y)
        }

        // Glow stroke
        drawPath(
            path = mainPath,
            color = traceColor.copy(alpha = 0.28f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Sharp trace
        drawPath(
            path = mainPath,
            color = traceColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
