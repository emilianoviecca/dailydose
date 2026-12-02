package com.emilianoviecca.dailydose.data

import java.time.LocalDate

/** Riepilogo di un gruppo di sessioni (uno sport, un anno o un mese). */
data class WorkoutSummary(
    val count: Int,
    val last: LocalDate?,
    /** Media per metrica; ritmo e velocità sono pesati su tempo e distanza totali. */
    val averages: Map<String, Double>,
    /** Somme delle metriche "cumulabili" (distanza, tempo, durata, calorie, dislivello, passi). */
    val totals: Map<String, Double>,
)

object WorkoutStats {
    private val SUMMABLE = setOf("distance_m", "distance_km", "time_s", "duration_min", "kcal", "elevation_m", "steps", "volume_kg")

    fun summarize(sport: SportDef, workouts: List<Workout>): WorkoutSummary =
        summarizeValues(sport, workouts.map { Sports.fromJson(it.valuesJson) }).copy(
            count = workouts.size,
            last = workouts.maxOfOrNull { LocalDate.parse(it.date) },
        )

    fun summarizeValues(sport: SportDef, values: List<Map<String, Double>>): WorkoutSummary {
        val avg = mutableMapOf<String, Double>()
        val tot = mutableMapOf<String, Double>()
        for (m in sport.metrics) {
            val xs = values.mapNotNull { it[m.key] }
            if (xs.isEmpty()) continue
            avg[m.key] = xs.average()
            if (m.key in SUMMABLE) tot[m.key] = xs.sum()
        }
        // Ritmo/velocità medi corretti: solo sulle sessioni con distanza e tempo, rapporto dei totali
        when (val t = sport.triad) {
            is Triad.Pace -> {
                val both = values.filter { (it[t.distanceKey] ?: 0.0) > 0 && (it[t.timeKey] ?: 0.0) > 0 }
                if (both.isNotEmpty()) {
                    val meters = both.sumOf { it.getValue(t.distanceKey) * t.distanceToMeters }
                    val secs = both.sumOf { it.getValue(t.timeKey) }
                    avg[t.rateKey] = secs / (meters / t.perMeters)
                }
            }
            is Triad.Speed -> {
                val both = values.filter { (it[t.distanceKey] ?: 0.0) > 0 && (it[t.timeKey] ?: 0.0) > 0 }
                if (both.isNotEmpty()) {
                    val km = both.sumOf { it.getValue(t.distanceKey) }
                    val secs = both.sumOf { it.getValue(t.timeKey) }
                    avg[t.rateKey] = km / (secs / 3600.0)
                }
            }
            null -> {}
        }
        return WorkoutSummary(values.size, null, avg, tot)
    }

    /** Le metriche da mostrare nei riepiloghi, nell'ordine dello sport, solo se hanno dati. */
    fun displayMetrics(sport: SportDef, summary: WorkoutSummary, max: Int = 4): List<MetricDef> =
        sport.metrics.filter { summary.averages.containsKey(it.key) }.take(max)

    /** Distanza totale in km (se lo sport ha una distanza), per i riepiloghi di anno e mese. */
    fun totalKm(sport: SportDef, summary: WorkoutSummary): Double? =
        summary.totals["distance_km"] ?: summary.totals["distance_m"]?.div(1000.0)?.takeIf { sport.metric("distance_m") != null }
}
