package dev.milinko.carsensorstestapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.UiState
import dev.milinko.carsensorstestapp.ui.sections.AccelSection
import dev.milinko.carsensorstestapp.ui.sections.DiagnosticsSection
import dev.milinko.carsensorstestapp.ui.sections.SpeedSection
import dev.milinko.carsensorstestapp.ui.sections.TimerBar
import dev.milinko.carsensorstestapp.ui.sections.TurnSection
import dev.milinko.carsensorstestapp.ui.sections.VibrationSection

@Composable
fun MainScreen(
    state: UiState,
    locationPermitted: Boolean,
    onRequestPermission: () -> Unit,
    onToggleRecording: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .systemBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TimerBar(state.timer, onToggleRecording)

        if (!locationPermitted) {
            PermissionPrompt(onRequestPermission)
            return@Column
        }
        if (!state.gpsEnabled) {
            Text("GPS (lokacija) je isključen u podešavanjima telefona.", color = Palette.Bad, fontSize = 18.sp)
        }

        SpeedSection(state.speed)
        AccelSection(state.accel)
        TurnSection(state.turn)
        VibrationSection(state.vibration)
        DiagnosticsSection(state.diagnostics)
    }
}

@Composable
private fun PermissionPrompt(onRequest: () -> Unit) {
    Text("Treba dozvola za lokaciju (GPS brzina).", color = Palette.Warn, fontSize = 18.sp)
    Button(onClick = onRequest) { Text("Dozvoli lokaciju") }
}
