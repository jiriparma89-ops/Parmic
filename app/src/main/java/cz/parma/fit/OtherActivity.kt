package cz.parma.fit

import java.time.LocalDate

// Qualitative only. Replacing a selection never adds a session, steps, minutes or energy.
internal enum class OtherActivity(val label:String) {
    GARDEN("Práce na zahradě"), FAMILY("Hry s dětmi"), WORK("Fyzická práce"), OTHER("Jiný pohyb")
}
internal data class ExtraLoad(val activity:OtherActivity,val hard:Boolean) {
    val label get()=activity.label+" • "+if(hard) "náročná zátěž" else "mírná zátěž"
    fun encode()=activity.name+if(hard) ".hard" else ".moderate"
}
internal fun Map<String,*>.extraLoad(day:LocalDate):ExtraLoad? {
    val raw=this["extraLoad.$day"] as? String ?: return null
    val kind=OtherActivity.entries.find { it.name==raw.substringBefore('.') } ?: return null
    return ExtraLoad(kind,raw.endsWith(".hard")).takeIf { it.encode()==raw }
}
internal fun Map<String,*>.heavyDay(day:LocalDate)=this["heavy.$day"]==true || extraLoad(day)?.hard==true

internal fun trainingLoad(result:CoachResult, day:LocalDate, diary:Map<String,*>, movement:Movement,
    sport:Long?, available:Int?):CoachResult {
    val extra=diary.extraLoad(day)
    val timed=lifePlan(result,movement,sport,diary.heavyDay(day),diary.heavyDay(day.minusDays(1)),available,
        extra?.takeUnless { it.hard }?.label)
    if(extra==null) return timed
    val detail="Další aktivity • ${extra.label}. Minuty ani kalorie nepřičítám."
    return timed.copy(plan=timed.plan.copy(note=timed.plan.note+"\n"+detail))
}
