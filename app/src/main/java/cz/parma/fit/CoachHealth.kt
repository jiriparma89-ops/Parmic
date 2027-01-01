package cz.parma.fit

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.records.StepsRecord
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
internal suspend fun <T> coachSource(read: suspend () -> T): T? = try {
    kotlinx.coroutines.withTimeoutOrNull(2500L) { read() }.also { currentCoroutineContext().ensureActive() }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    currentCoroutineContext().ensureActive()
    null
}

private fun List<WorkoutSession>.todaySessions(midnight: Instant, now: Instant) =
    filter { it.start < it.end && it.end > midnight && it.start < now }
        .distinct().sortedWith(compareBy<WorkoutSession> { it.end }.thenBy { it.start }
            .thenBy { it.source }.thenBy { it.type })

internal fun coachSnapshot(
    now: Instant, zone: ZoneId, sleep: CoachSleep?, sessions: List<WorkoutSession>?,
    samples: List<Pair<String, WorkoutPulse>>
): CoachActivity? {
    if (sessions == null && sleep == null) return null
    val midnight = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
    val today = sessions.orEmpty().todaySessions(midnight, now)
    val byOrigin = samples.asSequence()
        .filter { (origin, sample) -> origin.isNotBlank() && sample.time <= now && sample.bpm in 1L..300L }
        .distinct().sortedBy { it.second.time }.groupBy({ it.first }, { it.second })
    val records = today.map { session ->
        val pulse = session.uniquePulse(today, byOrigin[session.source].orEmpty())
        CoachRecord(session, pulse, session.start >= midnight && session.end <= now)
    }
    val last = records.lastOrNull()?.session
    return CoachActivity(
        now.atZone(zone).toLocalTime(), last != null, sleep, records.lastOrNull()?.pulse.orEmpty(),
        last?.let { "${it.label} • ${it.source.ifBlank { "neznámý zdroj" }}" },
        last?.type == ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
        records.singleOrNull()?.takeIf { it.completed }?.session?.minutes,
        activityKnown = sessions != null, records = records
    )
}

// Only unambiguous walks wholly within yesterday. Avoid assigning the same
// exertion to a competing source or to both sides of midnight.
private fun List<WorkoutSession>.yesterdayWalks(day: LocalDate, zone: ZoneId): List<WorkoutSession> {
    val start = day.minusDays(1).atStartOfDay(zone).toInstant()
    val end = day.atStartOfDay(zone).toInstant()
    return distinct().filter { walk ->
        walk.type == ExerciseSessionRecord.EXERCISE_TYPE_WALKING && walk.source.isNotBlank() &&
            walk.start >= start && walk.end <= end && walk.minutes >= 2 &&
            none { it != walk && it.start < walk.end && it.end > walk.start }
    }
}

