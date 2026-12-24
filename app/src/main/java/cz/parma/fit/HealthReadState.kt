package cz.parma.fit

import java.time.Duration
import java.time.Instant

// Main-thread only. A late reply must not resurrect steps after permission was
// revoked, even if the user has since granted permission in another Activity.
internal class StepReadOrder {
    private var active = 0L
    fun begin(): Long = ++active
    fun accept(ticket: Long, allowed: Boolean, update: (Boolean) -> Unit) {
        if (ticket != active) return
        if (!allowed) begin()
        update(allowed)
    }
}

internal fun stepRecency(end: Instant?, now: Instant): String = when {
    end == null || end > now -> "Čas záznamu kroků není dostupný."
    Duration.between(end, now) >= Duration.ofHours(1) -> "Starší záznam kroků • alespoň hodinu bez nových dat."
    else -> "Záznam kroků z poslední hodiny."
}

// Samples belong to exactly one recorded interval from the same source.
// Even after manual matching, do not infer which overlapping session raised HR.
internal fun WorkoutSession.uniquePulse(
    sessions: List<WorkoutSession>, sameSource: List<WorkoutPulse>
): List<WorkoutPulse> {
    if (source.isBlank()) return emptyList()
    val overlaps = sessions.filter {
        it != this && it.source == source && it.start < end && start < it.end
    }
    return sameSource.filter { sample ->
        sample.bpm in 1L..300L && sample.time >= start && sample.time < end &&
            overlaps.none { sample.time >= it.start && sample.time < it.end }
    }.distinct()
        // Duplicate records from one origin can disagree at the same instant.
        // Do not count both readings as separate evidence or choose one arbitrarily.
        .groupBy { it.time }.values.mapNotNull { it.singleOrNull() }
        .sortedBy { it.time }
}
