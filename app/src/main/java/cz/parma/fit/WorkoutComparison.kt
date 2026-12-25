package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

internal const val TREADMILL = "Běžecký pás"
internal const val SPINNING = "Spinning"
internal const val BODY_WEIGHT = "Posilování vlastní vahou"

internal data class WorkoutPlan(val day: LocalDate, val kind: String, val minutes: Int)

internal data class WorkoutSession(val start: Instant, val end: Instant, val type: Int, val source: String) {
    val minutes get() = Duration.between(start, end).toMinutes()
    val label get() = when (type) {
        Session.EXERCISE_TYPE_RUNNING_TREADMILL -> TREADMILL
        Session.EXERCISE_TYPE_BIKING_STATIONARY -> "Rotoped / spinning"
        Session.EXERCISE_TYPE_BIKING -> "Kolo"
        Session.EXERCISE_TYPE_CALISTHENICS -> BODY_WEIGHT
        Session.EXERCISE_TYPE_STRENGTH_TRAINING -> "Silový trénink"
        Session.EXERCISE_TYPE_WALKING -> "Chůze"
        Session.EXERCISE_TYPE_HIKING -> "Turistika"
        Session.EXERCISE_TYPE_RUNNING -> "Běh"
        Session.EXERCISE_TYPE_SKIING -> "Lyžování"
        Session.EXERCISE_TYPE_SWIMMING_OPEN_WATER, Session.EXERCISE_TYPE_SWIMMING_POOL -> "Plavání"
        else -> "Aktivita (typ $type)"
    }
}

internal fun WorkoutPlan.accepts(type: Int) = when (kind) {
    TREADMILL -> type == Session.EXERCISE_TYPE_RUNNING_TREADMILL
    SPINNING -> type == Session.EXERCISE_TYPE_BIKING_STATIONARY
    BODY_WEIGHT -> type == Session.EXERCISE_TYPE_CALISTHENICS
    // A single cardio record cannot establish a combined workout.
    else -> false
}

// Only suggest mutually unambiguous closest durations. Do not mark anything completed.
internal fun suggestWorkouts(
    plans: List<WorkoutPlan>, sessions: List<WorkoutSession>, zone: ZoneId
): Map<Int, WorkoutSession> {
    val distinct = sessions.filter { it.start < it.end }.distinct()
    val unambiguous = distinct.filter { session ->
        distinct.none { other ->
            other !== session && other.start < session.end && session.start < other.end
        }
    }
    data class Candidate(val index: Int, val session: WorkoutSession, val difference: Duration)
    val candidates = plans.flatMapIndexed { index, plan ->
        unambiguous.mapNotNull { session ->
            // Compare actual intervals. A 12:59 recording is outside a 10 min plan's
            // 20% tolerance even though the displayed duration rounds down to 12.
            val expected = Duration.ofMinutes(plan.minutes.toLong())
            val difference = Duration.between(session.start, session.end).minus(expected).abs()
            if (plan.minutes > 0 && session.source.isNotBlank() &&
                session.start.atZone(zone).toLocalDate() == plan.day && plan.accepts(session.type) &&
                session.minutes > 0 && difference <= maxOf(Duration.ofMinutes(1), expected.dividedBy(5))) {
                Candidate(index, session, difference)
            } else null
        }
    }
    fun List<Candidate>.uniqueBest(): Candidate? {
        val best = minOfOrNull { it.difference } ?: return null
        return singleOrNull { it.difference == best }
    }
    val bySession = candidates.groupBy { it.session }
    return candidates.groupBy { it.index }.values.mapNotNull { choices ->
        val best = choices.uniqueBest() ?: return@mapNotNull null
        if (bySession.getValue(best.session).uniqueBest() == best) best.index to best.session else null
    }.toMap()
}

internal data class WorkoutPulse(val time: Instant, val bpm: Long)

// Counts describe actual samples. No interpolation over missing minutes.
internal data class PulseZone(val below: Int, val inside: Int, val above: Int, val target: IntRange) {
    val total get() = below + inside + above
    val summary get() = "V rozmezí ${target.first}–${target.last} tep/min $inside/$total vzorků, nad ním $above, pod ním $below. Jde o vzorky, ne dobu v zóně."
}

internal fun WorkoutSession.pulseZone(samples: List<WorkoutPulse>, target: IntRange?): PulseZone? {
    if (target == null || !validWorkoutHr(target.first.toString(), target.last.toString())) return null
    val measured = uniquePulse(emptyList(),samples)
    if (measured.isEmpty()) return null
    val below = measured.count { it.bpm < target.first }
    val above = measured.count { it.bpm > target.last }
    return PulseZone(below, measured.size - below - above, above, target)
}

internal fun WorkoutSession.pulseText(samples: List<WorkoutPulse>, target: IntRange? = null): String {
    val rates = uniquePulse(emptyList(), samples).map { it.bpm }
    if (rates.isEmpty()) return "tep ze stejného zdroje chybí"
    val measured = if (rates.size == 1) "jediný vzorek ${rates.first()} tep/min"
        else "tep min / průměr / max ${rates.min()} / ${rates.average().roundToInt()} / ${rates.max()} tep/min (${rates.size} vzorků)"
    return measured + (pulseZone(samples,target)?.let { "\n${it.summary}" } ?: "")
}

internal fun validWorkoutHr(low: String, high: String): Boolean {
    if (low.isBlank() && high.isBlank()) return true
    val from = low.toIntOrNull() ?: return false
    val to = high.toIntOrNull() ?: return false
    return from in 40..210 && to in 41..230 && from < to
}
