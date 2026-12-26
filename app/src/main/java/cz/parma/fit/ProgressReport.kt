package cz.parma.fit

import org.json.JSONArray
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

// Parse the diary once. A missing day is unknown rather than a day with no intake.
internal fun dailyIntakes(today: LocalDate, settings: Map<String, *>, days: Long = 28): Map<LocalDate, Int> = runCatching {
    val meals = JSONArray(settings["foods"] as? String ?: "[]")
    val rows = mutableMapOf<LocalDate, MutableList<Double?>>()
    for (i in 0 until meals.length()) {
        val meal = meals.getJSONObject(i)
        val day = LocalDate.parse(meal.getString("day"))
        if (day >= today.minusDays(days) && day < today)
            rows.getOrPut(day) { mutableListOf() }.add(mealNumber(meal.optString("kcal")))
    }
    rows.mapNotNull { (day, values) ->
        diaryTotal(values)?.let { day to it }
    }.toMap()
}.getOrDefault(emptyMap())

internal fun dailyGoalRatios(today: LocalDate, settings: Map<String, *>,
    intake: Map<LocalDate, Int> = dailyIntakes(today, settings)): Map<LocalDate, Double> =
    intake.mapNotNull { (day, logged) ->
        val goal = DailyGoal.on(day, settings)?.kcal ?: return@mapNotNull null
        day to logged * 100.0 / goal
    }.toMap()

internal fun progressReport(
    now: Instant, zone: ZoneId, sessions: List<WorkoutSession>?, sleep: List<SleepEntry>?,
    settings: Map<String, *>, weightSettings: Map<String, *> = emptyMap<String, String>()
): String {
    val today = now.atZone(zone).toLocalDate()
    val from = today.minusDays(27).atStartOfDay(zone).toInstant()
    val clock = DateTimeFormatter.ofPattern("d. M. HH:mm").withZone(zone)
    val formats = DateTimeFormatter.ofPattern("d. M.")
    val workouts = sessions.orEmpty().filter { it.start < it.end && it.end > from && it.end <= now }
    val activity = activityMinutes(workouts, from, now, zone, now)
    val valid = sleep.orEmpty().filter { it.usable && it.end <= now }
    val nights = wakeDayMinutes(valid, zone, now).filterKeys { it >= today.minusDays(27) }
    val mainNights = valid.groupBy { it.end.atZone(zone).toLocalDate() }
        .filterKeys { it in nights }.mapNotNull { (day, records) ->
            mainSleep(records, records.maxOf { it.end }, zone)?.let { day to it.upperMinutes }
        }.toMap()
    val intake = dailyIntakes(today, settings)
    val goals = dailyGoalRatios(today, settings, intake)
    val weights = weightHistory(weightSettings, today)
    fun percent(values: List<Double>) = if (values.isEmpty()) "–" else "${values.average().roundToLong()} %"
    fun duration(minutes: Long) = "${minutes / 60} h ${minutes % 60} min"
    fun stamp(last: Instant?, sources: List<String>, accessible: Boolean): String {
        if (!accessible) return "nedostupné • zkontroluj oprávnění a spojení"
        if (last == null) return "bez záznamů"
        val age = Duration.between(last, now)
        val elapsed = if (age.toHours() < 1) "${age.toMinutes()} min" else "${age.toHours()} h"
        return "${sources.distinct().sorted().joinToString()} • ${clock.format(last)} (před $elapsed)"
    }
    return buildString {
        appendLine(weekReview(today, activity, mainNights, intake, weights, settings))
        for (size in listOf(7, 28)) {
            val first = today.minusDays(size - 1L)
            val active = activity.filterKeys { it >= first }.values
            val nightsHere = nights.filterKeys { it >= first }.values
            val rest = mainNights.filterKeys { it >= first }.values
            val ratios = goals.filterKeys { it >= first.minusDays(1) }.values.toList()
            appendLine("$size DNÍ   •   ${first.format(formats)} – ${today.format(formats)}")
            appendLine("Trénink • " + if (active.isEmpty()) "–" else "${duration(active.sum())} • dny s aktivitou ${active.size}/$size")
            appendLine("Hmotnost • " + meanWeight(weights.filterKeys { it >= first }.values, size))
            appendLine("Spánek včetně bdění • " + if (nightsHere.isEmpty()) "–" else
                "průměr ${duration(nightsHere.average().roundToLong())} (${nightsHere.size}/$size dní)")
            appendLine("Regenerace • " + if (rest.isEmpty()) "–" else
                "hlavní spánek pod 7 h v ${rest.count { it < 420 }}/${rest.size} záznamech")
            val responses = observedResponses(now, zone, workouts, valid)
                .filter { it.day.plusDays(1) >= first }.mapNotNull { it.shortSleep }
            if (responses.isNotEmpty())
                appendLine("Po tréninku • spánek pod 7 h v ${responses.count { it }}/${responses.size} měřených nocí")
            appendLine("Příjem vůči cíli do včerejška • " + if (ratios.isEmpty()) "–" else
                "${percent(ratios)} (${ratios.size}/$size dní)")
            appendLine()
        }
        appendLine("DENÍK   •   týdny od nejstaršího")
        for (index in 4 downTo 1) {
            val day = today.minusDays(7L * index)
            val values = (0L..6L).mapNotNull { goals[day.plusDays(it)] }
            appendLine("${day.format(formats)} – ${day.plusDays(6).format(formats)}   ${percent(values)}")
        }
        appendLine("Průměr zapsaných kcal vůči cíli platnému pro každý den. Neúplný zápis může výsledek zkreslit.")
        appendLine()
        appendLine("HEALTH CONNECT   •   přehled k ${clock.format(now)}")
        val lastWorkout = workouts.maxOfOrNull { it.end }
        appendLine("Poslední aktivita • " + stamp(lastWorkout, workouts.filter { it.end == lastWorkout }.map {
            when (it.source) {
                "com.garmin.android.apps.connectmobile" -> "Garmin Connect"
                "" -> "neznámý zdroj"
                else -> it.source
            }
        }, sessions != null))
        val recent = valid.filter { it.end >= from }
        val lastWake = recent.maxOfOrNull { it.end }
        appendLine("Poslední probuzení • " + stamp(lastWake, recent.filter { it.end == lastWake }.map { it.source }, sleep != null))
        append("– znamená chybějící údaje. Krátký spánek po odečtu známého bdění je orientační ukazatel regenerace.")
    }
}
