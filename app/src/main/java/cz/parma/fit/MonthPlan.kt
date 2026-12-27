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
    val meals: List<String>, val training: GuidedPlan, val window: String, val end: java.time.LocalTime? = null)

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
    val training = trainingWeek(today,current,inputs,finished,30)
    val days = training.map { (day,code,plan) ->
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
            val minutes = minOf(profile?.optInt("minutes",30) ?: 30,
                ((settings["freeUntil.$day"] as? Int) ?: 1440)-hour*60)
            val reason = when {
                after -> "Po noční • spánek a regenerace"
                code in setOf("N","N2") -> "Před noční • odpočinek"
                day == today && finished -> "Hotovo"
                !profile?.optString("limits").isNullOrBlank() -> "Ověř zdravotní omezení před pohybem"
                settings["heavy.$day"] == true -> "Náročný den • odpočinek"
                plan.totalSeconds > minutes*60 -> "Nedostatek času • odpočinek"
                else -> null
            }
            val workout = reason?.let { GuidedPlan(it,emptyList(),"") } ?: plan
            val end = if (workout.steps.isEmpty()) null else
                java.time.LocalTime.of(hour,0).plusSeconds(workout.totalSeconds.toLong())
            PlanDay(day,goal,label,emptyList(),workout,if (end == null) "" else
                "$hour:00 • ${(workout.totalSeconds+59)/60} min",end)
    }
    val menu = monthMenu(today,settings,kitchen,days)
    return days.map { row ->
        val meals = menu?.plates?.filter { it.at.toLocalDate() == row.date }?.map { it.detail() }
            ?: MealSlot.entries.map { "${it.label} • potvrď omezení v jídelníčku" }
        row.copy(meals = meals.ifEmpty { listOf("Zkontroluj rozpočet, deník a vhodné suroviny.") })
    }
}

internal fun monthMenu(today: LocalDate, settings: Map<String,*>, kitchen: Map<String,*>,
    days: List<PlanDay>, recent: java.time.LocalTime? = null): Menu? {
    val profile = confirmedKitchen(settings,kitchen) ?: return null
    val times = days.mapNotNull { row -> row.end?.let { row.date to it } }.toMap().toMutableMap()
    if (recent != null) times[today] = recent
    val shifts = checkedShifts(settings["shifts"])
    val roster = (-1L..29L).map { today.plusDays(it) }.associateWith { shifts?.optString(it.toString()).orEmpty() }
    val stock = PantryItem.entries.associateWith { kitchen[it.name] as? Int ?: 0 }
    val overrides = mutableMapOf<Pair<LocalDate,MealSlot>,Dinner>()
    for (row in days) for (slot in MealSlot.entries) {
        val name = kitchen["choice."+slot.key(row.date)]
        Dinner.entries.find { it.name == name }?.let { overrides[row.date to slot] = it }
    }
    return personalMenu(today,settings,profile,stock,roster,overrides,times)
}

internal fun ComponentActivity.showMonthPlan(current: GuidedPlan?, energy: EnergyPlan?) = lifecycleScope.launch {
    val prefs = diaryPrefs("parma_fit",0).all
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
