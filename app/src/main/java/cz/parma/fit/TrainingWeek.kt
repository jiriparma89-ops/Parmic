package cz.parma.fit

import org.json.JSONArray
import java.time.LocalDate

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
    val trained = recentCompletions(today) { settings[it] as? String }.take(2).count {
        it.day >= today.minusDays(14) && it.minutes >= 60 && it.rating in setOf(Effort.RIGHT, Effort.EASY)
    } == 2
    // Only confirmed capacity or today's smaller recommendation may set the ceiling.
    // Projections alternate exercises but never advance the training level.
    val capacity = current?.mix?.takeIf { it.strength <= 12 }
    var variant = 1 - (capacity?.variant ?: 1)
    var streak = 0
    var lastMode: CoachMode? = null
    return (0L..29L).map { offset ->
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
            settings["heavy.$day"] == true -> pause("Náročný den • odpočinek")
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
                val tempo = goal == GoalKind.LOSE && trained && streak == 0 && shift in setOf("V","D")
                val label = if (goal != GoalKind.LOSE) "Orientačně"
                    else if (tempo) "60 min • intervaly podle regenerace"
                    else "60 min • lehce"
                val draft = mixedPlan(label,mode,budget,!tempo,"Skutečnou zátěž určí až dnešní regenerace.")
                if (goal == GoalKind.LOSE) adaptRoutine(draft,day) { settings[it] as? String } else draft

            }
        }
        // A saved plan reserves time even though it has not been performed.
        val busy = plan.steps.isNotEmpty() || (offset == 0L && finished) || reserved?.contains(day) == true
        streak = if (busy) streak + 1 else 0
        if (plan.mode != null) lastMode = plan.mode
        TrainingDay(day,shift,plan)
    }
}
