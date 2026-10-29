package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.TurnUi
import dev.milinko.carsensorstestapp.ui.Palette
import dev.milinko.carsensorstestapp.ui.formatNumber
import kotlin.math.abs

private const val SHOW_LAST_TURN_MS = 10_000L

@Composable
fun TurnSection(turn: TurnUi) {
    val last = turn.last?.takeIf { turn.nowMs - it.endedAtMs < SHOW_LAST_TURN_MS }
    val headline = when {
        turn.inTurn -> "SKREĆE  ${side(turn.yawDegS > 0)}  ${formatNumber(abs(turn.yawDegS), 0)}°/s"
        last != null ->
            "${side(last.left)} ${formatNumber(last.angleDeg, 0)}° · ${last.kind.label} · ${formatNumber(last.durationS, 1)} s"
        else -> "ravno"
    }
    Column {
        Text(
            headline,
            color = if (turn.inTurn || last != null) Palette.Warn else Palette.Muted,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            turn.lateral?.let { "bočno: ${side(it > 0)} ${formatNumber(abs(it), 2)} m/s²" }
                ?: "bočno: čeka kalibraciju",
            color = Palette.Muted,
            fontSize = 14.sp,
        )
    }
}

private fun side(left: Boolean) = if (left) "LEVO" else "DESNO"
