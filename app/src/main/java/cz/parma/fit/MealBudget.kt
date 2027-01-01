package cz.parma.fit

import org.json.JSONArray
import java.time.LocalDate
import kotlin.math.roundToInt

internal data class MealIntake(val kcal: Int, val recorded: Set<MealSlot>) {
    companion object {
        // A missing date could belong to today. Don't infer a free budget from broken data.
        fun read(day: LocalDate, raw: Any?, withSnack: Boolean = false): MealIntake? =
            period(listOf(day),raw,withSnack)[day]

        // Parse the diary once. A bad quantity invalidates only its own dated balance.
        fun period(days: List<LocalDate>, raw: Any?, withSnack: Boolean = true): Map<LocalDate, MealIntake?> {
            val rows = runCatching {
                val array = JSONArray((raw ?: "[]") as String)
                (0 until array.length()).groupBy { LocalDate.parse(array.getJSONObject(it).getString("day").trim()) }
                    .mapValues { (_, indices) -> indices.map { array.getJSONObject(it) } }
            }.getOrNull() ?: return days.associateWith { null }
            return days.associateWith { day ->
                val meals = rows[day].orEmpty()
                val kcal = diaryTotal(meals.map { mealNumber(it.optString("kcal")) })
                    ?: return@associateWith null
                val recorded = meals.mapNotNull { meal ->
                    MealSlot.entries.find { it.label == meal.optString("meal") && (withSnack || it != MealSlot.SNACK) }
                }.toSet()
                MealIntake(kcal,recorded)
            }
        }
    }
}

// Never inflate a swap to use up the remaining daily allowance.
internal fun DinnerBatch.forBudget(limit: Int): DinnerBatch? {
    val reference = DinnerBatch(dish, portions)
    var low = 50
    var high = 100
    var best: DinnerBatch? = null
    while (low <= high) {
        val percent = (low + high) / 2
        val batch = reference.copy(perPlate = dish.grams.mapValues { (_,g) ->
            (g * percent / 100.0).roundToInt()
        })
        if (batch.kcal <= limit) {
            best = batch
            low = percent + 1
        } else high = percent - 1
    }
    return best
}

// Keep customised proportions when re-budgeting a saved recipe. Never modify storage.
private fun DinnerBatch.fitSaved(limit: Int): DinnerBatch? {
    if (kcal <= 0 || limit <= 0) return null
    val scale = (limit.toDouble() / kcal).coerceAtMost(1.0)
    if (scale < 0.5) return null
    return copy(perPlate = perPlate.mapValues { (_,g) -> (g*scale).toInt().coerceIn(1,5000) })
        .takeIf { it.kcal in 1..limit }
}

internal fun WeekPlan.suggest(day: LocalDate, goal: DailyGoal?) =
    proposeDay(day, goal, days.takeWhile { it < day }.flatMap { pending(it).values }, false)

private fun WeekPlan.proposeDay(day: LocalDate, goal: DailyGoal?, earlier: List<DinnerBatch>,
    vary: Boolean, automatic:Boolean=false): Map<MealSlot,DinnerBatch>? {
    val target = goal?.kcal ?: return null
    val eaten = intake(day) ?: return null
    var remaining = target - eaten.kcal
    val slots = pending(day)
    if (slots.isEmpty() || remaining <= 0) return null
    val result = mutableMapOf<MealSlot,DinnerBatch>()
    val available = stockOn(day).toMutableMap()
    fun reserve(batch: DinnerBatch) {
        batch.perPlate.forEach { (item,g) ->
            available[item] = (available.getValue(item) - g * batch.portions).coerceAtLeast(0)
        }
    }
    earlier.forEach(::reserve)
    for ((slot, original) in slots) {
        val limit = if (MealSlot.SNACK in slots) {
            fun weight(key: MealSlot) = when (key) {
                MealSlot.BREAKFAST -> 25
                MealSlot.SNACK -> 15
                MealSlot.LUNCH -> 32
                MealSlot.DINNER -> 28
            }
            remaining * weight(slot) / (slots.keys - result.keys).sumOf { weight(it) }
        } else remaining / (slots.size - result.size)
        val recovery = afterWorkout(day)?.takeIf { it.slot == slot }
        val candidates = recovery?.choices?.map { DinnerBatch(it) }
            ?.filter { permits(day,it) }?.takeIf { it.isNotEmpty() } ?: options(slot,day)
        // Keep compatible selections first. Do not copy previous intake or debit real pantry stock.
        val saved = existing(day,slot)?.takeIf { automatic }
        if (saved != null && saved.kcal in (limit * 9 / 10)..limit) {
            result[slot] = saved
            remaining -= saved.kcal
            reserve(saved)
            continue
        }
        val choice = saved?.fitSaved(limit) ?: candidates.mapNotNull { it.copy(portions = original.portions).forBudget(limit) }
            .minWithOrNull(compareBy<DinnerBatch>(
                { if (automatic && it.kcal < limit * 0.9) limit - it.kcal else 0 },
                { candidate -> automatic && (result.values.any { it.dish == candidate.dish } ||
                    earlier.takeLast(3).any { it.dish == candidate.dish }) },
                { (vary || recovery != null) && shoppingList(listOf(it), available).isNotEmpty() },
                { if (recovery == null) 0 else -it.protein },
                { candidate -> if (vary) earlier.count { it.dish == candidate.dish } else 0 },
                { shoppingList(listOf(it), available).values.sum() },
                { candidate -> result.values.count { it.dish == candidate.dish } },
                { limit - it.kcal }, { it.dish.name }
            )) ?: return null
        result[slot] = choice
        remaining -= choice.kcal
        reserve(choice)
    }
    return result
}

