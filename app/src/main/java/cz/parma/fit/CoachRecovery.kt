package cz.parma.fit

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

internal data class CoachSleep(val upperMinutes: Long, val source: String)

// Time not marked awake is an upper bound, not a measure of recovery.
// Use one main session to avoid adding overlapping sources or treating a nap as a full night.
internal fun mainSleep(records: List<SleepEntry>, now: Instant, zone: ZoneId): CoachSleep? {
    val day = now.atZone(zone).toLocalDate()
    return records.filter { it.usable && it.end <= now && it.end.atZone(zone).toLocalDate() == day }
        .maxWithOrNull(compareBy<SleepEntry> { Duration.between(it.start, it.end) }.thenBy { it.modified })
        ?.let {
            val upper = Duration.between(it.start, it.end) - it.awake
            upper.toMinutes().takeIf { minutes -> minutes>0 }?.let { minutes -> CoachSleep(minutes,it.source) }
        }
}

internal enum class CoachMode(val title: String, val movement: String) {
    AUTO("Automaticky", ""),
    WALK("Pás • chůze po rovině", "na pásu bez sklonu"),
    BIKE("Kolo • spinning", "vsedě s minimálním odporem, pouze bez bolesti"),
    STRENGTH("Posilování vsedě", "vsedě střídavě stáhni lopatky a povol, s pauzami")
}

internal data class CoachRecovery(
    val pain: Boolean = false,
    val tired: Boolean = false,
    val target: IntRange? = null,
    val mode: CoachMode = CoachMode.AUTO,
    val shorter: Boolean = false,
    val bedtime: LocalDateTime? = null,
    val lowEnergy: Boolean = false,
    val bikeTarget: IntRange? = null
)

// One occurrence, never an inferred recurring schedule.
internal fun nextBedtime(now: LocalDateTime, time: LocalTime): LocalDateTime {
    val selected = now.toLocalDate().atTime(time)
    return if (selected.isBefore(now.withSecond(0).withNano(0))) selected.plusDays(1) else selected
}

internal fun coachRange(low: String, high: String): IntRange? {
    if (low.isBlank() || !validWorkoutHr(low, high)) return null
    return low.toInt()..high.toInt()
}

internal fun pulseFeedback(samples: List<WorkoutPulse>, target: IntRange?): String {
    if (samples.isEmpty()) return "Tep poslední aktivity ze stejného zdroje chybí."
    val rates = samples.distinct().map { it.bpm }
    val observed = if (rates.size == 1) "Jediný vzorek ${rates.first()}"
        else "Naměřeno ${rates.min()}–${rates.max()}"
    val comparison = target?.let { range ->
        val inside = rates.count { it in range.first.toLong()..range.last.toLong() }
        " • ve vlastním rozmezí pro chůzi $inside/${rates.size} vzorků"
    }.orEmpty()
    return "$observed tep/min$comparison."
}