// Today's training is independent of the selected dashboard period and step permissions.
internal suspend fun readCoachToday(client: HealthConnectClient, day: LocalDate,
    settings: Map<String,*> = emptyMap<String,String>(), fullHistory: Boolean = false,
    prior: PersonalHistory = PersonalHistory(), personal: (PersonalHistory) -> Unit = {},
    movement: (Movement) -> Unit = {},
    diagnostics: (Set<String>,Boolean,Instant?) -> Unit = { _,_,_ -> }): CoachActivity? {
    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    val midnight = day.atStartOfDay(zone).toInstant()
    if (now.atZone(zone).toLocalDate() != day || now <= midnight) return null
    val granted = coachSource { client.permissionController.getGrantedPermissions() } ?: return null
    val cached = prior.takeIf { !fullHistory && it.day == day && it.zone == zone }
    // Include a leading day for sessions that cross into the first day.
    suspend fun <T> readWindow(load: suspend (TimeRangeFilter) -> T): T? {
        fun range(days: Long) = TimeRangeFilter.between(day.minusDays(days).atStartOfDay(zone).toInstant(), now)
        // If a longer query fails, retain the previous Preview's daily read.
        if (cached == null) coachSource { load(range(91)) }?.let { return it }
        return coachSource { load(range(29)) } ?: coachSource { load(range(8)) } ?: coachSource { load(range(1)) }
    }
    val nights = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) readWindow { range ->
        healthPages { token ->
            val page = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range, pageToken = token))
            currentCoroutineContext().ensureActive()
            page.records.map { it.asSleepEntry() } to page.pageToken
        }
    } else null
    var modified: Instant? = null
    val sessions = if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) readWindow { range ->
        modified = null
        healthPages { token ->
            val page = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range, pageToken = token))
            currentCoroutineContext().ensureActive()
            page.records.map {
                if (it.metadata.dataOrigin.packageName == GARMIN_ORIGIN && it.endTime <= now) {
                    val stamp = it.metadata.lastModifiedTime
                    if (stamp > Instant.EPOCH && stamp <= now && stamp > (modified ?: Instant.EPOCH)) modified = stamp
                }
                WorkoutSession(it.startTime, it.endTime, it.exerciseType, it.metadata.dataOrigin.packageName)
            } to page.pageToken
        }
    } else null
    diagnostics(granted,sessions != null,modified.takeIf { sessions != null })
    val aggregates = readPersonalMetrics(client,day,zone,granted,cached)
    val profile = personalHistory(now,zone,sessions,nights,aggregates)
    val boundary = day.minusDays(28)
    personal(profile.copy(
        minutes = if (sessions == null) emptyMap() else cached?.minutes.orEmpty().filterKeys { it < boundary } + profile.minutes,
        sleep = if (nights == null) emptyMap() else cached?.sleep.orEmpty().filterKeys { it < boundary } + profile.sleep
    ))
    // One paged request for the entire exercise window, never one query per activity.
    val today = sessions.orEmpty().todaySessions(midnight, now)
    // Today's records always take priority. Only query yesterday if there is
    // no workout today, so a failed historical read cannot erase today's HR.
    val window = today.ifEmpty { sessions.orEmpty().yesterdayWalks(day, zone) }
    val canRead = HealthPermission.getReadPermission(HeartRateRecord::class) in granted
    suspend fun readPulse(interval: TimeRangeFilter) =
        healthPages { token ->
            val page = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, interval, pageToken = token))
            currentCoroutineContext().ensureActive()
            page.records.flatMap { record ->
                record.samples.map { record.metadata.dataOrigin.packageName to WorkoutPulse(it.time, it.beatsPerMinute) }
            } to page.pageToken
        }
    val steps = if (HealthPermission.getReadPermission(StepsRecord::class) in granted) coachSource {
        val total = StepsRecord.COUNT_TOTAL
        client.aggregate(AggregateRequest(setOf(total),TimeRangeFilter.between(midnight,now)))[total]
    } else null
    val ambient = if (canRead && today.isEmpty()) coachSource {
        readPulse(TimeRangeFilter.between(maxOf(midnight,now.minusSeconds(7200)),now))
            .filter { it.first == GARMIN_ORIGIN }.map { it.second }
    } else null
    movement(Movement(steps,sustainedRise(ambient.orEmpty(),now)))
    val samples = if (window.isNotEmpty() && canRead) coachSource {
        readPulse(TimeRangeFilter.between(window.minOf { it.start }, minOf(window.maxOf { it.end }, now)))
    }.orEmpty() else emptyList()
    // Limit automatic background reads to recent matched intervals. Never scan
    // weeks of unrelated continuous pulse or drop today's data if a query fails.
    val extra = mutableListOf<Pair<String,WorkoutPulse>>()
    if (canRead && sessions != null) {
        val matched = matchedWorkouts(trainingWindows(settings,day,zone),sessions.filter { it.end <= now })
        val older = matched.values.filterNot { it in window }
        coachSource {
            for (record in if (fullHistory) older else older.take(4)) {
                extra.addAll(readPulse(TimeRangeFilter.between(record.start, record.end)))
            }
        }
    }
    val first = day.minusDays(29).atStartOfDay(zone).toInstant()
    val yesterday=day.minusDays(1).atStartOfDay(zone).toInstant()
    val recent=sessions.orEmpty().filter { it.source==GARMIN_ORIGIN && it.end>yesterday && it.start<now }
    val performed=recent.filter { it.start>=yesterday && it.start<it.end && it.end<=now }
    if(canRead) coachSource {
        // Keep today's data even if the historical window times out.
        for(row in performed.distinct().filter { it.end<=midnight && it !in window }
            .sortedByDescending { it.end }.take(4)) {
            extra.addAll(readPulse(TimeRangeFilter.between(row.start,row.end)))
        }
    }
    val metrics=if(performed.isEmpty()) emptyMap() else readActivityMetrics(client,granted,
        TimeRangeFilter.between(yesterday,now),recent,includeEnergy=false)
    return coachWeekSnapshot(now, zone, nights?.filter { it.end > first }, sessions?.filter { it.end > first }, samples + extra)
        ?.copy(activityMetrics=metrics)
}

internal fun coachWeekSnapshot(
    now: Instant, zone: ZoneId, nights: List<SleepEntry>?, sessions: List<WorkoutSession>?,
    samples: List<Pair<String, WorkoutPulse>>
): CoachActivity? {
    val history = coachHistory(now, zone, sessions, nights, days = 28)
    val sleep = nights?.let { mainSleep(it, now, zone) }
    val snapshot = coachSnapshot(now, zone, sleep, sessions, samples)
        ?: if (history.sleep.isEmpty()) return null
        else CoachActivity(now.atZone(zone).toLocalTime(), false, activityKnown = false)
    val midnight = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
    val records = snapshot.records.map { record ->
        val session = record.session
        if (session.start >= midnight || session.end > now) record
        else record.copy(
            session = session.copy(start = midnight),
            pulse = record.pulse.filter { it.time >= midnight },
            completed = true,
            overnightStart = session.start
        )
    }
    val walks = if (records.isNotEmpty() || samples.isEmpty()) emptyList() else {
        val bySource = samples.groupBy({ it.first }, { it.second })
        sessions.orEmpty().yesterdayWalks(now.atZone(zone).toLocalDate(), zone).map { walk ->
            walk.uniquePulse(emptyList(), bySource[walk.source].orEmpty())
        }
    }
    val garmin = sessions.orEmpty().filter {
        it.source == GARMIN_ORIGIN && it.start < it.end && it.end <= now
    }.distinct().sortedByDescending { it.start }
    val observed = samples.filter { it.first == GARMIN_ORIGIN }.map { it.second }
    val completed = garmin.map { CoachRecord(it,it.uniquePulse(garmin,observed),true) }
    return snapshot.copy(completedRecords = completed, history = history, records = records, yesterdayWalks = walks,
        responses = observedResponses(now,zone,sessions.orEmpty(),nights.orEmpty()),
        sleepSignals = sleepSignals(nights, now, zone),
        sleep24 = nights?.let { sleepLast24(it, now, zone) },
        afterShiftSleep = nights?.let { rows ->
            val endOfShift=now.atZone(zone).toLocalDate().atTime(6,0).atZone(zone).toInstant()
            sleepLast24(rows.filter { it.start>=endOfShift },now,zone)?.upperMinutes
        },
        latestPulse = records.lastOrNull()?.pulse.orEmpty())
}
