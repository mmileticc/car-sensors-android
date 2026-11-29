package dev.milinko.carsensorstestapp.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.milinko.carsensorstestapp.analysis.AnalysisController

/** The three dialogs of the analysis flow: the offer after a recording, the progress, and errors. */
@Composable
fun AnalysisDialogs(controller: AnalysisController) {
    val context = LocalContext.current
    val busy = controller.busy
    val offer = controller.offer
    val message = controller.message
    val wakeButton: (@Composable () -> Unit)? = if (controller.canWake) {
        @Composable {
            TextButton(onClick = { controller.wakeUrl()?.let { openInBrowser(context, it) } }) { Text("Probudi server") }
        }
    } else {
        null
    }

    if (busy != null) {
        // No way to dismiss: the upload cannot be cancelled, and it only takes a moment.
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Analiza snimka") },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(busy.sessionName)
                    Text(busy.stage)
                    if (busy.progress != null) {
                        LinearProgressIndicator(progress = { busy.progress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        CircularProgressIndicator()
                    }
                }
            },
            confirmButton = {},
        )
    } else if (message != null) {
        AlertDialog(
            onDismissRequest = controller::dismissMessage,
            title = { Text("Analiza nije uspela") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = controller::dismissMessage) { Text("U redu") } },
            dismissButton = wakeButton,
        )
    } else if (offer != null) {
        AlertDialog(
            onDismissRequest = controller::declineOffer,
            title = { Text("Snimak je završen") },
            text = { Text("Da pošaljem $offer na analizu i prikažem izveštaj?") },
            confirmButton = { TextButton(onClick = { controller.analyze(offer) }) { Text("Pošalji") } },
            dismissButton = { TextButton(onClick = controller::declineOffer) { Text("Ne sada") } },
        )
    }
}

/** Opens [url] in the phone's browser; the hosting platform wakes a sleeping server only for such a visit. */
fun openInBrowser(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        // No browser installed: nothing sensible to do.
    }
}
