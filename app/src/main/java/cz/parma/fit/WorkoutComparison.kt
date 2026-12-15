package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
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
    val distinct = sessions.distinct()
    val unambiguous = distinct.filter { session ->
        distinct.none { other ->
            other !== session && other.start < session.end && session.start < other.end
        }
    }
    data class Candidate(val index: Int, val session: WorkoutSession, val difference: Long)
    val candidates = plans.flatMapIndexed { index, plan ->
        unambiguous.mapNotNull { session ->
            val difference = abs(plan.minutes - session.minutes)
            // Within 20% of planned minutes, allowing for rounding on short sessions.
            if (session.start.atZone(zone).toLocalDate() == plan.day && plan.accepts(session.type) &&
                session.minutes > 0 && difference <= maxOf(1, plan.minutes / 5)) {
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

internal fun WorkoutSession.pulseText(samples: List<WorkoutPulse>): String {
    val rates = samples.filter { it.time >= start && it.time < end }
        .distinct().map { it.bpm }
    if (rates.isEmpty()) return "tep ze stejného zdroje chybí"
    if (rates.size == 1) return "jediný vzorek ${rates.first()} tep/min"
    return "tep min / průměr / max ${rates.min()} / ${rates.average().roundToInt()} / ${rates.max()} tep/min (${rates.size} vzorků)"
}

internal fun validWorkoutHr(low: String, high: String): Boolean {
    if (low.isBlank() && high.isBlank()) return true
    val from = low.toIntOrNull() ?: return false
    val to = high.toIntOrNull() ?: return false
    return from in 40..210 && to in 41..230 && from < to
}
