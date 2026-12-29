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
    if(mode !in setOf(CoachMode.WALK,CoachMode.BIKE) || minutes<330 || (capacity?:12)<12) return null
    val loaded=(previousMinutes ?: 0)>=45
    val longShift=shift in setOf("R","R2")
    val limit=when {
        lowEnergy || minutes<360 || caution -> 12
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
        if(lowEnergy) add("Hlásíš málo energie.")
        if(loaded) add("Včera $previousMinutes min pohybu.")
        if(longShift) add("Po dlouhé směně bez intervalů.")
        if(debt!=null) add(debt.reason)
        add("Dnes velmi lehce včetně uvolnění.")
    }.joinToString(" ")
    return recoveryPlan(mode,0,why,duration)
}
