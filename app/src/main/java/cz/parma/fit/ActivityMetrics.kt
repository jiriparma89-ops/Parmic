package cz.parma.fit

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Read-only annotations on imported workouts. These values never increase the daily food budget.
internal data class ActivitySlice(val source:String, val start:Instant, val end:Instant, val value:Double)
internal data class ActivityValue(val total:Double, val partial:Boolean)
internal data class ActivityMetrics(val meters:ActivityValue?, val activeKcal:ActivityValue?, val ascent:ActivityValue?=null)

private class ActivitySeries(rows:List<ActivitySlice>) {
    private val bySource=rows.filter { it.start<it.end }.distinct().groupBy { it.source }
        .mapValues { (_, entries) -> entries.sortedBy { it.start } }

    fun during(session:WorkoutSession,allowZero:Boolean=false):ActivityValue? {
        val records=bySource[session.source] ?: return null
        // Never prorate an all-day value or sum a workout total with its individual segments.
        var cursor=session.start
        var gaps=false
        var total=0.0
        for (row in records) {
            if(row.start>=session.end) break
            if(row.end<=session.start) continue
            if(row.start<cursor || row.end>session.end || !row.value.isFinite() || row.value<0) return null
            if(row.start>cursor) gaps=true
            total+=row.value
            cursor=row.end
        }
        if((total<=0 && (!allowZero || cursor==session.start)) || !total.isFinite()) return null
        return ActivityValue(total,gaps || cursor<session.end)
    }
}

internal fun matchActivityMetrics(sessions:List<WorkoutSession>, distance:List<ActivitySlice>,
    energy:List<ActivitySlice>, now:Instant, elevation:List<ActivitySlice> = emptyList()):Map<WorkoutSession,ActivityMetrics> {
    val valid=sessions.filter { it.start<it.end && it.source.isNotBlank() }.distinct()
    val meters=ActivitySeries(distance)
    val kcal=ActivitySeries(energy)
    val gain=ActivitySeries(elevation)
    return valid.filter { s ->
        s.end<=now && valid.none { it!=s && it.source==s.source && it.start<s.end && s.start<it.end }
    }.associateWith { ActivityMetrics(meters.during(it),kcal.during(it),gain.during(it,true)) }
}

internal suspend fun readActivityMetrics(client:HealthConnectClient, granted:Set<String>,
    range:TimeRangeFilter, sessions:List<WorkoutSession>, includeEnergy:Boolean=true):Map<WorkoutSession,ActivityMetrics> {
    if(sessions.isEmpty()) return emptyMap()
    return withContext(Dispatchers.IO) {
        val distance=if(HealthPermission.getReadPermission(DistanceRecord::class) in granted) coachSource {
            healthPages { token ->
                val page=client.readRecords(ReadRecordsRequest(DistanceRecord::class,range,pageToken=token))
                page.records.map { ActivitySlice(it.metadata.dataOrigin.packageName,it.startTime,it.endTime,
                    it.distance.inMeters) } to page.pageToken
            }
        } else null
        val energy=if(includeEnergy && HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted) coachSource {
            healthPages { token ->
                val page=client.readRecords(ReadRecordsRequest(ActiveCaloriesBurnedRecord::class,range,pageToken=token))
                page.records.map { ActivitySlice(it.metadata.dataOrigin.packageName,it.startTime,it.endTime,
                    it.energy.inKilocalories) } to page.pageToken
            }
        } else null
        val elevation=if(HealthPermission.getReadPermission(ElevationGainedRecord::class) in granted) coachSource {
            healthPages { token ->
                val page=client.readRecords(ReadRecordsRequest(ElevationGainedRecord::class,range,pageToken=token))
                page.records.map { ActivitySlice(it.metadata.dataOrigin.packageName,it.startTime,it.endTime,
                    it.elevation.inMeters) } to page.pageToken
            }
        } else null
        matchActivityMetrics(sessions,distance.orEmpty(),energy.orEmpty(),Instant.now(),elevation.orEmpty())
    }
}

private fun ActivityValue.display(unit:String):String {
    val value=when {
        unit=="m" && total>=1000 -> String.format(Locale.forLanguageTag("cs-CZ"),"%.2f km",total/1000)
        total<1 -> "<1 $unit"
        else -> "${total.roundToInt()} $unit"
    }
    return if(partial) "$value (část záznamu)" else value
}

internal fun activityDetails(session:WorkoutSession, metrics:ActivityMetrics?, zone:ZoneId):String {
    val from=session.start.atZone(zone)
    val until=session.end.atZone(zone)
    val format=DateTimeFormatter.ofPattern("d. M. HH:mm")
    val endFormat=if(from.toLocalDate()==until.toLocalDate()) DateTimeFormatter.ofPattern("HH:mm") else format
    val sport=session.sportLabel()
    val source=if(session.source==GARMIN_ORIGIN) "Garmin Connect" else session.source.ifBlank { "neznámý zdroj" }
    val duration=if(session.minutes>0) "${session.minutes} min" else "<1 min"
    return "${from.format(format)}–${until.format(endFormat)} • $sport • $duration\n" +
        "$source • synchronizovaný záznam\n" +
        "Vzdálenost ${metrics?.meters?.display("m") ?: "–"} • aktivní výdej (odhad) ${metrics?.activeKcal?.display("kcal") ?: "–"}"
}

internal fun WorkoutSession.sportLabel()=when(type) {
        Session.EXERCISE_TYPE_BIKING -> "Venkovní cyklistika"
        Session.EXERCISE_TYPE_ROWING -> "Veslování"
        Session.EXERCISE_TYPE_ROWING_MACHINE -> "Veslovací trenažér"
        Session.EXERCISE_TYPE_SOCCER -> "Fotbal"
        Session.EXERCISE_TYPE_TENNIS -> "Tenis"
        Session.EXERCISE_TYPE_YOGA -> "Jóga"
        Session.EXERCISE_TYPE_STRETCHING -> "Protahování"
        Session.EXERCISE_TYPE_OTHER_WORKOUT -> "Jiná aktivita"
        else -> label
    }
