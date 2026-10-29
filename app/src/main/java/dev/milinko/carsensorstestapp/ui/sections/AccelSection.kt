package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.AccelUi
import dev.milinko.carsensorstestapp.ui.Palette
import dev.milinko.carsensorstestapp.ui.formatSigned

private const val THRESHOLD = 0.3f

@Composable
fun AccelSection(accel: AccelUi) {
    val gps = accel.gps
    val label = when {
        gps == null -> "--"
        gps > THRESHOLD -> "UBRZAVA"
        gps < -THRESHOLD -> "KOČI"
        else -> "RAVNOMERNO"
    }
    val color = when {
        gps == null -> Palette.Muted
        gps > THRESHOLD -> Palette.Good
        gps < -THRESHOLD -> Palette.Bad
        else -> Palette.Text
    }
    Column {
        Text(
            "$label  ${formatSigned(gps)} m/s²",
            color = color,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "GPS (izvedeno iz brzine) | senzor: " +
                (accel.sensor?.let { "${formatSigned(it)} m/s²" } ?: "čeka kalibraciju"),
            color = Palette.Muted,
            fontSize = 14.sp,
        )
    }
}
