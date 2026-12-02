package com.emilianoviecca.dailydose.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.SportDef
import com.emilianoviecca.dailydose.data.Sports
import com.emilianoviecca.dailydose.data.Workout
import com.emilianoviecca.dailydose.data.WorkoutStats
import com.emilianoviecca.dailydose.data.WorkoutSummary
import com.emilianoviecca.dailydose.ui.components.GlassCard
import com.emilianoviecca.dailydose.ui.theme.CardBorder
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SlateNavy
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val weekdayFmt = DateTimeFormatter.ofPattern("EEE", Locale.ITALY)

private fun monthName(ym: YearMonth) =
    ym.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.ITALY).replaceFirstChar { it.uppercase() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SportDetailScreen(sportKey: String, onBack: () -> Unit, onOpenWorkout: (Long) -> Unit, onNew: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val all by remember { repo.db.workouts().workoutsFlow() }.collectAsState(initial = null)
    val sport = Sports.get(sportKey)
    val workouts = remember(all) { all?.filter { it.sport == sportKey }.orEmpty() }

    // Anno -> mese -> sessioni (dal più recente)
    val byYear = remember(workouts) {
        workouts.groupBy { LocalDate.parse(it.date).year }.toSortedMap(compareByDescending { it })
            .mapValues { (_, ws) ->
                ws.groupBy { YearMonth.from(LocalDate.parse(it.date)) }.toSortedMap(compareByDescending { it })
                    .mapValues { (_, m) -> m.sortedWith(compareByDescending<Workout> { it.date }.thenByDescending { it.createdAt }) }
            }
    }
    val overall = remember(workouts) { WorkoutStats.summarize(sport, workouts) }

    // Aperti di default: l'anno e il mese più recenti
    var expanded by rememberSaveable { mutableStateOf<Set<String>?>(null) }
    val open: Set<String> = expanded ?: byYear.entries.firstOrNull()?.let { (y, months) ->
        setOfNotNull("y$y", months.keys.firstOrNull()?.let { "m$it" })
    } ?: emptySet()
    fun toggle(k: String) { expanded = if (k in open) open - k else open + k }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(sport.label, style = DD.h2, modifier = Modifier.semantics { heading() }) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro") } },
            actions = { IconButton(onClick = onNew) { Icon(Icons.Filled.Add, contentDescription = "Registra allenamento di ${sport.label}", tint = ElectricCyan) } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MidnightAbyss),
        )
        if (all != null && workouts.isEmpty()) {
            // Nessuna sessione rimasta (es. dopo un'eliminazione): torna indietro
            Text("Nessuna sessione per questo sport.", style = DD.caption, modifier = Modifier.padding(20.dp))
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "overall") { OverallCard(sport, overall) }
            byYear.forEach { (year, months) ->
                val yk = "y$year"
                val yearWs = months.values.flatten()
                item(key = yk) {
                    GroupHeader(
                        title = year.toString(),
                        summary = remember(yearWs) { WorkoutStats.summarize(sport, yearWs) },
                        sport = sport, expanded = yk in open, big = true,
                    ) { toggle(yk) }
                }
                if (yk in open) {
                    months.forEach { (ym, ws) ->
                        val mk = "m$ym"
                        item(key = mk) {
                            GroupHeader(
                                title = monthName(ym),
                                summary = remember(ws) { WorkoutStats.summarize(sport, ws) },
                                sport = sport, expanded = mk in open, big = false,
                                modifier = Modifier.padding(start = 12.dp),
                            ) { toggle(mk) }
                        }
                        if (mk in open) {
                            items(ws, key = { it.id }) { w ->
                                SessionRow(sport, w, Modifier.padding(start = 24.dp)) { onOpenWorkout(w.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverallCard(sport: SportDef, s: WorkoutSummary) {
    val metrics = WorkoutStats.displayMetrics(sport, s)
    val km = WorkoutStats.totalKm(sport, s)
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(SteelBlue), contentAlignment = Alignment.Center) {
                Icon(sportIcon(sport.key), contentDescription = null, tint = ElectricCyan)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("${s.count} ${if (s.count == 1) "sessione" else "sessioni"} in totale", style = DD.h2.copy(fontSize = 17.sp))
                val parts = buildList {
                    km?.let { add("${Sports.formatNumber(it, 1)} km") }
                    s.totals["time_s"]?.let { add("${Sports.formatDuration(it)} di attività") }
                        ?: s.totals["duration_min"]?.let { add("${Sports.formatDuration(it * 60)} di attività") }
                }
                if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = DD.caption)
            }
        }
        if (metrics.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Media di tutte le sessioni", style = DD.caption.copy(fontSize = 11.sp, color = ElectricCyan))
            Spacer(Modifier.height(4.dp))
            MetricValues(metrics, s.averages, valueSize = 17)
        }
    }
}

/** Intestazione di un anno o di un mese: apribile/chiudibile, con sessioni, km e medie. */
@Composable
private fun GroupHeader(
    title: String, summary: WorkoutSummary, sport: SportDef, expanded: Boolean, big: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val rot by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    val km = WorkoutStats.totalKm(sport, summary)
    val metrics = WorkoutStats.displayMetrics(sport, summary, max = 3)
    val shape = RoundedCornerShape(if (big) 16.dp else 14.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(if (big) SteelBlue else SlateNavy)
            .clickable(role = Role.Button, onClickLabel = if (expanded) "Chiudi $title" else "Apri $title", onClick = onClick)
            .semantics { stateDescription = if (expanded) "aperto" else "chiuso" }
            .padding(horizontal = 14.dp, vertical = if (big) 14.dp else 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 28.dp)) {
            Text(title, style = if (big) DD.h2 else DD.body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text(
                "${summary.count} ${if (summary.count == 1) "sessione" else "sessioni"}" + (km?.let { " · ${Sports.formatNumber(it, 1)} km" } ?: ""),
                style = DD.caption.copy(color = if (big) PureIce else CoolMist), textAlign = TextAlign.End,
            )
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = ElectricCyan, modifier = Modifier.rotate(rot))
        }
        if (metrics.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Medie: " + metrics.joinToString(" · ") { "${it.label.lowercase()} ${Sports.format(it, summary.averages.getValue(it.key))}" },
                style = DD.caption.copy(fontSize = 12.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SessionRow(sport: SportDef, w: Workout, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val values = remember(w.valuesJson) { Sports.fromJson(w.valuesJson) }
    val metrics = sport.metrics.filter { values[it.key] != null }.take(3)
    val date = LocalDate.parse(w.date)
    GlassCard(modifier.fillMaxWidth(), onClick = onClick, border = CardBorder, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(date.dayOfMonth.toString(), style = DD.number.copy(fontSize = 20.sp))
                Text(date.format(weekdayFmt), style = DD.caption.copy(fontSize = 11.sp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (metrics.isNotEmpty()) MetricValues(metrics, values, valueSize = 14)
                val extra = listOfNotNull(w.label, w.source?.let { "da $it" }).joinToString(" · ")
                if (extra.isNotEmpty()) Text(extra, style = DD.caption.copy(fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
