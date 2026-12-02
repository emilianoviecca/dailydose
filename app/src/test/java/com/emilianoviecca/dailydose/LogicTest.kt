package com.emilianoviecca.dailydose

import com.emilianoviecca.dailydose.data.Backup
import com.emilianoviecca.dailydose.data.DoseLog
import com.emilianoviecca.dailydose.data.DoseStatus
import com.emilianoviecca.dailydose.data.Medicine
import com.emilianoviecca.dailydose.data.Moment
import com.emilianoviecca.dailydose.data.Profile
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.Sports
import com.emilianoviecca.dailydose.data.TherapyPlan
import com.emilianoviecca.dailydose.data.WeightEntry
import com.emilianoviecca.dailydose.data.Workout
import com.emilianoviecca.dailydose.data.Xlsx
import com.emilianoviecca.dailydose.data.WorkoutStats
import com.emilianoviecca.dailydose.update.Updater
import com.emilianoviecca.dailydose.health.HealthSync
import androidx.health.connect.client.records.ExerciseSessionRecord
import com.emilianoviecca.dailydose.ui.screens.partKey
import com.emilianoviecca.dailydose.ui.screens.readDuration
import com.emilianoviecca.dailydose.ui.screens.splitDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

class LogicTest {

    // ---------------------------------------------------------------- sport

    @Test fun running_pace_from_distance_and_time() {
        val corsa = Sports.get("CORSA")
        val v = Sports.complete(corsa, mapOf("distance_m" to 10000.0, "time_s" to 3000.0))
        assertEquals(300.0, v.getValue("pace_km"), 0.001) // 5:00 /km
        assertEquals("5:00 /km", Sports.format(corsa.metric("pace_km")!!, v.getValue("pace_km")))
    }

    @Test fun running_time_from_pace_and_distance() {
        val v = Sports.complete(Sports.get("CORSA"), mapOf("distance_m" to 5000.0, "pace_km" to 330.0))
        assertEquals(1650.0, v.getValue("time_s"), 0.001)
        assertEquals("27:30", Sports.formatDuration(v.getValue("time_s")))
    }

    @Test fun running_distance_from_time_and_pace() {
        val v = Sports.complete(Sports.get("CORSA"), mapOf("time_s" to 3600.0, "pace_km" to 360.0))
        assertEquals(10000.0, v.getValue("distance_m"), 0.001)
    }

    @Test fun cycling_speed() {
        val v = Sports.complete(Sports.get("CICLISMO"), mapOf("distance_km" to 60.0, "time_s" to 7200.0))
        assertEquals(30.0, v.getValue("speed_kmh"), 0.001)
    }

    @Test fun swim_pace_per_100() {
        val v = Sports.complete(Sports.get("NUOTO"), mapOf("distance_m" to 1500.0, "time_s" to 1800.0))
        assertEquals(120.0, v.getValue("pace_100m"), 0.001)
    }

    @Test fun gym_one_rep_max_and_volume() {
        val v = Sports.complete(Sports.get("PALESTRA"), mapOf("weight_kg" to 100.0, "reps" to 6.0, "sets" to 4.0))
        assertEquals(120.0, v.getValue("one_rm"), 0.001)
        assertEquals(2400.0, v.getValue("volume_kg"), 0.001)
    }

    @Test fun duration_parsing() {
        assertEquals(3930.0, Sports.parseDuration("1:05:30")!!, 0.001)
        assertEquals(1510.0, Sports.parseDuration("25:10")!!, 0.001)
        assertEquals(1500.0, Sports.parseDuration("25")!!, 0.001)
        assertNull(Sports.parseDuration("abc"))
        assertNull(Sports.parseDuration(""))
        assertEquals(12.5, Sports.parseNumber("12,5")!!, 0.001)
    }

    @Test fun all_sports_have_unique_keys_and_metrics() {
        assertEquals(Sports.all.size, Sports.all.map { it.key }.toSet().size)
        Sports.all.forEach { s ->
            assertTrue(s.metrics.isNotEmpty())
            assertEquals(s.metrics.size, s.metrics.map { it.key }.toSet().size)
            s.triad?.let { t ->
                assertTrue(s.metric(t.distanceKey) != null && s.metric(t.timeKey) != null && s.metric(t.rateKey) != null)
            }
        }
    }

    // ---------------------------------------------------------------- pianificazione

    private val plan = TherapyPlan(id = 1, startDate = "2026-12-01", endDate = "2026-12-31", doctor = "Dr. Rossi")
    private val med = Medicine(
        id = 10, planId = 1, name = "Magnesio", dosage = "1 bustina", type = "Bustina",
        daysMask = 0b0011111, // lun-ven
        morning = true, evening = true, morningTime = "07:30", eveningTime = "21:00",
    )

