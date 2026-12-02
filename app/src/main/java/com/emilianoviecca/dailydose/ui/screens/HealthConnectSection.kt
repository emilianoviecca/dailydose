package com.emilianoviecca.dailydose.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.emilianoviecca.dailydose.health.HealthSync
import com.emilianoviecca.dailydose.health.SyncMode
import com.emilianoviecca.dailydose.ui.components.GlassCard
import com.emilianoviecca.dailydose.ui.components.GradientButton
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.CoralPulse
import com.emilianoviecca.dailydose.ui.theme.CyanGradient
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SlateNavy
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val stampFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy 'alle' HH:mm")

@Composable
fun HealthConnectSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(HealthSync.mode(context)) }
    var sdk by remember { mutableIntStateOf(HealthSync.sdkStatus(context)) }
    var hasAccess by remember { mutableStateOf<Boolean?>(null) }
    var pendingAuto by remember { mutableStateOf(false) }
    val state by HealthSync.state.collectAsState()

    // Aggiorna disponibilità e permessi quando si torna nell'app (es. dopo l'installazione)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                sdk = HealthSync.sdkStatus(context)
                scope.launch { hasAccess = HealthSync.hasAccess(context) }
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    fun runSync() = scope.launch {
        val r = HealthSync.sync(context)
        Toast.makeText(context, r.error ?: HealthSync.state.value.lastMessage ?: "Fatto", Toast.LENGTH_SHORT).show()
    }

    val permLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        val ok = HealthSync.PERM_EXERCISE in granted || HealthSync.PERM_WEIGHT in granted
        hasAccess = ok
        if (ok) {
            if (pendingAuto) { mode = SyncMode.AUTO; HealthSync.setMode(context, SyncMode.AUTO) }
            runSync()
        } else {
            Toast.makeText(context, "Senza permessi DailyDose non può leggere i dati da Health Connect", Toast.LENGTH_LONG).show()
        }
        pendingAuto = false
    }

    /** Verifica i permessi (chiedendoli se mancano), poi eventualmente attiva l'automatico e sincronizza. */
    fun connectThen(auto: Boolean) = scope.launch {
        if (HealthSync.hasAccess(context)) {
            hasAccess = true
            if (auto) { mode = SyncMode.AUTO; HealthSync.setMode(context, SyncMode.AUTO) }
            runSync()
        } else {
            pendingAuto = auto
            runCatching { permLauncher.launch(HealthSync.permissions) }.onFailure {
                pendingAuto = false
                Toast.makeText(context, "Impossibile aprire la richiesta dei permessi di Health Connect", Toast.LENGTH_LONG).show()
            }
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = ElectricCyan)
            Spacer(Modifier.width(10.dp))
            Text(
                "Importa allenamenti e peso registrati da Google Fit, Samsung Health, Strava, smartwatch e dalle altre app collegate a Health Connect.",
                style = DD.caption.copy(color = PureIce),
            )
        }
        Spacer(Modifier.height(14.dp))

        if (sdk != HealthConnectClient.SDK_AVAILABLE) {
            Text(
                if (sdk == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED)
                    "Health Connect va installato o aggiornato dal Play Store."
                else "Health Connect non risulta disponibile su questo telefono. Se non è installato puoi scaricarlo dal Play Store.",
                style = DD.caption,
            )
            Spacer(Modifier.height(10.dp))
            GradientButton("Installa Health Connect", onClick = {
                runCatching { context.startActivity(HealthSync.installIntent()) }
                    .onFailure { Toast.makeText(context, "Play Store non disponibile", Toast.LENGTH_SHORT).show() }
            })
            return@GlassCard
        }

        Text("Aggiornamento dati", style = DD.body.copy(fontSize = 14.sp))
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MidnightAbyss).padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ModeOption("Manuale", mode == SyncMode.MANUAL, Modifier.weight(1f)) {
                mode = SyncMode.MANUAL; HealthSync.setMode(context, SyncMode.MANUAL)
            }
            ModeOption("Automatico", mode == SyncMode.AUTO, Modifier.weight(1f)) {
                if (mode != SyncMode.AUTO) connectThen(auto = true)
            }
        }
        Spacer(Modifier.height(14.dp))

        if (mode == SyncMode.MANUAL) {
            GradientButton(
                if (state.running) "Importazione in corso…" else "Importa ora da Health Connect",
                onClick = { connectThen(auto = false) },
                enabled = !state.running,
                leading = { Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = if (state.running) CoolMist else MidnightAbyss) },
            )
        } else {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.AutoMode, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "I nuovi allenamenti e le pesate vengono scaricati in automatico da Health Connect ogni volta che apri DailyDose. Non devi fare nulla.",
                    style = DD.caption.copy(color = PureIce),
                )
            }
            if (hasAccess == false) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) { connectThen(auto = true) }.padding(vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = CoralPulse, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("I permessi sono stati revocati: tocca per concederli di nuovo", style = DD.caption.copy(color = CoralPulse))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val last = state.lastSync.takeIf { it > 0 }?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(stampFmt)
        }
        Text(
            when {
                state.running -> "Lettura da Health Connect in corso…"
                last == null -> "Nessuna importazione ancora effettuata. La prima volta vengono letti i dati dell'ultimo anno (o degli ultimi 30 giorni, se non concedi l'accesso allo storico)."
                else -> "Ultimo aggiornamento il $last" + (state.lastMessage?.let { " · $it" } ?: "")
            },
            style = DD.caption,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) {
                    runCatching { context.startActivity(HealthSync.settingsIntent()) }
                        .onFailure { Toast.makeText(context, "Impossibile aprire Health Connect", Toast.LENGTH_SHORT).show() }
                }
                .padding(vertical = 10.dp),
        ) {
            Icon(Icons.Filled.Settings, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Gestisci i permessi in Health Connect", style = DD.body.copy(color = ElectricCyan, fontSize = 14.sp))
        }
    }
}

@Composable
private fun ModeOption(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(11.dp))
            .background(if (selected) CyanGradient else Brush.linearGradient(listOf(SlateNavy, SlateNavy)))
            .border(1.dp, if (selected) Color.Transparent else SteelBlue, RoundedCornerShape(11.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "Aggiornamento $text" },
    ) {
        Text(
            text, color = if (selected) MidnightAbyss else PureIce, fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
