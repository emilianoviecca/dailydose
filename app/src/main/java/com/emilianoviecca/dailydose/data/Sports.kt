package com.emilianoviecca.dailydose.data

import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

enum class MetricKind { NUMBER, INTEGER, DURATION, PACE }

/**
 * Definizione di una metrica di prestazione.
 * DURATION e PACE sono salvati in secondi; PACE si riferisce a [paceUnit] (es. "/km").
 */
data class MetricDef(
    val key: String,
    val label: String,
    val unit: String,
    val kind: MetricKind = MetricKind.NUMBER,
    val decimals: Int = 1,
    val lowerIsBetter: Boolean = false,
    val derived: Boolean = false,
    val hint: String? = null,
)

/** Relazione distanza / tempo / ritmo: inserendo due valori si calcola il terzo. */
sealed class Triad(val distanceKey: String, val timeKey: String, val rateKey: String) {
    /** ritmo (s) per [perMeters] metri; distanza espressa in metri * [distanceToMeters]. */
    class Pace(d: String, t: String, r: String, val distanceToMeters: Double, val perMeters: Double) : Triad(d, t, r)
    /** velocità in km/h; distanza espressa in km. */
    class Speed(d: String, t: String, r: String) : Triad(d, t, r)
}

data class SportDef(
    val key: String,
    val label: String,
    val metrics: List<MetricDef>,
    val triad: Triad? = null,
    /** Etichetta del campo testo libero (es. "Esercizio"), null se assente. */
    val labelField: String? = null,
    val labelSuggestions: List<String> = emptyList(),
) {
    fun metric(key: String) = metrics.firstOrNull { it.key == key }
}

object Sports {
    private val distanceM = MetricDef("distance_m", "Distanza", "m", MetricKind.NUMBER, decimals = 0, hint = "metri")
    private val distanceKm = MetricDef("distance_km", "Distanza", "km", MetricKind.NUMBER, decimals = 2)
    private val time = MetricDef("time_s", "Tempo impiegato", "", MetricKind.DURATION, lowerIsBetter = true)
    private val paceKm = MetricDef("pace_km", "Tempo sul km", "/km", MetricKind.PACE, lowerIsBetter = true, derived = true)
    private val durationMin = MetricDef("duration_min", "Durata", "min", MetricKind.INTEGER, decimals = 0)
    private val kcal = MetricDef("kcal", "Calorie", "kcal", MetricKind.INTEGER, decimals = 0)
    private val elevation = MetricDef("elevation_m", "Dislivello +", "m", MetricKind.INTEGER, decimals = 0)
    private val speed = MetricDef("speed_kmh", "Velocità media", "km/h", MetricKind.NUMBER, decimals = 1, derived = true)
    private val hr = MetricDef("hr_avg", "FC media", "bpm", MetricKind.INTEGER, decimals = 0)
    private val steps = MetricDef("steps", "Passi", "", MetricKind.INTEGER, decimals = 0)

