package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.GraphUi
import dev.milinko.carsensorstestapp.ui.Palette
import dev.milinko.carsensorstestapp.ui.graphAxisLabels
import dev.milinko.carsensorstestapp.ui.letter
import dev.milinko.carsensorstestapp.ui.lineColor
import dev.milinko.carsensorstestapp.ui.tintColor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Each lane has a fixed square-root scale: engine 0 to 8 m/s^2 (a hard bump reaches 7 or more there),
 * road 0 to 4. Fixed means heights can be compared over time; square root keeps small values visible.
 */
private class LaneScale(val max: Float, val ticks: List<Float>)

private val ENGINE_SCALE = LaneScale(8f, listOf(0.5f, 2f, 8f))
private val ROAD_SCALE = LaneScale(4f, listOf(0.25f, 1f, 4f))

/**
 * Two lanes that share one time axis: engine band on top, road band below. Shaded regions and
 * vertical lines run through both lanes, so an event can be followed from one lane to the other.
 */
@Composable
fun VibrationGraph(g: GraphUi) {
    val measurer = rememberTextMeasurer()
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
    ) {
        val gutter = 34.dp.toPx()
        val axisHeight = 16.dp.toPx()
        val gap = 8.dp.toPx()
        val plotWidth = size.width - gutter
        val laneHeight = (size.height - axisHeight - gap) / 2f
        val plotBottom = size.height - axisHeight
        val span = max(1L, g.toMs - g.fromMs).toFloat()
        fun xOf(t: Long) = gutter + plotWidth * ((t - g.fromMs) / span).coerceIn(0f, 1f)

        val engineTop = 0f
        val roadTop = laneHeight + gap
        listOf(engineTop, roadTop).forEach {
            drawRect(Palette.GraphBackground, Offset(gutter, it), Size(plotWidth, laneHeight))
        }

        // shaded regions first, so everything else is drawn on top of them
        g.idle.forEach { drawBand(xOf(it.startMs), xOf(it.endMs), plotBottom, Palette.IdleTint) }
        g.markers.forEach { m ->
            m.span?.let { drawBand(xOf(it.startMs), xOf(it.endMs), plotBottom, m.kind.tintColor) }
        }

        drawGrid(measurer, engineTop, laneHeight, gutter, ENGINE_SCALE)
        drawGrid(measurer, roadTop, laneHeight, gutter, ROAD_SCALE)
        drawBandLine(Palette.EngineLine, g.engine, gutter, plotWidth, engineTop, laneHeight, ENGINE_SCALE)
        drawBandLine(Palette.RoadLine, g.road, gutter, plotWidth, roadTop, laneHeight, ROAD_SCALE)

        // idle: solid lines at both ends; markers: dashed line at the moment of the press
        g.idle.forEach { idle ->
            drawLine(Palette.IdleLine, Offset(xOf(idle.startMs), 0f), Offset(xOf(idle.startMs), plotBottom), 3f)
            if (idle.endMs < g.toMs - 150L) { // a still-running interval has no end line yet
                drawLine(Palette.IdleLine, Offset(xOf(idle.endMs), 0f), Offset(xOf(idle.endMs), plotBottom), 3f)
            }
        }
        val dashes = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        // A marker whose shaded region reaches into the window, but whose press is outside it, gets no line.
        g.markers.filter { it.atMs in g.fromMs..g.toMs }.forEach { m ->
            val x = xOf(m.atMs)
            drawLine(m.kind.lineColor, Offset(x, 0f), Offset(x, plotBottom), 3f, pathEffect = dashes)
            drawText(
                measurer, m.kind.letter, Offset(x + 3.dp.toPx(), 0f),
                TextStyle(color = m.kind.lineColor, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            )
        }

        val title = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold)
        drawText(measurer, "MOTOR", Offset(gutter + 4.dp.toPx(), engineTop + 1.dp.toPx()), title.copy(color = Palette.EngineLine))
        drawText(measurer, "PUT", Offset(gutter + 4.dp.toPx(), roadTop + 1.dp.toPx()), title.copy(color = Palette.RoadLine))

        drawTimeAxis(measurer, g, gutter, plotWidth, plotBottom)
    }
}

private fun DrawScope.drawBand(x0: Float, x1: Float, bottom: Float, color: Color) {
    val left = min(x0, x1)
    drawRect(color, Offset(left, 0f), Size(max(2f, kotlin.math.abs(x1 - x0)), bottom))
}

private fun yOf(top: Float, laneHeight: Float, scale: LaneScale, value: Float): Float {
    val v = value.coerceIn(0f, scale.max)
    return top + laneHeight * (1f - sqrt(v / scale.max))
}

private fun DrawScope.drawGrid(
    measurer: TextMeasurer, top: Float, laneHeight: Float, gutter: Float, scale: LaneScale,
) {
    val style = TextStyle(color = Palette.Muted, fontSize = 9.sp)
    for (tick in scale.ticks) {
        val y = yOf(top, laneHeight, scale, tick)
        drawLine(Palette.GraphGrid, Offset(gutter, y), Offset(size.width, y), 1f)
        val label = when {
            tick == 0.25f -> "0,25"
            tick == 0.5f -> "0,5"
            else -> tick.toInt().toString()
        }
        drawText(measurer, label, Offset(2.dp.toPx(), y - 6.dp.toPx()), style)
    }
}

/** Polyline of [values] (one per time bucket); NaN breaks the line. */
private fun DrawScope.drawBandLine(
    color: Color, values: List<Float>, left: Float, width: Float, top: Float, laneHeight: Float, scale: LaneScale,
) {
    if (values.isEmpty()) return
    val path = Path()
    var penDown = false
    values.forEachIndexed { i, v ->
        if (v.isNaN()) {
            penDown = false
        } else {
            val x = left + width * (i + 0.5f) / values.size
            val y = yOf(top, laneHeight, scale, v)
            if (penDown) path.lineTo(x, y) else path.moveTo(x, y)
            penDown = true
        }
    }
    drawPath(path, color, style = Stroke(width = 3f))
}

private fun DrawScope.drawTimeAxis(measurer: TextMeasurer, g: GraphUi, gutter: Float, width: Float, plotBottom: Float) {
    val style = TextStyle(color = Palette.Muted, fontSize = 10.sp)
    val (a, b, c) = graphAxisLabels(g)
    val y = plotBottom + 2.dp.toPx()
    drawText(measurer, a, Offset(gutter, y), style)
    val mid = measurer.measure(b, style).size.width
    drawText(measurer, b, Offset(gutter + width / 2f - mid / 2f, y), style)
    val right = measurer.measure(c, style).size.width
    drawText(measurer, c, Offset(gutter + width - right, y), style)
}
