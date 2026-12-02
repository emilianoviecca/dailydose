package com.emilianoviecca.dailydose.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilianoviecca.dailydose.BuildConfig
import com.emilianoviecca.dailydose.R
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SpaceGrotesk
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import com.emilianoviecca.dailydose.update.UpdateInfo
import com.emilianoviecca.dailydose.update.Updater
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun SplashScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appear = remember { Animatable(0f) }
    var status by remember { mutableStateOf("Verifico la presenza di aggiornamenti…") }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        launch { appear.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
        val minShow = async { delay(1600) }
        val found = withTimeoutOrNull(6000) { Updater.check() }
        minShow.await()
        if (found != null) {
            status = "È disponibile la versione ${found.version}"
            update = found
        } else {
            status = "Sei aggiornato"
            delay(250)
            onDone()
        }
    }

    Box(
        Modifier.fillMaxSize().background(MidnightAbyss)
            .background(Brush.radialGradient(listOf(ElectricCyan.copy(alpha = 0.10f), MidnightAbyss), radius = 900f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.alpha(appear.value).scale(0.92f + 0.08f * appear.value),
        ) {
            Image(
                painterResource(R.drawable.logo_dailydose), contentDescription = "Logo DailyDose",
                modifier = Modifier.size(150.dp),
            )
            Spacer(Modifier.height(24.dp))
            Text(
                "DailyDose", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 38.sp,
                color = PureIce, modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(4.dp))
            Text("Versione ${BuildConfig.VERSION_NAME}", style = DD.caption.copy(fontSize = 14.sp))
            Spacer(Modifier.height(36.dp))
            if (downloading) {
                LinearProgressIndicator(
                    progress = { progress }, color = ElectricCyan, trackColor = SteelBlue,
                    modifier = Modifier.width(200.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text("Scaricamento ${(progress * 100).toInt()}%", style = DD.caption)
            } else if (update == null) {
                CircularProgressIndicator(color = ElectricCyan, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(12.dp))
                Text(status, style = DD.caption, textAlign = TextAlign.Center)
            }
        }
        Text(
            "powered by Emiliano & C.",
            style = DD.caption.copy(color = CoolMist, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 28.dp),
        )
    }

    val u = update
    if (u != null && !downloading) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = SteelBlue,
            title = { Text("Nuova versione ${u.version}", style = DD.h2) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stai usando la ${BuildConfig.VERSION_NAME}. Vuoi scaricare e installare l'aggiornamento? I tuoi dati restano sul telefono.", style = DD.body)
                    if (u.sizeBytes > 0) Text("Dimensione: ${"%.1f".format(u.sizeBytes / 1_048_576.0)} MB", style = DD.caption)
                    if (u.notes.isNotBlank() && u.notes.trim() != "DailyDose v${u.version}") Text(u.notes.take(600), style = DD.caption)
                    error?.let { Text(it, style = DD.caption.copy(color = com.emilianoviecca.dailydose.ui.theme.CoralPulse)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (!Updater.canInstall(context)) {
                        error = "Consenti a DailyDose di installare app, poi torna qui e tocca di nuovo \"Scarica\"."
                        Updater.openInstallPermissionSettings(context)
                        return@TextButton
                    }
                    downloading = true; error = null
                    scope.launch {
                        runCatching { Updater.download(context, u) { progress = it } }
                            .onSuccess { file -> downloading = false; Updater.install(context, file) }
                            .onFailure { e -> downloading = false; error = "Download non riuscito: ${e.message}" }
                    }
                }) { Text("Scarica", color = ElectricCyan, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { update = null; onDone() }) { Text("Più tardi", color = CoolMist) } },
        )
    }
}
