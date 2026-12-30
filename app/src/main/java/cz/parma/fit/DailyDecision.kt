package cz.parma.fit

import java.time.LocalDate
import java.time.format.DateTimeFormatter

// Only render the dated projection. Never save a suggestion into the manual workout diary.
internal fun plannedTrainingText(today:LocalDate, from:LocalDate, until:LocalDate,
    current:GuidedPlan?, outlook:List<TrainingDay>, loading:Boolean):String {
    val rows=outlook.takeIf { it.firstOrNull()?.day==today }.orEmpty()
    val dates=rows.associate { it.day to it.plan }.toMutableMap()
    if (current!=null) dates[today]=current
    val fmt=DateTimeFormatter.ofPattern("d. M.")
    val visible=dates.filterKeys { it>=from && it<until }.toSortedMap()
    return buildString {
        appendLine("PLÁN TRENÉRA")
        if(visible.isEmpty()) append(when {
            until<=today -> "Minulé období • viz zaznamenané aktivity."
            loading -> "Přepočítávám plán…"
            else -> "Pro toto období otevři výhled v plánu na 31 dní."
        })
        for((date,plan) in visible) {
            appendLine("${date.format(fmt)} • ${plan.title}")
            if(plan.steps.isEmpty() && plan.note.isNotBlank()) appendLine(plan.note.lineSequence().first())
        }
    }.trimEnd()
}

internal fun decisionDetails(version:String, day:LocalDate, plan:GuidedPlan?, reason:String?,
    shift:String, previous:String, profile:CoreProfile?, recovery:CoachRecovery,
    activity:CoachActivity?, steps:Long?, available:Int?, manual:String?, skipped:Boolean,
    busy:Boolean, running:Boolean, loading:Boolean):String=buildString {
    appendLine("Parmic $version • ${day.format(DateTimeFormatter.ofPattern("d. M. yyyy"))}")
    if(loading) appendLine("Probíhá ověření dat. Výsledek se může změnit.")
    appendLine(plan?.title ?: "Nelze ověřit dnešní sestavu.")
    if(running) appendLine("Spuštěná sestava zůstává beze změny.")
    else if(plan?.steps?.isNotEmpty()==true && !reason.isNullOrBlank()) appendLine(reason)
    if(!plan?.note.isNullOrBlank()) appendLine(plan?.note)
    appendLine("\nDnes • $shift\nVčera • $previous")
    appendLine("Výdrž v profilu • "+(profile?.capacity?.takeIf { it>0 }?.let { "$it min" } ?: "nepotvrzená"))
    appendLine("Vlastní plán • "+(manual ?: "žádný pro dnešek"))
    if(skipped) appendLine("Ručně zvolený odpočinek. Zrušíš ho tlačítkem Obnovit dnešní doporučení.")
    if(recovery.pain) appendLine("Hlášená bolest kolene.")
    if(recovery.tired) appendLine("Hlášená únava.")
    if(recovery.lowEnergy) appendLine("Hlášená nízká energie.")
    if(busy) appendLine("Označen fyzicky náročný den.")
    if(available!=null) appendLine("Volný čas • $available min")
    val sleep=activity?.sleep?.takeIf { it.upperMinutes>0 }
    appendLine("Spánek • "+(sleep?.let { "nejvýše ${it.upperMinutes} min • ${it.source}" } ?: "bez měření"))
    appendLine("Posledních 24 h • "+(activity?.sleep24?.let { "nejvýše ${it.upperMinutes} min • ${it.source}" } ?: "bez aktuálního měření"))
    appendLine("Kroky • "+(steps?.toString() ?: "bez měření"))
    appendLine("Aktivity • "+when {
        activity?.activityKnown!=true -> "nelze ověřit"
        else -> "Health Connect v ${activity.readAt.withSecond(0).withNano(0)} • ${activity.records.size} záznamů"
    })
    activity?.history?.let { history ->
        val nights=(0L..6L).mapNotNull { history.sleep[day.minusDays(it)]?.takeIf { minutes -> minutes>0 } }
        if(nights.isNotEmpty()) appendLine("Posledních 7 dní • spánek pod 7 h v ${nights.count { it<420 }}/${nights.size} záznamech.")
        val prior=(1L..7L).mapNotNull { history.minutes[day.minusDays(it)] }
        if(prior.isNotEmpty()) appendLine("Aktivita za předchozích 7 dní • zaznamenáno ${prior.sum()} min.")
    }
    append("Přepočet načte aktuální údaje. Historii ani vlastní plány nezmění.")
}
