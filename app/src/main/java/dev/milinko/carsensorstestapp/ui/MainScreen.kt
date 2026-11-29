package dev.milinko.carsensorstestapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.GraphRange
import dev.milinko.carsensorstestapp.model.MarkerKind
import dev.milinko.carsensorstestapp.model.UiState
import dev.milinko.carsensorstestapp.ui.sections.AccelSection
import dev.milinko.carsensorstestapp.ui.sections.DiagnosticsSection
import dev.milinko.carsensorstestapp.ui.sections.EventButtons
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
    recordScreen: Boolean,
    onRecordScreenChange: (Boolean) -> Unit,
    onGraphRange: (GraphRange) -> Unit,
    onToggleIdle: () -> Unit,
    onMarker: (MarkerKind) -> Unit,
    onOpenSessions: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TimerBar(state.timer, onToggleRecording, recordScreen, onRecordScreenChange)
        OutlinedButton(onClick = onOpenSessions) { Text("Snimci i analiza") }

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
        VibrationSection(state.vibration, onGraphRange)
        EventButtons(
            enabled = state.timer.running,
            idleActive = state.timer.idleActive,
            flash = state.timer.flash,
            onIdle = onToggleIdle,
            onMarker = onMarker,
        )
        DiagnosticsSection(state.diagnostics)
    }
}

@Composable
private fun PermissionPrompt(onRequest: () -> Unit) {
    Text("Treba dozvola za lokaciju (GPS brzina).", color = Palette.Warn, fontSize = 18.sp)
    Button(onClick = onRequest) { Text("Dozvoli lokaciju") }
}
