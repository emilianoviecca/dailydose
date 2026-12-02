package com.emilianoviecca.dailydose.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.provider.AlarmClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.emilianoviecca.dailydose.MainActivity
import com.emilianoviecca.dailydose.R
import com.emilianoviecca.dailydose.data.DoseStatus
import com.emilianoviecca.dailydose.data.Medicine
import com.emilianoviecca.dailydose.data.Moment
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.widget.DoseWidget
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object Alarms {
    const val CHANNEL_ID = "dose_alarms_v1"
    private const val PREFS = "alarms"
    private const val KEY_CODES = "scheduled_codes"

    const val EXTRA_MED = "medicineId"
    const val EXTRA_MOMENT = "moment"
    const val EXTRA_DATE = "date"
    const val EXTRA_STATUS = "status"

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun requestCode(medicineId: Long, moment: Moment): Int = (medicineId * 3 + moment.ordinal).toInt()
    fun notificationId(medicineId: Long, moment: Moment): Int = 100000 + requestCode(medicineId, moment)

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val ch = NotificationChannel(CHANNEL_ID, "Promemoria dosi", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Sveglie per ricordarti di prendere medicinali e integratori"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        nm.createNotificationChannel(ch)
    }

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    /** Ricalcola e programma tutte le sveglie future (una per medicinale e momento). */
    suspend fun rescheduleAll(context: Context) {
        val repo = Repository.get(context)
        val am = context.getSystemService(AlarmManager::class.java)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = prefs.getStringSet(KEY_CODES, emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()

        val plans = repo.db.plans().allPlans().associateBy { it.id }
        val meds = repo.db.plans().allMedicines()
        val now = LocalDateTime.now()
        val scheduled = mutableSetOf<Int>()

        for (m in meds) {
            if (!m.alarmEnabled) continue
            val plan = plans[m.planId] ?: continue
            for (mo in m.moments()) {
                val time = Repository.parseTime(m.timeFor(mo)) ?: continue
                // prossima occorrenza nei prossimi 15 giorni
                var next: LocalDateTime? = null
                for (i in 0..14) {
                    val d = now.toLocalDate().plusDays(i.toLong())
                    if (!plan.isActiveOn(d) || !m.takesOn(d.dayOfWeek)) continue
                    val at = d.atTime(time)
                    if (at.isAfter(now)) { next = at; break }
                }
                if (next == null) continue
                val code = requestCode(m.id, mo)
                schedule(context, am, m, mo, next, code)
                scheduled += code
            }
        }
        (old - scheduled).forEach { code -> cancel(context, am, code) }
        prefs.edit().putStringSet(KEY_CODES, scheduled.map { it.toString() }.toSet()).apply()
    }

    private fun alarmIntent(context: Context, code: Int, m: Medicine?, mo: Moment?, date: LocalDate?): PendingIntent {
        val i = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.emilianoviecca.dailydose.ALARM_$code"
            if (m != null && mo != null && date != null) {
                putExtra(EXTRA_MED, m.id); putExtra(EXTRA_MOMENT, mo.name); putExtra(EXTRA_DATE, date.toString())
            }
        }
        return PendingIntent.getBroadcast(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun schedule(context: Context, am: AlarmManager, m: Medicine, mo: Moment, at: LocalDateTime, code: Int) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = alarmIntent(context, code, m, mo, at.toLocalDate())
        if (canScheduleExact(context)) {
            val show = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }

    private fun cancel(context: Context, am: AlarmManager, code: Int) {
        am.cancel(alarmIntent(context, code, null, null, null))
    }

    fun rescheduleAsync(context: Context) {
        val app = context.applicationContext
        appScope.launch { runCatching { rescheduleAll(app) } }
    }

    // ---------- Notifica ----------

    fun showDoseNotification(context: Context, m: Medicine, mo: Moment, date: LocalDate) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val nid = notificationId(m.id, mo)
        fun action(status: DoseStatus, reqOffset: Int): PendingIntent {
            val i = Intent(context, DoseActionReceiver::class.java).apply {
                action = "com.emilianoviecca.dailydose.DOSE_${status.name}_$nid"
                putExtra(EXTRA_MED, m.id); putExtra(EXTRA_MOMENT, mo.name)
                putExtra(EXTRA_DATE, date.toString()); putExtra(EXTRA_STATUS, status.name)
            }
            return PendingIntent.getBroadcast(context, nid * 4 + reqOffset, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val open = PendingIntent.getActivity(
            context, nid, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val detail = buildString {
            append(m.dosage); append(" · "); append(m.type); append(" · "); append(mo.label); append(" "); append(m.timeFor(mo))
            when (m.fullStomach) { true -> append(" · a stomaco pieno"); false -> append(" · a stomaco vuoto"); null -> {} }
        }
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF00E5FF.toInt())
            .setContentTitle("È ora di: ${m.name}")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOngoing(false)
            .addAction(0, "Presa ✓", action(DoseStatus.TAKEN, 1))
            .addAction(0, "Non la prendo", action(DoseStatus.SKIPPED, 2))
            .build()
        n.flags = n.flags or android.app.Notification.FLAG_INSISTENT
        NotificationManagerCompat.from(context).notify(nid, n)
    }

    fun cancelNotification(context: Context, medicineId: Long, mo: Moment) {
        NotificationManagerCompat.from(context).cancel(notificationId(medicineId, mo))
    }

    /** Crea le sveglie anche nell'app Orologio del telefono (una per momento selezionato). */
    fun addToSystemClock(context: Context, m: Medicine): Int {
        var created = 0
        val days = ArrayList<Int>()
        // Calendar: domenica=1 ... sabato=7; il nostro mask: bit0=lunedì
        for (bit in 0..6) if ((m.daysMask shr bit) and 1 == 1) days += if (bit == 6) 1 else bit + 2
        for (mo in m.moments()) {
            val t = Repository.parseTime(m.timeFor(mo)) ?: continue
            val i = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, t.hour)
                putExtra(AlarmClock.EXTRA_MINUTES, t.minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, "DailyDose: ${m.name} (${m.dosage})")
                if (days.isNotEmpty()) putIntegerArrayListExtra(AlarmClock.EXTRA_DAYS, days)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(i) }.isSuccess) created++
        }
        return created
    }
}

