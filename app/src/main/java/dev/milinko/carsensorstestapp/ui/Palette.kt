package dev.milinko.carsensorstestapp.ui

import androidx.compose.ui.graphics.Color

object Palette {
    val Background = Color.Black
    val Text = Color.White
    val Muted = Color(0xFF9E9E9E)
    val Good = Color(0xFF4CAF50)
    val Warn = Color(0xFFFFC107)
    val Bad = Color(0xFFF44336)
    val GraphBackground = Color(0xFF111111)
    val GraphBaseline = Color(0xFF333333)
    val GraphGrid = Color(0xFF2A2A2A)
    val Chip = Color(0xFF263238)

    // Vibration graph: one colour per line and per button, shade (Tint) for the highlighted regions.
    val EngineLine = Color(0xFFFFB74D)
    val RoadLine = Color(0xFF4DD0E1)
    val IdleLine = Color(0xFF90CAF9)
    val IdleTint = Color(0x334F8FD6)
    val PotholeLine = Color(0xFFEF5350)
    val PotholeTint = Color(0x44EF5350)
    val SpeedBumpLine = Color(0xFFCE93D8)
    val SpeedBumpTint = Color(0x44AB47BC)
    val OtherLine = Color(0xFFBDBDBD)
    val OtherTint = Color(0x33BDBDBD)
}
