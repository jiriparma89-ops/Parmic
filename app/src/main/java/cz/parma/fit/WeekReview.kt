package cz.parma.fit

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

internal fun meanWeight(values: Collection<Double>, days: Int): String =
    if (values.isEmpty()) "–" else String.format(Locale.forLanguageTag("cs-CZ"),
        "průměr %.1f kg (%d/%d dní)", values.average(), values.size, days)

// Compare closed calendar weeks only. Missing dates are never inserted as zeroes.
// Activity minutes have already been merged across overlapping Health Connect sources.
internal fun weekReview(today: LocalDate, activity: Map<LocalDate, Long>,
    mainNights: Map<LocalDate, Long>, intake: Map<LocalDate, Int>, weights: Map<LocalDate, Double>,
    diary: Map<String, *>): String = buildString {
    val monday = today.minusDays(today.dayOfWeek.value - 1L)
    val format = DateTimeFormatter.ofPattern("d. M.")
    for (offset in 1L..2L) {
        val first = monday.minusWeeks(offset)
        val days = (0L..6L).map { first.plusDays(it) }
        val moving = days.mapNotNull(activity::get)
        val nights = days.mapNotNull(mainNights::get)
        val food = days.mapNotNull(intake::get)
        val heading = if (offset == 1L) "POSLEDNÍ CELÝ TÝDEN" else "PŘEDCHOZÍ TÝDEN"
        appendLine("$heading • ${format.format(first)} – ${format.format(days.last())}")
        appendLine("Kondice • " + if (moving.isEmpty()) "–"
            else "${moving.sum()} min tréninku (${moving.size}/7 dní)")
        appendLine("Hmotnost • " + meanWeight(days.mapNotNull(weights::get), 7))
        appendLine("Hlavní spánek • " + if (nights.isEmpty()) "–" else {
            val minutes = nights.average().roundToLong()
            "průměr nejvýše ${minutes / 60} h ${minutes % 60} min (${nights.size}/7 dní)"
        })
        appendLine("Jídlo • " + if (food.isEmpty()) "–"
            else "zapsáno průměrně ${food.average().roundToLong()} kcal (${food.size}/7 dní)")
        val complaints = days.count { day ->
            diary["response.$day"] in setOf("TIRED", "LOW") ||
                diary["response.$day.energy"] == "LOW" || diary["response.$day.knee"] == "PAIN"
        }
        val signals = listOfNotNull(
            if (nights.isEmpty()) null else "spánek pod 7 h v ${nights.count { it < 420 }}/${nights.size} měření",
            if (complaints == 0) null else "dny s hlášením únavy, nízké energie či bolesti kolene • $complaints"
        )
        appendLine("Regenerace • " + signals.joinToString("\n").ifBlank { "–" })
        appendLine()
    }
    appendLine("– znamená chybějící údaje. Porovnávej i počet dní se záznamem. Tréninkové minuty z Health Connect ukazují objem pohybu, samotnou výkonnost z nich nelze určit.")
}
