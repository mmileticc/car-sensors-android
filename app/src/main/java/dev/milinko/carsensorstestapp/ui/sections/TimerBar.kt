package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.TimerUi
import dev.milinko.carsensorstestapp.ui.Palette
import dev.milinko.carsensorstestapp.ui.formatClock

@Composable
fun TimerBar(
    timer: TimerUi,
    onToggle: () -> Unit,
    recordScreen: Boolean,
    onRecordScreenChange: (Boolean) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                formatClock(timer.elapsedMs),
                color = if (timer.running) Palette.Text else Palette.Muted,
                fontSize = 40.sp,
                fontFamily = FontFamily.Monospace,
            )
            Button(onClick = onToggle) { Text(if (timer.running) "STOP" else "START") }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Snimaj ekran i zvuk (video)", color = Palette.Muted, fontSize = 14.sp)
            // Locked during a session: the mode is fixed when the session starts.
            Switch(checked = recordScreen, onCheckedChange = onRecordScreenChange, enabled = !timer.running)
        }
        timer.sessionPath?.let {
            Text("snima: $it · ${timer.linesWritten} redova", color = Palette.Muted, fontSize = 12.sp)
        }
        timer.error?.let { Text(it, color = Palette.Bad, fontSize = 14.sp) }
    }
}
