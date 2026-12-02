package com.emilianoviecca.dailydose.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Rowing
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SportsBasketball
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material3.Icon
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.SportDef
import com.emilianoviecca.dailydose.data.Sports
import com.emilianoviecca.dailydose.data.Workout
import com.emilianoviecca.dailydose.data.WorkoutStats
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.emilianoviecca.dailydose.ui.components.ChartPoint
import com.emilianoviecca.dailydose.ui.components.EmptyState
import com.emilianoviecca.dailydose.ui.components.GlassCard
import com.emilianoviecca.dailydose.ui.components.GradientButton
import com.emilianoviecca.dailydose.ui.components.LineChart
import com.emilianoviecca.dailydose.ui.components.PillChip
import com.emilianoviecca.dailydose.ui.components.it
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import com.emilianoviecca.dailydose.ui.theme.VoltLime
import java.time.LocalDate

fun sportIcon(key: String): ImageVector = when (key) {
    "CORSA" -> Icons.AutoMirrored.Filled.DirectionsRun
    "CICLISMO" -> Icons.AutoMirrored.Filled.DirectionsBike
    "CAMMINATA" -> Icons.AutoMirrored.Filled.DirectionsWalk
    "TREKKING" -> Icons.Filled.Hiking
    "NUOTO" -> Icons.Filled.Pool
    "VOGATORE" -> Icons.Filled.Rowing
    "PALESTRA" -> Icons.Filled.FitnessCenter
    "CALISTHENICS" -> Icons.Filled.SportsGymnastics
    "HIIT" -> Icons.Filled.Bolt
    "CALCIO" -> Icons.Filled.SportsSoccer
    "BASKET" -> Icons.Filled.SportsBasketball
    "TENNIS" -> Icons.Filled.SportsTennis
    "YOGA" -> Icons.Filled.SelfImprovement
    "BOXE" -> Icons.Filled.SportsMma
    else -> Icons.Filled.EmojiEvents
}

@Composable
fun FitnessScreen(onOpenSport: (String) -> Unit, onNew: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val workouts by remember { repo.db.workouts().workoutsFlow() }.collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
            Text("Fitness", style = DD.h1, modifier = Modifier.semantics { heading() })
            Text("Le tue prestazioni, sport per sport", style = DD.caption)
        }
        TabRow(
            selectedTabIndex = tab,
            containerColor = MidnightAbyss,
            contentColor = PureIce,
            indicator = { pos -> TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(pos[tab]), color = ElectricCyan, height = 3.dp) },
            modifier = Modifier.padding(top = 8.dp),
        ) {
            listOf("Allenamenti", "Andamenti").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i },
                    text = { Text(t, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium) },
                    selectedContentColor = ElectricCyan, unselectedContentColor = CoolMist)
            }
        }
        if (tab == 0) SportOverview(workouts, onOpenSport, onNew) else Trends(workouts, onNew)
    }
}

/** Un riquadro per sport con il numero di sessioni e le medie complessive. */
@Composable
private fun SportOverview(workouts: List<Workout>, onOpenSport: (String) -> Unit, onNew: () -> Unit) {
    // Sport ordinati dal più recente
    val bySport = remember(workouts) {
        workouts.groupBy { it.sport }.toList().sortedByDescending { (_, ws) -> ws.maxOf { it.date } }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GradientButton("Registra allenamento", onClick = onNew,
                leading = { Icon(Icons.Filled.Add, contentDescription = null, tint = MidnightAbyss) })
        }
        if (bySport.isEmpty()) item {
            EmptyState("Nessun allenamento registrato", "Scegli lo sport e inserisci le tue prestazioni, oppure importale da Health Connect dal Profilo.")
        }
        items(bySport, key = { it.first }) { (key, ws) -> SportCard(key, ws) { onOpenSport(key) } }
    }
}

@Composable
private fun SportCard(key: String, ws: List<Workout>, onClick: () -> Unit) {
    val sport = Sports.get(key)
    val summary = remember(ws) { WorkoutStats.summarize(sport, ws) }
    val metrics = WorkoutStats.displayMetrics(sport, summary)
    val totKm = WorkoutStats.totalKm(sport, summary)
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(SteelBlue), contentAlignment = Alignment.Center) {
                Icon(sportIcon(sport.key), contentDescription = null, tint = ElectricCyan)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(sport.label, style = DD.h2.copy(fontSize = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${summary.count} ${if (summary.count == 1) "sessione" else "sessioni"}" +
                        (totKm?.let { " · ${Sports.formatNumber(it, 1)} km in totale" } ?: "") +
                        (summary.last?.let { " · ultima il ${it.it()}" } ?: ""),
                    style = DD.caption, maxLines = 2,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CoolMist)
        }
        if (metrics.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Media di tutte le sessioni", style = DD.caption.copy(fontSize = 11.sp, color = ElectricCyan))
            Spacer(Modifier.height(4.dp))
            MetricValues(metrics, summary.averages)
        }
    }
}