    @Test fun slots_on_weekday_and_weekend() {
        val wed = LocalDate.of(2026, 12, 2) // mercoledì
        val slots = Repository.buildSlots(wed, listOf(plan), listOf(med), emptyList())
        assertEquals(2, slots.size)
        assertEquals(LocalTime.of(7, 30), slots[0].time)
        assertEquals(Moment.SERA, slots[1].moment)
        val sat = LocalDate.of(2026, 12, 5)
        assertTrue(Repository.buildSlots(sat, listOf(plan), listOf(med), emptyList()).isEmpty())
    }

    @Test fun slots_respect_plan_dates_and_logs() {
        val before = LocalDate.of(2026, 11, 30)
        assertTrue(Repository.buildSlots(before, listOf(plan), listOf(med), emptyList()).isEmpty())
        val after = LocalDate.of(2027, 1, 4)
        assertTrue(Repository.buildSlots(after, listOf(plan), listOf(med), emptyList()).isEmpty())
        val d = LocalDate.of(2026, 12, 2)
        val logs = listOf(DoseLog(medicineId = 10, date = d.toString(), moment = "MATTINO", status = DoseStatus.TAKEN.name))
        val slots = Repository.buildSlots(d, listOf(plan), listOf(med), logs)
        assertEquals(DoseStatus.TAKEN, slots[0].status)
        assertNull(slots[1].status)
    }

    // ---------------------------------------------------------------- aggiornamenti

    @Test fun version_comparison() {
        assertTrue(Updater.isNewer("1.0.1", "1.0.0"))
        assertTrue(Updater.isNewer("1.10.0", "1.9.9"))
        assertTrue(Updater.isNewer("2.0", "1.9.9"))
        assertFalse(Updater.isNewer("1.0.0", "1.0.0"))
        assertFalse(Updater.isNewer("0.9.0", "1.0.0"))
    }

    // ---------------------------------------------------------------- backup Excel

    @Test fun backup_roundtrip() {
        val snap = Backup.Snapshot(
            profile = Profile(name = "Alex & Co. <test>", targetWeight = 72.5, photoPath = null),
            weights = listOf(WeightEntry(1, "2026-11-30", 74.8), WeightEntry(2, "2026-12-02", 74.5)),
            plans = listOf(plan, TherapyPlan(id = 2, startDate = "2026-10-01", endDate = null, doctor = "Dott.ssa Bianchi")),
            medicines = listOf(
                med,
                Medicine(id = 11, planId = 2, name = "Creatina", dosage = "1 scoop (5g)", type = "Polvere (scoop)",
                    afternoon = true, afternoonTime = "18:15", fullStomach = false, alarmEnabled = false, sortOrder = 0),
            ),
            logs = listOf(
                DoseLog(medicineId = 10, date = "2026-12-01", moment = "MATTINO", status = "TAKEN", timestamp = 1764565200000),
                DoseLog(medicineId = 11, date = "2026-12-01", moment = "POMERIGGIO", status = "SKIPPED", timestamp = 1764565300000),
            ),
            workouts = listOf(
                Workout(id = 5, date = "2026-12-01", sport = "CORSA", valuesJson = Sports.toJson(mapOf("distance_m" to 10000.0, "time_s" to 3000.0, "pace_km" to 300.0)), note = "Lungo, \"facile\""),
                Workout(id = 6, date = "2026-12-02", sport = "PALESTRA", valuesJson = Sports.toJson(mapOf("weight_kg" to 80.5, "reps" to 8.0, "sets" to 3.0)), label = "Panca piana"),
                Workout(id = 7, date = "2026-12-02", sport = "CICLISMO", valuesJson = Sports.toJson(mapOf("distance_km" to 42.3, "time_s" to 5400.0, "kcal" to 950.0, "hr_avg" to 141.0)),
                    externalId = "hc-abc-123", source = "Strava"),
            ),
        )
        val out = ByteArrayOutputStream()
        Xlsx.write(out, Backup.buildSheets(snap))
        val bytes = out.toByteArray()

        // copia per l'ispezione manuale in CI
        File("build/test-sample").mkdirs()
        File("build/test-sample/DailyDose_test.xlsx").writeBytes(bytes)

        val book = Xlsx.read(ByteArrayInputStream(bytes))
        val back = Backup.parseBook(book, Profile(photoPath = "/data/foto.jpg"))

        assertEquals("Alex & Co. <test>", back.profile?.name)
        assertEquals(72.5, back.profile?.targetWeight!!, 0.0001)
        assertEquals("/data/foto.jpg", back.profile?.photoPath)
        assertEquals(snap.weights.map { it.date to it.kg }, back.weights.map { it.date to it.kg })
        assertEquals(snap.plans.sortedBy { it.id }.map { it.copy(createdAt = 0) }, back.plans.sortedBy { it.id }.map { it.copy(createdAt = 0) })
        assertEquals(snap.medicines.sortedBy { it.id }, back.medicines.sortedBy { it.id })
        assertEquals(snap.logs.map { it.copy(id = 0) }.toSet(), back.logs.map { it.copy(id = 0) }.toSet())
        assertEquals(3, back.workouts.size)
        val ride = back.workouts.first { it.sport == "CICLISMO" }
        assertEquals("hc-abc-123", ride.externalId)
        assertEquals("Strava", ride.source)
        assertEquals(950.0, Sports.fromJson(ride.valuesJson).getValue("kcal"), 0.001)
        val run = back.workouts.first { it.sport == "CORSA" }
        assertEquals(300.0, Sports.fromJson(run.valuesJson).getValue("pace_km"), 0.0001)
        assertEquals("Lungo, \"facile\"", run.note)
        val gym = back.workouts.first { it.sport == "PALESTRA" }
        assertEquals("Panca piana", gym.label)
        assertEquals(80.5, Sports.fromJson(gym.valuesJson).getValue("weight_kg"), 0.0001)
    }

