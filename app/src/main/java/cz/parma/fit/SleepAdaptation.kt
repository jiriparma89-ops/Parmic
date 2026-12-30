package cz.parma.fit

import java.time.LocalDate

// Today's sleep may include a nap. Yesterday's tail can appear in the rolling
// total, but cannot by itself turn a short night into a rested morning.
internal fun CoachActivity.coachSleep(day:LocalDate):CoachSleep? {
    val main = sleep?.takeIf { it.upperMinutes>0 } ?: return null
    val window = sleep24 ?: return main
    val minutes = minOf(window.upperMinutes, history?.sleep?.get(day) ?: main.upperMinutes)
    return window.copy(upperMinutes=minutes).takeIf { minutes>0 }
}

internal const val REST_TIP = "Po směně si vyhraď delší nerušený spánek v tichu a tmě. Pokud to jde, doplň ho krátkým zdřímnutím. Při ospalosti necvič."

// Conservative planning bands, not an estimate of physiological readiness.
// Called only for an otherwise eligible session. Never turn a stop into exercise.
internal fun sleepSession(day:LocalDate, data:CoachActivity, shift:String, capacity:Int?,
    previousMinutes:Long?, lowEnergy:Boolean, mode:CoachMode, weekly:LoadChoice?,
    debt:WeekAdvice?, caution:Boolean):GuidedPlan? {
    val minutes=data.coachSleep(day)?.upperMinutes ?: return null
    val main=data.sleep?.upperMinutes ?: return null
    if(minutes>=420 && main>=420 && debt==null) return null
    if(mode !in setOf(CoachMode.WALK,CoachMode.BIKE) || minutes<270 || (capacity?:12)<12) return null
    val loaded=(previousMinutes ?: 0)>=45
    val longShift=shift in setOf("R","R2")
    val limit=when {
        lowEnergy || minutes<300 || caution || minutes<360 && loaded -> 12
        minutes<360 && debt!=null -> if(longShift) 14 else 16
        minutes<360 -> 12
        debt!=null || loaded -> 16
        minutes<390 || longShift -> 18
        minutes<420 -> 22
        else -> 24
    }
    val duration=minOf(capacity?:12,limit,weekly?.let { it.limit-it.used } ?: 24,
        if(weekly?.kind==TrainingLoad.RECOVERY) 20 else 24)
    if(duration<12) return null
    val why=buildList {
        add(if(minutes>main) "Dělený spánek • hlavní $main min, celkem započteno nejvýše $minutes min."
            else "Spánek pro dnešní plán nejvýše $minutes min.")
        if(minutes<360) add("Součet je pod 6 h. Necvič při ospalosti.")
        if(lowEnergy) add("Hlásíš málo energie.")
        if(loaded) add("Včera $previousMinutes min pohybu.")
        if(longShift) add("Po dlouhé směně bez intervalů.")
        if(debt!=null) add(debt.reason)
        add("Dnes velmi lehce včetně uvolnění.")
    }.joinToString(" ")
    return recoveryPlan(mode,0,why,duration)
}

// An information gap limits confidence, not measured health. Use only declared
// capacity and recorded workload. Never promote a safety stop or a matched workout.
internal fun cautiousSession(capacity:Int?, mode:CoachMode, shift:String, previous:String,
    data:CoachActivity?, weekly:LoadChoice?, yesterday:Long?, week:WeekAdvice?, combined:Boolean):GuidedPlan? {
    val missing=buildList {
        if(shift.isBlank() || previous.isBlank()) add("směna")
        if(data?.activityKnown!=true) add("aktivity")
        if((data?.sleep?.upperMinutes ?: 0)<=0) add("spánek")
    }
    if(capacity==null || capacity<12 || mode !in setOf(CoachMode.WALK,CoachMode.BIKE)) return null
    if(missing.isEmpty() && (combined || week?.adjustment!=WeekAdjustment.LIGHT)) return null
    val cautious=shift in setOf("R","R2") || shift.isBlank() || previous.isBlank()
    val base=if(missing.isNotEmpty()) capacity/3 else capacity/2
    val ceiling=when {
        (yesterday ?: 0)>=45 || week!=null && missing.isNotEmpty() -> 12
        cautious -> 16
        (yesterday ?: 0)>=20 -> 18
        weekly?.kind==TrainingLoad.RECOVERY -> 20
        else -> 24
    }
    val duration=minOf(base.coerceAtLeast(12),weekly?.let { it.limit-it.used } ?: 24,ceiling)
    if(duration<12) return null
    val why=buildList {
        if(missing.isNotEmpty()) add("Neúplná měření • chybí údaje pro položky ${missing.joinToString()}. Z toho nelze posoudit regeneraci.")
        week?.let { add(it.reason) }
        add("Podle výdrže $capacity min dnes $duration min volně.")
        if(cautious) add("Po dlouhé směně šetři síly, po noční necvič.")
        if(yesterday!=null && yesterday>=20) add("Včera $yesterday min pohybu.")
    }
    return recoveryPlan(mode,0,why.joinToString(" "),duration)
}

// Scale down within the original time and ability. Do not prescribe new
// exercises to someone who only has a seated session or a short remainder.
internal fun GuidedPlan.unload(limit:Int,reason:String):GuidedPlan {
    val minutes=minOf(totalSeconds/60,limit)
    val sport=mode ?: return this
    if(minutes>=12 && sport in setOf(CoachMode.WALK,CoachMode.BIKE))
        return recoveryPlan(sport,mix?.variant ?: 0,reason,minutes.coerceAtMost(24))
    val length=minOf(14,minutes)/2*2
    if(length<8) return GuidedPlan("Odpočinek",emptyList(),reason)
    return GuidedPlan("${title.substringBefore(" • ")} • ${sport.title} $length min",
        guidedSteps(sport,length-6,"velmi lehce"),reason,sport,target=target,activeRecovery=true)
}

// A night shift is a time constraint. No exercise on duty, between two nights,
// or immediately after a shift based only on the previous evening's sleep.
internal fun shiftRecoveryPlan(day:LocalDate,now:java.time.LocalTime,night:Boolean,after:Boolean,
    data:CoachActivity,mode:CoachMode,capacity:Int,previous:String,shift:String,debt:WeekAdvice?):GuidedPlan? {
    val sleep=data.coachSleep(day)?.upperMinutes ?: return null
    if(data.sleep24==null || sleep<300 || previous.isBlank() || night && after) return null
    val why=when {
        after && shift in setOf("V","D") && now.hour in 13..18 && (data.afterShiftSleep ?: 0)>=300 ->
            "Po noční je od 06:00 zaznamenáno nejvýše ${data.afterShiftSleep} min spánku."
        night && now.hour in 10..16 -> "Před noční do 18:00 ponech čas na odpočinek."
        else -> return null
    }
    if(mode==CoachMode.STRENGTH) return GuidedPlan("Uvolnění vsedě • 10 min",
        guidedSteps(mode,4,"velmi lehce"),
        "$why Po předchozích aktivitách se opakoval krátký spánek nebo únava, proto dnes bez kardia. Při ospalosti odpočívej.",
        mode,activeRecovery=true)
    val duration=minOf(capacity,if(sleep<360 || debt!=null || after) 12 else 16)
    return recoveryPlan(mode,0,"$why Jen pokud jsi bdělý a bez potíží. Při ospalosti vynech i uvolnění.",duration)
}