// Build a separate proposal. A cancelled preview never touches the draft or inventory.
internal data class PeriodMeals(val changes: Map<LocalDate,Map<MealSlot,DinnerBatch>>,
    val missing: Map<PantryItem,Int>)

internal fun WeekPlan.proposePeriod(goalFor: (LocalDate) -> DailyGoal?): PeriodMeals {
    val earlier = mutableListOf<DinnerBatch>()
    val changes = linkedMapOf<LocalDate,Map<MealSlot,DinnerBatch>>()
    for (date in days) {
        val proposal = proposeDay(date, goalFor(date), earlier, true)
        if (proposal != null) changes[date] = proposal
        // Days without a usable budget keep their current meals and grocery reservation.
        earlier.addAll((proposal ?: pending(date)).values)
    }
    return PeriodMeals(changes,datedShopping(days.associateWith { (changes[it] ?: pending(it)).values.toList() },stock,expires))
}


// A seven-day window starts on the first day of the plan. Carry pantry
// consumption across weeks, but never charge last week's shopping twice.
internal fun WeekPlan.groceryAllowance(date:LocalDate, draft:Map<LocalDate,Map<MealSlot,DinnerBatch>>,
    settings:Map<String,*>):Double? {
    val limit=groceryGoal(settings) ?: return null
    val offset=((date.toEpochDay()-days.first().toEpochDay())%7).toInt()
    val spent=basketCost(weekNeeds(date,draft),settings)
    return (limit-spent).coerceAtLeast(0.0)/(7-offset)
}

// One projection for the agenda, plan editor and monthly coaching calendar.
// An empty day is an unavailable proposal, never a zero calorie prescription.
internal fun WeekPlan.automaticMeals(settings:Map<String,*>, training:Map<LocalDate,Int> = emptyMap()):Map<LocalDate,Map<MealSlot,DinnerBatch>> {
    val reserved = mutableListOf<DinnerBatch>()
    var previous = emptyMap<MealSlot,DinnerBatch>()
    var carry:DinnerBatch?=null
    val draft = linkedMapOf<LocalDate,Map<MealSlot,DinnerBatch>>()
    for (date in days) {
        val lunch=MealSlot.LUNCH
        val slots=pending(date)
        fun choose(settings:Map<String,*>,candidate:DinnerBatch?):Map<MealSlot,DinnerBatch> {
            val box=candidate?.takeIf { lunch in slots && existing(date,lunch)==null &&
                permits(date,it) && options(lunch,date).any { candidate -> candidate.dish==it.dish } }
            fun day(fixed:DinnerBatch?)=balancedDay(date,settings,reserved,training[date] ?: 0,previous,fixed,groceryAllowance(date,draft,settings),draft)
            val paired=box?.let { day(it) }
            return if(paired==null) day(null) else {
                val left=(energyPlan(date,settings)?.kcal ?: 0)-(intake(date)?.kcal ?: 0)
                val gap=left-paired.values.sumOf { it.kcal }
                if(paired.keys!=slots.keys || paired[lunch]!=box || gap<0) day(null)
                else if(gap>left/12) {
                    val separate=day(null)
                    if(separate.keys==slots.keys && separate.values.sumOf { it.kcal }>left-gap+60) separate else paired
                } else paired
            }
        }
        // Optimize the pair with only the budget known on its first day.
        // Otherwise adding a later trend would undo yesterday's optimization.
        // Always recheck today's actual allowance and medical constraints.
        val updates=listOf("profile.","profileTrend.","budgetAdjustment.","program.").map { it+date }.filter { it in settings }
        val baseline=if(carry!=null && updates.isNotEmpty()) settings-updates else settings
        var meals=choose(baseline,carry)
        if (carry!=null && meals[lunch]==carry) {
            val first=date.minusDays(1)
            val prior=reserved.dropLast(previous.size)
            refinePair(first,previous,meals,baseline,training,prior,draft[first.minusDays(1)].orEmpty(),draft)?.let { (a,b) ->
                draft[first]=a
                reserved.subList(prior.size,reserved.size).clear()
                reserved.addAll(a.values)
                previous=a
                carry=a[lunch]
                meals=b
            }
        }
        if(baseline!==settings) meals=choose(settings,carry)
        val used=carry
        carry=meals[lunch]?.takeIf { it!=used && it.portions==1 && it.dish.canPackTwice() &&
            existing(date,lunch)==null }
        previous = meals
        reserved.addAll(meals.values)
        draft[date]=meals
    }
    // A greedy daily choice can leave a partly used package. Try one
    // nutrition-matched improvement per week, rechecking all stock effects.
    if(groceryGoal(settings)!=null && days.size>1) {
        val options=cheaperMeals(settings,draft,automatic=true)
        var prices=baskets(draft).map { basketCost(it,settings) }
        for((w,week) in days.chunked(7).withIndex()){
            if(week.any { date->date!=days.first() && listOf("profile.","profileTrend.","budgetAdjustment.","program.").any { "$it$date" in settings } }) continue
            for(option in options.filter { it.date in week }){
                val menu=draft.getValue(option.date)+(option.slot to option.next)
                val costs=baskets(draft+(option.date to menu)).map { basketCost(it,settings) }
                if(costs[w]+1.0<prices[w] && costs.indices.all { costs[it]<=prices[it]+0.001 }){
                    draft[option.date]=menu
                    prices=costs
                    break
                }
            }
        }
    }
    return draft
}
