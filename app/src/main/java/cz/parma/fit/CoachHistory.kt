package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// An absent day is unknown. Today's exercise stays exclusively in coachSnapshot.
internal data class CoachHistory(
    val minutes: Map<LocalDate, Long>,
    val sleep: Map<LocalDate, Long>,
    val yesterdayCycling: Boolean = false
)

internal fun coachHistory(
    now: Instant, zone: ZoneId, sessions: List<WorkoutSession>?, sleep: List<SleepEntry>?, days: Long = 7
): CoachHistory {
    val today = now.atZone(zone).toLocalDate()
    val midnight = today.atStartOfDay(zone).toInstant()
    val first = today.minusDays(days).atStartOfDay(zone).toInstant()

    val completed = sessions.orEmpty()
        .filter { it.start < it.end && it.start < midnight && it.end > first && it.end <= now }
    val minutes = activityMinutes(completed, first, midnight, zone, now)

    val nights = sleep.orEmpty()
        .filter { it.usable && it.end <= now }
        .groupBy { it.end.atZone(zone).toLocalDate() }
        .filterKeys { it >= today.minusDays(days - 1) }
        .mapNotNull { (day, entries) ->
            // Use the last observed wake time as cutoff for that local day.
            mainSleep(entries, entries.maxOf { it.end }, zone)?.let { day to it.upperMinutes }
        }.toMap()
    val yesterday = today.minusDays(1)
    val recent = completed.filter { it.end > yesterday.atStartOfDay(zone).toInstant() }
    val cycling = recent.isNotEmpty() && recent.all {
        it.type == Session.EXERCISE_TYPE_BIKING || it.type == Session.EXERCISE_TYPE_BIKING_STATIONARY
    }
    return CoachHistory(minutes, nights, cycling)
}

internal fun activityMinutes(sessions: List<WorkoutSession>, first: Instant, until: Instant,
    zone: ZoneId, now: Instant): Map<LocalDate,Long> {
    // Union the timeline before grouping. Even two sources whose records end
    // on opposite sides of midnight cannot claim the same instant twice.
    val totals = mutableMapOf<LocalDate, Duration>()
    var coveredUntil = first
    val completed = sessions.filter { it.start < it.end && it.end <= now && it.end > first && it.start < until }
        .map { if (it.end > until) it.copy(end = until) else it }
        .sortedWith(compareBy<WorkoutSession> { it.start }.thenByDescending { it.end })
    for (record in completed) {
        if (record.end <= coveredUntil) continue
        // Split unique time at local midnight, including DST days.
        var cursor = maxOf(record.start, coveredUntil)
        while (cursor < record.end) {
            val day = cursor.atZone(zone).toLocalDate()
            val boundary = day.plusDays(1).atStartOfDay(zone).toInstant()
            val end = minOf(boundary, record.end)
            totals[day] = (totals[day] ?: Duration.ZERO) + Duration.between(cursor, end)
            cursor = end
        }
        coveredUntil = record.end
    }
    return totals.mapValues { it.value.toMinutes() }.filterValues { it > 0 }

}