/** Azione comune: registra la dose, chiude la notifica, aggiorna widget e sveglie. */
object DoseActions {
    suspend fun mark(context: Context, medicineId: Long, date: LocalDate, moment: Moment, status: DoseStatus?) {
        val repo = Repository.get(context)
        if (status == null) repo.unmark(medicineId, date, moment) else repo.mark(medicineId, date, moment, status)
        Alarms.cancelNotification(context, medicineId, moment)
        runCatching { DoseWidget().updateAll(context) }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getLongExtra(Alarms.EXTRA_MED, -1)
        val moment = intent.getStringExtra(Alarms.EXTRA_MOMENT)?.let { runCatching { Moment.valueOf(it) }.getOrNull() }
        val date = intent.getStringExtra(Alarms.EXTRA_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        val pending = goAsync()
        Alarms.appScope.launch {
            try {
                if (medId > 0 && moment != null) {
                    val repo = Repository.get(context)
                    val m = repo.db.plans().medicine(medId)
                    val already = repo.db.doses().logsOn(date.toString()).any { it.medicineId == medId && it.moment == moment.name }
                    if (m != null && m.alarmEnabled && !already) Alarms.showDoseNotification(context, m, moment, date)
                }
                Alarms.rescheduleAll(context)
                runCatching { DoseWidget().updateAll(context) }
            } finally {
                pending.finish()
            }
        }
    }
}

class DoseActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getLongExtra(Alarms.EXTRA_MED, -1)
        val moment = intent.getStringExtra(Alarms.EXTRA_MOMENT)?.let { runCatching { Moment.valueOf(it) }.getOrNull() } ?: return
        val date = intent.getStringExtra(Alarms.EXTRA_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
        val status = intent.getStringExtra(Alarms.EXTRA_STATUS)?.let { runCatching { DoseStatus.valueOf(it) }.getOrNull() } ?: return
        val pending = goAsync()
        Alarms.appScope.launch {
            try { DoseActions.mark(context, medId, date, moment, status) } finally { pending.finish() }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Alarms.appScope.launch {
            try { Alarms.rescheduleAll(context) } finally { pending.finish() }
        }
    }
}
