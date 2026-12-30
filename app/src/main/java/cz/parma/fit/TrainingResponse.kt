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
            val duration = dailyCoachSleep(after,now,zone)[date.plusDays(1)]
            AfterTraining(date,mode,duration?.let { it < 420 })
        }.sortedByDescending { it.day }
}

internal fun sleepDebt(day: LocalDate, history: CoachHistory?): WeekAdvice? {
    val sleep = history?.sleep ?: return null
    val recent = (0L..6L).mapNotNull { sleep[day.minusDays(it)]?.takeIf { n -> n>0 } }
    val month = (0L..27L).mapNotNull { sleep[day.minusDays(it)]?.takeIf { n -> n>0 } }
    val short = recent.count { it < 420 }
    if (short < 4 && month.count { it < 420 } < 14) return null
    if (recent.count { it < 360 } >= 3)
        return WeekAdvice(WeekAdjustment.LIGHT,"Alespoň tři spánky pod 6 hodin za týden. Bez náročných intervalů. $REST_TIP")
    return WeekAdvice(WeekAdjustment.LIGHT,"Za 28 dní spánek pod 7 hodin v ${month.count { it<420 }}/${month.size} zaznamenaných dnech. $REST_TIP")
}

internal fun sensitiveSport(day: LocalDate, mode: CoachMode, observations: List<AfterTraining>,
    completed: List<Completion>, history:CoachHistory?=null, report: (LocalDate) -> String?): Boolean {
    val same = observations.filter { it.mode == mode }.associateBy { it.day }
    val local = completed.filter { it.mode == mode }.map { it.day }
    // A common pattern on other days is not evidence against one particular
    // device. Sleep debt still limits intensity independently of this comparison.
    val comparison=history?.sleep.orEmpty().filter { (wake,minutes) ->
        val prior=wake.minusDays(1)
        wake in day.minusDays(27)..day && minutes>0 && prior !in same && prior !in local
    }.values
    val usualDeficit=comparison.size>=5 && comparison.count { it<420 }*2>comparison.size
    val evidence = (same.keys + local).filter { it < day && it >= day.minusDays(28) }.mapNotNull { date ->
        val fatigue = report(date.plusDays(1))
        when {
            fatigue in setOf("LOW","TIRED") -> true
            same[date]?.shortSleep == true -> !usualDeficit
            same[date]?.shortSleep == false -> false
            else -> null
        }
    }
    return evidence.count { it } >= 2 && evidence.count { it } * 2 > evidence.size
}
