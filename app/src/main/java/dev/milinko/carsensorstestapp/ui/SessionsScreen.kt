package dev.milinko.carsensorstestapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.analysis.AnalysisController
import dev.milinko.carsensorstestapp.analysis.SessionRowUi
import java.util.Locale

/** Recorded sessions, newest first: pick one to send for analysis or to open its saved report. */
@Composable
fun SessionsScreen(controller: AnalysisController, recording: Boolean, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { controller.refreshSessions() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Palette.Background).systemBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onBack) { Text("Nazad") }
                Text("Snimci", color = Palette.Text, fontSize = 22.sp)
            }
        }
        item { ServerSettings(controller) }
        if (recording) {
            item { Text("Snimanje je u toku: analiza je isključena dok se ne završi.", color = Palette.Warn, fontSize = 14.sp) }
        }
        if (controller.sessions.isEmpty()) {
            item { Text("Nema snimaka.", color = Palette.Muted, fontSize = 16.sp) }
        }
        items(controller.sessions, key = { it.name }) { row ->
            SessionRow(row, enabled = controller.busy == null && !recording, controller)
        }
    }
}

@Composable
private fun ServerSettings(controller: AnalysisController) {
    var url by remember(controller.serverUrl) { mutableStateOf(controller.serverUrl) }
    var token by remember(controller.token) { mutableStateOf(controller.token) }
    var auto by remember(controller.autoOffer) { mutableStateOf(controller.autoOffer) }
    val changed = url.trim() != controller.serverUrl || token.trim() != controller.token || auto != controller.autoOffer

    Column(
        Modifier.fillMaxWidth().background(Palette.Chip).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Server za analizu", color = Palette.Text, fontSize = 16.sp)
        OutlinedTextField(
            value = url, onValueChange = { url = it }, singleLine = true,
            label = { Text("Adresa (https://…)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = token, onValueChange = { token = it }, singleLine = true,
            label = { Text("Token") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Switch(checked = auto, onCheckedChange = { auto = it })
            Text("Ponudi analizu na kraju snimanja", color = Palette.Text, fontSize = 14.sp)
        }
        val context = LocalContext.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { controller.saveSettings(url, token, auto) }, enabled = changed) { Text("Sačuvaj") }
            OutlinedButton(
                onClick = { controller.wakeUrl()?.let { openInBrowser(context, it) } },
                enabled = controller.serverUrl.isNotBlank(),
            ) { Text("Probudi server") }
        }
    }
}

@Composable
private fun SessionRow(row: SessionRowUi, enabled: Boolean, controller: AnalysisController) {
    Column(
        Modifier.fillMaxWidth().background(Palette.GraphBackground).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(row.name, color = Palette.Text, fontSize = 16.sp)
        Text(
            String.format(Locale.US, "%.1f MB", row.sizeBytes / 1_048_576.0) +
                if (row.usable) "" else " · nepotpun, nema podataka za analizu",
            color = if (row.usable) Palette.Muted else Palette.Warn, fontSize = 13.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { controller.analyze(row.name) }, enabled = enabled && row.usable) {
                Text(if (row.hasReport) "Analiziraj ponovo" else "Analiziraj")
            }
            if (row.hasReport) {
                OutlinedButton(onClick = { controller.openReport(row.name) }, enabled = enabled) { Text("Izveštaj") }
            }
        }
    }
}
