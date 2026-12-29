package cz.parma.fit

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Health Connect gives us session spans and an aggregate awake duration. For
// overlapping records we cannot locate individual awake minutes. Use the
// strongest known deduction in each overlap group, never add duplicate awake
// totals. The resulting duration is still an upper bound, not measured sleep.
private data class SleepSpan(val start: Instant, val end: Instant, val awake: Duration) {
    val upper: Duration get() = Duration.between(start, end) - awake
}

private fun sleepSpans(entries: List<SleepEntry>, now: Instant, since: Instant): List<SleepSpan> {
    val spans = mutableListOf<SleepSpan>()
    for (row in entries.filter { it.usable && it.end <= now && it.end > since }.sortedBy { it.start }) {
        val start = maxOf(row.start, since)
        // Wakefulness may have occurred outside the clipped window.
        val awake = maxOf(Duration.ZERO, row.awake - Duration.between(row.start, start))
        val last = spans.lastOrNull()
        if (last == null || start >= last.end) spans += SleepSpan(start, row.end, awake)
        else spans[spans.lastIndex] = SleepSpan(last.start, maxOf(last.end, row.end), maxOf(last.awake, awake))
    }
    return spans
}

private fun List<SleepSpan>.totalMinutes(): Long =
    fold(Duration.ZERO) { sum, span -> sum + span.upper }.toMinutes()

// Merge before assigning a local wake date. Two sources can place the same
// awakening just before and after midnight. Do not invent zeroes for gaps.
internal fun dailyCoachSleep(entries: List<SleepEntry>, now: Instant, zone: ZoneId): Map<LocalDate, Long> =
    sleepSpans(entries, now, Instant.MIN)
        .groupBy { it.end.atZone(zone).toLocalDate() }
        .mapValues { (_, spans) -> spans.totalMinutes() }
        .filterValues { it > 0 }

// Only supplementary to the primary session. An old sleep alone must not
// resolve missing data today. Elapsed hours are independent of DST.
internal fun sleepLast24(entries: List<SleepEntry>, now: Instant, zone: ZoneId): CoachSleep? {
    val since = now.minus(Duration.ofHours(24))
    val spans = sleepSpans(entries, now, since)
    val today = now.atZone(zone).toLocalDate()
    if (spans.none { it.end.atZone(zone).toLocalDate() == today && it.upper.toMinutes() > 0 }) return null
    val sources = entries.asSequence().filter { it.usable && it.end <= now && it.end > since }
        .map { it.source }.distinct().sorted().joinToString()
    return CoachSleep(spans.totalMinutes(), sources)
}
