package cz.parma.fit

import kotlin.math.abs
import kotlin.math.roundToInt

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

// Freeze the adjustment for the next local day only. No raw Health Connect samples
// are written to the diary. Editing the profile invalidates the pending adjustment.
internal data class BudgetAdjustment(val kcal:Int, val stepDays:Int, val intakeUsed:Boolean) {
    fun encode() = "$kcal|$stepDays|$intakeUsed"
    companion object {
        fun read(raw:Any?):BudgetAdjustment? = runCatching {
            val parts=(raw as String).split("|")
            require(parts.size==3)
            BudgetAdjustment(parts[0].toInt(),parts[1].toInt(),parts[2].toBooleanStrict())
                .also { require(it.kcal in -100..100 && it.stepDays in 0..7 && (it.intakeUsed || it.stepDays>=4)) }
        }.getOrNull()
    }
}

internal fun CoreProfile.restingKcal(kg:Double) = 10*kg+6.25*height-5*age+(if(male)5 else -161)
internal val CoreProfile.activityFactor get() = listOf(1.2,1.375,1.55,1.725)[activity]

internal fun CoreProfile.adjustment(steps:List<Long>, intake:List<Int>, trend:WeightTrend?):BudgetAdjustment? {
    val kg=trend?.recentKg ?: currentKg
    val rest=restingKcal(kg)
    val observed=trend?.let { it.recentKg - it.previousKg }
    val evidence=energyEvidence(rest,activityFactor,steps,intake,observed,kg)
    if(evidence.rapidChange || evidence.stepDays<4 && evidence.correction==null) return null
    val delta=evidence.estimate - rest*activityFactor + (evidence.correction ?: 0.0)
    return BudgetAdjustment(delta.roundToInt().coerceIn(-100,100),evidence.stepDays,evidence.correction!=null)
}
