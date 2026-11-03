package dev.milinko.carsensorstestapp.ui

import androidx.compose.ui.graphics.Color
import dev.milinko.carsensorstestapp.model.MarkerKind

/** Colours and the one-letter tag a marker gets on the graph. */
val MarkerKind.lineColor: Color
    get() = when (this) {
        MarkerKind.RUPA -> Palette.PotholeLine
        MarkerKind.LEZECI -> Palette.SpeedBumpLine
        MarkerKind.OSTALO -> Palette.OtherLine
    }

val MarkerKind.tintColor: Color
    get() = when (this) {
        MarkerKind.RUPA -> Palette.PotholeTint
        MarkerKind.LEZECI -> Palette.SpeedBumpTint
        MarkerKind.OSTALO -> Palette.OtherTint
    }

val MarkerKind.letter: String
    get() = when (this) {
        MarkerKind.RUPA -> "R"
        MarkerKind.LEZECI -> "Ž"
        MarkerKind.OSTALO -> "O"
    }
