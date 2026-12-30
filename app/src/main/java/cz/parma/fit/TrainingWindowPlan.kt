package cz.parma.fit

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal fun trainingStart(shift: String, now: LocalTime): LocalTime = maxOf(now, when (shift) {
    "R", "R2" -> LocalTime.of(19,0)
    "SD" -> LocalTime.of(15,0)
    "D", "V" -> LocalTime.of(10,0)
    else -> LocalTime.MIN
})

// This describes only the existing recommendation. An occupied day or a paused timer
// must not generate a competing timetable. Recovery starts when the optional slot ends.
internal fun trainingWindow(day: LocalDate, now: LocalTime, shift: String, plan: GuidedPlan,
    available: Int?): String? {
    if (plan.steps.isEmpty() || (shift in setOf("N","N2") && !plan.activeRecovery) ||
        (available != null && plan.totalSeconds > available * 60L)) return null
    val start = day.atTime(trainingStart(shift,now))
    val end = start.plusSeconds(plan.totalSeconds.toLong())
    val clock = DateTimeFormatter.ofPattern("HH:mm")
    val until = (if (end.toLocalDate() != day) "zítra " else "") + end.format(clock)
    return "Trénink ${start.format(clock)}–$until • potom odpočinek"
}

// Reuse the two already approved movements and their posture. Never add a new
// exercise or make an interval harder when shortening the original recommendation.
internal fun compactSession(plan: GuidedPlan, remaining: Int): GuidedPlan? {
    val mix = plan.mix ?: return null
    val mode = plan.mode ?: return null
    if (plan.steps.size < 5 || mode !in setOf(CoachMode.WALK,CoachMode.BIKE) || remaining !in 8 until mix.total) return null
    val start = plan.title.substringBefore(" • ")
    val strength = if (mix.strength >= 14 && remaining >= 54) (remaining - 40) / 2 * 2
        else (remaining / 8 * 2).coerceIn(4,minOf(12,mix.strength))
    val cardio = minOf(remaining - strength,mix.cardio)
    val pair = plan.steps.mapNotNull { step -> moves.find { it.id == step.moveId } }.distinctBy { it.id }.take(2)
    if (pair.size != 2 || pair.any { !it.safe || it.position != pair.first().position }) return null
    val position = pair.first().position
    val combined = cardio >= 8
    val shortened = if (combined) mix.copy(cardio=cardio,strength=strength) else null
    val rounds = if (combined) strength-2 else remaining-6
    val steps = buildList {
        if (combined) addAll(mixedSteps(mode,cardio,strength,mix.variant,true).take(3))
        val transition = plan.steps[plan.intervalIndex(mix.cardio * 60)]
        add(if (combined) transition else transition.copy(title="1 · Příprava"))
        if (!combined) add(GuidedStep("2 · Zahřátí",120,
            "Zůstaň $position, zvolna rozhýbej ramena, zápěstí a lokty bez bolesti."))
        repeat(rounds) { index ->
            val round = "kolo ${index+1}/$rounds"
            add(GuidedStep("Cvik • $round",20,"").replaceWith(pair[index % 2]))
            add(GuidedStep("Pauza • $round",40,"Odpočívej $position, dýchej volně."))
        }
        add(if (combined) plan.steps.last() else plan.steps.last().copy(title="3 · Zklidnění",seconds=180))
    }
    val title = if (combined) "$start • ${if (mode == CoachMode.BIKE) "Kolo" else "Pás"} $cardio min + kalistenika $position $strength min"
        else "$start • kalistenika $position $remaining min"
    return GuidedPlan(title,steps,"Velmi lehce • 20 s pohybu, 40 s pauzy. Při bolesti či únavě skonči.",
        if (combined) mode else CoachMode.STRENGTH,shortened,plan.focus,true,
        if (combined) plan.target else null)
}
