package cz.parma.fit

import java.time.LocalDate

// Conservative planning categories, not a physiological score. Missing samples
// never count as a good night's sleep or a low heart rate.
internal fun recoveryWarning(activity: CoachActivity?, state: CoachRecovery, highPulse: Boolean): WeekAdvice? {
    val signals = activity?.sleepSignals
    val disrupted = signals?.disrupted == true
    val shifted = signals?.irregular == true
    val short = activity?.sleep?.upperMinutes?.let { it in 1L..419L } == true
    val concerns = listOfNotNull(
        "delší bdění".takeIf { disrupted }, "posunutý spánek".takeIf { shifted },
        "málo energie".takeIf { state.lowEnergy }, "opakovaně zvýšený tep".takeIf { highPulse },
        "kratší spánek".takeIf { short })
    val reason = when {
        state.lowEnergy -> "Hlásíš málo energie"
        disrupted -> "Spánek přerušilo delší bdění" + signals?.awakeMinutes?.let { " ($it min)" }.orEmpty()
        shifted -> "Čas spánku se posunul proti obvyklému rytmu"
        else -> return null // duration and HR alone are already handled by the coach
    }
    return if (concerns.size >= 2 && (disrupted || state.lowEnergy || highPulse)) WeekAdvice(WeekAdjustment.REST,
        "Dnes odpočívej. Důvody • ${concerns.joinToString()}.")
    else WeekAdvice(WeekAdjustment.LIGHT,"$reason, dnes proto jen velmi lehce.")
}

internal fun autoSport(shift: String, goal: GoalKind?, state: CoachRecovery,
    day: LocalDate, completed: List<Completion>): CoachMode {
    if (state.mode != CoachMode.AUTO || shift !in setOf("V","D")) return trainingMode(shift,state)
    if (goal == GoalKind.GAIN) return CoachMode.STRENGTH
    // Alternate after two comfortable walks. Never switch to avoid a hard rating.
    val recent = completed.take(2)
    if (goal == GoalKind.FITNESS && recent.size == 2 && recent.all {
            it.day >= day.minusDays(7) && it.minutes >= 10 && it.mode == CoachMode.WALK && it.rating == Effort.RIGHT
        }) return CoachMode.BIKE
    return CoachMode.WALK
}

internal fun personalRange(day: LocalDate, mode: CoachMode, state: CoachRecovery,
    targets: List<Pair<WorkoutPlan, IntRange>>): IntRange? {
    if (mode == CoachMode.BIKE && state.bikeTarget != null) return state.bikeTarget
    if (mode == CoachMode.WALK && state.target != null) return state.target
    val sport = when(mode) {
        CoachMode.BIKE -> SPINNING
        CoachMode.STRENGTH -> BODY_WEIGHT
        CoachMode.WALK -> TREADMILL
        else -> return null
    }
    return targets.filter { it.first.day == day && it.first.kind == sport }
        .map { it.second }.distinct().singleOrNull()
}

internal fun readinessLabel(plan: GuidedPlan, activity: CoachActivity?, shift: String, previous: String,
    history: WeekAdvice?): String {
    val level = when {
        plan.steps.isEmpty() -> "bez další zátěže"
        activity?.activityKnown != true || (activity.sleep?.upperMinutes ?: 0L) <= 0L || shift.isBlank() || previous.isBlank() -> "neúplná data • opatrně"
        plan.activeRecovery || plan.totalSeconds <= 600 || history != null -> "snížená"
        activity.sleepSignals.disrupted == null || activity.sleepSignals.irregular == null -> "běžná • omezené údaje"
        else -> "dobrá"
    }
    return "Připravenost • $level\nOdhad Parmicu, bez Garmin Body Battery"
}
