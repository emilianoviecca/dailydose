package com.emilianoviecca.dailydose.ui.screens

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.emilianoviecca.dailydose.data.MetricDef
import com.emilianoviecca.dailydose.data.MetricKind
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.Sports
import com.emilianoviecca.dailydose.data.Workout
import com.emilianoviecca.dailydose.ui.components.DDTextField
import com.emilianoviecca.dailydose.ui.components.DateField
import com.emilianoviecca.dailydose.ui.components.GlassCard
import com.emilianoviecca.dailydose.ui.components.GradientButton
import com.emilianoviecca.dailydose.ui.components.PillChip
import com.emilianoviecca.dailydose.ui.components.ddFieldColors
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.CoralPulse
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutEditScreen(workoutId: Long?, onBack: () -> Unit, initialSport: String? = null) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val scope = rememberCoroutineScope()

    var loaded by remember { mutableStateOf(workoutId == null) }
    var sportKey by remember { mutableStateOf<String?>(null) }
    var date by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var label by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var externalId by remember { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf<String?>(null) }
    val inputs = remember { mutableStateMapOf<String, String>() }
    var showErrors by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(workoutId) {
        if (workoutId != null) {
            repo.db.workouts().workout(workoutId)?.let { w ->
                sportKey = w.sport; date = LocalDate.parse(w.date); label = w.label ?: ""; note = w.note ?: ""; createdAt = w.createdAt
                externalId = w.externalId; source = w.source
                val sport = Sports.get(w.sport)
                Sports.fromJson(w.valuesJson).forEach { (k, v) ->
                    sport.metric(k)?.let { m ->
                        if (m.isTime()) splitDuration(m, v).forEach { (part, text) -> inputs[partKey(k, part)] = text }
                        else inputs[k] = Sports.toInput(m, v)
                    }
                }
            }
            loaded = true
        } else {
            // Propone l'ultimo sport usato
            sportKey = initialSport ?: repo.db.workouts().allWorkouts().maxByOrNull { it.createdAt }?.sport
        }
    }

    val sport = sportKey?.let { Sports.get(it) }
    val parsed: Map<String, Double?> = sport?.metrics?.associate { m ->
        m.key to if (m.isTime()) readDuration(m, inputs)?.takeIf { !it.isNaN() } else inputs[m.key]?.let { Sports.parse(m, it) }
    } ?: emptyMap()
    val invalid = sport?.metrics?.filter { m ->
        if (m.isTime()) readDuration(m, inputs)?.isNaN() == true else !inputs[m.key].isNullOrBlank() && parsed[m.key] == null
    }?.map { it.key }?.toSet() ?: emptySet()
    val completed = sport?.let { Sports.complete(it, parsed.filterValues { v -> v != null }.mapValues { e -> e.value!! }) } ?: emptyMap()

    fun save() {
        showErrors = true
        val s = sport
        when {
            s == null -> { Toast.makeText(context, "Scegli lo sport", Toast.LENGTH_SHORT).show(); return }
            date == null -> { Toast.makeText(context, "Inserisci la data", Toast.LENGTH_SHORT).show(); return }
            invalid.isNotEmpty() -> { Toast.makeText(context, "Controlla i valori evidenziati", Toast.LENGTH_SHORT).show(); return }
            completed.isEmpty() -> { Toast.makeText(context, "Inserisci almeno un valore", Toast.LENGTH_SHORT).show(); return }
        }
        scope.launch {
            repo.db.workouts().upsert(
                Workout(
                    id = workoutId ?: 0, date = date.toString(), sport = s!!.key,
                    valuesJson = Sports.toJson(completed),
                    label = label.trim().ifBlank { null }, note = note.trim().ifBlank { null }, createdAt = createdAt,
                    externalId = externalId, source = source,
                )
            )
            onBack()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (workoutId == null) "Nuovo allenamento" else "Modifica allenamento", style = DD.h2, modifier = Modifier.semantics { heading() }) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro") } },
            actions = {
                if (workoutId != null) IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Elimina allenamento", tint = CoralPulse)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MidnightAbyss),
        )
        if (!loaded) return@Column
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = sport?.label ?: "", onValueChange = {}, readOnly = true, singleLine = true,
                        label = { Text("Sport praticato *") },
                        isError = showErrors && sport == null,
                        leadingIcon = if (sport != null) ({ Icon(sportIcon(sport.key), contentDescription = null, tint = ElectricCyan) }) else null,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        shape = RoundedCornerShape(14.dp), colors = ddFieldColors(), textStyle = DD.body,
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        Sports.all.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.label) },
                                leadingIcon = { Icon(sportIcon(s.key), contentDescription = null, tint = ElectricCyan) },
                                onClick = {
                                    if (s.key != sportKey) { inputs.clear(); label = "" }
                                    sportKey = s.key; expanded = false
                                },
                            )
                        }
                    }
                }
            }
            if (source != null || externalId != null) item {
                Text("Importato da Health Connect" + (source?.let { " · $it" } ?: "") + ". Puoi correggere o completare i valori: le modifiche non verranno sovrascritte.", style = DD.caption)
            }
            item { DateField("Data *", date, { date = it }, isError = showErrors && date == null) }

            if (sport != null) {
                if (sport.labelField != null) {
                    item {
                        Column {
                            DDTextField(label, { label = it }, sport.labelField,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                            if (sport.labelSuggestions.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    sport.labelSuggestions.forEach { sug -> PillChip(sug, label == sug, { label = sug }) }
                                }
                            }
                        }
                    }
                }
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("Prestazione", style = DD.h2)
                        val triadNote = when (sport.triad) {
                            null -> null
                            else -> "Inserisci due valori tra distanza, tempo e ${sport.metric(sport.triad.rateKey)?.label?.lowercase()}: il terzo viene calcolato."
                        }
                        triadNote?.let { Text(it, style = DD.caption) }
                        Spacer(Modifier.height(4.dp))
                    }
                }
                items(sport.metrics, key = { it.key }) { m ->
                    val empty = if (m.isTime()) timeParts(m).all { (p, _) -> inputs[partKey(m.key, p)].isNullOrBlank() } else inputs[m.key].isNullOrBlank()
                    val computed = if (empty) completed[m.key] else null
                    if (m.isTime()) {
                        DurationField(m, inputs, isError = m.key in invalid, computed = computed)
                    } else {
                        MetricField(m, inputs[m.key] ?: "", { inputs[m.key] = it }, isError = m.key in invalid, computed = computed)
                    }
                }
                item {
                    DDTextField(note, { note = it }, "Note (opzionale)", singleLine = false,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                GradientButton("Salva allenamento", onClick = { save() })
                Spacer(Modifier.height(8.dp))
                Text("* campi obbligatori · gli altri sono opzionali", style = DD.caption)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = SteelBlue,
            title = { Text("Eliminare l'allenamento?", style = DD.h2) },
            text = { Text("L'operazione non si può annullare.", style = DD.body) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        externalId?.let { com.emilianoviecca.dailydose.health.HealthSync.ignore(context, it) }
                        workoutId?.let { repo.db.workouts().delete(it) }
                        onBack()
                    }
                }) { Text("Elimina", color = CoralPulse) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annulla", color = CoolMist) } },
        )
    }
}