    /** Backup aperto e risalvato con un programma di fogli di calcolo (stringhe condivise, stili propri). */
    @Test fun import_file_resaved_by_spreadsheet_app() {
        val stream = javaClass.classLoader!!.getResourceAsStream("resaved_by_calc.xlsx")
        val back = Backup.parseBook(Xlsx.read(stream), null)
        assertEquals("Alex & Co. <test>", back.profile?.name)
        assertEquals(2, back.plans.size)
        assertEquals(2, back.medicines.size)
        val magnesio = back.medicines.first { it.id == 10L }
        assertEquals(0b0011111, magnesio.daysMask)
        assertEquals("21:00", magnesio.eveningTime)
        assertTrue(magnesio.morning && magnesio.evening && !magnesio.afternoon)
        val creatina = back.medicines.first { it.id == 11L }
        assertEquals(false, creatina.fullStomach)
        assertFalse(creatina.alarmEnabled)
        assertEquals(2, back.logs.size)
        assertEquals(1764565200000, back.logs.first { it.medicineId == 10L }.timestamp)
        assertEquals(2, back.workouts.size)
        assertEquals(10000.0, Sports.fromJson(back.workouts.first { it.sport == "CORSA" }.valuesJson).getValue("distance_m"), 0.001)
    }

    // ---------------------------------------------------------------- campi Ore / Minuti / Secondi

    @Test fun duration_fields_hms() {
        val time = Sports.get("CORSA").metric("time_s")!!
        fun f(h: String, m: String, s: String) = mapOf(partKey("time_s", "h") to h, partKey("time_s", "m") to m, partKey("time_s", "s") to s)
        assertEquals(3930.0, readDuration(time, f("1", "5", "30"))!!, 0.001)
        assertEquals(1510.0, readDuration(time, f("", "25", "10"))!!, 0.001)   // ore vuote = 0
        assertEquals(1500.0, readDuration(time, f("", "25", ""))!!, 0.001)     // secondi vuoti = 0
        assertNull(readDuration(time, f("", "", "")))                          // tutto vuoto
        assertTrue(readDuration(time, f("0", "61", "0"))!!.isNaN())            // minuti >= 60
        assertTrue(readDuration(time, f("0", "10", "75"))!!.isNaN())           // secondi >= 60
        assertTrue(readDuration(time, f("0", "0", "0"))!!.isNaN())             // zero
        assertEquals(listOf("h" to "1", "m" to "5", "s" to "30"), splitDuration(time, 3930.0))
    }

    @Test fun pace_fields_minutes_seconds() {
        val pace = Sports.get("CORSA").metric("pace_km")!!
        fun f(m: String, s: String) = mapOf(partKey("pace_km", "m") to m, partKey("pace_km", "s") to s)
        assertEquals(312.0, readDuration(pace, f("5", "12"))!!, 0.001)
        assertEquals(75.0, readDuration(pace, f("1", "15"))!!, 0.001)
        assertEquals(330.5, readDuration(Sports.get("CORSA").metric("pace_km")!!, f("5", "30,5"))!!, 0.001)
        assertEquals(listOf("m" to "5", "s" to "30,5"), splitDuration(pace, 330.5))
        // una corsa di oltre un'ora resta valida anche come minuti sul ritmo (es. 65:00 /km camminata lenta)
        assertEquals(3900.0, readDuration(pace, f("65", "0"))!!, 0.001)
    }

