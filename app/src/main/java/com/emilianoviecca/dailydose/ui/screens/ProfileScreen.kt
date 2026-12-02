package com.emilianoviecca.dailydose.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.emilianoviecca.dailydose.BuildConfig
import com.emilianoviecca.dailydose.alarm.Alarms
import com.emilianoviecca.dailydose.data.Backup
import com.emilianoviecca.dailydose.data.Profile
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.Sports
import com.emilianoviecca.dailydose.data.WeightEntry
import com.emilianoviecca.dailydose.ui.components.Avatar
import com.emilianoviecca.dailydose.ui.components.DDTextField
import com.emilianoviecca.dailydose.ui.components.DateField
import com.emilianoviecca.dailydose.ui.components.GlassCard
import com.emilianoviecca.dailydose.ui.components.RulerPicker
import com.emilianoviecca.dailydose.ui.components.SectionTitle
import com.emilianoviecca.dailydose.ui.components.it
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.CoralPulse
import com.emilianoviecca.dailydose.ui.theme.CyanGradient
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import com.emilianoviecca.dailydose.ui.theme.VoltLime
import com.emilianoviecca.dailydose.update.UpdateInfo
import com.emilianoviecca.dailydose.update.Updater
import com.emilianoviecca.dailydose.widget.DoseWidget
import androidx.compose.foundation.background
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

