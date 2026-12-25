package cz.parma.fit

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import org.json.JSONArray
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class TrainingDay(val day: LocalDate, val shift: String, val plan: GuidedPlan)

// A rolling, read-only outlook. Never store projections as completed activities or
// feed them back to the coach as measured minutes. Today belongs to TodayCard.
internal fun trainingWeek(
    today: LocalDate, current: GuidedPlan?, settings: Map<String,*>, finished: Boolean = false
): List<TrainingDay> {
    val shifts = checkedShifts(settings["shifts"])
    val reserved = runCatching {
        val rows = JSONArray((settings["workouts"] ?: "[]") as String)
        (0 until rows.length()).map { LocalDate.parse(rows.getJSONObject(it).getString("day")) }.toSet()
    }.getOrNull()
    val state = CoachRecovery()
    var streak = 0
    var lastMode: CoachMode? = null
    return (0L..6L).map { offset ->
        val day = today.plusDays(offset)
        val shift = shifts?.optString(day.toString()).orEmpty()
        val previous = shifts?.optString(day.minusDays(1).toString()).orEmpty()
        val goal = DailyGoal.on(day, settings)?.kind
        fun pause(title: String) = GuidedPlan(title, emptyList(), "")
        val plan = when {
            offset == 0L -> current ?: pause("Zkontroluj dnešní kartu")
            previous in setOf("N","N2") -> pause("Po noční • spánek a regenerace")
            shift in setOf("N","N2") -> pause("Odpočinek před noční")
            shift.isEmpty() -> pause("Směna chybí • zatím bez zátěže")
            previous.isEmpty() -> pause("Předchozí směna chybí • ověř odpočinek po noční")
            reserved == null -> pause("Nelze ověřit uložené tréninky")
            streak >= 2 -> pause("Regenerace po dvou dnech pohybu")
            day in reserved -> pause("Vlastní plán v deníku • nic nepřidávám")
            else -> {
                val preferred = autoSport(shift,goal,state,day,emptyList())
                val mode = when {
                    preferred == CoachMode.STRENGTH && lastMode == preferred -> null
                    preferred == CoachMode.WALK && lastMode == preferred && goal == GoalKind.FITNESS -> CoachMode.BIKE
                    else -> preferred
                }
                if (mode == null) pause("Regenerace po posilování")
                else dailyAdvice(LocalTime.MIDNIGHT,shift,previous,goal,null,false,false,
                    today = day,selectedMode = mode).copy(note = "Předběžně velmi lehce")
            }
        }
        // A saved plan reserves time even though it has not been performed.
        val busy = plan.steps.isNotEmpty() || (offset == 0L && finished) || reserved?.contains(day) == true
        streak = if (busy) streak + 1 else 0
        lastMode = plan.mode
        TrainingDay(day,shift,plan)
    }
}

internal fun Activity.showTrainingWeek(todayPlan: GuidedPlan?) {
    val today = LocalDate.now()
    val settings = getSharedPreferences("parma_fit", Context.MODE_PRIVATE).all
    val finished = getSharedPreferences("guided_session_v1", Context.MODE_PRIVATE)
        .getString("done", null) == today.toString()
    val rows = trainingWeek(today,todayPlan,settings,finished)
    val fmt = DateTimeFormatter.ofPattern("EEEE d. M.",Locale.forLanguageTag("cs-CZ"))
    val summary = rows.joinToString("\n\n") { (day, code, plan) ->
        val shift = when (code) {
            "R","R2" -> "ranní do 18 h"
            "N","N2" -> "noční 18–06"
            "SD" -> "krátká do 14 h"
            "V" -> "volno"
            "D" -> "dovolená"
            else -> "směna nezadaná"
        }
        val date = if (day == today) "Dnes" else day.format(fmt).replaceFirstChar { it.uppercase() }
        "$date • $shift\n${plan.title}"
    }
    AlertDialog.Builder(this).setTitle("Trénink na 7 dní")
        .setMessage("$summary\n\nBudoucí dny jsou předběžné, cvičení velmi lehké. Každý den rozhodne aktuální spánek, únava a stav kolene. Cvič jen podle dnešní karty.")
        .setPositiveButton("Zavřít",null).show()
}
