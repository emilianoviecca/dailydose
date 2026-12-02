package com.emilianoviecca.dailydose.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.emilianoviecca.dailydose.MainActivity
import com.emilianoviecca.dailydose.R
import com.emilianoviecca.dailydose.alarm.DoseActions
import com.emilianoviecca.dailydose.data.DoseSlot
import com.emilianoviecca.dailydose.data.DoseStatus
import com.emilianoviecca.dailydose.data.Moment
import com.emilianoviecca.dailydose.data.Repository
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime

private val Ice = ColorProvider(Color(0xFFF4F8FB))
private val Mist = ColorProvider(Color(0xFF8FA4BD))
private val Cyan = ColorProvider(Color(0xFF00E5FF))
private val Coral = ColorProvider(Color(0xFFFF4D6D))
private val Lime = ColorProvider(Color(0xFFB8FF00))
private val Abyss = ColorProvider(Color(0xFF07111F))

private data class WidgetState(val next: DoseSlot?, val total: Int, val done: Int, val loaded: Boolean)

class DoseWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository.get(context)
        val today = LocalDate.now()
        val flow = repo.slotsFlow(today).map { slots ->
            WidgetState(
                next = slots.firstOrNull { it.status == null },
                total = slots.size,
                done = slots.count { it.status != null },
                loaded = true,
            )
        }
        provideContent {
            val state by remember { flow }.collectAsState(initial = WidgetState(null, 0, 0, false))
            Content(state)
        }
    }

    @Composable
    private fun Content(s: WidgetState) {
        Column(
            modifier = GlanceModifier.fillMaxSize()
                .background(ImageProvider(R.drawable.widget_bg))
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                Image(ImageProvider(R.drawable.widget_logo), contentDescription = null, modifier = GlanceModifier.size(22.dp))
                Spacer(GlanceModifier.width(8.dp))
                Text("DailyDose", style = TextStyle(color = Ice, fontSize = 14.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.defaultWeight())
                if (s.total > 0) {
                    Text("${s.done}/${s.total} oggi", style = TextStyle(color = Mist, fontSize = 12.sp))
                }
            }
            Spacer(GlanceModifier.height(10.dp))
            val next = s.next
            when {
                !s.loaded -> Text("Caricamento…", style = TextStyle(color = Mist, fontSize = 13.sp))
                s.total == 0 -> {
                    Text("Nessuna dose in programma oggi", style = TextStyle(color = Ice, fontSize = 15.sp, fontWeight = FontWeight.Medium))
                    Text("Tocca per aprire l'app", style = TextStyle(color = Mist, fontSize = 12.sp))
                }
                next == null -> {
                    Text("Tutto fatto per oggi ✓", style = TextStyle(color = Lime, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    Text("Ottimo lavoro, ci vediamo domani", style = TextStyle(color = Mist, fontSize = 12.sp))
                }
                else -> {
                    val late = next.time.isBefore(LocalTime.now())
                    Text(
                        next.medicine.name, maxLines = 1,
                        style = TextStyle(color = Ice, fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        "${next.medicine.dosage} · ${next.medicine.type}", maxLines = 1,
                        style = TextStyle(color = Mist, fontSize = 12.sp),
                    )
                    Text(
                        "${next.moment.label} · ${next.medicine.timeFor(next.moment)}" +
                            (if (late) " · in ritardo" else "") +
                            when (next.medicine.fullStomach) { true -> " · stomaco pieno"; false -> " · stomaco vuoto"; null -> "" },
                        maxLines = 1,
                        style = TextStyle(color = if (late) Coral else Cyan, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    )
                    Spacer(GlanceModifier.height(10.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        ActionButton(
                            text = "✓ Presa", bg = R.drawable.widget_btn_take, color = Abyss,
                            params = params(next, DoseStatus.TAKEN),
                            modifier = GlanceModifier.defaultWeight(),
                        )
                        Spacer(GlanceModifier.width(8.dp))
                        ActionButton(
                            text = "Non la prendo", bg = R.drawable.widget_btn_skip, color = Ice,
                            params = params(next, DoseStatus.SKIPPED),
                            modifier = GlanceModifier.defaultWeight(),
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun ActionButton(text: String, bg: Int, color: ColorProvider, params: ActionParameters, modifier: GlanceModifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.height(40.dp)
                .background(ImageProvider(bg))
                .clickable(actionRunCallback<MarkDoseAction>(params)),
        ) {
            Text(text, maxLines = 1, style = TextStyle(color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold))
        }
    }

    private fun params(slot: DoseSlot, status: DoseStatus) = actionParametersOf(
        MarkDoseAction.KeyMed to slot.medicine.id,
        MarkDoseAction.KeyMoment to slot.moment.name,
        MarkDoseAction.KeyDate to slot.date.toString(),
        MarkDoseAction.KeyStatus to status.name,
    )
}

class MarkDoseAction : ActionCallback {
    companion object {
        val KeyMed = ActionParameters.Key<Long>("med")
        val KeyMoment = ActionParameters.Key<String>("moment")
        val KeyDate = ActionParameters.Key<String>("date")
        val KeyStatus = ActionParameters.Key<String>("status")
    }

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val med = parameters[KeyMed] ?: return
        val moment = parameters[KeyMoment]?.let { runCatching { Moment.valueOf(it) }.getOrNull() } ?: return
        val date = parameters[KeyDate]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
        val status = parameters[KeyStatus]?.let { runCatching { DoseStatus.valueOf(it) }.getOrNull() } ?: return
        DoseActions.mark(context, med, date, moment, status)
    }
}

class DoseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DoseWidget()
}
