package cz.parma.fit

import android.app.Activity
import android.graphics.Color
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import org.json.JSONArray
import java.time.LocalDateTime
import java.time.LocalDate

internal data class QuickPortion(val slot: MealSlot, val food: FoodPortion, val fromPlan: Boolean, val review: Boolean = false)
internal data class ShiftOffers(val repeat: QuickPortion?, val night: QuickPortion?)

private fun DinnerBatch.quick(slot: MealSlot) = QuickPortion(slot, FoodPortion(
    "${dish.label} • ${perPlate.values.sum()} g (odhad)",kcal.toString(),protein.toString()),true)

// Only offer a draft. The one diary writer supplies the actual calendar date at confirmation.
// Never move the original meal, copy its photo, change stock, or create a synthetic shift date.
internal fun shiftOffers(now: LocalDateTime, prefs: Map<String,*>, kitchen: Map<String,*>): ShiftOffers {
    val day = now.toLocalDate()
    val profile=profileOn(day,prefs)
    if(profile!=null && !profile.canReuseDiary) return ShiftOffers(null,null)
    val yesterday = day.minusDays(1)
    val previous = checkedShifts(prefs["shifts"])?.optString(yesterday.toString())
    val afterMidnight = previous in setOf("N","N2") && now.hour < 6
    val current = MealIntake.read(day,prefs["foods"],true) ?: return ShiftOffers(null,null)
    val rows = runCatching { JSONArray(prefs["foods"] as? String ?: "[]") }.getOrNull()
        ?: return ShiftOffers(null,null)
    fun old(slot: MealSlot): DinnerBatch? =
        (kitchen[slot.key(yesterday)] as? String)?.let { DinnerBatch.decode(it) }?.takeIf { profile==null || it.allowedFor(profile.blocked,profile.avoidedDishes) }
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
        QuickPortion(slot,FoodPortion(name,kcal,protein),false,
            row.has("portionGrams") || row.optString("photo").isNotBlank())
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

// A favourite requires the same portion on at least two separate days.
// Keep missing protein distinct from zero and never copy photo references.
internal fun familiarPortions(day: LocalDate, raw: Any?): List<QuickPortion> {
    val intake = MealIntake.read(day,raw,true) ?: return emptyList()
    val rows = runCatching { JSONArray(raw as String) }.getOrNull() ?: return emptyList()
    val history = mutableMapOf<QuickPortion,MutableSet<LocalDate>>()
    for (i in 0 until rows.length()) {
        val row = rows.getJSONObject(i)
        val date = LocalDate.parse(row.getString("day").trim())
        if (date >= day || date < day.minusDays(90)) continue
        val slot = MealSlot.entries.find { it.label == row.optString("meal") } ?: continue
        if (slot in intake.recorded || row.optString("photo").isNotBlank() || row.has("portionGrams")) continue
        val name = (row.opt("name") as? String)?.trim()?.takeIf { it.isNotBlank() } ?: continue
        fun value(key: String) = mealNumber(row.optString(key))?.let {
            java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString()
        }
        val kcal = value("kcal") ?: continue
        val protein = if (row.optBoolean("proteinMissing") || !row.has("protein")) null
            else value("protein") ?: continue
        val portion = QuickPortion(slot,FoodPortion(name,kcal,protein),false)
        history.getOrPut(portion) { mutableSetOf() }.add(date)
    }
    return history.filterValues { it.size >= 2 }.entries
        .sortedWith(compareByDescending<Map.Entry<QuickPortion, Set<LocalDate>>> { it.value.size }
            .thenByDescending { it.value.maxOrNull() })
        .map { it.key }.distinctBy { it.slot }.take(3)
}

internal class ShiftMeals(
    private val host: Activity,
    private val parent: LinearLayout,
    private val fill: (MealSlot,FoodPortion,Boolean) -> Unit
) {
    constructor(host: Activity, parent: LinearLayout, draft: (MealSlot,FoodPortion) -> Unit) :
        this(host,parent,{ slot,portion,_ -> draft(slot,portion) }) { direct = false }
    private var direct = true
    private var blockedUntil = 0L
    private val diary = host.diaryPrefs("parma_fit",Activity.MODE_PRIVATE)
    private val plan = host.diaryPrefs("dinnerPlanV1",Activity.MODE_PRIVATE)
    private fun button() = Button(host).apply {
        isAllCaps = false
        setTextColor(Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(0,104,89))
        visibility = View.GONE
        this@ShiftMeals.parent.addView(this)
    }
    private val favourites = List(3) { button() }
    private val night = button()
    private val repeat = button()
    private fun offers(): ShiftOffers {
        val prefs=diary.all
        val now=LocalDateTime.now()
        val profile=profileOn(now.toLocalDate(),prefs) ?: return ShiftOffers(null,null)
        // Older diary entries lack complete ingredient provenance.
        if(!profile.canReuseDiary) return ShiftOffers(null,null)
        return shiftOffers(now,prefs,plan.all)
    }
    private fun bind(button: Button, title: String, choice: QuickPortion?, instant: Boolean,
        day: LocalDate, current: () -> QuickPortion?) {
        button.visibility = if (choice == null) View.GONE else View.VISIBLE
        if (choice == null) return
        val origin = if (choice.fromPlan) "návrh" else "z deníku"
        val prefix = if (instant) "Uložit dnes • " else ""
        val protein = choice.food.protein?.let { " • $it g bílkovin" }.orEmpty()
        button.text = "$prefix$title\n${choice.slot.label} • $origin • ${choice.food.name} • ${choice.food.kcal} kcal$protein"
        button.setOnClickListener {
            val time = android.os.SystemClock.elapsedRealtime()
            if (time < blockedUntil) return@setOnClickListener
            if (day != LocalDate.now() || current() != choice) {
                refresh()
                return@setOnClickListener
            }
            // Suppress a second tap even when a different meal moves into this position.
            blockedUntil = time + 1200
            fill(choice.slot,choice.food,instant)
        }
    }

    fun refresh() {
        val options = offers()
        val day = LocalDate.now()
        bind(night,"Noční do 06:00 • předvyplnit na dnešek",options.night,false,day) { offers().night }
        val repeat = options.repeat
        // A planned estimate still goes through review. A recorded portion can be logged directly.
        val immediate = direct && repeat != null && !repeat.fromPlan && !repeat.review
        bind(this.repeat,if (immediate) "včerejší krabička" else "Předvyplnit včerejší krabičku",
            repeat,immediate,day) { offers().repeat }
        if (!direct) return
        fun choices() = if(profileOn(day,diary.all)?.canReuseDiary!=true) emptyList() else familiarPortions(day,diary.all["foods"]).filterNot {
            repeat != null && it.slot == repeat.slot && it.food.name == repeat.food.name
        }
        val frequent = choices()
        favourites.forEachIndexed { index, button ->
            bind(button,"oblíbená porce",frequent.getOrNull(index),true,day) { choices().getOrNull(index) }
        }
    }
}
