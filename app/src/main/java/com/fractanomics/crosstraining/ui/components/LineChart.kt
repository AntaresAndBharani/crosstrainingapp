package com.fractanomics.crosstraining.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.util.Locale

/** A single point on a [LineChart]. */
data class ChartPoint(
    val label: String,
    val value: Float? = null,
    val isHollowMarker: Boolean = false
)

/** A named series for [MultiLineChart]. Series are aligned by point index. */
data class ChartSeries(val name: String, val points: List<ChartPoint>, val color: Color)

private fun fmt(v: Float): String =
    if (v % 1f == 0f) v.toLong().toString() else String.format(Locale.getDefault(), "%.1f", v)

/**
 * A lightweight line chart drawn with Canvas: a connected series with dots, a
 * baseline, min/max value labels on the Y axis and first/last point labels on
 * the X axis. No third-party charting dependency.
 */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    valueSuffix: String = ""
) {
    ChartCanvas(listOf(ChartSeries("", points, lineColor)), modifier, valueSuffix = valueSuffix)
}

/**
 * Several series over the same X positions (e.g. top and average weight per
 * session), with a color legend. Series are matched by point index, so they
 * should be built from the same ordered date list.
 */
@Composable
fun MultiLineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    valueSuffix: String = ""
) {
    val visible = series.filter { it.points.isNotEmpty() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (visible.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                visible.forEach { s ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(s.color, CircleShape)
                        )
                        Text(s.name, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        ChartCanvas(series, valueSuffix = valueSuffix)
    }
}

@Composable
private fun ChartCanvas(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    valueSuffix: String = ""
) {
    val visible = series.filter { it.points.isNotEmpty() }
    if (visible.isEmpty()) {
        Text("No data yet.", style = MaterialTheme.typography.bodyMedium)
        return
    }

    val axisColor = MaterialTheme.colorScheme.outlineVariant
    val markerBgColor = MaterialTheme.colorScheme.surface
    val labelArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val density = LocalDensity.current.density

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
    ) {
        val leftPad = 56f * density
        val rightPad = 12f * density
        val topPad = 14f * density
        val botPad = 26f * density
        val plotW = size.width - leftPad - rightPad
        val plotH = size.height - topPad - botPad

        val values = visible.flatMap { s -> s.points.mapNotNull { it.value } }
        if (values.isEmpty()) {
            // Draw empty axis lines and return early with zero NaN propagation
            drawLine(axisColor, Offset(leftPad, topPad), Offset(leftPad, topPad + plotH), 1.5f * density)
            drawLine(axisColor, Offset(leftPad, topPad + plotH), Offset(leftPad + plotW, topPad + plotH), 1.5f * density)
            return@Canvas
        }
        var minV = values.min()
        var maxV = values.max()
        if (minV == maxV) { minV -= 1f; maxV += 1f }
        val range = maxV - minV
        val xCount = visible.maxOf { it.points.size }

        fun xAt(i: Int): Float =
            if (xCount == 1) leftPad + plotW / 2f
            else leftPad + plotW * i / (xCount - 1)

        fun yAt(v: Float): Float = topPad + plotH * (1f - (v - minV) / range)

        // Axes + dashed mid gridline
        drawLine(axisColor, Offset(leftPad, topPad), Offset(leftPad, topPad + plotH), 1.5f * density)
        drawLine(axisColor, Offset(leftPad, topPad + plotH), Offset(leftPad + plotW, topPad + plotH), 1.5f * density)
        val midY = yAt((minV + maxV) / 2f)
        drawLine(
            axisColor,
            Offset(leftPad, midY),
            Offset(leftPad + plotW, midY),
            strokeWidth = 1f * density,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * density, 6f * density))
        )

        // Series lines + dots (gap-aware; hollow markers for qualitative assisted overlays)
        visible.forEach { s ->
            var lastPoint: Offset? = null
            s.points.forEachIndexed { i, p ->
                val v = p.value
                if (v != null) {
                    val currentOffset = Offset(xAt(i), yAt(v))
                    if (lastPoint != null && !p.isHollowMarker) {
                        drawLine(s.color, lastPoint!!, currentOffset, strokeWidth = 3f * density, cap = StrokeCap.Round)
                    }
                    if (p.isHollowMarker) {
                        drawCircle(markerBgColor, radius = 4.5f * density, center = currentOffset)
                        drawCircle(
                            color = s.color,
                            radius = 4.5f * density,
                            center = currentOffset,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f * density)
                        )
                        lastPoint = null
                    } else {
                        drawCircle(s.color, radius = 4f * density, center = currentOffset)
                        lastPoint = currentOffset
                    }
                } else {
                    // Gap encountered: break the polyline cleanly across null gaps
                    lastPoint = null
                }
            }
        }

        // Labels
        val paint = android.graphics.Paint().apply {
            color = labelArgb
            textSize = 11f * density
            isAntiAlias = true
        }
        drawContext.canvas.nativeCanvas.apply {
            drawText("${fmt(maxV)}$valueSuffix", 6f * density, topPad + paint.textSize / 2f, paint)
            drawText("${fmt((minV + maxV) / 2f)}$valueSuffix", 6f * density, midY + paint.textSize / 2f, paint)
            drawText("${fmt(minV)}$valueSuffix", 6f * density, topPad + plotH, paint)
            val longest = visible.maxBy { it.points.size }.points
            val first = longest.first().label
            val last = longest.last().label
            drawText(first, leftPad, size.height - 6f * density, paint)
            if (longest.size > 1) {
                val lastW = paint.measureText(last)
                drawText(last, leftPad + plotW - lastW, size.height - 6f * density, paint)
            }
        }
    }
}