@Composable
fun ProfileScreen() {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val scope = rememberCoroutineScope()
    val profile by remember { repo.db.profile().profileFlow() }.collectAsState(initial = null)
    val weights by remember { repo.db.profile().weightsFlow() }.collectAsState(initial = emptyList())
    var name by remember { mutableStateOf<String?>(null) }
    var photoVersion by remember { mutableIntStateOf(0) }
    var weightDialog by remember { mutableStateOf(false) }
    var targetDialog by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(profile) { if (name == null && profile != null) name = profile?.name }

    // Stato permessi (aggiornato al ritorno nell'app)
    var notifOk by remember { mutableStateOf(notificationsGranted(context)) }
    var exactOk by remember { mutableStateOf(Alarms.canScheduleExact(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                notifOk = notificationsGranted(context); exactOk = Alarms.canScheduleExact(context)
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it }

    fun saveProfile(transform: (Profile) -> Profile) = scope.launch {
        val cur = repo.db.profile().profile() ?: Profile()
        repo.db.profile().upsert(transform(cur))
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) { runCatching { savePhoto(context, uri) }.getOrNull() }
            if (path == null) Toast.makeText(context, "Impossibile caricare la foto", Toast.LENGTH_SHORT).show()
            else {
                val old = repo.db.profile().profile()?.photoPath
                saveProfile { it.copy(photoPath = path) }.join()
                if (old != null && old != path) File(old).delete()
                photoVersion++
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) scope.launch {
            busy = "Esportazione in corso…"
            val r = withContext(Dispatchers.IO) { runCatching { Backup.export(context, uri) } }
            busy = null
            Toast.makeText(context, if (r.isSuccess) "Dati esportati in Excel" else "Esportazione non riuscita: ${r.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmImport = uri
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Profilo", style = DD.h1, modifier = Modifier.statusBarsPadding().padding(top = 20.dp).semantics { heading() })
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Avatar(profile?.photoPath, name ?: profile?.name ?: "", 112.dp, version = photoVersion)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.align(Alignment.BottomEnd).size(40.dp).clip(CircleShape).background(CyanGradient)
                            .clickable(role = Role.Button, onClickLabel = "Cambia foto profilo") {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                    ) { Icon(Icons.Filled.CameraAlt, contentDescription = "Cambia foto profilo", tint = MidnightAbyss, modifier = Modifier.size(20.dp)) }
                }
            }
        }
        item {
            DDTextField(
                name ?: "", { name = it; saveProfile { p -> p.copy(name = it.trim()) } }, "Nome",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
        }
        item {
            val last = weights.lastOrNull()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    Icons.Filled.MonitorWeight, "Peso attuale",
                    last?.let { "${Sports.formatNumber(it.kg, 1)} kg" } ?: "—",
                    last?.let { "al ${LocalDate.parse(it.date).it()}" } ?: "Tocca per registrare",
                    Modifier.weight(1f),
                ) { weightDialog = true }
                val t = profile?.targetWeight
                val reached = t != null && last != null && kotlin.math.abs(last.kg - t) < 0.05
                MetricTile(
                    Icons.Filled.Flag, "Peso target",
                    t?.let { "${Sports.formatNumber(it, 1)} kg" } ?: "—",
                    when { t == null -> "Tocca per impostare"; reached -> "Obiettivo raggiunto!"; last != null -> "mancano ${Sports.formatNumber(kotlin.math.abs(last.kg - t), 1)} kg"; else -> "" },
                    Modifier.weight(1f), highlight = reached,
                ) { targetDialog = true }
            }
        }
        if (weights.isNotEmpty()) {
            item { SectionTitle("Storico peso") }
            items(weights.reversed().take(12), key = { it.id }) { w ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp)
                ) {
                    Text(LocalDate.parse(w.date).it(), style = DD.caption.copy(color = PureIce), modifier = Modifier.weight(1f))
                    Text("${Sports.formatNumber(w.kg, 1)} kg", style = DD.number.copy(fontSize = 16.sp))
                    IconButton(onClick = { scope.launch { repo.db.profile().deleteWeight(w) } }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Elimina peso del ${LocalDate.parse(w.date).it()}", tint = CoolMist)
                    }
                }
            }
        }

        item { SectionTitle("Promemoria e sveglie") }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                SettingRow(
                    Icons.Filled.Notifications, "Notifiche",
                    if (notifOk) "Attive" else "Disattivate: le sveglie non verranno mostrate",
                    ok = notifOk,
                ) {
                    if (!notifOk && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else openAppNotificationSettings(context)
                }
                SettingRow(
                    Icons.Filled.Alarm, "Sveglie esatte",
                    if (exactOk) "Attive: suonano all'orario preciso" else "Non consentite: tocca per abilitarle",
                    ok = exactOk,
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                        }
                    }
                }
            }
        }

        item { SectionTitle("Google Health Connect") }
        item { HealthConnectSection() }

        item { SectionTitle("I tuoi dati") }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("I dati sono salvati solo su questo telefono. Per passarli a un nuovo cellulare esporta il file Excel e importalo sul nuovo dispositivo. La foto profilo va reimpostata.", style = DD.caption)
                Spacer(Modifier.height(8.dp))
                SettingRow(Icons.Filled.FileDownload, "Esporta in Excel (.xlsx)", "Piani, medicinali, assunzioni, peso e allenamenti (anche quelli importati)") {
                    exportLauncher.launch(Backup.defaultFileName())
                }
                SettingRow(Icons.Filled.FileUpload, "Importa da Excel", "Sostituisce i dati attuali con quelli del file") {
                    importLauncher.launch(arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/octet-stream", "application/zip"
                    ))
                }
                busy?.let { Text(it, style = DD.caption.copy(color = ElectricCyan)) }
            }
        }

        item { SectionTitle("App") }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                SettingRow(Icons.Filled.SystemUpdate, "Verifica aggiornamenti", "Versione installata ${BuildConfig.VERSION_NAME}") {
                    scope.launch {
                        busy = "Verifica aggiornamenti…"
                        val u = Updater.check()
                        busy = null
                        if (u == null) Toast.makeText(context, "Hai già l'ultima versione (o la rete non risponde)", Toast.LENGTH_SHORT).show()
                        else update = u
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("DailyDose ${BuildConfig.VERSION_NAME} · powered by Emiliano & C.", style = DD.caption.copy(fontSize = 12.sp))
            }
        }
    }

    if (weightDialog) {
        WeightDialog(
            title = "Registra peso",
            initial = weights.lastOrNull()?.kg ?: 70.0,
            withDate = true,
            onDismiss = { weightDialog = false },
        ) { kg, date ->
            scope.launch { repo.db.profile().putWeight(WeightEntry(date = date.toString(), kg = kg)) }
            weightDialog = false
        }
    }
    if (targetDialog) {
        WeightDialog(
            title = "Peso target",
            initial = profile?.targetWeight ?: weights.lastOrNull()?.kg ?: 70.0,
            withDate = false,
            onDismiss = { targetDialog = false },
            onClear = if (profile?.targetWeight != null) ({ saveProfile { it.copy(targetWeight = null) }; targetDialog = false }) else null,
        ) { kg, _ ->
            saveProfile { it.copy(targetWeight = kg) }
            targetDialog = false
        }
    }
    confirmImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmImport = null },
            containerColor = SteelBlue,
            title = { Text("Importare il backup?", style = DD.h2) },
            text = { Text("Tutti i dati attuali dell'app verranno sostituiti con quelli del file. L'operazione non si può annullare.", style = DD.body) },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = null
                    scope.launch {
                        busy = "Importazione in corso…"
                        val r = withContext(Dispatchers.IO) { runCatching { Backup.import(context, uri) } }
                        busy = null
                        r.onSuccess { s ->
                            name = repo.db.profile().profile()?.name
                            Alarms.rescheduleAll(context)
                            runCatching { DoseWidget().updateAll(context) }
                            Toast.makeText(context, "Importati ${s.plans} piani, ${s.medicines} medicinali, ${s.workouts} allenamenti, ${s.weights} pesate", Toast.LENGTH_LONG).show()
                        }.onFailure { e ->
                            Toast.makeText(context, "Importazione non riuscita: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Importa", color = CoralPulse) }
            },
            dismissButton = { TextButton(onClick = { confirmImport = null }) { Text("Annulla", color = CoolMist) } },
        )
    }
    update?.let { u ->
        var downloading by remember { mutableStateOf(false) }
        var progress by remember { mutableStateOf(0f) }
        AlertDialog(
            onDismissRequest = { if (!downloading) update = null },
            containerColor = SteelBlue,
            title = { Text("Nuova versione ${u.version}", style = DD.h2) },
            text = { Text(if (downloading) "Scaricamento ${(progress * 100).toInt()}%…" else "Vuoi scaricare e installare l'aggiornamento? I tuoi dati restano sul telefono.", style = DD.body) },
            confirmButton = {
                TextButton(enabled = !downloading, onClick = {
                    if (!Updater.canInstall(context)) { Updater.openInstallPermissionSettings(context); return@TextButton }
                    downloading = true
                    scope.launch {
                        runCatching { Updater.download(context, u) { progress = it } }
                            .onSuccess { downloading = false; update = null; Updater.install(context, it) }
                            .onFailure { downloading = false; Toast.makeText(context, "Download non riuscito", Toast.LENGTH_SHORT).show() }
                    }
                }) { Text("Scarica", color = ElectricCyan) }
            },
            dismissButton = { TextButton(enabled = !downloading, onClick = { update = null }) { Text("Più tardi", color = CoolMist) } },
        )
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector, label: String, value: String, sub: String, modifier: Modifier,
    highlight: Boolean = false, onClick: () -> Unit,
) {
    GlassCard(modifier, onClick = onClick, border = if (highlight) VoltLime.copy(alpha = 0.5f) else com.emilianoviecca.dailydose.ui.theme.CardBorder) {
        Icon(icon, contentDescription = null, tint = if (highlight) VoltLime else ElectricCyan)
        Spacer(Modifier.height(6.dp))
        Text(label, style = DD.caption)
        Text(value, style = DD.number.copy(fontSize = 22.sp, color = if (highlight) VoltLime else PureIce))
        Text(sub, style = DD.caption.copy(fontSize = 11.sp))
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, ok: Boolean? = null, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = when (ok) { false -> CoralPulse; else -> ElectricCyan })
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = DD.body.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, style = DD.caption.copy(color = if (ok == false) CoralPulse else CoolMist))
        }
    }
}

