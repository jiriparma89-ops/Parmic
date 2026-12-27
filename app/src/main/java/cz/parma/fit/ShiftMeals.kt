package cz.parma.fit

import android.app.Activity
import android.graphics.Color
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import org.json.JSONArray
import java.time.LocalDateTime

internal data class QuickPortion(val slot: MealSlot, val food: FoodPortion, val fromPlan: Boolean)
internal data class ShiftOffers(val repeat: QuickPortion?, val night: QuickPortion?)

private fun DinnerBatch.quick(slot: MealSlot) = QuickPortion(slot, FoodPortion(
    "${dish.label} • ${perPlate.values.sum()} g (odhad)",kcal.toString(),protein.toString()),true)

// Only offer a draft. The one diary writer supplies the actual calendar date at confirmation.
// Never move the original meal, copy its photo, change stock, or create a synthetic shift date.
internal fun shiftOffers(now: LocalDateTime, prefs: Map<String,*>, kitchen: Map<String,*>): ShiftOffers {
    val day = now.toLocalDate()
    val yesterday = day.minusDays(1)
    val previous = checkedShifts(prefs["shifts"])?.optString(yesterday.toString())
    val afterMidnight = previous in setOf("N","N2") && now.hour < 6
    val current = MealIntake.read(day,prefs["foods"],true) ?: return ShiftOffers(null,null)
    val rows = runCatching { JSONArray(prefs["foods"] as? String ?: "[]") }.getOrNull()
        ?: return ShiftOffers(null,null)
    fun old(slot: MealSlot): DinnerBatch? =
        (kitchen[slot.key(yesterday)] as? String)?.let { DinnerBatch.decode(it) }
    val priority = if (previous in setOf("N","N2")) listOf(MealSlot.DINNER, MealSlot.SNACK, MealSlot.LUNCH)
        else listOf(MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)
    val repeat = priority.filterNot { it in current.recorded }.firstNotNullOfOrNull { slot ->
        val found = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }.filter {
            it.optString("day") == yesterday.toString() && it.optString("meal") == slot.label
        }
        if (found.isEmpty()) return@firstNotNullOfOrNull old(slot)?.quick(slot)
        val row = found.singleOrNull() ?: return@firstNotNullOfOrNull null
        val name = (row.opt("name") as? String)?.takeIf { it.isNotBlank() } ?: return@firstNotNullOfOrNull null
        val kcal = row.optString("kcal").takeIf { mealNumber(it) != null } ?: return@firstNotNullOfOrNull null
        val protein = row.optString("protein").takeIf { !row.optBoolean("proteinMissing") && mealNumber(it) != null }
        QuickPortion(slot,FoodPortion(name,kcal,protein),false)
    }
    val night = if (afterMidnight && MealSlot.SNACK !in current.recorded) {
        val goal = DailyGoal.on(day,prefs)?.kcal
        val remaining = goal?.let { it - current.kcal }
        val batch = old(MealSlot.SNACK) ?: DinnerBatch(Dinner.EGG_ROLL)
        when {
            remaining == null || batch.kcal <= remaining -> batch
            else -> batch.forBudget(remaining)
        }?.quick(MealSlot.SNACK)
    } else null
    return ShiftOffers(repeat,night)
}

internal class ShiftMeals(
    private val host: Activity,
    private val parent: LinearLayout,
    private val fill: (MealSlot,FoodPortion) -> Unit
) {
    private val diary = host.diaryPrefs("parma_fit",Activity.MODE_PRIVATE)
    private val plan = host.diaryPrefs("dinnerPlanV1",Activity.MODE_PRIVATE)
    private fun button() = Button(host).apply {
        isAllCaps = false
        setTextColor(Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(18,115,158))
        visibility = View.GONE
        this@ShiftMeals.parent.addView(this)
    }
    private val night = button()
    private val repeat = button()
    private fun offers(): ShiftOffers {
        val profile = runCatching { readProfile(org.json.JSONObject(requireNotNull(plan.getString(PROFILE,null)))) }.getOrNull()
        if (profile == null || profile.verified.size != PantryItem.entries.size) return ShiftOffers(null,null)
        return shiftOffers(LocalDateTime.now(),diary.all,plan.all)
    }
    private fun bind(button: Button, title: String, pick: (ShiftOffers) -> QuickPortion?, snapshot: ShiftOffers) {
        val choice = pick(snapshot)
        button.visibility = if (choice == null) View.GONE else View.VISIBLE
        if (choice == null) return
        val origin = if (choice.fromPlan) "návrh" else "z deníku"
        button.text = "$title\n${choice.slot.label} • $origin • ${choice.food.name} • ${choice.food.kcal} kcal"
        button.setOnClickListener {
            if (pick(offers()) != choice) refresh()
            else fill(choice.slot,choice.food)
        }
    }

    fun refresh() {
        val options = offers()
        bind(night,"Noční do 06:00 • předvyplnit na dnešek",{ it.night },options)
        bind(repeat,"Zopakovat včerejší krabičku",{ it.repeat },options)
    }
}
