package cz.parma.fit

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

// Local planning signals, not Garmin scores. Unknown phase coverage is not zero awake time.
internal data class SleepSignals(
    val awakeMinutes: Long? = null,
    val irregular: Boolean? = null,
    val disrupted: Boolean? = null
)

internal fun sleepSignals(entries: List<SleepEntry>?, now: Instant, zone: ZoneId): SleepSignals {
    val today = now.atZone(zone).toLocalDate()
    // Use the same longest session and modification-time tie-break as mainSleep.
    val nights = entries.orEmpty().filter {
        it.usable && it.end <= now && it.end.atZone(zone).toLocalDate() >= today.minusDays(6)
    }.distinct().groupBy { it.end.atZone(zone).toLocalDate() }.mapValues { (_, rows) ->
        rows.maxWith(compareBy<SleepEntry> { Duration.between(it.start, it.end) }.thenBy { it.modified })
    }
    val night = nights[today] ?: return SleepSignals()
    val span = Duration.between(night.start, night.end)
    if (span > Duration.ofHours(24)) return SleepSignals()

    // A lower bound can warn about a long interruption even with partial coverage.
    // Only classify a quiet night when every minute was accounted for.
    val covered = night.phases.values.takeIf { values -> values.all { it > Duration.ZERO && it <= span } }
        ?.fold(Duration.ZERO, Duration::plus)
    val awake = night.awake.takeIf { it >= Duration.ofMinutes(1) }?.toMinutes()
    val disrupted = when {
        awake != null && awake >= 45 && night.awake >= span.dividedBy(8) -> true
        covered == span -> false
        else -> null
    }

    // Compare local midpoints on a circular clock. Do not mix naps, overlapping copies,
    // future records or a missing current night into the rhythm.
    fun midpoint(row: SleepEntry): Int? {
        val duration = Duration.between(row.start, row.end)
        if (duration < Duration.ofHours(3) || duration > Duration.ofHours(16)) return null
        return row.start.plus(duration.dividedBy(2)).atZone(zone).toLocalTime().toSecondOfDay() / 60
    }
    val current = midpoint(night) ?: return SleepSignals(awake, null, disrupted)
    var boundary = night.start
    val offsets = nights.values.sortedByDescending { it.end }.mapNotNull { row ->
        if (row.end > boundary) return@mapNotNull null
        val previous = midpoint(row) ?: return@mapNotNull null
        boundary = row.start
        val distance = abs(current - previous)
        minOf(distance, 1440 - distance)
    }
    // A two-hour shift against a majority of at least three prior wake days.
    val irregular = if (offsets.size < 3) null else offsets.count { it >= 120 } * 2 > offsets.size
    return SleepSignals(awake, irregular, disrupted)
}
