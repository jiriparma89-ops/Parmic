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
    val valid = entries.filter { it.usable }
    if (valid.isEmpty()) return null
    var duration = Duration.ZERO
    var until = Instant.MIN
    for (entry in valid.sortedBy { it.start }) {
        if (entry.end <= until) continue
        duration += Duration.between(maxOf(until, entry.start), entry.end)
        until = entry.end
    }
    return duration.toMinutes()
}

private fun length(minutes: Long) = "${minutes / 60} h ${minutes % 60} min"

internal fun sleepHistory(
    entries: List<SleepEntry>, first: LocalDate, last: LocalDate, zone: ZoneId, now: Instant
): String {
    val days = entries.filter { it.usable && it.end <= now }
        .groupBy { it.end.atZone(zone).toLocalDate() }
    val selected = days.filterKeys { it in first..last }.values.flatten()
    val clock = DateTimeFormatter.ofPattern("d. M. HH:mm").withZone(zone)
    val day = DateTimeFormatter.ofPattern("d.M.")
    val lines = mutableListOf<String>()
    val total = sessionMinutes(selected)
    if (total == null) {
        lines += "Spánek v období: bez údajů"
    } else {
        lines += "Spánek podle probuzení • záznamy včetně bdění: " + length(total)
        lines += "Zdroje: " + selected.map { it.source }.distinct().sorted().joinToString()
        val latest = selected.maxWith(compareBy<SleepEntry> { it.end }.thenBy { it.modified })
        lines += "Poslední záznam (${latest.source}): ${clock.format(latest.start)} – ${clock.format(latest.end)}" +
            " • " + length(Duration.between(latest.start, latest.end).toMinutes())
        if (latest.modified > Instant.EPOCH && latest.modified <= now) {
            lines += "Změna záznamu v Health Connect: " + clock.format(latest.modified)
        }
        val span = Duration.between(latest.start, latest.end)
        val validPhases = latest.phases.values.all { !it.isNegative && it <= span } &&
            latest.phases.values.fold(Duration.ZERO) { sum, value -> sum.plus(value) } <= span
        lines += (if (validPhases) latest.phases else emptyMap()).entries.joinToString(" • ") { (phase, duration) ->
            "$phase ${duration.toMinutes()} min"
        }.ifEmpty { "Fáze spánku nejsou dostupné." }
    }
    val week = (6L downTo 0L).map { last.minusDays(it) }
    if (week.any { it in days }) {
        lines += "7 dní podle probuzení • délka záznamů (– bez dat)"
        lines += week.joinToString("   ") { date ->
            val minutes = sessionMinutes(days[date].orEmpty())
            day.format(date) + " " + (minutes?.let { "${it/60}:${(it%60).toString().padStart(2, '0')}" } ?: "–")
        }
    }
    val month = (29L downTo 0L).map { last.minusDays(it) }
    val observed = month.mapNotNull { sessionMinutes(days[it].orEmpty()) }
    lines += "30 dní podle probuzení • dostupné dny: ${observed.size}/30"
    if (observed.isNotEmpty()) {
        lines += "Průměr dostupných dnů (včetně bdění): " + length(observed.sum() / observed.size)
    }
    lines += month.chunked(5).joinToString("\n") { dates ->
        dates.joinToString("   ") { date ->
            val minutes = sessionMinutes(days[date].orEmpty())
            day.format(date) + " " + (minutes?.let { "${it/60}:${(it%60).toString().padStart(2, '0')}" } ?: "–")
        }
    }
    lines += "– bez dostupných údajů (může jít i o omezení historie Health Connect)."
    return lines.joinToString("\n")
}