    val all: List<SportDef> = listOf(
        SportDef(
            "CORSA", "Corsa",
            listOf(paceKm, distanceM, time, kcal, hr, elevation),
            triad = Triad.Pace("distance_m", "time_s", "pace_km", distanceToMeters = 1.0, perMeters = 1000.0)
        ),
        SportDef(
            "CICLISMO", "Ciclismo",
            listOf(distanceKm, time, speed, elevation, hr, kcal),
            triad = Triad.Speed("distance_km", "time_s", "speed_kmh")
        ),
        SportDef(
            "CAMMINATA", "Camminata",
            listOf(distanceM, time, paceKm, steps, kcal, hr),
            triad = Triad.Pace("distance_m", "time_s", "pace_km", distanceToMeters = 1.0, perMeters = 1000.0)
        ),
        SportDef(
            "TREKKING", "Trekking / Escursionismo",
            listOf(distanceKm, time, elevation, speed, steps, kcal, hr),
            triad = Triad.Speed("distance_km", "time_s", "speed_kmh")
        ),
        SportDef(
            "NUOTO", "Nuoto",
            listOf(
                distanceM, time,
                MetricDef("pace_100m", "Passo sui 100 m", "/100 m", MetricKind.PACE, lowerIsBetter = true, derived = true),
                MetricDef("laps", "Vasche", "", MetricKind.INTEGER, decimals = 0),
                kcal, hr,
            ),
            triad = Triad.Pace("distance_m", "time_s", "pace_100m", distanceToMeters = 1.0, perMeters = 100.0)
        ),
        SportDef(
            "VOGATORE", "Vogatore / Canottaggio",
            listOf(
                distanceM, time,
                MetricDef("pace_500m", "Passo sui 500 m", "/500 m", MetricKind.PACE, lowerIsBetter = true, derived = true),
                MetricDef("spm", "Colpi al minuto", "spm", MetricKind.INTEGER, decimals = 0),
                kcal, hr,
            ),
            triad = Triad.Pace("distance_m", "time_s", "pace_500m", distanceToMeters = 1.0, perMeters = 500.0)
        ),
        SportDef(
            "PALESTRA", "Palestra / Pesi",
            listOf(
                MetricDef("weight_kg", "Carico", "kg", MetricKind.NUMBER, decimals = 1),
                MetricDef("sets", "Serie", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("reps", "Ripetizioni", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("one_rm", "1RM stimato", "kg", MetricKind.NUMBER, decimals = 1, derived = true, hint = "formula di Epley"),
                MetricDef("volume_kg", "Volume totale", "kg", MetricKind.NUMBER, decimals = 0, derived = true),
                durationMin, kcal, hr,
            ),
            labelField = "Esercizio",
            labelSuggestions = listOf("Panca piana", "Squat", "Stacco da terra", "Military press", "Trazioni", "Rematore", "Curl bicipiti", "Leg press", "Dip"),
        ),
        SportDef(
            "CALISTHENICS", "Calisthenics / Corpo libero",
            listOf(
                MetricDef("max_reps", "Ripetizioni massime", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("sets", "Serie", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("hold_s", "Tenuta isometrica", "", MetricKind.DURATION),
                durationMin, kcal, hr,
            ),
            labelField = "Esercizio",
            labelSuggestions = listOf("Piegamenti", "Trazioni", "Dip", "Plank", "Squat a corpo libero", "L-sit", "Muscle-up"),
        ),
        SportDef(
            "HIIT", "HIIT / Functional",
            listOf(durationMin, MetricDef("rounds", "Round completati", "", MetricKind.INTEGER, decimals = 0), kcal, hr),
            labelField = "WOD / Allenamento",
        ),
        SportDef(
            "CALCIO", "Calcio / Calcetto",
            listOf(
                durationMin,
                MetricDef("goals", "Gol", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("assists", "Assist", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("distance_km", "Km percorsi", "km", MetricKind.NUMBER, decimals = 1),
                kcal, hr,
            ),
        ),
        SportDef(
            "BASKET", "Basket",
            listOf(
                durationMin,
                MetricDef("points", "Punti", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("rebounds", "Rimbalzi", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("assists", "Assist", "", MetricKind.INTEGER, decimals = 0),
                kcal, hr,
            ),
        ),
        SportDef(
            "TENNIS", "Tennis / Padel",
            listOf(
                durationMin,
                MetricDef("sets_won", "Set vinti", "", MetricKind.INTEGER, decimals = 0),
                MetricDef("sets_lost", "Set persi", "", MetricKind.INTEGER, decimals = 0, lowerIsBetter = true),
                kcal, hr,
            ),
            labelField = "Avversario / Note partita",
        ),
        SportDef(
            "YOGA", "Yoga / Pilates",
            listOf(durationMin, MetricDef("rpe", "Intensità percepita", "/10", MetricKind.INTEGER, decimals = 0, hint = "da 1 a 10"), kcal, hr),
        ),
        SportDef(
            "BOXE", "Boxe / Arti marziali",
            listOf(durationMin, MetricDef("rounds", "Round", "", MetricKind.INTEGER, decimals = 0), kcal, hr),
        ),
        SportDef(
            "ALTRO", "Altro sport",
            listOf(durationMin, kcal, hr),
            labelField = "Attività",
        ),
    )

    private val byKey = all.associateBy { it.key }
    fun get(key: String): SportDef = byKey[key] ?: all.last()

    // ---------- Calcoli ----------

    /** Completa i valori derivati (terzo valore della triade, 1RM, volume). */
    fun complete(sport: SportDef, input: Map<String, Double>): Map<String, Double> {
        val v = input.filterValues { it.isFinite() && it > 0 }.toMutableMap()
        when (val t = sport.triad) {
            is Triad.Pace -> {
                val d = v[t.distanceKey]?.times(t.distanceToMeters)
                val tm = v[t.timeKey]
                val r = v[t.rateKey]
                when {
                    d != null && tm != null && r == null -> v[t.rateKey] = tm / (d / t.perMeters)
                    d != null && r != null && tm == null -> v[t.timeKey] = r * d / t.perMeters
                    tm != null && r != null && d == null -> v[t.distanceKey] = (tm / r * t.perMeters) / t.distanceToMeters
                }
            }
            is Triad.Speed -> {
                val d = v[t.distanceKey]
                val tm = v[t.timeKey]
                val s = v[t.rateKey]
                when {
                    d != null && tm != null && s == null -> v[t.rateKey] = d / (tm / 3600.0)
                    d != null && s != null && tm == null -> v[t.timeKey] = d / s * 3600.0
                    tm != null && s != null && d == null -> v[t.distanceKey] = s * tm / 3600.0
                }
            }
            null -> {}
        }
        if (sport.key == "PALESTRA") {
            val w = v["weight_kg"]; val reps = v["reps"]; val sets = v["sets"]
            if (w != null && reps != null) v["one_rm"] = w * (1 + reps / 30.0)
            if (w != null && reps != null) v["volume_kg"] = w * reps * (sets ?: 1.0)
        }
        return v
    }

    fun toJson(values: Map<String, Double>): String = JSONObject().apply {
        values.forEach { (k, x) -> put(k, x) }
    }.toString()

    fun fromJson(json: String): Map<String, Double> = runCatching {
        val o = JSONObject(json)
        o.keys().asSequence().associateWith { o.getDouble(it) }
    }.getOrDefault(emptyMap())

    // ---------- Formattazione / parsing ----------

    fun formatDuration(seconds: Double): String {
        val s = seconds.roundToInt()
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) String.format(Locale.ITALY, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ITALY, "%d:%02d", m, sec)
    }

    /** Accetta "1:05:30", "25:10", "25" (minuti) o "25.5" (minuti). */
    fun parseDuration(text: String, plainNumberIsMinutes: Boolean = true): Double? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val parts = t.split(":")
        return runCatching {
            when (parts.size) {
                1 -> parts[0].replace(',', '.').toDouble().let { if (plainNumberIsMinutes) it * 60 else it }
                2 -> parts[0].toInt() * 60.0 + parts[1].replace(',', '.').toDouble()
                3 -> parts[0].toInt() * 3600.0 + parts[1].toInt() * 60.0 + parts[2].replace(',', '.').toDouble()
                else -> null
            }
        }.getOrNull()?.takeIf { it > 0 }
    }

    fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    fun parse(def: MetricDef, text: String): Double? = when (def.kind) {
        MetricKind.DURATION, MetricKind.PACE -> parseDuration(text)
        else -> parseNumber(text)
    }

    fun format(def: MetricDef, value: Double, withUnit: Boolean = true): String {
        val body = when (def.kind) {
            MetricKind.DURATION, MetricKind.PACE -> formatDuration(value)
            MetricKind.INTEGER -> value.roundToInt().toString()
            MetricKind.NUMBER -> formatNumber(value, def.decimals)
        }
        return if (withUnit && def.unit.isNotEmpty()) "$body ${def.unit}" else body
    }

    fun formatNumber(value: Double, decimals: Int): String {
        val s = String.format(Locale.ITALY, "%.${decimals}f", value)
        return if (decimals > 0) s.trimEnd('0').trimEnd(',') else s
    }

    /** Valore da mostrare nel campo di input quando si modifica un record. */
    fun toInput(def: MetricDef, value: Double): String = when (def.kind) {
        MetricKind.DURATION, MetricKind.PACE -> formatDuration(value)
        MetricKind.INTEGER -> value.roundToInt().toString()
        MetricKind.NUMBER -> formatNumber(value, def.decimals.coerceAtLeast(1)).replace('.', ',')
    }
}
