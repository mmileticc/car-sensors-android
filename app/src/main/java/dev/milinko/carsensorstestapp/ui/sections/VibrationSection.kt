package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.VibrationUi
import dev.milinko.carsensorstestapp.ui.Palette
import dev.milinko.carsensorstestapp.ui.formatNumber
import kotlin.math.max

private const val HISTORY_POINTS = 100
private const val MIN_SCALE = 0.5f

@Composable
fun VibrationSection(vibration: VibrationUi) {
    Column {
        Text(
            "VIBRACIJE  ${formatNumber(vibration.current, 2)} m/s²",
            color = Palette.Text,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
        VibrationGraph(vibration.history)
    }
}

@Composable
private fun VibrationGraph(history: List<Float>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp)
            .background(Palette.GraphBackground),
    ) {
        if (history.size < 2) return@Canvas
        val top = max(MIN_SCALE, history.max())
        val path = Path()
        history.forEachIndexed { i, v ->
            val x = size.width * (i + HISTORY_POINTS - history.size) / (HISTORY_POINTS - 1f)
            val y = size.height * (1f - (v / top).coerceIn(0f, 1f))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Palette.Warn, style = Stroke(width = 3f))
        drawLine(Palette.GraphBaseline, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f))
    }
}
