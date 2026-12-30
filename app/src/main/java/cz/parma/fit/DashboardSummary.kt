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

internal fun sleepLine(sleep: CoachSleep?, loading: Boolean): String = when {
    loading -> "Spánek • načítám…"
    sleep == null || sleep.upperMinutes <= 0 -> "Spánek • dnes bez ověřeného údaje"
    else -> "Spánek • nejvýše ${sleep.upperMinutes / 60} h ${sleep.upperMinutes % 60} min • ${sleep.source}"
}

// Show only the user's saved plan. A suggested recipe is not a recorded meal.
internal fun nextMealLine(day: LocalDate, logged: Set<String>, settings: Map<String,*>, excluded:Set<PantryItem>?=emptySet(),avoided:Set<Dinner> = emptySet()) : String {
    val pending = MealSlot.entries.filterNot { it.label in logged }
    if (pending.isEmpty()) return "Jídlo • všechny čtyři části dne zapsány"
    for (slot in pending) {
        val raw = settings[slot.key(day)] as? String ?: continue
        val batch = DinnerBatch.decode(raw) ?: return "Jídlo • zkontroluj uložený plán"
        if(!batch.allowedFor(excluded,avoided)) continue
        return "${slot.label} • ${batch.dish.label} ≈ ${batch.kcal} kcal"
    }
    return "Jídlo • ${logged.size} druhů jídel zapsáno • bez dalšího plánu"
}
