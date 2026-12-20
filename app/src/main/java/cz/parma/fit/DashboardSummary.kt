package cz.parma.fit

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

internal fun dashboardStart(date: LocalDate, period: Int): LocalDate = when(period) {
    1 -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    2 -> date.withDayOfMonth(1)
    else -> date
}

internal fun dashboardEnd(date: LocalDate, period: Int): LocalDate = when(period) {
    1 -> dashboardStart(date, period).plusWeeks(1)
    2 -> dashboardStart(date, period).plusMonths(1)
    else -> date.plusDays(1)
}

internal fun activityLine(now: LocalTime, readAt: LocalTime?, known: Boolean, label: String?, pending: Boolean): String {
    if (pending) return "Aktivita • načítám…"
    if (!known || readAt == null || readAt > now) return "Aktivita • údaje nedostupné"
    val stale = Duration.between(readAt, now).toMinutes() >= 60
    val time = readAt.format(DateTimeFormatter.ofPattern("HH:mm"))
    return (label ?: "Aktivita bez záznamu") + (if (stale) " • starší údaj z " else " • načteno ") + time
}
