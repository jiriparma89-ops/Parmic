package cz.parma.fit

import java.time.LocalDate
import java.util.Locale

internal fun parseWeightKg(raw: String): Double? {
    val value = raw.trim().replace(',', '.')
    if (!Regex("""[0-9]{1,3}(\.[0-9]{1,2})?""").matches(value)) return null
    return value.toDouble().takeIf { it > 0 }
}

// One manual measurement per calendar date. A correction writes only that day's key.
internal fun weightHistory(values: Map<String, *>, today: LocalDate): Map<LocalDate, Double> =
    values.mapNotNull { (key, value) ->
        val day = runCatching { LocalDate.parse(key) }.getOrNull() ?: return@mapNotNull null
        if (day > today || value !is String) return@mapNotNull null
        parseWeightKg(value)?.let { day to it }
    }.toMap().toSortedMap(reverseOrder())

internal data class WeightTrend(val previousKg: Double, val recentKg: Double) {
    fun summary(): String {
        val locale = Locale.forLanguageTag("cs-CZ")
        return String.format(locale,
            "Průměry za dvě po sobě jdoucí období po 7 dnech do dneška\n" +
                "Dříve %.1f kg → nyní %.1f kg", previousKg, recentKg)
    }
}

internal fun weightTrend(history: Map<LocalDate, Double>, today: LocalDate): WeightTrend? {
    fun mean(end: LocalDate): Double? {
        val days = (0L..6L).mapNotNull { history[end.minusDays(it)]?.takeIf { kg -> kg.isFinite() && kg > 0 && kg < 1000 } }
        return days.takeIf { it.size >= 3 }?.average()
    }
    return WeightTrend(mean(today.minusDays(7)) ?: return null, mean(today) ?: return null)
}

internal val weightCalendarDate = java.time.format.DateTimeFormatter.ofPattern("d. M. yyyy")
internal data class WeightDay(val date: LocalDate, val kg: Double?)

internal fun weightDays(history: Map<LocalDate, Double>, today: LocalDate, count: Int): List<WeightDay> {
    require(count == 7 || count == 28)
    return (count - 1 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        WeightDay(date, history[date]?.takeIf { it.isFinite() && it > 0 && it < 1000 })
    }
}
