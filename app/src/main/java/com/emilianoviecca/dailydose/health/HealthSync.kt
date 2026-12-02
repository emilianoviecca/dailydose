package com.emilianoviecca.dailydose.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.aggregate.AggregateMetric
import com.emilianoviecca.dailydose.data.Repository
import com.emilianoviecca.dailydose.data.Sports
import com.emilianoviecca.dailydose.data.WeightEntry
import com.emilianoviecca.dailydose.data.Workout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

enum class SyncMode { MANUAL, AUTO }

data class SyncState(
    val running: Boolean = false,
    val lastSync: Long = 0,
    val lastMessage: String? = null,
)

/**
 * Importazione da Health Connect: allenamenti (sessioni di esercizio con distanza, calorie,
 * frequenza cardiaca, dislivello, passi) e peso. I dati restano sul telefono: si legge e basta.
 */
object HealthSync {
    const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
    private const val PREFS = "health_connect"
    private const val K_MODE = "mode"
    private const val K_LAST = "last_sync"
    private const val K_MSG = "last_message"
    private const val K_IGNORED = "ignored_ids"
    private const val AUTO_MIN_INTERVAL_MS = 15 * 60 * 1000L

    val PERM_EXERCISE = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    val PERM_WEIGHT = HealthPermission.getReadPermission(WeightRecord::class)
    private val PERM_DISTANCE = HealthPermission.getReadPermission(DistanceRecord::class)
    private val PERM_ACTIVE_KCAL = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
    private val PERM_TOTAL_KCAL = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
    private val PERM_HR = HealthPermission.getReadPermission(HeartRateRecord::class)
    private val PERM_ELEVATION = HealthPermission.getReadPermission(ElevationGainedRecord::class)
    private val PERM_STEPS = HealthPermission.getReadPermission(StepsRecord::class)
    const val PERM_HISTORY = "android.permission.health.READ_HEALTH_DATA_HISTORY"

    /** Permessi richiesti all'utente (sola lettura). */
    val permissions: Set<String> = setOf(
        PERM_EXERCISE, PERM_WEIGHT, PERM_DISTANCE, PERM_ACTIVE_KCAL, PERM_TOTAL_KCAL,
        PERM_HR, PERM_ELEVATION, PERM_STEPS, PERM_HISTORY,
    )

