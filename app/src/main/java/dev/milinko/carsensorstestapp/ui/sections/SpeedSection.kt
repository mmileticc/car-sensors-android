package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.SpeedUi
import dev.milinko.carsensorstestapp.ui.Palette
import dev.milinko.carsensorstestapp.ui.formatNumber

@Composable
fun SpeedSection(speed: SpeedUi) {
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                formatNumber(speed.kmh, 0),
                color = Palette.Text,
                fontSize = 110.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                " km/h",
                color = Palette.Muted,
                fontSize = 24.sp,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Text(
            text = if (speed.kmh == null) "GPS: nema signala"
            else "GPS ±${formatNumber(speed.gpsAccuracyM, 0)} m   brzina ±${formatNumber(speed.speedAccuracyKmh, 1)} km/h",
            color = accuracyColor(speed.gpsAccuracyM),
            fontSize = 16.sp,
        )
    }
}

private fun accuracyColor(accuracyM: Float?) = when {
    accuracyM == null -> Palette.Muted
    accuracyM < 5f -> Palette.Good
    accuracyM < 15f -> Palette.Warn
    else -> Palette.Bad
}
