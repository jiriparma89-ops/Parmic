package cz.parma.fit

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit.DAYS
import kotlin.math.*

internal data class GoalProfile(
    val kind: GoalKind, val kg: Double, val target: Double?, val due: LocalDate?,
    val height: Int, val age: Int, val male: Boolean, val activity: Int,
    val minutes: Int, val limits: String, val equipment: String, val experience: String,
    val diet: String, val routine: String
) {
    val direction get() = when (kind) {
        GoalKind.LOSE -> -1
        GoalKind.GAIN -> 1
        else -> 0
    }
}

internal data class EnergyPlan(val goal: DailyGoal, val explanation: String, val delta: Double)

internal data class MacroBudget(val protein: Int, val fat: Int, val carbs: Int)
internal fun macroBudget(kcal: Int) = MacroBudget(kcal/20,kcal/30,kcal/8)
internal fun nutrition(kcal: Int) = with(macroBudget(kcal)) {
    "Bílkoviny ~$protein g • tuky ~$fat g • sacharidy ~$carbs g"
}

internal fun GoalProfile.calculate(today: LocalDate, weights: Map<LocalDate,Double>,
    history: PersonalHistory, intake: List<Int>): EnergyPlan {
    require(age in 18..80 && height in 130..220 && activity in 0..2 && minutes in 0..180)
    val latest = weights.entries.filter { it.key <= today }.maxByOrNull { it.key }?.value ?: kg
    val trend = weightTrend(weights,today)
    val weight = trend?.recentKg ?: latest
    fun valid(value: Double) = value / (height / 100.0).pow(2) in 18.5..45.0
    require(valid(latest) && valid(weight) && (direction == 0 || target != null && valid(target) && due != null))
    val rest = 10*weight + 6.25*height - 5*age + if (male) 5 else -161
    val steps = if (history.day == today && history.zone == ZoneId.systemDefault())
        (1L..7L).mapNotNull { history.steps[today.minusDays(it)]?.takeIf { n -> n in 1..80000 } }
        else emptyList()
    val base = listOf(1.25,1.45,1.65)[activity]
    val observed = trend?.let { it.recentKg - it.previousKg }
    val evidence = energyEvidence(rest,base,steps,intake,observed,weight)
    val estimate = evidence.estimate
    val expenditure = max(estimate + (evidence.correction ?: 0.0),if (male) 1500.0 else 1200.0)
    val left = max(0.0, ((target ?: weight)-weight)*direction)
    val days = due?.let { DAYS.between(today,it) } ?: 0L
    val request = left*7700/max(1L,days)
    val minimum = max(rest, if (male) 1500.0 else 1200.0)
    val cap = if (direction < 0) minOf(500.0, expenditure*.15, weight*5.5, max(0.0,expenditure-minimum))
        else min(250.0,expenditure*.1)
    val delta = if (evidence.rapidChange) 0.0 else direction * min(request,cap)
    val kcal = (expenditure + delta).roundToInt()
    val detail = buildString {
        appendLine("Automaticky • $kcal kcal/den")
        appendLine(nutrition(kcal))
        appendLine("Mifflin–St Jeor: klid ~${rest.roundToInt()} × aktivita %.2f = ~%d kcal.".format(evidence.pal,estimate.roundToInt()))
        appendLine(if (steps.size < 4) "Garmin ani jiné dostatečné měření nemám ověřené. Vycházím z profilu."
            else "Aktivita zahrnuje kroky Health Connect za ${steps.size} dní. Zdroj nemusí být Garmin.")
        appendLine("Tréninky nepřičítám. Úprava výdeje ${(expenditure-estimate).roundToInt()} kcal.")
        appendLine(if (evidence.correction != null)
            "Zohledňuji příjem za 7 dní a změnu průměrné váhy (%+.1f kg/týden).".format(observed)
            else "Pro korekci potřebuji 7 dní běžného příjmu a spolehlivý trend.")
        appendLine(trend?.summary() ?: "Na váhový trend zatím chybí vážení.")
        if (direction != 0) {
            appendLine("Požadavek $target kg do ${due?.format(weightCalendarDate)} • poslední vážení $latest kg")
            appendLine("Zbývá %.1f kg • plán %+.2f kg/týden".format(left,delta*7/7700))
            when {
                evidence.rapidChange -> append("Rychlá změna váhy • ověř měření a poraď se s odborníkem. Do té doby udržování.")
                left == 0.0 -> append("Cíl dosažen • udržování")
                abs(delta) < 1 -> append("Termín nelze bezpečně odhadnout.")
                else -> {
                    val weeks = left*1100/abs(delta)
                    if (request > cap) appendLine("Termín je příliš krátký. Navrhuji mírnější tempo.")
                    append("Orientačně ${today.plusWeeks(floor(weeks*.8).toLong()).format(weightCalendarDate)} až " +
                        "${today.plusWeeks(ceil(weeks*1.3).toLong()).format(weightCalendarDate)}. Model 7 700 kcal/kg, scénáře −20 až +30 % času, skutečnost se může lišit.")
                }
            }
        }
    }
    return EnergyPlan(DailyGoal(kind,kcal),detail,delta)
}