    private val _state = MutableStateFlow(SyncState())
    val state: StateFlow<SyncState> = _state.asStateFlow()
    private val mutex = Mutex()

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        val p = prefs(context)
        _state.value = _state.value.copy(lastSync = p.getLong(K_LAST, 0), lastMessage = p.getString(K_MSG, null))
    }

    fun mode(context: Context): SyncMode =
        runCatching { SyncMode.valueOf(prefs(context).getString(K_MODE, SyncMode.MANUAL.name)!!) }.getOrDefault(SyncMode.MANUAL)

    fun setMode(context: Context, mode: SyncMode) {
        prefs(context).edit().putString(K_MODE, mode.name).apply()
    }

    /** SDK_AVAILABLE, SDK_UNAVAILABLE o SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED. */
    fun sdkStatus(context: Context): Int = HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)

    fun isAvailable(context: Context) = sdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun grantedPermissions(context: Context): Set<String> =
        if (!isAvailable(context)) emptySet()
        else runCatching { HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    suspend fun hasAccess(context: Context): Boolean {
        val g = grantedPermissions(context)
        return PERM_EXERCISE in g || PERM_WEIGHT in g
    }

    /** Intent per installare o aggiornare Health Connect dal Play Store. */
    fun installIntent(): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PROVIDER_PACKAGE&url=healthconnect%3A%2F%2Fonboarding"))
            .setPackage("com.android.vending")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun settingsIntent(): Intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Un allenamento importato e poi cancellato dall'utente non viene più reimportato. */
    fun ignore(context: Context, externalId: String) {
        val p = prefs(context)
        val set = p.getStringSet(K_IGNORED, emptySet())!!.toMutableSet().apply { add(externalId) }
        p.edit().putStringSet(K_IGNORED, set).apply()
    }

    /** Sincronizzazione automatica (all'apertura dell'app), al massimo ogni 15 minuti. */
    suspend fun autoSyncIfDue(context: Context) {
        if (mode(context) != SyncMode.AUTO) return
        val last = prefs(context).getLong(K_LAST, 0)
        if (System.currentTimeMillis() - last < AUTO_MIN_INTERVAL_MS) return
        if (!hasAccess(context)) return
        sync(context)
    }

    data class Result(val workouts: Int, val weights: Int, val error: String? = null)

    suspend fun sync(context: Context): Result = withContext(Dispatchers.IO) {
        if (!mutex.tryLock()) return@withContext Result(0, 0, "Sincronizzazione già in corso")
        try {
            _state.value = _state.value.copy(running = true)
            val r = runCatching { doSync(context) }.getOrElse { e ->
                Result(0, 0, when (e) {
                    is SecurityException -> "Permessi di Health Connect non concessi"
                    else -> "Errore durante la lettura: ${e.message ?: e.javaClass.simpleName}"
                })
            }
            val now = System.currentTimeMillis()
            val msg = r.error ?: when {
                r.workouts == 0 && r.weights == 0 -> "Nessun dato nuovo"
                else -> buildList {
                    if (r.workouts > 0) add("${r.workouts} ${if (r.workouts == 1) "allenamento" else "allenamenti"}")
                    if (r.weights > 0) add("${r.weights} ${if (r.weights == 1) "pesata" else "pesate"}")
                }.joinToString(" e ") + if (r.workouts + r.weights == 1) " importato" else " importati"
            }
            val p = prefs(context).edit().putString(K_MSG, msg)
            if (r.error == null) p.putLong(K_LAST, now)
            p.apply()
            _state.value = SyncState(running = false, lastSync = if (r.error == null) now else _state.value.lastSync, lastMessage = msg)
            r
        } finally {
            _state.value = _state.value.copy(running = false)
            mutex.unlock()
        }
    }

    private suspend fun doSync(context: Context): Result {
        if (!isAvailable(context)) return Result(0, 0, "Health Connect non è disponibile su questo telefono")
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        if (PERM_EXERCISE !in granted && PERM_WEIGHT !in granted) return Result(0, 0, "Permessi di Health Connect non concessi")

        val db = Repository.get(context).db
        val last = prefs(context).getLong(K_LAST, 0)
        val now = Instant.now()
        // Prima volta: ultimo anno (Health Connect limita a 30 giorni se manca il permesso per lo storico).
        // Poi: dall'ultima sincronizzazione con 14 giorni di margine per i dati arrivati in ritardo.
        val from = if (last == 0L) now.minus(Duration.ofDays(365)) else Instant.ofEpochMilli(last).minus(Duration.ofDays(14))
        val range = TimeRangeFilter.between(from, now)
        val zone = ZoneId.systemDefault()

        var newWorkouts = 0
        if (PERM_EXERCISE in granted) {
            val known = db.workouts().externalIds().toHashSet()
            val ignored = prefs(context).getStringSet(K_IGNORED, emptySet())!!
            val metrics = buildSet<AggregateMetric<*>> {
                if (PERM_DISTANCE in granted) add(DistanceRecord.DISTANCE_TOTAL)
                if (PERM_ACTIVE_KCAL in granted) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
                if (PERM_TOTAL_KCAL in granted) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
                if (PERM_HR in granted) add(HeartRateRecord.BPM_AVG)
                if (PERM_ELEVATION in granted) add(ElevationGainedRecord.ELEVATION_GAINED_TOTAL)
                if (PERM_STEPS in granted) add(StepsRecord.COUNT_TOTAL)
            }
            var pageToken: String? = null
            do {
                val resp = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range, pageToken = pageToken))
                for (s in resp.records) {
                    val id = s.metadata.id
                    if (id.isBlank() || id in known || id in ignored) continue
                    if (!s.endTime.isAfter(s.startTime)) continue
                    val agg = if (metrics.isEmpty()) null else runCatching {
                        client.aggregate(AggregateRequest(metrics, TimeRangeFilter.between(s.startTime, s.endTime)))
                    }.getOrNull()
                    val sportKey = sportFor(s.exerciseType)
                    val kcal = agg?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories
                        ?: agg?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)?.inKilocalories
                    val values = buildValues(
                        sportKey,
                        durationSec = Duration.between(s.startTime, s.endTime).seconds.toDouble(),
                        distanceM = agg?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters,
                        kcal = kcal,
                        hrAvg = agg?.get(HeartRateRecord.BPM_AVG)?.toDouble(),
                        elevationM = agg?.get(ElevationGainedRecord.ELEVATION_GAINED_TOTAL)?.inMeters,
                        steps = agg?.get(StepsRecord.COUNT_TOTAL)?.toDouble(),
                    )
                    val start = s.startTime.atZone(s.startZoneOffset ?: zone.rules.getOffset(s.startTime))
                    val label = if (sportKey == "ALTRO") s.title?.takeIf { it.isNotBlank() } ?: otherLabel(s.exerciseType) else null
                    val note = s.title?.takeIf { it.isNotBlank() && sportKey != "ALTRO" }
                    val inserted = db.workouts().insertIgnore(
                        Workout(
                            date = start.toLocalDate().toString(),
                            sport = sportKey,
                            valuesJson = Sports.toJson(values),
                            label = label,
                            note = note,
                            createdAt = s.startTime.toEpochMilli(),
                            externalId = id,
                            source = appName(context, s.metadata.dataOrigin.packageName),
                        )
                    )
                    if (inserted != -1L) { newWorkouts++; known += id }
                }
                pageToken = resp.pageToken
            } while (!pageToken.isNullOrEmpty())
        }

        var newWeights = 0
        if (PERM_WEIGHT in granted) {
            val existing = db.profile().weightDates().toHashSet()
            val byDate = mutableMapOf<String, WeightRecord>()
            var pageToken: String? = null
            do {
                val resp = client.readRecords(ReadRecordsRequest(WeightRecord::class, range, pageToken = pageToken))
                for (w in resp.records) {
                    val d = w.time.atZone(w.zoneOffset ?: zone.rules.getOffset(w.time)).toLocalDate().toString()
                    val cur = byDate[d]
                    if (cur == null || w.time.isAfter(cur.time)) byDate[d] = w
                }
                pageToken = resp.pageToken
            } while (!pageToken.isNullOrEmpty())
            // Il peso inserito a mano ha la precedenza: si importano solo i giorni senza pesata.
            for ((d, w) in byDate) {
                if (d in existing) continue
                val kg = (w.weight.inKilograms * 10).roundToInt() / 10.0
                if (kg <= 0) continue
                db.profile().putWeight(WeightEntry(date = d, kg = kg))
                newWeights++
            }
        }
        return Result(newWorkouts, newWeights)
    }

    @Suppress("DEPRECATION")
    private fun appName(context: Context, pkg: String): String = KNOWN_APPS[pkg] ?: runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private val KNOWN_APPS = mapOf(
        "com.google.android.apps.fitness" to "Google Fit",
        "com.sec.android.app.shealth" to "Samsung Health",
        "com.strava" to "Strava",
        "com.garmin.android.apps.connectmobile" to "Garmin Connect",
        "com.fitbit.FitbitMobile" to "Fitbit",
        "com.google.android.apps.healthdata" to "Health Connect",
    )

    // ------------------------------------------------------------ mappature (pure, testate)

    fun sportFor(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "CORSA"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "CICLISMO"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "CAMMINATA"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "TREKKING"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "NUOTO"
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING, ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "VOGATORE"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "PALESTRA"
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> "CALISTHENICS"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP -> "HIIT"
        ExerciseSessionRecord.EXERCISE_TYPE_SOCCER -> "CALCIO"
        ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> "BASKET"
        ExerciseSessionRecord.EXERCISE_TYPE_TENNIS, ExerciseSessionRecord.EXERCISE_TYPE_SQUASH,
        ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON, ExerciseSessionRecord.EXERCISE_TYPE_RACQUETBALL,
        ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS -> "TENNIS"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA, ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> "YOGA"
        ExerciseSessionRecord.EXERCISE_TYPE_BOXING, ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS -> "BOXE"
        else -> "ALTRO"
    }

    private fun otherLabel(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Ellittica"
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING, ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> "Scale"
        ExerciseSessionRecord.EXERCISE_TYPE_SKIING -> "Sci"
        ExerciseSessionRecord.EXERCISE_TYPE_SNOWBOARDING -> "Snowboard"
        ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> "Ballo"
        ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING -> "Arrampicata"
        ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL -> "Pallavolo"
        ExerciseSessionRecord.EXERCISE_TYPE_GOLF -> "Golf"
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> "Stretching"
        else -> "Attività"
    }

    /** Converte i dati di una sessione nei campi dello sport di DailyDose (solo quelli previsti). */
    fun buildValues(
        sportKey: String, durationSec: Double, distanceM: Double?, kcal: Double?,
        hrAvg: Double?, elevationM: Double?, steps: Double?,
    ): Map<String, Double> {
        val sport = Sports.get(sportKey)
        val keys = sport.metrics.map { it.key }.toSet()
        val v = mutableMapOf<String, Double>()
        if ("time_s" in keys) v["time_s"] = durationSec
        else if ("duration_min" in keys) v["duration_min"] = (durationSec / 60.0).roundToInt().toDouble()
        distanceM?.takeIf { it > 0 }?.let { d ->
            when {
                "distance_m" in keys -> v["distance_m"] = d.roundToInt().toDouble()
                "distance_km" in keys -> v["distance_km"] = (d / 10.0).roundToInt() / 100.0
            }
        }
        kcal?.takeIf { it > 0 && "kcal" in keys }?.let { v["kcal"] = it.roundToInt().toDouble() }
        hrAvg?.takeIf { it > 0 && "hr_avg" in keys }?.let { v["hr_avg"] = it.roundToInt().toDouble() }
        elevationM?.takeIf { it > 0 && "elevation_m" in keys }?.let { v["elevation_m"] = it.roundToInt().toDouble() }
        steps?.takeIf { it > 0 && "steps" in keys }?.let { v["steps"] = it }
        return Sports.complete(sport, v)
    }
}
