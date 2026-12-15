package cz.parma.fit

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

internal data class PeriodSteps(val days: Map<LocalDate, Long?>) {
    private val values = days.values.filterNotNull()
    val maximum = values.maxOrNull() ?: 0L
    val summary: String get() {
        val best = days.entries.first { it.value == maximum }.key
        val peak = if (maximum == 0L) "" else
            "\nMaximum $maximum kroků • " + best.format(DateTimeFormatter.ofPattern("d. M."))
        return "Průměr ${values.average().roundToLong()} kroků za den s údaji • ${values.size}/${days.size} dní$peak"
    }
}

// Calendar days can span 23 or 25 hours. Missing buckets do not count as zero.
internal fun dailyStepSeries(
    first: LocalDate, last: LocalDate, total: Long, buckets: List<Pair<LocalDate, Long?>>
): PeriodSteps? {
    if (total < 0 || last < first || last > first.plusDays(30)) return null
    val days = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }
        .associateWithTo(linkedMapOf<LocalDate, Long?>()) { null }
    var remaining = total
    val seen = mutableSetOf<LocalDate>()
    for ((day, count) in buckets) {
        if (day !in days || !seen.add(day)) return null
        if (count == null) continue
        if (count !in 0..remaining) return null
        remaining -= count
        days[day] = count
    }
    return if (remaining == 0L && days.values.any { it != null }) PeriodSteps(days) else null
}
