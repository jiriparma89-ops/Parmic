package cz.parma.fit

import android.app.AlertDialog
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import org.json.JSONObject

internal data class PlanDay(val date: LocalDate, val goal: DailyGoal?, val shift: String,
    val meals: List<String>, val training: GuidedPlan, val window: String)

internal fun monthPlan(today: LocalDate, settings: Map<String,*>, kitchen: Map<String,*>,
    current: GuidedPlan?, finished: Boolean): List<PlanDay> {
    val profile = runCatching { JSONObject(settings["profileV1"] as String) }.getOrNull()
    val roster = checkedShifts(settings["shifts"])
    val normalized = JSONObject(roster?.toString() ?: "{}")
    if (roster != null) for (i in -1L..29L) {
        val key = today.plusDays(i).toString()
        if (!normalized.has(key)) normalized.put(key,"V")
    }
    val inputs = mutableMapOf<String,Any?>().apply { putAll(settings) }
    inputs["shifts"] = normalized.toString()
    val training = trainingWeek(today,current,inputs,finished)
    val shifts = training.associate { it.day to it.shift }
    val intake = MealIntake.read(today,settings["foods"],true)
    return training.chunked(7).flatMap { week ->
        val start = week.first().day
        val menu = runCatching {
            WeekPlan(start,kitchen,if (start == today) intake else MealIntake(0,emptySet()),shifts,true)
                .apply { length = week.size }
        }.getOrNull()
        val proposals = if (profile?.optString("diet").isNullOrBlank())
            menu?.proposePeriod { DailyGoal.on(it,settings) }?.changes else null
        week.map { (day,code,plan) ->
            val goal = DailyGoal.on(day,settings)
            val after = normalized.optString(day.minusDays(1).toString()) in setOf("N","N2")
            val (label,hour) = when (code) {
                "R","R2" -> "Ranní 06–18" to 19
                "SD" -> "SD 06–14" to 16
                "N","N2" -> "Noční 18–06" to 15
                "D" -> "Dovolená" to 10
                "V" -> "Volno" to 10
                else -> "Ověř směny" to 10
            }
            val minutes = minOf(profile?.optInt("minutes",60) ?: 60,
                ((settings["freeUntil.$day"] as? Int) ?: 1440)-hour*60)
            val fitted = if (plan.totalSeconds > minutes*60) compactSession(plan,minutes) else plan
            val reason = when {
                after -> "Po noční • spánek a regenerace"
                code in setOf("N","N2") -> "Před noční • odpočinek"
                day == today && finished -> "Hotovo"
                !profile?.optString("limits").isNullOrBlank() -> "Ověř zdravotní omezení před pohybem"
                settings["heavy.$day"] == true -> "Náročný den • odpočinek"
                fitted == null -> "Nedostatek času • odpočinek"
                else -> null
            }
            val workout = reason?.let { GuidedPlan(it,emptyList(),"") } ?: requireNotNull(fitted)
            val times = when {
                after -> listOf("13","16","18","21")
                code in setOf("N","N2") -> listOf("09","21","13","17")
                code in setOf("R","R2","SD") -> listOf("05","09","12","20")
                else -> listOf("08","11","13","18")
            }
            val dishes = when {
                !profile?.optString("diet").isNullOrBlank() -> null
                menu == null -> null
                MealSlot.entries.any { it.key(day) in kitchen } -> menu.pending(day)
                else -> proposals?.get(day)
            }
            val meals = MealSlot.entries.filterNot { day == today && it in intake?.recorded.orEmpty() }.map {
                "${times[it.ordinal]} h • ${it.label} • " + (dishes?.get(it)?.let { meal -> "${meal.dish.label} • ${meal.kcal} kcal" } ?: "vyber podle omezení a rozpočtu")
            }.sorted()
            PlanDay(day,goal,label,meals,workout,if (workout.steps.isEmpty()) "" else
                "$hour:00 • ${(workout.totalSeconds+59)/60} min")
        }
    }
}

internal fun ComponentActivity.showMonthPlan(current: GuidedPlan?, energy: EnergyPlan?) = lifecycleScope.launch {
    val guided = diaryPrefs("guided_session_v1",0).all
    val prefs = guided + diaryPrefs("parma_fit",0).all
    val today = LocalDate.now()
    val kitchen = diaryPrefs("dinnerPlanV1",0).all
    val finished = diaryPrefs("guided_session_v1",0).getString("done",null) == today.toString()
    val days = withContext(Dispatchers.Default) { monthPlan(today,prefs,kitchen,current,finished) }
    if (isFinishing || isDestroyed) return@launch
    val host = this@showMonthPlan
    val summary = energy?.explanation ?: "Ruční režim nebo neúplný profil. Automatiku zapneš v nabídce Můj cíl."
    val rows = days.map { day ->
        "${day.date.format(weightCalendarDate)} • ${day.shift}\n${day.goal?.kcal ?: "—"} kcal • ${day.window} ${day.training.title}"
    }
    AlertDialog.Builder(host).setTitle("30 dní • vyber den")
        .setAdapter(android.widget.ArrayAdapter(host, android.R.layout.simple_list_item_1, (listOf("Výpočet a pokrok\n" + summary.substringBefore('\n')) + rows))) { dialog,i ->
            val day = days.getOrNull(i-1)
            AlertDialog.Builder(host).setTitle(day?.shift ?: "Výpočet a pokrok")
                .setMessage(if (day == null) summary else listOf(rows[i-1],day.meals.joinToString("\n"),
                    day.training.summary + "\nOrientační plán. Před cvičením ověř dnešní kartu.").joinToString("\n\n"))
                .setPositiveButton("Zpět") { _,_ -> (dialog as AlertDialog).show() }.show()
        }.setNegativeButton("Zavřít",null).show()
}
