package cz.parma.fit

import java.time.LocalDate

/** Two disjoint windows ending yesterday. Missing days stay gaps, including days before a grant. */
internal class ProgressSeries(today: LocalDate, days: Int, private val source: Map<LocalDate, Number>) {
    init { require(days in listOf(7,28,90)) }
    val start = today.minusDays(days.toLong())
    private fun sample(day: LocalDate) = source[day]?.toDouble()?.takeIf { it.isFinite() && it >= 0 }
    val values = List(days) { sample(start.plusDays(it.toLong())) }
    val measured = values.filterNotNull()
    val mean = measured.takeIf { it.isNotEmpty() }?.average()
    val previous = (1L..days.toLong()).mapNotNull { sample(start.minusDays(it)) }
    val change = if (previous.size >= 3 && measured.size >= 3) measured.average() - previous.average() else null
}

internal class ChartData(val data: ProgressData) {
    val intake = dailyIntakes(data.today, data.settings, 180)
    private val history = coachHistory(data.now,data.zone,data.sessions,data.nights,181)
    val exercises = dailyMoves(data.guided,data.today,data.zone)
    val activity = history.minutes
    val sleep = history.sleep
}
