package com.emilianoviecca.dailydose.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilianoviecca.dailydose.alarm.Alarms
import com.emilianoviecca.dailydose.data.MEDICINE_TYPES
import com.emilianoviecca.dailydose.data.Medicine
import com.emilianoviecca.dailydose.data.Moment
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.TherapyPlan
import com.emilianoviecca.dailydose.ui.components.DDTextField
import com.emilianoviecca.dailydose.ui.components.DateField
import com.emilianoviecca.dailydose.ui.components.GlassCard
import com.emilianoviecca.dailydose.ui.components.GradientButton
import com.emilianoviecca.dailydose.ui.components.PillChip
import com.emilianoviecca.dailydose.ui.components.TimeChip
import com.emilianoviecca.dailydose.ui.components.TimePickerDialog
import com.emilianoviecca.dailydose.ui.components.ddFieldColors
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.CoralPulse
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import com.emilianoviecca.dailydose.widget.DoseWidget
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private val uidCounter = java.util.concurrent.atomic.AtomicLong(1)

private data class MedForm(
    val uid: Long = uidCounter.getAndIncrement(),
    val id: Long = 0,
    val name: String = "",
    val dosage: String = "",
    val type: String = "",
    val daysMask: Int = 0x7F,
    val morning: Boolean = false,
    val afternoon: Boolean = false,
    val evening: Boolean = false,
    val fullStomach: Boolean? = null,
    val morningTime: String = Moment.MATTINO.defaultTime,
    val afternoonTime: String = Moment.POMERIGGIO.defaultTime,
    val eveningTime: String = Moment.SERA.defaultTime,
    val alarmEnabled: Boolean = true,
) {
    fun has(m: Moment) = when (m) { Moment.MATTINO -> morning; Moment.POMERIGGIO -> afternoon; Moment.SERA -> evening }
    fun toggle(m: Moment) = when (m) {
        Moment.MATTINO -> copy(morning = !morning); Moment.POMERIGGIO -> copy(afternoon = !afternoon); Moment.SERA -> copy(evening = !evening)
    }
    fun time(m: Moment) = when (m) { Moment.MATTINO -> morningTime; Moment.POMERIGGIO -> afternoonTime; Moment.SERA -> eveningTime }
    fun withTime(m: Moment, t: String) = when (m) {
        Moment.MATTINO -> copy(morningTime = t); Moment.POMERIGGIO -> copy(afternoonTime = t); Moment.SERA -> copy(eveningTime = t)
    }
    val valid get() = name.isNotBlank() && dosage.isNotBlank() && type.isNotBlank() && daysMask != 0 && (morning || afternoon || evening)

    fun toMedicine(planId: Long) = Medicine(
        id = id, planId = planId, name = name.trim(), dosage = dosage.trim(), type = type, daysMask = daysMask,
        morning = morning, afternoon = afternoon, evening = evening, fullStomach = fullStomach,
        morningTime = morningTime, afternoonTime = afternoonTime, eveningTime = eveningTime, alarmEnabled = alarmEnabled,
    )

    companion object {
        fun from(m: Medicine) = MedForm(
            id = m.id, name = m.name, dosage = m.dosage, type = m.type, daysMask = m.daysMask,
            morning = m.morning, afternoon = m.afternoon, evening = m.evening, fullStomach = m.fullStomach,
            morningTime = m.morningTime, afternoonTime = m.afternoonTime, eveningTime = m.eveningTime, alarmEnabled = m.alarmEnabled,
        )
    }
}

