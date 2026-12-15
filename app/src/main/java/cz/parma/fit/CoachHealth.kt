package cz.parma.fit

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// A failed source must not erase a warning from another source, e.g. a short night.
private suspend fun <T> coachSource(read: suspend () -> T): T? = try {
    kotlinx.coroutines.withTimeoutOrNull(2500L) { read() }.also { currentCoroutineContext().ensureActive() }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    currentCoroutineContext().ensureActive()
    null
}

internal fun coachSnapshot(
    now: Instant, zone: ZoneId, sleep: CoachSleep?, sessions: List<WorkoutSession>?,
    samples: List<Pair<String, WorkoutPulse>>
): CoachActivity? {
    if (sessions == null && sleep == null) return null
    val midnight = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
    val today = sessions.orEmpty().filter { it.start < it.end && it.end > midnight && it.start < now }
    val last = today.maxByOrNull { it.end }
    val pulse = if (last == null || last.source.isBlank()) emptyList() else samples.mapNotNull { (origin, sample) ->
        sample.takeIf { origin == last.source && it.time >= last.start && it.time < last.end && it.time <= now }
    }.distinct()
    return CoachActivity(
        now.atZone(zone).toLocalTime(), last != null, sleep, pulse,
        last?.let { "${it.label} • ${it.source.ifBlank { "neznámý zdroj" }}" },
        last?.type == ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
        last?.takeIf { today.size == 1 && it.start >= midnight && it.end <= now }?.minutes,
        activityKnown = sessions != null
    )
}

// Today's training is independent of the selected dashboard period and step permissions.
internal suspend fun readCoachToday(client: HealthConnectClient, day: LocalDate): CoachActivity? {
    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    val midnight = day.atStartOfDay(zone).toInstant()
    if (now.atZone(zone).toLocalDate() != day || now <= midnight) return null
    val granted = coachSource { client.permissionController.getGrantedPermissions() } ?: return null
    val range = TimeRangeFilter.between(day.minusDays(1).atStartOfDay(zone).toInstant(), now)
    val sleep = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) coachSource {
        val records = healthPages { token ->
            val page = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range, pageToken = token))
            currentCoroutineContext().ensureActive()
            page.records.map { it.asSleepEntry() } to page.pageToken
        }
        mainSleep(records, now, zone)
    } else null
    val sessions = if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) coachSource {
        healthPages { token ->
            val page = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range, pageToken = token))
            currentCoroutineContext().ensureActive()
            page.records.map {
                WorkoutSession(it.startTime, it.endTime, it.exerciseType, it.metadata.dataOrigin.packageName)
            } to page.pageToken
        }
    } else null
    val last = sessions?.filter { it.start < it.end && it.end > midnight && it.start < now }?.maxByOrNull { it.end }
    val samples = if (last != null && HealthPermission.getReadPermission(HeartRateRecord::class) in granted) coachSource {
        val interval = TimeRangeFilter.between(last.start, minOf(last.end, now))
        healthPages { token ->
            val page = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, interval, pageToken = token))
            currentCoroutineContext().ensureActive()
            page.records.flatMap { record ->
                record.samples.map { record.metadata.dataOrigin.packageName to WorkoutPulse(it.time, it.beatsPerMinute) }
            } to page.pageToken
        }
    } else null
    return coachSnapshot(now, zone, sleep, sessions, samples.orEmpty())
}
