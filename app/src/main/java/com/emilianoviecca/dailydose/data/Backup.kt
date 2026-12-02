package com.emilianoviecca.dailydose.data

import android.content.Context
import android.net.Uri
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Esportazione/importazione completa dei dati in un file Excel (.xlsx).
 * Ogni foglio ha un'intestazione leggibile; le colonne tecniche (ID) servono per il ripristino.
 */
object Backup {
    private const val S_PROFILE = "Profilo"
    private const val S_WEIGHT = "Peso"
    private const val S_PLANS = "Piani terapeutici"
    private const val S_MEDS = "Medicinali"
    private const val S_LOGS = "Assunzioni"
    private const val S_WORKOUTS = "Allenamenti"
    private const val H_SOURCE = "Origine"
    private const val H_EXTERNAL = "ID Health Connect"

    private val itDate = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    private fun parseStamp(s: String): Long? {
        runCatching { return java.time.LocalDateTime.parse(s.trim(), stamp).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
        return s.trim().toDoubleOrNull()?.toLong()?.takeIf { it > 1_000_000_000_000 }
    }
    private const val DAYS = "LMMGVSD"

    fun defaultFileName(): String = "DailyDose_backup_${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.xlsx"

    data class Snapshot(
        val profile: Profile?, val weights: List<WeightEntry>, val plans: List<TherapyPlan>,
        val medicines: List<Medicine>, val logs: List<DoseLog>, val workouts: List<Workout>,
    )

    suspend fun export(context: Context, uri: Uri) {
        val db = Repository.get(context).db
        val snap = Snapshot(
            db.profile().profile(), db.profile().allWeights(), db.plans().allPlans(),
            db.plans().allMedicines(), db.doses().allLogs(), db.workouts().allWorkouts(),
        )
        context.contentResolver.openOutputStream(uri, "wt")?.use { Xlsx.write(it, buildSheets(snap)) }
            ?: error("Impossibile scrivere il file")
    }

    fun buildSheets(snap: Snapshot): List<Sheet> {
        val profile = snap.profile
        val weights = snap.weights.sortedBy { it.date }
        val plans = snap.plans.sortedBy { it.id }
        val meds = snap.medicines.sortedWith(compareBy({ it.planId }, { it.sortOrder }))
        val logs = snap.logs.sortedWith(compareBy({ it.date }, { it.medicineId }))
        val workouts = snap.workouts.sortedWith(compareBy({ it.date }, { it.id }))
        val medNames = meds.associate { it.id to it.name }

        val sheets = mutableListOf<Sheet>()
        sheets += Sheet(S_PROFILE, listOf(
            listOf("Campo", "Valore"),
            listOf("Nome", profile?.name ?: ""),
            listOf("Peso target (kg)", profile?.targetWeight),
            listOf("Versione formato", 1),
        ))
        sheets += Sheet(S_WEIGHT, listOf(listOf("Data", "Peso (kg)")) +
            weights.map { listOf(it.date, it.kg) })
        sheets += Sheet(S_PLANS, listOf(listOf("ID", "Data di avvio", "Scadenza", "Medico")) +
            plans.map { listOf(it.id, it.startDate, it.endDate ?: "", it.doctor) })
        sheets += Sheet(S_MEDS, listOf(listOf(
            "ID", "ID piano", "Nome", "Dosaggio", "Tipo", "Giorni (L M M G V S D)",
            "Mattino", "Ora mattino", "Pomeriggio", "Ora pomeriggio", "Sera", "Ora sera",
            "Stomaco pieno", "Sveglia", "Ordine"
        )) + meds.map { m ->
            listOf(
                m.id, m.planId, m.name, m.dosage, m.type, daysToString(m.daysMask),
                m.morning, m.morningTime, m.afternoon, m.afternoonTime, m.evening, m.eveningTime,
                when (m.fullStomach) { true -> "Sì"; false -> "No"; null -> "" }, m.alarmEnabled, m.sortOrder
            )
        })
        sheets += Sheet(S_LOGS, listOf(listOf("Data", "ID medicinale", "Medicinale", "Momento", "Esito", "Registrato il")) +
            logs.map {
                listOf(it.date, it.medicineId, medNames[it.medicineId] ?: "", it.moment,
                    if (it.status == DoseStatus.TAKEN.name) "Presa" else "Non presa",
                    java.time.Instant.ofEpochMilli(it.timestamp).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().format(stamp))
            })

        // Allenamenti: una colonna per ogni metrica di ogni sport ("Etichetta (unità) [chiave]")
        val metricKeys = LinkedHashMap<String, MetricDef>()
        Sports.all.forEach { s -> s.metrics.forEach { m -> metricKeys.putIfAbsent(m.key, m) } }
        val header = mutableListOf<Any?>("ID", "Data", "Sport", "Sport (descrizione)", "Esercizio / dettaglio", "Note", H_SOURCE, H_EXTERNAL)
        metricKeys.values.forEach { m ->
            val unit = when (m.kind) { MetricKind.DURATION -> "secondi"; MetricKind.PACE -> "secondi${m.unit}"; else -> m.unit }
            header += if (unit.isNotEmpty()) "${m.label} ($unit) [${m.key}]" else "${m.label} [${m.key}]"
        }
        sheets += Sheet(S_WORKOUTS, listOf(header) + workouts.map { w ->
            val v = Sports.fromJson(w.valuesJson)
            listOf<Any?>(w.id, w.date, w.sport, Sports.get(w.sport).label, w.label ?: "", w.note ?: "", w.source ?: "", w.externalId ?: "") +
                metricKeys.keys.map { k -> v[k] }
        })

        return sheets
    }

    data class ImportSummary(val plans: Int, val medicines: Int, val logs: Int, val weights: Int, val workouts: Int)

    suspend fun import(context: Context, uri: Uri): ImportSummary {
        val book = context.contentResolver.openInputStream(uri)?.use { Xlsx.read(it) } ?: error("Impossibile leggere il file")
        val existing = Repository.get(context).db.profile().profile()
        val snap = parseBook(book, existing)
        Repository.get(context).db.maintenance().replaceAll(snap.profile, snap.weights, snap.plans, snap.medicines, snap.logs, snap.workouts)
        return ImportSummary(snap.plans.size, snap.medicines.size, snap.logs.size, snap.weights.size, snap.workouts.size)
    }

    /** Converte le righe lette dal file in entità; la foto profilo esistente viene mantenuta. */
    fun parseBook(book: Map<String, List<List<String>>>, existingProfile: Profile?): Snapshot {
        if (S_PLANS !in book && S_WORKOUTS !in book && S_PROFILE !in book) error("Il file non sembra un backup di DailyDose")

        fun rows(name: String) = book[name]?.drop(1)?.filter { r -> r.any { it.isNotBlank() } } ?: emptyList()
        fun List<String>.s(i: Int) = getOrNull(i)?.trim().orEmpty()
        fun List<String>.d(i: Int) = s(i).replace(',', '.').toDoubleOrNull()
        fun List<String>.l(i: Int) = d(i)?.toLong()
        fun List<String>.b(i: Int) = s(i).lowercase().let { it == "sì" || it == "si" || it == "true" || it == "1" || it == "x" }

        var profile = existingProfile?.copy(name = "", targetWeight = null) ?: Profile()
        rows(S_PROFILE).forEach { r ->
            when (r.s(0)) {
                "Nome" -> profile = profile.copy(name = r.s(1))
                "Peso target (kg)" -> profile = profile.copy(targetWeight = r.d(1))
            }
        }
        val weights = rows(S_WEIGHT).mapNotNull { r ->
            val date = normDate(r.s(0)) ?: return@mapNotNull null
            WeightEntry(date = date, kg = r.d(1) ?: return@mapNotNull null)
        }
        val plans = rows(S_PLANS).mapNotNull { r ->
            TherapyPlan(
                id = r.l(0) ?: return@mapNotNull null,
                startDate = normDate(r.s(1)) ?: return@mapNotNull null,
                endDate = normDate(r.s(2)),
                doctor = r.s(3),
            )
        }
        val planIds = plans.map { it.id }.toSet()
        val meds = rows(S_MEDS).mapNotNull { r ->
            val planId = r.l(1)?.takeIf { it in planIds } ?: return@mapNotNull null
            Medicine(
                id = r.l(0) ?: return@mapNotNull null, planId = planId,
                name = r.s(2), dosage = r.s(3), type = r.s(4).ifBlank { "Altro" },
                daysMask = stringToDays(r.s(5)),
                morning = r.b(6), morningTime = r.s(7).ifBlank { Moment.MATTINO.defaultTime },
                afternoon = r.b(8), afternoonTime = r.s(9).ifBlank { Moment.POMERIGGIO.defaultTime },
                evening = r.b(10), eveningTime = r.s(11).ifBlank { Moment.SERA.defaultTime },
                fullStomach = when (r.s(12).lowercase()) { "sì", "si" -> true; "no" -> false; else -> null },
                alarmEnabled = r.s(13).isBlank() || r.b(13),
                sortOrder = r.l(14)?.toInt() ?: 0,
            )
        }
        val medIds = meds.map { it.id }.toSet()
        val logs = rows(S_LOGS).mapNotNull { r ->
            val medId = r.l(1)?.takeIf { it in medIds } ?: return@mapNotNull null
            DoseLog(
                medicineId = medId, date = normDate(r.s(0)) ?: return@mapNotNull null,
                moment = r.s(3).takeIf { m -> Moment.entries.any { it.name == m } } ?: return@mapNotNull null,
                status = if (r.s(4).equals("Presa", true)) DoseStatus.TAKEN.name else DoseStatus.SKIPPED.name,
                timestamp = parseStamp(r.s(5)) ?: System.currentTimeMillis(),
            )
        }
        val wsRows = book[S_WORKOUTS] ?: emptyList()
        val keyCols = wsRows.firstOrNull()?.mapIndexedNotNull { i, h ->
            Regex("\\[([a-z0-9_]+)]").find(h)?.groupValues?.get(1)?.let { it to i }
        } ?: emptyList()
        val wsHeader = wsRows.firstOrNull() ?: emptyList()
        val srcCol = wsHeader.indexOf(H_SOURCE)
        val extCol = wsHeader.indexOf(H_EXTERNAL)
        val workouts = rows(S_WORKOUTS).mapNotNull { r ->
            val values = keyCols.mapNotNull { (k, i) -> r.d(i)?.let { k to it } }.toMap()
            Workout(
                id = r.l(0) ?: 0, date = normDate(r.s(1)) ?: return@mapNotNull null,
                sport = r.s(2).ifBlank { return@mapNotNull null },
                valuesJson = Sports.toJson(values),
                label = r.s(4).ifBlank { null }, note = r.s(5).ifBlank { null },
                source = if (srcCol >= 0) r.s(srcCol).ifBlank { null } else null,
                externalId = if (extCol >= 0) r.s(extCol).ifBlank { null } else null,
            )
        }.let { list ->
            // Evita ID duplicati o mancanti
            val seen = mutableSetOf<Long>()
            val seenExt = mutableSetOf<String>()
            list.map { w -> if (w.id == 0L || !seen.add(w.id)) w.copy(id = 0) else w }
                .map { w -> if (w.externalId != null && !seenExt.add(w.externalId)) w.copy(externalId = null) else w }
        }

        return Snapshot(profile, weights, plans, meds, logs, workouts)
    }

    private fun daysToString(mask: Int) = buildString {
        for (i in 0..6) append(if ((mask shr i) and 1 == 1) DAYS[i] else '-')
    }

    private fun stringToDays(s: String): Int {
        if (s.isBlank()) return 0x7F
        var mask = 0
        s.take(7).forEachIndexed { i, c -> if (c != '-' && c != ' ') mask = mask or (1 shl i) }
        return mask
    }

    /** Accetta yyyy-MM-dd, dd/MM/yyyy oppure un numero seriale di Excel. */
    private fun normDate(s: String): String? {
        val t = s.trim()
        if (t.isEmpty()) return null
        runCatching { return LocalDate.parse(t).toString() }
        runCatching { return LocalDate.parse(t, itDate).toString() }
        t.toDoubleOrNull()?.let { serial ->
            if (serial > 20000 && serial < 80000) return LocalDate.of(1899, 12, 30).plusDays(serial.toLong()).toString()
        }
        return null
    }
}
