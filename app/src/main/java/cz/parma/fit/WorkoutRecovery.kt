package cz.parma.fit

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

// One response per day. A short night or a symptom is a caution, not evidence
// that a particular movement caused it. Never infer good recovery from silence.
internal fun repeatedStrain(proposal: GuidedPlan, day: LocalDate, zone: ZoneId,
    timers: List<TrainingWindow>, history: CoachHistory?, read: (String) -> String?): Boolean {
    val mode = proposal.mode ?: return false
    val focus = proposal.focus ?: return false
    val moves = proposal.steps.mapNotNull { it.moveId }.toSet()
    if (moves.isEmpty()) return false
    val comparable = timers.groupBy { it.start.atZone(zone).toLocalDate() }
        .mapNotNull { (date, windows) ->
            val timer = windows.singleOrNull() ?: return@mapNotNull null
            val plan = timer.plan
            if (date >= day || date < day.minusDays(28) || timer.session.day != date ||
                timer.end.atZone(zone).toLocalDate() != date || timer.session.skippedIndices.isNotEmpty() ||
                plan.mode != mode || plan.focus != focus || plan.steps.mapNotNull { it.moveId }.toSet() != moves ||
                abs(plan.totalSeconds - proposal.totalSeconds) > 240) return@mapNotNull null
            date
        }.sortedDescending().take(3)
    return comparable.count { date ->
        val next = date.plusDays(1)
        read("response.$next") in setOf("TIRED","LOW") ||
            read("response.$next.energy") == "LOW" || read("response.$next.knee") == "PAIN" ||
            history?.sleep?.get(next)?.let { it in 1L..419L } == true
    } >= 2
}
