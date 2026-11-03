package dev.milinko.carsensorstestapp.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.milinko.carsensorstestapp.model.MarkerKind
import dev.milinko.carsensorstestapp.ui.Palette

/**
 * Large buttons for events while driving. They only work while a session is recorded.
 * LERO is a switch (start / end of idling); the others mark a moment, to be pressed after it happened.
 */
@Composable
fun EventButtons(
    enabled: Boolean,
    idleActive: Boolean,
    flash: String?,
    onIdle: () -> Unit,
    onMarker: (MarkerKind) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Always reserve the line, so the buttons do not jump when a confirmation appears.
        Text(flash ?: " ", color = Palette.Warn, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventButton("LERO", enabled, if (idleActive) Palette.IdleLine else Color(0xFF37474F), onIdle)
            EventButton("RUPA", enabled, Color(0xFF8E2A28), { onMarker(MarkerKind.RUPA) })
            EventButton("LEŽEĆI", enabled, Color(0xFF6A3B78), { onMarker(MarkerKind.LEZECI) })
            EventButton("OSTALO", enabled, Color(0xFF4F4F4F), { onMarker(MarkerKind.OSTALO) })
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.EventButton(
    label: String, enabled: Boolean, color: Color, onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .height(64.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = if (color == Palette.IdleLine) Color.Black else Color.White,
            disabledContainerColor = Color(0xFF1C1C1C),
            disabledContentColor = Color(0xFF616161),
        ),
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
