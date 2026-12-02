package com.emilianoviecca.dailydose.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilianoviecca.dailydose.alarm.DoseActions
import com.emilianoviecca.dailydose.data.DoseSlot
import com.emilianoviecca.dailydose.data.DoseStatus
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.Sports
import com.emilianoviecca.dailydose.ui.components.AdherenceHeatmap
import com.emilianoviecca.dailydose.ui.components.Avatar
import com.emilianoviecca.dailydose.ui.components.ChartPoint
import com.emilianoviecca.dailydose.ui.components.EmptyState
import com.emilianoviecca.dailydose.ui.components.GlassCard
import com.emilianoviecca.dailydose.ui.components.GradientButton
import com.emilianoviecca.dailydose.ui.components.LineChart
import com.emilianoviecca.dailydose.ui.components.ProgressRing
import com.emilianoviecca.dailydose.ui.components.SectionTitle
import com.emilianoviecca.dailydose.ui.components.itLongDate
import com.emilianoviecca.dailydose.ui.theme.CardBorder
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.CoralPulse
import com.emilianoviecca.dailydose.ui.theme.CyanGradient
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SlateNavy
import com.emilianoviecca.dailydose.ui.theme.SpaceGrotesk
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import com.emilianoviecca.dailydose.ui.theme.VoltLime
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun HomeScreen(onOpenProfile: () -> Unit, onNewPlan: () -> Unit, onOpenPlans: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val profile by remember { repo.db.profile().profileFlow() }.collectAsState(initial = null)
    val weights by remember { repo.db.profile().weightsFlow() }.collectAsState(initial = emptyList())
    val slots by remember { repo.slotsFlow(today) }.collectAsState(initial = emptyList())
    val streak by remember { repo.streakFlow() }.collectAsState(initial = 0)
    val adherence by remember { repo.adherenceFlow(28) }.collectAsState(initial = emptyList())
    var undoSlot by remember { mutableStateOf<DoseSlot?>(null) }

    fun mark(s: DoseSlot, status: DoseStatus?) = scope.launch { DoseActions.mark(context, s.medicine.id, s.date, s.moment, status) }

    val name = profile?.name?.takeIf { it.isNotBlank() }
    val hour = LocalTime.now().hour
    val greeting = when { hour < 13 -> "Buongiorno"; hour < 18 -> "Buon pomeriggio"; else -> "Buonasera" }
    val done = slots.count { it.status != null }
    val taken = slots.count { it.status == DoseStatus.TAKEN }

    LazyColumn(
        modifier = Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(ElectricCyan.copy(alpha = 0.08f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(300f, 0f), radius = 1100f)),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(profile?.photoPath, name ?: "", 52.dp, Modifier.clickable(onClickLabel = "Apri profilo", onClick = onOpenProfile))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("$greeting${name?.let { ", $it" } ?: ""}!", style = DD.h1.copy(fontSize = 22.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() })
                    Text(today.format(itLongDate).replaceFirstChar { it.uppercase() }, style = DD.caption)
                }
                ProgressRing(
                    progress = if (slots.isEmpty()) 0f else done.toFloat() / slots.size,
                    size = 58.dp, stroke = 6.dp, complete = slots.isNotEmpty() && taken == slots.size,
                    modifier = Modifier.semantics { contentDescription = "Dosi di oggi: $done su ${slots.size} registrate. Serie: $streak giorni" },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$streak", style = DD.number.copy(fontSize = 17.sp, color = if (streak > 0) VoltLime else PureIce))
                        Text("giorni", style = DD.caption.copy(fontSize = 9.sp))
                    }
                }
            }
        }

        // Card peso
        item {
            GlassCard(Modifier.fillMaxWidth(), onClick = onOpenProfile) {
                Text("Il tuo peso oggi", style = DD.caption.copy(color = PureIce, fontSize = 14.sp))
                val last = weights.lastOrNull()
                if (last == null) {
                    Spacer(Modifier.height(6.dp))
                    Text("— kg", style = DD.hero)
                    Text("Tocca per registrare il tuo peso e impostare un obiettivo", style = DD.caption)
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Sports.formatNumber(last.kg, 1), style = DD.hero)
                        Text(" kg", style = DD.h2.copy(color = CoolMist), modifier = Modifier.padding(bottom = 5.dp))
                        Spacer(Modifier.weight(1f))
                        profile?.targetWeight?.let { t ->
                            val diff = last.kg - t
                            val reached = kotlin.math.abs(diff) < 0.05
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Obiettivo", style = DD.caption.copy(fontSize = 11.sp))
                                Text(
                                    if (reached) "Raggiunto! 🏆" else "${Sports.formatNumber(t, 1)} kg",
                                    style = DD.number.copy(fontSize = 16.sp, color = if (reached) VoltLime else PureIce)
                                )
                                if (!reached) Text(
                                    "mancano ${Sports.formatNumber(kotlin.math.abs(diff), 1)} kg",
                                    style = DD.caption.copy(fontSize = 11.sp)
                                )
                            }
                        }
                    }
                    if (weights.size >= 2) {
                        val prev = weights[weights.size - 2]
                        val delta = last.kg - prev.kg
                        val sign = if (delta > 0) "+" else if (delta < 0) "−" else "±"
                        Text("$sign${Sports.formatNumber(kotlin.math.abs(delta), 1)} kg rispetto alla misurazione precedente", style = DD.caption)
                        Spacer(Modifier.height(10.dp))
                        LineChart(
                            points = weights.takeLast(30).map { ChartPoint(LocalDate.parse(it.date), it.kg) },
                            height = 110.dp,
                            format = { "${Sports.formatNumber(it, 1)} kg" },
                            targetLine = profile?.targetWeight,
                            showAxisLabels = false,
                        )
                    }
                }
            }
        }

        // Oggi in programma
        item {
            SectionTitle("Oggi in programma", trailing = {
                if (slots.isNotEmpty()) Text("$taken/${slots.size} prese", style = DD.caption.copy(color = ElectricCyan, fontWeight = FontWeight.SemiBold))
            })
        }
        if (slots.isEmpty()) {
            item {
                EmptyState(
                    "Nessuna dose prevista per oggi",
                    "Crea un piano terapeutico e aggiungi i medicinali o gli integratori da prendere.",
                )
            }
        } else {
            items(slots, key = { "${it.medicine.id}-${it.moment}" }) { s ->
                DoseCard(s, onTake = { mark(s, DoseStatus.TAKEN) }, onSkip = { mark(s, DoseStatus.SKIPPED) }, onUndo = { undoSlot = s })
            }
            if (slots.isNotEmpty() && taken == slots.size) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), border = VoltLime.copy(alpha = 0.4f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = VoltLime)
                            Spacer(Modifier.width(8.dp))
                            Text("Tutte le dosi di oggi prese. Serie di $streak ${if (streak == 1) "giorno" else "giorni"}!", style = DD.body.copy(color = VoltLime))
                        }
                    }
                }
            }
        }

        item {
            GradientButton(
                "Nuovo piano terapeutico", onClick = onNewPlan,
                leading = { Icon(Icons.Filled.Add, contentDescription = null, tint = MidnightAbyss) },
            )
        }

        // Costanza
        if (adherence.any { it.total > 0 }) {
            item { SectionTitle("Costanza ultime 4 settimane") }
            item {
                GlassCard(Modifier.fillMaxWidth()) { AdherenceHeatmap(adherence) }
            }
        }
    }

    undoSlot?.let { s ->
        AlertDialog(
            onDismissRequest = { undoSlot = null },
            containerColor = SteelBlue,
            title = { Text(s.medicine.name, style = DD.h2) },
            text = {
                Text(
                    "Hai segnato questa dose come ${if (s.status == DoseStatus.TAKEN) "presa" else "non presa"}. Vuoi annullare?",
                    style = DD.body
                )
            },
            confirmButton = { TextButton(onClick = { mark(s, null); undoSlot = null }) { Text("Annulla registrazione", color = ElectricCyan) } },
            dismissButton = { TextButton(onClick = { undoSlot = null }) { Text("Chiudi", color = CoolMist) } },
        )
    }
}

