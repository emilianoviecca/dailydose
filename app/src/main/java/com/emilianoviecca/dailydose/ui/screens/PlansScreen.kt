package com.emilianoviecca.dailydose.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.TherapyPlan
import com.emilianoviecca.dailydose.ui.components.EmptyState
import com.emilianoviecca.dailydose.ui.components.GlassCard
import com.emilianoviecca.dailydose.ui.components.GradientButton
import com.emilianoviecca.dailydose.ui.components.it
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.CoralPulse
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.DeepAzure
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import java.time.LocalDate

@Composable
fun PlansScreen(onOpen: (Long) -> Unit, onNew: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val plans by remember { repo.db.plans().plansFlow() }.collectAsState(initial = emptyList())
    val meds by remember { repo.db.plans().medicinesFlow() }.collectAsState(initial = emptyList())
    val today = LocalDate.now()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 20.dp, bottom = 4.dp)) {
                Text("Piani terapeutici", style = DD.h1, modifier = Modifier.semantics { heading() })
                Text("Medicinali e integratori organizzati per piano", style = DD.caption)
            }
        }
        item {
            GradientButton("Nuovo piano terapeutico", onClick = onNew,
                leading = { Icon(Icons.Filled.Add, contentDescription = null, tint = MidnightAbyss) })
        }
        if (plans.isEmpty()) {
            item { EmptyState("Ancora nessun piano", "Un piano raccoglie i medicinali prescritti da un medico, con date di inizio e scadenza.") }
        }
        items(plans, key = { it.id }) { p ->
            val pm = meds.filter { it.planId == p.id }
            PlanCard(p, pm.map { it.name }, pm.count { it.alarmEnabled }, today) { onOpen(p.id) }
        }
    }
}

@Composable
private fun PlanCard(p: TherapyPlan, medNames: List<String>, alarms: Int, today: LocalDate, onClick: () -> Unit) {
    val start = LocalDate.parse(p.startDate)
    val end = p.endDate?.let { LocalDate.parse(it) }
    val (label, color) = when {
        today.isBefore(start) -> "Da iniziare" to DeepAzure
        end != null && today.isAfter(end) -> "Scaduto" to CoralPulse
        else -> "Attivo" to ElectricCyan
    }
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Person, contentDescription = null, tint = CoolMist)
            Spacer(Modifier.width(8.dp))
            Text(p.doctor.ifBlank { "Medico non indicato" }, style = DD.h2.copy(fontSize = 17.sp), modifier = Modifier.weight(1f))
            Text(
                label, color = if (color == ElectricCyan) MidnightAbyss else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Dal ${start.it()}" + (end?.let { " al ${it.it()}" } ?: " · senza scadenza"),
            style = DD.caption
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (medNames.isEmpty()) "Nessun medicinale" else medNames.joinToString(" · "),
            style = DD.body, maxLines = 2
        )
        if (alarms > 0) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Alarm, contentDescription = null, tint = ElectricCyan, modifier = Modifier.padding(end = 4.dp))
                Text("Sveglia attiva per $alarms ${if (alarms == 1) "medicinale" else "medicinali"}", style = DD.caption.copy(color = ElectricCyan))
            }
        }
    }
}
