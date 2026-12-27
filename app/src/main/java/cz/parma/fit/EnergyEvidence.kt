package cz.parma.fit

import kotlin.math.abs

internal data class EnergyEvidence(val pal: Double, val stepDays: Int, val estimate: Double,
    val correction: Double?, val rapidChange: Boolean)

// Inputs cover the last seven closed local days. Supply aggregate steps only,
// one intake per adequately logged day and a difference of weekly weight means.
// No exercise kcal or planned workouts enter this estimate.
internal fun energyEvidence(rest: Double, basePal: Double, steps: List<Long>,
    intake: List<Int>, changeKg: Double?, weightKg: Double): EnergyEvidence {
    val valid = steps.filter { it in 1..80000 }
    val pal = if (valid.size !in 4..7) basePal
        else (basePal + (1.2 + valid.average()/30000).coerceAtMost(1.7))/2
    val estimate = rest * pal
    val rapid = changeKg != null && abs(changeKg) > .01 * weightKg
    val correction = if (!rapid && changeKg != null && abs(changeKg) <= 1 && intake.size == 7 &&
        intake.all { it.toDouble() in estimate*.65..estimate*1.45 })
        ((intake.average() - changeKg*7700/7 - estimate)*.2).coerceIn(-100.0,100.0)
    else null
    return EnergyEvidence(pal,valid.size,estimate,correction,rapid)
}
