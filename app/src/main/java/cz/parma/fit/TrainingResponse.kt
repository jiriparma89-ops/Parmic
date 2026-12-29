package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class AfterTraining(val day: LocalDate, val mode: CoachMode, val shortSleep: Boolean?)

// One observation per local day. A mixed day, a competing source or a sleep
// starting before the workout ended cannot be attributed to a single sport.
internal fun observedResponses(now: Instant, zone: ZoneId, sessions: List<WorkoutSession>,
    nights: List<SleepEntry>): List<AfterTraining> {
    val today = now.atZone(zone).toLocalDate()
    val sleep = nights.filter { it.usable && it.end <= now }.groupBy { it.end.atZone(zone).toLocalDate() }
    return sessions.filter { it.start < it.end && it.end <= now }.distinct()
        .groupBy { it.start.atZone(zone).toLocalDate() }.mapNotNull { (date, rows) ->
            if (date >= today || date < today.minusDays(28)) return@mapNotNull null
            val row = rows.singleOrNull() ?: return@mapNotNull null
            if (row.source.isBlank() || row.end.atZone(zone).toLocalDate() != date || row.minutes < 5) return@mapNotNull null
            val mode = when(row.type) {
                Session.EXERCISE_TYPE_RUNNING_TREADMILL, Session.EXERCISE_TYPE_WALKING -> CoachMode.WALK
                Session.EXERCISE_TYPE_BIKING, Session.EXERCISE_TYPE_BIKING_STATIONARY -> CoachMode.BIKE
                Session.EXERCISE_TYPE_CALISTHENICS, Session.EXERCISE_TYPE_STRENGTH_TRAINING -> CoachMode.STRENGTH
                else -> return@mapNotNull null
            }
            val after = sleep[date.plusDays(1)].orEmpty().filter { it.start >= row.end }
            val duration = after.maxOfOrNull { it.end }?.let { mainSleep(after,it,zone)?.upperMinutes }
            AfterTraining(date,mode,duration?.let { it < 420 })
        }.sortedByDescending { it.day }
}

internal fun sleepDebt(day: LocalDate, history: CoachHistory?): WeekAdvice? {
    val sleep = history?.sleep ?: return null
    val recent = (0L..6L).mapNotNull { sleep[day.minusDays(it)]?.takeIf { n -> n>0 } }
    val month = (0L..27L).mapNotNull { sleep[day.minusDays(it)]?.takeIf { n -> n>0 } }
    val short = recent.count { it < 420 }
    if (short < 4 && month.count { it < 420 } < 14) return null
    if (recent.count { it < 360 } >= 3 || (short >= 4 && sleep[day] in 1L..419L))
        return WeekAdvice(WeekAdjustment.REST,"Po opakovaně krátkém spánku dnes dej přednost odpočinku.")
    return WeekAdvice(WeekAdjustment.LIGHT,"V posledních týdnech se opakuje spánek pod 7 hodin, takže dnes jen lehce.")
}

internal fun sensitiveSport(day: LocalDate, mode: CoachMode, observations: List<AfterTraining>,
    completed: List<Completion>, report: (LocalDate) -> String?): Boolean {
    val same = observations.filter { it.mode == mode }.associateBy { it.day }
    val local = completed.filter { it.mode == mode }.map { it.day }
    val evidence = (same.keys + local).filter { it < day && it >= day.minusDays(28) }.mapNotNull { date ->
        val fatigue = report(date.plusDays(1))
        when {
            fatigue in setOf("LOW","TIRED") || same[date]?.shortSleep == true -> true
            same[date]?.shortSleep == false -> false
            else -> null
        }
    }
    return evidence.count { it } >= 2 && evidence.count { it } * 2 > evidence.size
}
