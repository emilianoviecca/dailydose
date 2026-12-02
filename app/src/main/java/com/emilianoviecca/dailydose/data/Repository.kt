package com.emilianoviecca.dailydose.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.LocalTime

/** Una singola assunzione prevista: medicinale + momento della giornata in una data. */
data class DoseSlot(
    val medicine: Medicine,
    val plan: TherapyPlan,
    val date: LocalDate,
    val moment: Moment,
    val time: LocalTime,
    val status: DoseStatus?,
)

data class DayAdherence(val date: LocalDate, val total: Int, val taken: Int, val skipped: Int)

class Repository private constructor(context: Context) {
    val db = AppDatabase.get(context)

    // ---------- Pianificazione ----------

    fun slotsFlow(date: LocalDate): Flow<List<DoseSlot>> =
        combine(db.plans().plansFlow(), db.plans().medicinesFlow(), db.doses().logsFlow()) { plans, meds, logs ->
            buildSlots(date, plans, meds, logs)
        }

    suspend fun slotsOn(date: LocalDate): List<DoseSlot> =
        buildSlots(date, db.plans().allPlans(), db.plans().allMedicines(), db.doses().logsOn(date.toString()))

    /** Costanza degli ultimi [days] giorni (oggi incluso), più vecchio per primo. */
    fun adherenceFlow(days: Int): Flow<List<DayAdherence>> =
        combine(db.plans().plansFlow(), db.plans().medicinesFlow(), db.doses().logsFlow()) { plans, meds, logs ->
            val today = LocalDate.now()
            val byDate = logs.groupBy { it.date }
            (days - 1 downTo 0).map { back ->
                val d = today.minusDays(back.toLong())
                val s = buildSlots(d, plans, meds, byDate[d.toString()] ?: emptyList())
                DayAdherence(d, s.size, s.count { it.status == DoseStatus.TAKEN }, s.count { it.status == DoseStatus.SKIPPED })
            }
        }

    /** Giorni consecutivi con tutte le dosi prese (i giorni senza dosi non interrompono la serie). */
    fun streakFlow(): Flow<Int> =
        combine(db.plans().plansFlow(), db.plans().medicinesFlow(), db.doses().logsFlow()) { plans, meds, logs ->
            var streak = 0
            val today = LocalDate.now()
            val byDate = logs.groupBy { it.date }
            // Oggi conta solo se già completato; altrimenti non interrompe la serie
            val todaySlots = buildSlots(today, plans, meds, byDate[today.toString()] ?: emptyList())
            if (todaySlots.isNotEmpty() && todaySlots.all { it.status == DoseStatus.TAKEN }) streak++
            var d = today.minusDays(1)
            repeat(366) {
                val s = buildSlots(d, plans, meds, byDate[d.toString()] ?: emptyList())
                if (s.isNotEmpty()) {
                    if (s.all { it.status == DoseStatus.TAKEN }) streak++ else return@combine streak
                }
                d = d.minusDays(1)
            }
            streak
        }

    suspend fun mark(medicineId: Long, date: LocalDate, moment: Moment, status: DoseStatus) {
        db.doses().put(DoseLog(medicineId = medicineId, date = date.toString(), moment = moment.name, status = status.name))
    }

    suspend fun unmark(medicineId: Long, date: LocalDate, moment: Moment) {
        db.doses().remove(medicineId, date.toString(), moment.name)
    }

    // ---------- Piani ----------

    suspend fun savePlan(plan: TherapyPlan, medicines: List<Medicine>): Long {
        val planId = if (plan.id == 0L) db.plans().insertPlan(plan) else { db.plans().upsertPlan(plan); plan.id }
        val keep = mutableSetOf<Long>()
        medicines.forEachIndexed { i, m ->
            val mm = m.copy(planId = planId, sortOrder = i)
            if (mm.id == 0L) keep += db.plans().insertMedicine(mm) else { db.plans().upsertMedicine(mm); keep += mm.id }
        }
        db.plans().medicinesOf(planId).filter { it.id !in keep }.forEach { db.plans().deleteMedicine(it.id) }
        return planId
    }

    companion object {
        @Volatile private var instance: Repository? = null
        fun get(context: Context): Repository = instance ?: synchronized(this) {
            instance ?: Repository(context.applicationContext).also { instance = it }
        }

        fun buildSlots(
            date: LocalDate, plans: List<TherapyPlan>, meds: List<Medicine>, logs: List<DoseLog>,
        ): List<DoseSlot> {
            val activePlans = plans.filter { it.isActiveOn(date) }.associateBy { it.id }
            val dateStr = date.toString()
            val logMap = logs.filter { it.date == dateStr }.associateBy { it.medicineId to it.moment }
            return meds.asSequence()
                .filter { it.planId in activePlans && it.takesOn(date.dayOfWeek) }
                .flatMap { m ->
                    m.moments().map { mo ->
                        DoseSlot(
                            medicine = m,
                            plan = activePlans.getValue(m.planId),
                            date = date,
                            moment = mo,
                            time = parseTime(m.timeFor(mo)) ?: parseTime(mo.defaultTime)!!,
                            status = logMap[m.id to mo.name]?.status?.let { runCatching { DoseStatus.valueOf(it) }.getOrNull() },
                        )
                    }
                }
                .sortedWith(compareBy<DoseSlot> { it.time }.thenBy { it.medicine.sortOrder }.thenBy { it.medicine.name })
                .toList()
        }

        fun parseTime(s: String): LocalTime? = runCatching {
            val (h, m) = s.trim().split(":").map { it.toInt() }
            LocalTime.of(h, m)
        }.getOrNull()
    }
}
