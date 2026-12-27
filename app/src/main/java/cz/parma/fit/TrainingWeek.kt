package cz.parma.fit

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import org.json.JSONArray
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class TrainingDay(val day: LocalDate, val shift: String, val plan: GuidedPlan)

// A rolling, read-only outlook. Never store projections as completed activities or
// feed them back to the coach as measured minutes. Today belongs to TodayCard.
internal fun trainingWeek(
    today: LocalDate, current: GuidedPlan?, settings: Map<String,*>, finished: Boolean = false, days: Int = 30
): List<TrainingDay> {
    val shifts = checkedShifts(settings["shifts"])
    val reserved = runCatching {
        val rows = JSONArray((settings["workouts"] ?: "[]") as String)
        (0 until rows.length()).map { LocalDate.parse(rows.getJSONObject(it).getString("day")) }.toSet()
    }.getOrNull()
    val state = CoachRecovery()
    // Only confirmed capacity or today's smaller recommendation may set the ceiling.
    // Projections alternate exercises but never advance the training level.
    val capacity = current?.mix?.takeIf { it.strength <= 12 }
    var variant = 1 - (capacity?.variant ?: 1)
    var streak = 0
    var lastMode: CoachMode? = null
    return (0L until days.toLong()).map { offset ->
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
                    goal == GoalKind.LOSE && lastMode != null -> alternateDevice(lastMode)
                    preferred == CoachMode.BIKE -> CoachMode.BIKE
                    lastMode == CoachMode.WALK && goal == GoalKind.FITNESS -> CoachMode.BIKE
                    else -> CoachMode.WALK
                }
                val budget = if (goal == GoalKind.LOSE) Mix(40,20,variant) else when (shift) {
                    "R","R2" -> Mix(8,4,variant)
                    "SD" -> Mix(minOf(16,capacity?.cardio ?: 10),minOf(6,capacity?.strength ?: 4),variant)
                    else -> capacity?.copy(variant=variant) ?: Mix(10,4,variant)
                }
                variant = 1 - variant
                val label = if (goal != GoalKind.LOSE) "Orientačně"
                    else if (streak == 0 && shift in setOf("V","D")) "60 min • dle kondice"
                    else "60 min • lehce"
                mixedPlan(label,mode,budget,true,"Skutečnou zátěž určí až dnešní regenerace.")

            }
        }
        // A saved plan reserves time even though it has not been performed.
        val busy = plan.steps.isNotEmpty() || (offset == 0L && finished) || reserved?.contains(day) == true
        streak = if (busy) streak + 1 else 0
        if (plan.mode != null) lastMode = plan.mode
        TrainingDay(day,shift,plan)
    }
}

internal fun Activity.showTrainingWeek(todayPlan: GuidedPlan?) {
    val today = LocalDate.now()
    val settings = diaryPrefs("parma_fit", Context.MODE_PRIVATE).all
    val finished = diaryPrefs("guided_session_v1", Context.MODE_PRIVATE)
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
    AlertDialog.Builder(this).setTitle("Trénink na 30 dní")
        .setMessage("$summary\n\nBudoucí dny jsou předběžné. Intervaly jen po zvládnutí lehké sestavy. Každý den rozhodne aktuální spánek, únava a stav kolene. Cvič jen podle dnešní karty.")
        .setPositiveButton("Zavřít",null).show()
}
