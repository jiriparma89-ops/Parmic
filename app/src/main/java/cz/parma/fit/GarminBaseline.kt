package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.LocalDate
import java.time.ZoneId

internal data class GarminBaseline(val mode: CoachMode, val observed: Long, val cardio: Int)

// This is an initial duration hint, never a completion or an addition to the day's load.
// Require two different days and recovery evidence for both. The response reader already
// excludes mixed days, ambiguous overlapping sources and sleep preceding the activity.
internal fun garminBaseline(day: LocalDate, zone: ZoneId, activity: CoachActivity, shift: String,
    recovery: CoachRecovery, read: (String) -> String?): GarminBaseline? {
    if (!activity.activityKnown || activity.hasActivity || activity.records.isNotEmpty() ||
        activity.excessiveLoad || shift !in setOf("V","D","SD")) return null
    val records = activity.completedRecords.filter { it.completed && it.overnightStart == null &&
        it.session.source == GARMIN_ORIGIN && it.session.start < it.session.end }
        .groupBy { it.session.start.atZone(zone).toLocalDate() }
    val observed = activity.responses.filter { it.day < day && it.day >= day.minusDays(14) }
        .sortedByDescending { it.day }
    for (mode in listOf(CoachMode.BIKE,CoachMode.WALK)) {
        if (shift == "SD" && mode != CoachMode.BIKE) continue
        val recent = observed.filter { it.mode == mode }.take(2)
        if (recent.map { it.day }.distinct().size != 2 || recent.first().day < day.minusDays(7)) continue
        val limit = if (mode == CoachMode.BIKE) recovery.bikeTarget?.last else recovery.target?.last
        val lengths = recent.mapNotNull { item ->
            val next = "response.${item.day.plusDays(1)}"
            if (item.shortSleep != false || read(next) in setOf("LOW","TIRED") ||
                read("$next.knee") == "PAIN" || read("$next.energy") == "LOW") return@mapNotNull null
            val rows = records[item.day] ?: return@mapNotNull null
            val row = rows.map { it.session }.distinct().singleOrNull() ?: return@mapNotNull null
            val same = if (mode == CoachMode.BIKE) row.type in setOf(Session.EXERCISE_TYPE_BIKING,
                Session.EXERCISE_TYPE_BIKING_STATIONARY)
                else row.type in setOf(Session.EXERCISE_TYPE_RUNNING_TREADMILL, Session.EXERCISE_TYPE_WALKING)
            if (!same || row.end.atZone(zone).toLocalDate() != item.day ||
                row.minutes !in 20L..180L || limit != null && rows.any { r -> r.pulse.any { it.bpm > limit } })
                return@mapNotNull null
            row.minutes
        }
        if (lengths.size != 2) continue
        // Recorded duration can include pauses. Use at most 70% of the shorter session,
        // capped at 24 min (20 on SD). No strength credit from Garmin cardio.
        val shorter = lengths.min()
        val cardio = minOf((shorter * 7 / 20).toInt() * 2, if (shift == "SD") 20 else 24)
        return GarminBaseline(mode,shorter,cardio)
    }
    return null
}
