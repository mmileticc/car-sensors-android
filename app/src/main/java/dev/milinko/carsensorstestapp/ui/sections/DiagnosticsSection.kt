package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.DiagnosticsUi
import dev.milinko.carsensorstestapp.model.RateInfo
import dev.milinko.carsensorstestapp.ui.Palette
import dev.milinko.carsensorstestapp.ui.formatNumber

@Composable
fun DiagnosticsSection(d: DiagnosticsUi) {
    Column {
        Text(
            "ACC ${rate(d.accelerometer)} · GYR ${rate(d.gyroscope)} · GPS ${formatNumber(d.gps.hz, 1)} Hz",
            color = Palette.Muted,
            fontSize = 13.sp,
        )
        Text(
            "gravitacija: ${if (d.gravityFromSensor) "senzor" else "filter"} · osa napred: " +
                if (d.axesCalibrated) "kalibrisana" else "ubrzaj/koči jače",
            color = Palette.Muted,
            fontSize = 13.sp,
        )
    }
}

private fun rate(r: RateInfo) = "${formatNumber(r.hz, 0)} Hz (jitter ${formatNumber(r.jitterMs, 2)} ms)"
