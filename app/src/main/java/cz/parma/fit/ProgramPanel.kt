package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import java.time.LocalDate
import java.time.ZoneId

// Evaluate only closed days. A late launch never writes back into earlier weeks.
internal fun MainActivity.closeProgramWeek(day:LocalDate,history:PersonalHistory) {
    val prefs=diaryPrefs("parma_fit",Context.MODE_PRIVATE)
    val settings=prefs.all
    val start=effective("profile.",day,settings) ?: return
    if(day!=LocalDate.now() || day<start.plusDays(7) || programOn(day,start,settings)!=null) return
    val weights=weightHistory(diaryPrefs("parmic_manual_weight_kg",0).all,day)
    val guided=diaryPrefs("guided_session_v1",0).all
    val observed=history.takeIf { it.day==day && it.zone==ZoneId.systemDefault() } ?: PersonalHistory()
    val decision=programReview(day,settings,guided,weights,observed) ?: return
    prefs.edit().putString("program.$day",decision.encode()).apply()
}

internal fun MainActivity.showProgram(openPlan:()->Unit) {
    val day=LocalDate.now()
    val settings=diaryPrefs("parma_fit",0).all
    val start=effective("profile.",day,settings) ?: return
    val week=programOn(day,start,settings)
    val next=week?.until?.plusDays(1) ?: start.plusDays(7)
    val phase=week?.phase ?: TrainingPhase.BASE
    val text=buildString {
        appendLine(profileSummary(day,settings))
        appendLine()
        appendLine(week?.report ?: "Sbírám první týden. Zapisuj váhu aspoň třikrát týdně, jídla a hodnocení tréninků.")
        appendLine("\nTento týden • ${phase.label}")
        appendLine(phase.aim)
        appendLine("Další vyhodnocení od ${next.format(weightCalendarDate)} po otevření aplikace.")
        appendLine("\nPokud zvládneš zátěž a dobře se zotavíš")
        phaseOutlook(phase).drop(1).forEachIndexed { index,stage ->
            val from=next.plusWeeks(index.toLong())
            appendLine("\n${from.format(weightCalendarDate)} • ${stage.label}\n${stage.aim}")
        }
        appendLine("\nPostup závisí na zvládnutých sestavách a spánku. Směna, koleno a aktuální únava mají přednost. Další týdny jsou předběžné.")
    }
    AlertDialog.Builder(this).setTitle("Týdenní rozbor").setMessage(text)
        .setPositiveButton("Plán na 31 dní"){_,_-> openPlan() }
        .setNegativeButton("Zavřít",null).show()
}
