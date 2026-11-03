package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.GraphRange
import dev.milinko.carsensorstestapp.model.VibrationUi
import dev.milinko.carsensorstestapp.ui.Palette
import dev.milinko.carsensorstestapp.ui.formatNumber

@Composable
fun VibrationSection(vibration: VibrationUi, onRange: (GraphRange) -> Unit) {
    var showLegend by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("VIBRACIJE", color = Palette.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "motor ${formatNumber(vibration.engine, 2)} · put ${formatNumber(vibration.road, 2)} m/s²",
                    color = Palette.Muted,
                    fontSize = 13.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                GraphRange.entries.forEach { range ->
                    Chip(range.label, selected = range == vibration.graph.range) { onRange(range) }
                }
                Chip("i", selected = false) { showLegend = true }
            }
        }
        VibrationGraph(vibration.graph)
    }
    if (showLegend) VibrationLegend { showLegend = false }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) Palette.Text else Palette.Muted,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .background(if (selected) Palette.Chip else Palette.Background, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}