@Composable
private fun WeightDialog(
    title: String, initial: Double, withDate: Boolean, onDismiss: () -> Unit,
    onClear: (() -> Unit)? = null, onSave: (Double, LocalDate) -> Unit,
) {
    var value by remember { mutableStateOf((initial * 10).let { kotlin.math.round(it) } / 10.0) }
    var date by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SteelBlue,
        title = { Text(title, style = DD.h2) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { value = ((value - 0.1) * 10).let { kotlin.math.round(it) } / 10.0 }) { Text("−", style = DD.h1, color = ElectricCyan) }
                    Text("${Sports.formatNumber(value, 1)} kg", style = DD.hero, modifier = Modifier.padding(horizontal = 8.dp))
                    IconButton(onClick = { value = ((value + 0.1) * 10).let { kotlin.math.round(it) } / 10.0 }) { Text("+", style = DD.h1, color = ElectricCyan) }
                }
                Spacer(Modifier.height(10.dp))
                RulerPicker(value = value, onValueChange = { value = it })
                if (withDate) {
                    Spacer(Modifier.height(14.dp))
                    DateField("Data", date, { date = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(value, date ?: LocalDate.now()) }) { Text("Salva", color = ElectricCyan, fontWeight = FontWeight.Bold) } },
        dismissButton = {
            Row {
                if (onClear != null) TextButton(onClick = onClear) { Text("Rimuovi", color = CoralPulse) }
                TextButton(onClick = onDismiss) { Text("Annulla", color = CoolMist) }
            }
        },
    )
}

private fun notificationsGranted(context: Context): Boolean =
    Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun openAppNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }
}

/** Ridimensiona la foto a 512px e la salva nella memoria interna dell'app. */
private fun savePhoto(context: Context, uri: Uri): String {
    val src: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            val s = info.size; val max = maxOf(s.width, s.height)
            if (max > 1024) { val f = 1024f / max; d.setTargetSize((s.width * f).toInt(), (s.height * f).toInt()) }
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }
    }
    val side = minOf(src.width, src.height)
    val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
    val scaled = Bitmap.createScaledBitmap(square, 512, 512, true)
    val f = File(context.filesDir, "profile_${System.currentTimeMillis()}.jpg")
    f.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    return f.absolutePath
}
