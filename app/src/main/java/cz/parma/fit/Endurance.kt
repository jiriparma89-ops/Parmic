package cz.parma.fit

import java.time.LocalDate
import java.time.ZoneId
import androidx.health.connect.client.records.ExerciseSessionRecord as Session

// Only completed, distinct combined days establish both components.
// A watch session may corroborate load but cannot certify strength work.
internal fun sustainedMix(day:LocalDate, completed:List<Completion>, history:CoachHistory?,
    read:(String)->String?):Mix? {
    val recent=completed.filter { !it.recovery && it.day >= day.minusDays(14) && it.day < day }
        .distinctBy { it.day }.sortedByDescending { it.day }
    if (recent.any {
        val key="response.${it.day.plusDays(1)}"
        it.rating==Effort.HARD || read(key) in setOf("TIRED","LOW") ||
            read("$key.energy")=="LOW" || read("$key.knee")=="PAIN"
    }) return null
    val proof=recent.filter { c ->
        val sleep=history?.sleep?.get(c.day.plusDays(1))
        c.mix!=null && (sleep==null || sleep>=420) && (sleep!=null || c.rating!=null)
    }.take(2)
    if(proof.size<2 || proof.first().day<day.minusDays(7)) return null
    val cardio=proof.minOf { it.mix!!.cardio }.coerceAtMost(40)
    val strength=proof.minOf { it.mix!!.strength }
    return Mix(cardio,strength,1-proof.first().mix!!.variant)
}

// One two-minute step, not a jump from 12 to 20 minutes of strength.
internal fun Mix.progressed(grow:Boolean, ceiling:Int):Mix {
    if(!grow || total+2>ceiling) return this
    return when {
        strength<12 && cardio>=strength*3+4 -> copy(strength=strength+2)
        cardio<40 -> copy(cardio=minOf(40,cardio+2))
        strength<20 -> copy(strength=strength+2)
        else -> this
    }
}

// A longer ride or walk can sustain only the cardio part. Count one day at
// most, excluding timer days and unreliable or conflicting recordings.
internal fun familiarCardioDays(day:LocalDate, zone:ZoneId, sport:CoachMode, data:CoachActivity,
    actual:List<Completion>, limit:Int?, read:(String)->String?):Int {
    val types=when(sport){
        CoachMode.BIKE -> setOf(Session.EXERCISE_TYPE_BIKING,Session.EXERCISE_TYPE_BIKING_STATIONARY)
        CoachMode.WALK -> setOf(Session.EXERCISE_TYPE_WALKING,Session.EXERCISE_TYPE_RUNNING_TREADMILL)
        else -> return 0
    }
    return data.completedRecords.groupBy { it.session.start.atZone(zone).toLocalDate() }.count { (date,rows) ->
        val s=rows.map { it.session }.distinct().singleOrNull() ?: return@count false
        val key="response.${date.plusDays(1)}"
        date in day.minusDays(28)..day.minusDays(2) && s.end.atZone(zone).toLocalDate()==date &&
            s.type in types && s.source==GARMIN_ORIGIN && s.minutes in 40L..120L &&
            rows.all { it.completed && it.overnightStart==null && (limit==null || it.pulse.none { p->p.bpm>limit }) } &&
            actual.none { it.day==date } && read(key) !in setOf("TIRED","LOW") &&
            read("$key.energy")!="LOW" && read("$key.knee")!="PAIN"
    }
}
