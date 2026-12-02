package com.emilianoviecca.dailydose.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalDate

/** Piano terapeutico. Date in formato ISO yyyy-MM-dd. */
@Entity(tableName = "plans")
data class TherapyPlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startDate: String,
    val endDate: String? = null,
    val doctor: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun isActiveOn(date: LocalDate): Boolean {
        val s = LocalDate.parse(startDate)
        val e = endDate?.let { LocalDate.parse(it) }
        return !date.isBefore(s) && (e == null || !date.isAfter(e))
    }
}

enum class Moment(val label: String, val defaultTime: String) {
    MATTINO("Mattino", "08:00"),
    POMERIGGIO("Pomeriggio", "14:00"),
    SERA("Sera", "20:00");
}

val MEDICINE_TYPES = listOf(
    "Compressa", "Capsula", "Bustina", "Polvere (scoop)", "Sciroppo", "Gocce",
    "Fiala", "Iniezione", "Crema / Pomata", "Spray", "Cerotto", "Altro"
)

@Entity(
    tableName = "medicines",
    foreignKeys = [ForeignKey(
        entity = TherapyPlan::class, parentColumns = ["id"], childColumns = ["planId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("planId")]
)
data class Medicine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val name: String,
    val dosage: String,
    val type: String,
    /** bit 0 = lunedì ... bit 6 = domenica */
    val daysMask: Int = 0x7F,
    val morning: Boolean = false,
    val afternoon: Boolean = false,
    val evening: Boolean = false,
    /** true = Sì, false = No, null = non indicato */
    val fullStomach: Boolean? = null,
    val morningTime: String = Moment.MATTINO.defaultTime,
    val afternoonTime: String = Moment.POMERIGGIO.defaultTime,
    val eveningTime: String = Moment.SERA.defaultTime,
    val alarmEnabled: Boolean = true,
    val sortOrder: Int = 0,
) {
    fun takesOn(day: DayOfWeek): Boolean = (daysMask shr (day.value - 1)) and 1 == 1

    fun moments(): List<Moment> = buildList {
        if (morning) add(Moment.MATTINO)
        if (afternoon) add(Moment.POMERIGGIO)
        if (evening) add(Moment.SERA)
    }

    fun timeFor(m: Moment): String = when (m) {
        Moment.MATTINO -> morningTime
        Moment.POMERIGGIO -> afternoonTime
        Moment.SERA -> eveningTime
    }
}

enum class DoseStatus { TAKEN, SKIPPED }

@Entity(
    tableName = "dose_logs",
    foreignKeys = [ForeignKey(
        entity = Medicine::class, parentColumns = ["id"], childColumns = ["medicineId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["medicineId", "date", "moment"], unique = true)]
)
data class DoseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val date: String,
    val moment: String,
    val status: String,
    val timestamp: Long = System.currentTimeMillis(),
)

/** Profilo utente: riga unica con id = 1. */
@Entity(tableName = "profile")
data class Profile(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val photoPath: String? = null,
    val targetWeight: Double? = null,
)

@Entity(tableName = "weights", indices = [Index(value = ["date"], unique = true)])
data class WeightEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val kg: Double,
)

/** Allenamento: i valori delle metriche sono salvati come JSON {chiave: numero}. */
@Entity(tableName = "workouts", indices = [Index("sport"), Index("date"), Index(value = ["externalId"], unique = true)])
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val sport: String,
    val valuesJson: String = "{}",
    /** Testo libero legato allo sport (es. esercizio in palestra). */
    val label: String? = null,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** ID del record in Health Connect (null se inserito a mano): evita doppie importazioni. */
    val externalId: String? = null,
    /** Nome dell'app di origine (es. "Strava") per i dati importati. */
    val source: String? = null,
)