private val DAY_LABELS = listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanEditScreen(planId: Long?, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val scope = rememberCoroutineScope()

    var loaded by remember { mutableStateOf(planId == null) }
    var start by remember { mutableStateOf<LocalDate?>(if (planId == null) LocalDate.now() else null) }
    var end by remember { mutableStateOf<LocalDate?>(null) }
    var doctor by remember { mutableStateOf("") }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    val meds = remember { mutableStateListOf<MedForm>() }
    var showErrors by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(planId) {
        if (planId != null) {
            repo.db.plans().plan(planId)?.let { p ->
                start = LocalDate.parse(p.startDate); end = p.endDate?.let { LocalDate.parse(it) }
                doctor = p.doctor; createdAt = p.createdAt
            }
            meds.clear(); meds.addAll(repo.db.plans().medicinesOf(planId).map { MedForm.from(it) })
            loaded = true
        } else if (meds.isEmpty()) meds.add(MedForm())
    }

    fun save() {
        showErrors = true
        val endBeforeStart = start != null && end != null && end!!.isBefore(start)
        if (start == null || doctor.isBlank() || meds.isEmpty() || meds.any { !it.valid } || endBeforeStart) {
            Toast.makeText(context, if (endBeforeStart) "La scadenza è precedente alla data di avvio" else "Compila i campi obbligatori evidenziati", Toast.LENGTH_SHORT).show()
            return
        }
        saving = true
        scope.launch {
            val plan = TherapyPlan(id = planId ?: 0, startDate = start.toString(), endDate = end?.toString(), doctor = doctor.trim(), createdAt = createdAt)
            repo.savePlan(plan, meds.map { it.toMedicine(plan.id) })
            Alarms.rescheduleAll(context)
            runCatching { DoseWidget().updateAll(context) }
            saving = false
            onBack()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (planId == null) "Nuovo piano terapeutico" else "Modifica piano", style = DD.h2, modifier = Modifier.semantics { heading() }) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro") } },
            actions = {
                if (planId != null) IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Elimina piano", tint = CoralPulse)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MidnightAbyss),
        )
        if (!loaded) return@Column
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DateField("Data di avvio *", start, { start = it }, Modifier.weight(1f), isError = showErrors && start == null)
                    DateField("Scadenza", end, { end = it }, Modifier.weight(1f), clearable = true,
                        isError = showErrors && start != null && end != null && end!!.isBefore(start))
                }
            }
            item {
                DDTextField(
                    doctor, { doctor = it }, "Medico che ha prescritto il piano *",
                    isError = showErrors && doctor.isBlank(),
                    supporting = if (showErrors && doctor.isBlank()) "Campo obbligatorio" else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            }
            itemsIndexed(meds, key = { _, m -> m.uid }) { i, m ->
                MedicineCard(
                    index = i, m = m, showErrors = showErrors,
                    onChange = { meds[i] = it },
                    onRemove = if (meds.size > 1) ({ meds.removeAt(i) }) else null,
                    onSystemAlarm = {
                        if (!m.valid) Toast.makeText(context, "Completa prima il medicinale", Toast.LENGTH_SHORT).show()
                        else {
                            val n = Alarms.addToSystemClock(context, m.toMedicine(0))
                            Toast.makeText(context, if (n > 0) "Sveglie create nell'Orologio: $n" else "Nessuna app Orologio disponibile", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
            item {
                OutlinedButton(
                    onClick = { meds.add(MedForm()) },
                    shape = RoundedCornerShape(50),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoolMist.copy(alpha = 0.5f)),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = ElectricCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Aggiungi medicinale", color = PureIce)
                }
            }
            item {
                GradientButton(if (saving) "Salvataggio…" else "Salva piano", onClick = { save() }, enabled = !saving)
                Spacer(Modifier.height(8.dp))
                Text("* campi obbligatori", style = DD.caption)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = SteelBlue,
            title = { Text("Eliminare il piano?", style = DD.h2) },
            text = { Text("Verranno eliminati anche i medicinali, le sveglie e lo storico delle assunzioni di questo piano. L'operazione non si può annullare.", style = DD.body) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        planId?.let { repo.db.plans().deletePlan(it) }
                        Alarms.rescheduleAll(context)
                        runCatching { DoseWidget().updateAll(context) }
                        onBack()
                    }
                }) { Text("Elimina", color = CoralPulse) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annulla", color = CoolMist) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MedicineCard(
    index: Int, m: MedForm, showErrors: Boolean,
    onChange: (MedForm) -> Unit, onRemove: (() -> Unit)?, onSystemAlarm: () -> Unit,
) {
    var timeFor by remember { mutableStateOf<Moment?>(null) }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Medicinale ${index + 1}", style = DD.h2, modifier = Modifier.weight(1f).semantics { heading() })
            if (onRemove != null) IconButton(onClick = onRemove) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Rimuovi medicinale ${index + 1}", tint = CoolMist)
            }
        }
        Spacer(Modifier.height(10.dp))
        DDTextField(
            m.name, { onChange(m.copy(name = it)) }, "Nome medicinale *",
            isError = showErrors && m.name.isBlank(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            DDTextField(
                m.dosage, { onChange(m.copy(dosage = it)) }, "Dosaggio *",
                modifier = Modifier.weight(1f), isError = showErrors && m.dosage.isBlank(),
                placeholder = "es. 500 mg",
            )
            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = m.type, onValueChange = {}, readOnly = true, singleLine = true,
                    label = { Text("Tipo *") },
                    isError = showErrors && m.type.isBlank(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    shape = RoundedCornerShape(14.dp), colors = ddFieldColors(), textStyle = DD.body,
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    MEDICINE_TYPES.forEach { t ->
                        DropdownMenuItem(text = { Text(t) }, onClick = { onChange(m.copy(type = t)); expanded = false })
                    }
                }
            }
        }
        // Dosaggio rapido
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
            listOf("1 compressa", "2 capsule", "1 scoop", "500 mg", "1000 UI", "20 gocce").forEach { q ->
                PillChip(q, selected = m.dosage == q, onClick = { onChange(m.copy(dosage = q)) })
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Giorni della settimana", style = DD.body.copy(fontSize = 14.sp))
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DAY_LABELS.forEachIndexed { i, d ->
                val sel = (m.daysMask shr i) and 1 == 1
                PillChip(d, sel, onClick = { onChange(m.copy(daysMask = m.daysMask xor (1 shl i))) })
            }
        }
        if (showErrors && m.daysMask == 0) Text("Seleziona almeno un giorno", style = DD.caption.copy(color = CoralPulse))

        Spacer(Modifier.height(16.dp))
        Text("Momento della giornata *", style = DD.body.copy(fontSize = 14.sp))
        Spacer(Modifier.height(8.dp))
        Moment.entries.forEach { mo ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                PillChip(mo.label, m.has(mo), onClick = { onChange(m.toggle(mo)) }, modifier = Modifier.width(130.dp))
                Spacer(Modifier.width(10.dp))
                if (m.has(mo)) TimeChip(m.time(mo), mo.label) { timeFor = mo }
            }
        }
        if (showErrors && !(m.morning || m.afternoon || m.evening)) Text("Seleziona almeno un momento", style = DD.caption.copy(color = CoralPulse))

        Spacer(Modifier.height(16.dp))
        Text("Stomaco pieno", style = DD.body.copy(fontSize = 14.sp))
        Row(Modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            listOf(true to "Sì", false to "No").forEach { (v, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.selectable(
                        selected = m.fullStomach == v, role = Role.RadioButton,
                        onClick = { onChange(m.copy(fullStomach = if (m.fullStomach == v) null else v)) }
                    ).padding(end = 24.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    RadioButton(selected = m.fullStomach == v, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = ElectricCyan, unselectedColor = CoolMist))
                    Spacer(Modifier.width(6.dp))
                    Text(label, style = DD.body)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().selectable(selected = m.alarmEnabled, role = Role.Switch, onClick = { onChange(m.copy(alarmEnabled = !m.alarmEnabled)) })
        ) {
            Column(Modifier.weight(1f)) {
                Text("Sveglia all'orario impostato", style = DD.body)
                Text("Suona e mostra una notifica con \"Presa\" / \"Non la prendo\"", style = DD.caption)
            }
            Switch(
                checked = m.alarmEnabled, onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedThumbColor = MidnightAbyss, checkedTrackColor = ElectricCyan, uncheckedTrackColor = SteelBlue),
            )
        }
        TextButton(onClick = onSystemAlarm) {
            Icon(Icons.Filled.AlarmAdd, contentDescription = null, tint = ElectricCyan)
            Spacer(Modifier.width(6.dp))
            Text("Crea anche nella Sveglia del telefono", color = ElectricCyan)
        }
    }

    timeFor?.let { mo ->
        TimePickerDialog(
            initial = Repository.parseTime(m.time(mo)) ?: LocalTime.of(8, 0),
            title = "Orario ${mo.label.lowercase()}",
            onDismiss = { timeFor = null },
            onConfirm = { t -> onChange(m.withTime(mo, "%02d:%02d".format(t.hour, t.minute))); timeFor = null },
        )
    }
}
