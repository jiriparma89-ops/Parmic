package cz.parma.fit

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class SleepEntry(
    val start: Instant,
    val end: Instant,
    val origin: String,
    val modified: Instant,
    val phases: Map<String, Duration> = emptyMap(),
    val awake: Duration = Duration.ZERO
) {
    // Sub-minute fragments round to zero at the resolution used in the diary.
    val usable: Boolean get() {
        val span = Duration.between(start, end)
        return span.toMinutes() > 0 && !awake.isNegative && awake <= span
    }
    val source: String get() = when (origin) {
        "com.garmin.android.apps.connectmobile" -> "Garmin Connect"
        "" -> "neznámý zdroj"
        else -> origin
    }
}

// Count overlapping sessions only once. This measures recorded intervals,
// including wakefulness, not a medical estimate of time asleep.
internal fun sessionMinutes(entries: List<SleepEntry>): Long? {
    val spans = mergedSpans(entries, Instant.MAX)
    return if (spans.isEmpty()) null else recordedMinutes(spans)
}

private fun length(minutes: Long) = "${minutes / 60} h ${minutes % 60} min"

private fun recordedMinutes(spans: List<SleepEntry>) = spans.fold(Duration.ZERO) { sum, record ->
    sum + Duration.between(record.start, record.end)
}.toMinutes()

// Two sources can place the same wake-up just before and after midnight.
// Merge overlapping intervals before assigning them to the last wake day.
internal fun wakeDayMinutes(entries: List<SleepEntry>, zone: ZoneId, now: Instant): Map<LocalDate, Long> =
    mergedSpans(entries, now).groupBy { it.end.atZone(zone).toLocalDate() }
        .mapValues { (_, records) -> recordedMinutes(records) }

private fun mergedSpans(entries: List<SleepEntry>, now: Instant): List<SleepEntry> {
    val spans = mutableListOf<SleepEntry>()
    for (entry in entries.filter { it.usable && it.end <= now }.sortedBy { it.start }) {
        val previous = spans.lastOrNull()
        if (previous == null || entry.start >= previous.end) spans += entry
        else if (entry.end > previous.end) spans[spans.lastIndex] = previous.copy(end = entry.end)
    }
    return spans
}

internal fun sleepHistory(
    entries: List<SleepEntry>, first: LocalDate, last: LocalDate, zone: ZoneId, now: Instant
): String {
    val valid = entries.filter { it.usable && it.end <= now }.distinct()
    // Attribute every contributing source to the same wake day as the merged interval.
    val selectedSpans = mergedSpans(valid, now).filter { it.end.atZone(zone).toLocalDate() in first..last }
    val selected = valid.filter { entry ->
        selectedSpans.any { span -> entry.start < span.end && entry.end > span.start }
    }
    val days = wakeDayMinutes(valid, zone, now)
    val clock = DateTimeFormatter.ofPattern("d. M. HH:mm").withZone(zone)
    val day = DateTimeFormatter.ofPattern("d.M.")
    val lines = mutableListOf<String>()
    if (last == now.atZone(zone).toLocalDate()) {
        val wake = valid.maxOfOrNull { it.end }
        lines += when {
            wake == null -> "Poslední probuzení není dostupné."
            wake.atZone(zone).toLocalDate() == last -> "Dnešní probuzení • " + clock.format(wake)
            else -> "Starší záznam • poslední probuzení " + clock.format(wake) + ". Dnes bez údajů."
        }
    }
    val total = days.filterKeys { it in first..last }.values.takeIf { it.isNotEmpty() }?.sum()
    if (total == null) {
        lines += "Spánek v období: bez údajů"
    } else {
        lines += "Spánek podle probuzení • záznamy včetně bdění: " + length(total)
        lines += "Zdroje: " + selected.map { it.source }.distinct().sorted().joinToString()
        val latest = selected.maxWith(compareBy<SleepEntry> { it.end }
            .thenBy { if (it.modified <= now) it.modified else Instant.MIN }
            .thenBy { it.origin }.thenBy { it.start })
        lines += "Poslední záznam (${latest.source}): ${clock.format(latest.start)} – ${clock.format(latest.end)}" +
            " • " + length(Duration.between(latest.start, latest.end).toMinutes())
        if (latest.modified > Instant.EPOCH && latest.modified <= now) {
            lines += "Změna záznamu v Health Connect: " + clock.format(latest.modified)
        }
        val span = Duration.between(latest.start, latest.end)
        val validPhases = latest.phases.values.all { it > Duration.ZERO && it <= span } &&
            latest.phases.values.fold(Duration.ZERO) { sum, value -> sum.plus(value) } <= span
        lines += (if (validPhases) latest.phases else emptyMap()).entries.joinToString(" • ") { (phase, duration) ->
            if (duration.toMinutes() == 0L) "$phase <1 min" else "$phase ${duration.toMinutes()} min"
        }.ifEmpty { "Fáze spánku nejsou dostupné." }
    }
    val week = (6L downTo 0L).map { last.minusDays(it) }
    if (week.any { it in days }) {
        lines += "7 dní podle probuzení • délka záznamů (– bez dat)"
        lines += week.joinToString("   ") { date ->
            val minutes = days[date]
            day.format(date) + " " + (minutes?.let { "${it/60}:${(it%60).toString().padStart(2, '0')}" } ?: "–")
        }
    }
    val month = (29L downTo 0L).map { last.minusDays(it) }
    val observed = month.mapNotNull { days[it] }
    lines += "30 dní podle probuzení • dostupné dny: ${observed.size}/30"
    if (observed.isNotEmpty()) {
        lines += "Průměr dostupných dnů (včetně bdění): " + length(observed.sum() / observed.size)
    }
    lines += month.chunked(5).joinToString("\n") { dates ->
        dates.joinToString("   ") { date ->
            val minutes = days[date]
            day.format(date) + " " + (minutes?.let { "${it/60}:${(it%60).toString().padStart(2, '0')}" } ?: "–")
        }
    }
    lines += "– bez dostupných údajů (může jít i o omezení historie Health Connect)."
    return lines.joinToString("\n")
}
