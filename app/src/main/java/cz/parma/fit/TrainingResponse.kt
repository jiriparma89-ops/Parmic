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

// These are explicit entries in RecoveryEditor. Absence of a flag is
// not an affirmative report of good recovery.
internal fun reportedSymptoms(day:LocalDate, read:(String)->String?):List<String> {
    val key="response.$day"
    val status=read(key)
    return listOfNotNull(
        "málo energie".takeIf { status=="LOW" || read("$key.energy")=="LOW" },
        when {
            status=="TIRED" -> "únava"
            read("$key.fatigue")=="MILD" -> "mírná únava"
            else -> null
        },
        "bolest kolene".takeIf { read("$key.knee")=="PAIN" }
    )
}

private fun CoachMode.afterSport()=when(this) {
    CoachMode.WALK -> "chůzi nebo pásu"
    CoachMode.BIKE -> "jízdě na kole"
    CoachMode.STRENGTH -> "posilování"
    CoachMode.AUTO -> null
}

private fun unambiguousResponses(day:LocalDate, observations:List<AfterTraining>) =
    observations.filter { it.day>=day.minusDays(28) && it.day<day }
        .distinct().groupBy { it.day }.values.mapNotNull { it.singleOrNull() }
        .sortedByDescending { it.day }

// Separate safety signal, not a 7/21 trend. Do not lose explicit reports
// during an outage, or clear them merely because sleep is imported later.
internal fun repeatedReports(day:LocalDate, observations:List<AfterTraining>,
    read:(String)->String?):String? {
    val recent=unambiguousResponses(day,observations).filter { it.day>=day.minusDays(7) }
    for((mode,rows) in recent.groupBy { it.mode }) {
        val category=mode.afterSport() ?: continue
        val latest=rows.take(2).map { reportedSymptoms(it.day.plusDays(1),read) }
        if(latest.size<2 || latest.any { it.isEmpty() }) continue
        val signs=latest.flatten().distinct().joinToString()
        return "V posledním týdnu se ve tvých hlášeních den po $category dvakrát objevily potíže ($signs). " +
            "Dnes proto bez rychlých úseků. Příčina není jistá."
    }
    return null
}

// Compare only observed recovery after a single exercise of the same kind
// on a day. A missing sleep record cannot count as a good or a short night.
// This signal may ease a future session, never award minutes or cancel one.
internal fun reactionTrend(day:LocalDate, observations:List<AfterTraining>,
    read:(String)->String?):String? {
    val unique=unambiguousResponses(day,observations)
    fun strained(row:AfterTraining)=row.shortSleep==true || reportedSymptoms(row.day.plusDays(1),read).isNotEmpty()
    for((mode,rows) in unique.filter { it.shortSleep!=null }.groupBy { it.mode }) {
        val (recent,prior)=rows.partition { it.day>=day.minusDays(7) }
        val count=recent.count(::strained)
        val before=prior.count(::strained)
        if(prior.size<3 || count<2 || count*2<=recent.size || before*2>=prior.size) continue
        val category=mode.afterSport() ?: continue
        return "Po $category se krátký spánek nebo hlášené potíže objevily " +
            "za 7 dní v $count/${recent.size} případech, v předchozích 21 dnech v $before/${prior.size}. " +
            "Dnes proto bez rychlých úseků. Příčina není jistá."
    }
    return null
}