    // ---------------------------------------------------------------- Health Connect

    @Test fun health_connect_sport_mapping() {
        assertEquals("CORSA", HealthSync.sportFor(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING))
        assertEquals("CORSA", HealthSync.sportFor(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL))
        assertEquals("CICLISMO", HealthSync.sportFor(ExerciseSessionRecord.EXERCISE_TYPE_BIKING))
        assertEquals("NUOTO", HealthSync.sportFor(ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL))
        assertEquals("PALESTRA", HealthSync.sportFor(ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING))
        assertEquals("TENNIS", HealthSync.sportFor(ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON))
        assertEquals("ALTRO", HealthSync.sportFor(ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL))
    }

    @Test fun health_connect_values_running() {
        val v = HealthSync.buildValues("CORSA", durationSec = 3000.0, distanceM = 10012.4, kcal = 712.6, hrAvg = 152.0, elevationM = 48.7, steps = 8800.0)
        assertEquals(3000.0, v.getValue("time_s"), 0.001)
        assertEquals(10012.0, v.getValue("distance_m"), 0.001)
        assertEquals(713.0, v.getValue("kcal"), 0.001)
        assertEquals(152.0, v.getValue("hr_avg"), 0.001)
        assertEquals(49.0, v.getValue("elevation_m"), 0.001)
        assertTrue("steps" !in v)                                   // la corsa non ha il campo passi
        assertEquals(3000.0 / 10.012, v.getValue("pace_km"), 0.01)  // passo calcolato
    }

    @Test fun health_connect_values_minutes_and_km() {
        val yoga = HealthSync.buildValues("YOGA", durationSec = 3540.0, distanceM = null, kcal = 180.0, hrAvg = null, elevationM = null, steps = null)
        assertEquals(59.0, yoga.getValue("duration_min"), 0.001)
        assertEquals(180.0, yoga.getValue("kcal"), 0.001)
        val ride = HealthSync.buildValues("CICLISMO", durationSec = 7200.0, distanceM = 60123.0, kcal = null, hrAvg = null, elevationM = null, steps = null)
        assertEquals(60.12, ride.getValue("distance_km"), 0.001)
        assertEquals(30.06, ride.getValue("speed_kmh"), 0.01)
    }

    @Test fun every_imported_sport_accepts_calories_and_duration() {
        Sports.all.forEach { s ->
            val keys = s.metrics.map { it.key }
            assertTrue("${s.key} senza calorie", "kcal" in keys)
            assertTrue("${s.key} senza durata", "time_s" in keys || "duration_min" in keys)
        }
    }

    // ---------------------------------------------------------------- riepiloghi per sport

    @Test fun summary_running_weighted_pace() {
        val corsa = Sports.get("CORSA")
        fun w(id: Long, date: String, m: Double, sec: Double) = Workout(id = id, date = date, sport = "CORSA",
            valuesJson = Sports.toJson(Sports.complete(corsa, mapOf("distance_m" to m, "time_s" to sec))))
        // 10 km in 50:00 (5:00/km) + 5 km in 30:00 (6:00/km) -> 15 km in 80:00 = 5:20/km (non 5:30)
        val s = WorkoutStats.summarize(corsa, listOf(w(1, "2026-11-02", 10000.0, 3000.0), w(2, "2026-11-20", 5000.0, 1800.0)))
        assertEquals(2, s.count)
        assertEquals(LocalDate.of(2026, 11, 20), s.last)
        assertEquals(320.0, s.averages.getValue("pace_km"), 0.001)
        assertEquals(7500.0, s.averages.getValue("distance_m"), 0.001)
        assertEquals(15.0, WorkoutStats.totalKm(corsa, s)!!, 0.001)
        assertEquals(listOf("pace_km", "distance_m", "time_s"), WorkoutStats.displayMetrics(corsa, s).map { it.key })
    }

    @Test fun summary_skips_missing_values() {
        val yoga = Sports.get("YOGA")
        val ws = listOf(
            Workout(id = 1, date = "2026-12-01", sport = "YOGA", valuesJson = Sports.toJson(mapOf("duration_min" to 60.0))),
            Workout(id = 2, date = "2026-12-02", sport = "YOGA", valuesJson = Sports.toJson(mapOf("duration_min" to 30.0, "kcal" to 150.0))),
        )
        val s = WorkoutStats.summarize(yoga, ws)
        assertEquals(45.0, s.averages.getValue("duration_min"), 0.001)
        assertEquals(150.0, s.averages.getValue("kcal"), 0.001)   // media solo sulle sessioni che hanno il valore
        assertNull(WorkoutStats.totalKm(yoga, s))
    }
}