@Composable
private fun MetricField(m: MetricDef, value: String, onChange: (String) -> Unit, isError: Boolean, computed: Double?) {
    val unit = when (m.kind) {
        MetricKind.DURATION -> ""
        else -> m.unit
    }
    val label = m.label + (if (unit.isNotEmpty()) " ($unit)" else "")
    val keyboard = when (m.kind) {
        MetricKind.INTEGER -> KeyboardType.Number
        MetricKind.NUMBER -> KeyboardType.Decimal
        MetricKind.DURATION, MetricKind.PACE -> KeyboardType.Text
    }
    val supporting = when {
        isError -> when (m.kind) {
            MetricKind.DURATION, MetricKind.PACE -> "Formato non valido: usa ${m.hint ?: "mm:ss"}"
            else -> "Inserisci un numero maggiore di zero"
        }
        computed != null -> "Calcolato: ${Sports.format(m, computed)}"
        else -> m.hint?.let { "Formato: $it" }
    }
    DDTextField(
        value, onChange, label,
        isError = isError,
        supporting = supporting,
        placeholder = computed?.let { Sports.toInput(m, it) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        trailing = if (computed != null) ({ Icon(Icons.Filled.Calculate, contentDescription = "Valore calcolato", tint = ElectricCyan, modifier = Modifier.size(20.dp)) }) else null,
    )
}

// ------------------------------------------------------------------ campi tempo: Ore / Minuti / Secondi

internal fun MetricDef.isTime() = kind == MetricKind.DURATION || kind == MetricKind.PACE

internal fun partKey(key: String, part: String) = "$key#$part"

/** Le durate hanno ore, minuti e secondi; i ritmi (es. tempo sul km) solo minuti e secondi. */
internal fun timeParts(m: MetricDef): List<Pair<String, String>> =
    if (m.kind == MetricKind.PACE) listOf("m" to "Minuti", "s" to "Secondi")
    else listOf("h" to "Ore", "m" to "Minuti", "s" to "Secondi")

/** Secondi totali; null se tutti i campi sono vuoti, NaN se i valori non sono validi. */
internal fun readDuration(m: MetricDef, inputs: Map<String, String>): Double? {
    val parts = timeParts(m)
    val raw = parts.map { (p, _) -> inputs[partKey(m.key, p)]?.trim().orEmpty() }
    if (raw.all { it.isEmpty() }) return null
    val nums = raw.map { t -> if (t.isEmpty()) 0.0 else t.replace(',', '.').toDoubleOrNull() ?: return Double.NaN }
    if (nums.any { it < 0 }) return Double.NaN
    val values = parts.map { it.first }.zip(nums).toMap()
    val h = values["h"] ?: 0.0
    val min = values.getValue("m")
    val sec = values.getValue("s")
    if (h % 1.0 != 0.0 || min % 1.0 != 0.0 || sec >= 60) return Double.NaN
    if ("h" in values && min >= 60) return Double.NaN
    val total = h * 3600 + min * 60 + sec
    return if (total > 0) total else Double.NaN
}

/** Scompone i secondi nei testi dei campi (i secondi possono avere decimali, es. nuoto). */
internal fun splitDuration(m: MetricDef, seconds: Double): List<Pair<String, String>> {
    val tenths = kotlin.math.round(seconds * 10).toLong()
    val wholeSec = tenths / 10
    val dec = (tenths % 10).toInt()
    val secText = (wholeSec % 60).toString() + if (dec != 0) ",$dec" else ""
    return if (m.kind == MetricKind.PACE) {
        listOf("m" to (wholeSec / 60).toString(), "s" to secText)
    } else {
        listOf("h" to (wholeSec / 3600).toString(), "m" to ((wholeSec % 3600) / 60).toString(), "s" to secText)
    }
}

@Composable
private fun DurationField(
    m: MetricDef, inputs: MutableMap<String, String>, isError: Boolean, computed: Double?,
) {
    val parts = timeParts(m)
    val placeholders = computed?.let { splitDuration(m, it).toMap() }
    Column {
        Text(
            m.label + if (m.kind == MetricKind.PACE && m.unit.isNotEmpty()) " (${m.unit})" else "",
            style = DD.body.copy(fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            parts.forEachIndexed { i, (p, label) ->
                val key = partKey(m.key, p)
                DDTextField(
                    value = inputs[key] ?: "",
                    onValueChange = { v -> inputs[key] = v.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(if (p == "s") 4 else 3) },
                    label = label,
                    modifier = Modifier.weight(1f).semantics { contentDescription = "${m.label}, ${label.lowercase()}" },
                    isError = isError,
                    placeholder = placeholders?.get(p),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (p == "s") KeyboardType.Decimal else KeyboardType.Number,
                        imeAction = if (i < parts.lastIndex) ImeAction.Next else ImeAction.Done,
                    ),
                )
            }
        }
        val msg = when {
            isError -> if (m.kind == MetricKind.PACE) "Valori non validi: i secondi devono essere meno di 60"
                       else "Valori non validi: minuti e secondi devono essere meno di 60"
            computed != null -> "Calcolato: ${Sports.format(m, computed)}"
            else -> null
        }
        msg?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = DD.caption.copy(color = if (isError) CoralPulse else ElectricCyan), modifier = Modifier.padding(start = 4.dp))
        }
    }
}