@Composable
fun DoseCard(s: DoseSlot, onTake: () -> Unit, onSkip: () -> Unit, onUndo: () -> Unit) {
    val now = LocalDateTime.now()
    val late = s.status == null && s.date.atTime(s.time).isBefore(now)
    val border = when {
        s.status == DoseStatus.TAKEN -> ElectricCyan.copy(alpha = 0.35f)
        late -> CoralPulse.copy(alpha = 0.6f)
        else -> CardBorder
    }
    GlassCard(Modifier.fillMaxWidth(), border = border, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(SteelBlue),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Medication, contentDescription = null, tint = ElectricCyan) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).alpha(if (s.status != null) 0.65f else 1f)) {
                Text(
                    s.medicine.name, style = DD.body.copy(fontWeight = FontWeight.SemiBold),
                    textDecoration = if (s.status == DoseStatus.SKIPPED) TextDecoration.LineThrough else null,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text("${s.medicine.dosage} · ${s.medicine.type}", style = DD.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val extra = when (s.medicine.fullStomach) { true -> " · stomaco pieno"; false -> " · stomaco vuoto"; null -> "" }
                Text(
                    "${s.moment.label} · ${s.medicine.timeFor(s.moment)}$extra" + if (late) " · in ritardo" else "",
                    style = DD.caption.copy(color = if (late) CoralPulse else CoolMist, fontWeight = if (late) FontWeight.SemiBold else FontWeight.Normal),
                )
            }
            Spacer(Modifier.width(8.dp))
            when (s.status) {
                null -> {
                    RoundAction(Icons.Filled.Close, "Non la prendo: ${s.medicine.name}", filled = false, onClick = onSkip)
                    Spacer(Modifier.width(8.dp))
                    RoundAction(Icons.Filled.Check, "Presa: ${s.medicine.name}", filled = true, onClick = onTake)
                }
                DoseStatus.TAKEN -> StatusBadge("Presa", ElectricCyan, Icons.Filled.Check, onUndo)
                DoseStatus.SKIPPED -> StatusBadge("Saltata", CoolMist, Icons.AutoMirrored.Filled.Undo, onUndo)
            }
        }
    }
}

@Composable
private fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(48.dp).clip(CircleShape)
            .then(if (filled) Modifier.background(CyanGradient) else Modifier.background(SlateNavy).border(1.5.dp, SteelBlue, CircleShape))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        Icon(icon, contentDescription = null, tint = if (filled) MidnightAbyss else CoolMist)
    }
}

@Composable
private fun StatusBadge(text: String, color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClickLabel = "Annulla registrazione", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = color, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}