/** Riga di valori (valore grande + etichetta), distribuiti sulla larghezza disponibile. */
@Composable
fun MetricValues(metrics: List<com.emilianoviecca.dailydose.data.MetricDef>, values: Map<String, Double>, valueSize: Int = 15) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        metrics.forEach { m ->
            Column(Modifier.weight(1f)) {
                Text(Sports.format(m, values.getValue(m.key)), style = DD.number.copy(fontSize = valueSize.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(m.label, style = DD.caption.copy(fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private enum class Period(val label: String, val days: Long?) { M1("1 mese", 31), M3("3 mesi", 92), Y1("1 anno", 366), ALL("Tutto", null) }

@Composable
private fun Trends(workouts: List<Workout>, onNew: () -> Unit) {
    val sports: List<SportDef> = workouts.map { it.sport }.distinct().map { Sports.get(it) }
    var sportKey by rememberSaveable { mutableStateOf<String?>(null) }
    var labelFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var metricKey by rememberSaveable { mutableStateOf<String?>(null) }
    var period by rememberSaveable { mutableStateOf(Period.M3) }

    if (sports.isEmpty()) {
        Column(Modifier.padding(20.dp)) {
            EmptyState("Nessun dato da mostrare", "Registra qualche allenamento: qui vedrai l'andamento delle prestazioni per ogni sport che pratichi.")
            Spacer(Modifier.height(12.dp))
            GradientButton("Registra allenamento", onClick = onNew)
        }
        return
    }
    val sport = sports.firstOrNull { it.key == sportKey } ?: sports.first()
    val ofSport = workouts.filter { it.sport == sport.key }
    val labels = ofSport.mapNotNull { it.label?.trim()?.takeIf { l -> l.isNotEmpty() } }.distinct()
    val activeLabel = labelFilter?.takeIf { it in labels }
    val filtered = ofSport.filter { activeLabel == null || it.label?.trim() == activeLabel }
    val parsed = filtered.map { it to Sports.fromJson(it.valuesJson) }
    val available = sport.metrics.filter { m -> parsed.any { it.second[m.key] != null } }
    val metric = available.firstOrNull { it.key == metricKey } ?: available.firstOrNull()
    val from = period.days?.let { LocalDate.now().minusDays(it) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sports.forEach { s ->
                    PillChip(s.label, s.key == sport.key, { sportKey = s.key; metricKey = null; labelFilter = null },
                        leading = { Icon(sportIcon(s.key), null, tint = if (s.key == sport.key) MidnightAbyss else ElectricCyan, modifier = Modifier.size(18.dp).padding(end = 4.dp)) })
                }
            }
        }
        if (sport.labelField != null && labels.size > 1) item {
            Column {
                Text(sport.labelField, style = DD.caption)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("Tutti", activeLabel == null, { labelFilter = null })
                    labels.forEach { l -> PillChip(l, activeLabel == l, { labelFilter = l }) }
                }
            }
        }
        if (metric == null) {
            item { EmptyState("Nessuna metrica registrata", "Gli allenamenti di questo sport non hanno ancora valori numerici.") }
            return@LazyColumn
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                available.forEach { m -> PillChip(m.label, m.key == metric.key, { metricKey = m.key }) }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Period.entries.forEach { p -> PillChip(p.label, p == period, { period = p }) }
            }
        }
        val points = parsed
            .filter { (w, v) -> v[metric.key] != null && (from == null || !LocalDate.parse(w.date).isBefore(from)) }
            .sortedWith(compareBy({ it.first.date }, { it.first.createdAt }))
            .map { (w, v) -> ChartPoint(LocalDate.parse(w.date), v.getValue(metric.key)) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(metric.label + if (metric.unit.isNotEmpty()) " (${metric.unit})" else "", style = DD.h2)
                Text(
                    if (metric.lowerIsBetter) "Più basso è, meglio è" else "Più alto è, meglio è",
                    style = DD.caption
                )
                Spacer(Modifier.height(12.dp))
                if (points.isEmpty()) {
                    Text("Nessun valore nel periodo selezionato", style = DD.caption)
                } else {
                    val best = if (metric.lowerIsBetter) points.minBy { it.value } else points.maxBy { it.value }
                    LineChart(points, height = 220.dp, format = { Sports.format(metric, it) }, highlightBest = best)
                }
            }
        }
        if (points.isNotEmpty()) {
            val best = if (metric.lowerIsBetter) points.minBy { it.value } else points.maxBy { it.value }
            val last = points.last()
            val avg = points.map { it.value }.average()
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Ultimo", Sports.format(metric, last.value), last.date.it(), Modifier.weight(1f))
                    StatTile("Record personale", Sports.format(metric, best.value), best.date.it(), Modifier.weight(1f), highlight = true)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Media", Sports.format(metric, avg), "${points.size} ${if (points.size == 1) "registrazione" else "registrazioni"}", Modifier.weight(1f))
                    val first = points.first()
                    val delta = last.value - first.value
                    val improved = if (metric.lowerIsBetter) delta < 0 else delta > 0
                    val pct = if (first.value != 0.0) kotlin.math.abs(delta / first.value * 100) else 0.0
                    StatTile(
                        "Progresso", if (points.size < 2 || delta == 0.0) "—" else "${if (improved) "▲" else "▼"} ${Sports.formatNumber(pct, 1)}%",
                        if (points.size < 2) "servono almeno 2 valori" else "dal ${first.date.it()}",
                        Modifier.weight(1f), highlight = points.size >= 2 && improved,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, sub: String, modifier: Modifier, highlight: Boolean = false) {
    GlassCard(modifier, border = if (highlight) VoltLime.copy(alpha = 0.45f) else com.emilianoviecca.dailydose.ui.theme.CardBorder, contentPadding = PaddingValues(14.dp)) {
        Text(label, style = DD.caption)
        Text(value, style = DD.number.copy(fontSize = 19.sp, color = if (highlight) VoltLime else PureIce), maxLines = 1)
        Text(sub, style = DD.caption.copy(fontSize = 11.sp), maxLines = 1)
    }
}
