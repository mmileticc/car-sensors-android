package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.ui.Palette

/** Explains every colour, line and button of the vibration graph. */
@Composable
fun VibrationLegend(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Zatvori") } },
        title = { Text("Legenda grafika") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Item(Palette.EngineLine, "MOTOR (gornja traka)", "Vibracije iznad 10 Hz u svim pravcima: motor i njegovi harmonici.")
                Item(Palette.RoadLine, "PUT (donja traka)", "Samo vertikalne vibracije 1 do 10 Hz: udari, rupe, ljuljanje karoserije.")
                Item(Palette.IdleLine, "LERO", "Puna linija označava početak i kraj. Plava pozadina je vreme dok je lero trajalo.")
                Item(Palette.PotholeLine, "R = RUPA", "Isprekidana linija je trenutak pritiska. Crvena pozadina je deo gde je put bio povišen u odnosu na pre i posle.")
                Item(Palette.SpeedBumpLine, "Ž = LEŽEĆI", "Isto kao RUPA, ljubičasto.")
                Item(Palette.OtherLine, "O = OSTALO", "Isto kao RUPA, sivo.")
                Text(
                    "Pritisni dugme POSLE prelaska, ne tokom njega. Pozadinu aplikacija sama nađe, a ako nema jasnog skoka, ostaje samo linija.\n\n" +
                        "Jak udar (rupa) se vidi u obe trake: u PUT kao jasan skok, a u MOTOR kao kratak skok, " +
                        "jer udar ima i brze komponente. Čistiji pokazatelj rupe je PUT.\n\n" +
                        "Skala: svaka traka ima svoju fiksnu, korensku skalu u m/s² (MOTOR 0,5 / 2 / 8, PUT 0,25 / 1 / 4), " +
                        "da se vide i mali skokovi. Dugmad 30 s / 5 min / Sve menjaju koliko istorije se vidi.",
                    fontSize = 13.sp,
                )
            }
        },
    )
}

@Composable
private fun Item(color: Color, title: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(14.dp).background(color))
        Column {
            Text(title, fontSize = 14.sp)
            Text(text, fontSize = 12.sp)
        }
    }
}
