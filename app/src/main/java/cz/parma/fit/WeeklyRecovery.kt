package cz.parma.fit

import java.time.LocalDate

internal enum class WeekAdjustment { SHORT, LIGHT, REST }
internal data class WeekAdvice(val adjustment: WeekAdjustment, val reason: String)

// Planning heuristics, not a medical score. Only observed load can reduce the plan.
// Workouts and shifts end their lookback yesterday, sleep uses today's wake day.
internal fun weeklyRecovery(day: LocalDate, history: CoachHistory?, shifts: Map<LocalDate, String>): WeekAdvice? {
    val weights = listOf(1.0, .65, .45, .35, .25, .20, .15)
    val yesterday = day.minusDays(1)
    val workout = weights.mapIndexedNotNull { i, weight ->
        history?.minutes?.get(yesterday.minusDays(i.toLong()))?.let { it.coerceAtMost(90L) * weight }
    }
    val shortSleep = weights.mapIndexedNotNull { i, weight ->
        history?.sleep?.get(day.minusDays(i.toLong()))?.takeIf { it in 1L..419L }
            ?.let { (420L - it).coerceAtMost(90L) * weight }
    }
    val work = weights.mapIndexedNotNull { i, weight ->
        when (shifts[yesterday.minusDays(i.toLong())]) {
            "N", "N2" -> 55 * weight
            "R", "R2" -> 15 * weight
            "SD" -> 5 * weight
            else -> null
        }
    }
    fun night(daysAgo: Long) = shifts[day.minusDays(daysAgo)] in setOf("N", "N2")
    val consecutive = (1L..6L).firstOrNull { night(it) && night(it + 1) }
    if (consecutive == 1L) return WeekAdvice(WeekAdjustment.REST,
        "Po sérii nočních směn dej dnes přednost spánku.")
    // A longer pattern can temper a recent load, never force rest on its own.
    // Unknown days carry no evidence of either fitness or inactivity.
    val prior = (8L..28L).sumOf { age ->
        val date = day.minusDays(age)
        val weight = when {
            age <= 14 -> .10
            age <= 21 -> .07
            else -> .04
        }
        val minutes = history?.minutes?.get(date)?.coerceIn(0,90)
        val deficit = history?.sleep?.get(date.plusDays(1))?.takeIf { it>0 }?.let { (420 - it).coerceIn(0,90) }
        val workLoad = when (shifts[date]) {
            "N","N2" -> 55L
            "R","R2" -> 15L
            "SD" -> 5L
            else -> null
        }
        listOfNotNull(minutes,deficit,workLoad).sum() * weight
    }.coerceAtMost(30.0)
    val total = workout.sum() + shortSleep.sum() + work.sum() + prior
    if (total < 40) return null
    // Sleep loss and shift timing can describe the same disrupted night.
    // Require independent exercise load before stopping for the combined score.
    val rest = total >= 135 && workout.sum() >= 60
    val recent = history?.minutes?.get(yesterday)
    val shortNight = history?.sleep?.get(day)?.let { it in 1..419 } == true
    val cycling = history?.yesterdayCycling == true && recent != null && recent >= 30
    val reason = when {
        consecutive != null && consecutive <= 3 -> "Po sérii nočních směn"
        prior >= 5 -> "Kvůli zátěži a regeneraci za posledních 28 dní"
        cycling && shortNight -> "Po včerejším kole a krátkém spánku"
        cycling -> "Po včerejší jízdě na kole ($recent min)"
        recent != null && recent >= 30 && shortNight -> "Po včerejší zátěži a krátkém spánku"
        recent != null && recent >= 45 -> "Po včerejších $recent minutách pohybu"
        shortSleep.sum() >= 45 && shortSleep.size >= 2 -> "Po několika krátkých spáncích"
        shortNight -> "Po krátkém spánku"
        work.sum() >= 40 -> "Kvůli směnám a zátěži z posledních dnů"
        else -> "Kvůli zátěži z posledních sedmi dnů"
    }
    return if (rest) WeekAdvice(WeekAdjustment.REST,
            "$reason dnes odpočívej. Za posledních sedm dní je doloženo ${(1L..7L).sumOf { history?.minutes?.get(day.minusDays(it)) ?: 0L }} min pohybu.")
        else if (total >= 60) WeekAdvice(WeekAdjustment.LIGHT, "$reason je dnes plán lehčí.")
        else WeekAdvice(WeekAdjustment.SHORT, "$reason zkracuji hlavní část o dvě minuty.")
}
