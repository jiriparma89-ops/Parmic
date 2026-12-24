package cz.parma.fit

import java.time.LocalDate

internal enum class MealSlot(val label: String, val diaryIndex: Int) {
    BREAKFAST("Snídaně", 0), LUNCH("Oběd", 2), DINNER("Večeře", 3);

    // Keep the original ISO date key so existing dinners (including custom grams) survive.
    fun key(day: LocalDate) = if (this == DINNER) day.toString() else "$name.$day"
}

internal class WeekPlan(private val start: LocalDate, settings: Map<String, *>,
    private val todayIntake: MealIntake? = MealIntake(0, emptySet())) {
    fun intake(day: LocalDate) = if (day == start) todayIntake else MealIntake(0, emptySet())
    fun pending(day: LocalDate) = this[day] - intake(day)?.recorded.orEmpty()

    var length = (settings["days"] as? Int ?: 3).coerceIn(1,7)
        set(value) {
            require(value in 1..7)
            field = value
        }

    val stock = PantryItem.entries.associateWith {
        val raw = settings[it.name] ?: 0
        require(raw is Int && raw in 0..100000)
        raw
    }.toMutableMap()

    private val slots = (0..6).associate { offset ->
        val date = start.plusDays(offset.toLong())
        date to MealSlot.entries.associateWith { slot ->
            val raw = settings[slot.key(date)]
            if (raw != null) requireNotNull(DinnerBatch.decode(raw as String))
            else {
                val choices = options(slot)
                val shift = if (slot == MealSlot.DINNER) 1 else 0
                choices[(offset + shift) % choices.size]
            }
        }.toMutableMap()
    }

    val days get() = slots.keys.take(length)
    operator fun get(day: LocalDate) = slots.getValue(day)

    fun options(slot: MealSlot): List<DinnerBatch> =
        if (slot == MealSlot.BREAKFAST) listOf(Dinner.OAT_BOWL, Dinner.FRUIT_YOGURT)
            .map { DinnerBatch(it) }.sortedBy { shoppingList(listOf(it), stock).values.sum() }
        else suggestDinners(stock)

    // Reserve one plate per other meal for energy, but every portion for shopping.
    fun replacementBudget(day: LocalDate, slot: MealSlot, goal: DailyGoal?): Int? {
        val target = goal?.kcal ?: return null
        val logged = intake(day)?.kcal ?: return null
        if (day !in days || slot !in pending(day)) return null
        val otherMeals = (pending(day) - slot).values.sumOf { it.kcal }
        return ((target - logged).coerceAtLeast(0) - otherMeals).coerceAtLeast(0)
    }

    // Reserve all other pending meals before comparing replacements for this slot.
    fun replacementOptions(day: LocalDate, slot: MealSlot, goal: DailyGoal? = null): List<Pair<DinnerBatch, Int>> {
        if (day !in days) return emptyList()
        val current = pending(day)[slot] ?: return emptyList()
        val limit = replacementBudget(day, slot, goal)
        val others = days.flatMap { date ->
            pending(date).filterKeys { date != day || it != slot }.values
        }
        val remaining = stock.mapValues { (item, grams) ->
            (grams - others.sumOf { (it.perPlate[item] ?: 0) * it.portions }).coerceAtLeast(0)
        }
        return options(slot).filter { it.dish != current.dish }
            .map { it.copy(portions = current.portions) }
            // Keep an explicit manual fallback if even half a plate exceeds the budget.
            .map { batch -> limit?.let { batch.forBudget(it) } ?: batch }
            .map { it to shoppingList(listOf(it), remaining).values.sum() }
            .sortedWith(compareBy({ limit != null && it.first.kcal > limit }, { it.second }))
    }

    // A prospective swap shares the very same pantry as the rest of the draft.
    fun missingAfterSwap(day: LocalDate, slot: MealSlot, candidate: DinnerBatch): Map<PantryItem,Int> {
        require(day in days && pending(day)[slot]?.portions == candidate.portions)
        return shoppingList(days.flatMap { date ->
            pending(date).map { (key,batch) -> if (day == date && slot == key) candidate else batch }
        }, stock)
    }

    fun missing() = shoppingList(days.flatMap { pending(it).values }, stock)

    fun savedMeals(): Map<String,String> = buildMap {
        for (day in days) for ((slot,batch) in this@WeekPlan[day]) put(slot.key(day),batch.encode())
    }

    // One plate per person and meal, even when shopping for a larger batch.
    fun summary(day: LocalDate, goal: DailyGoal?): String {
        val meals = pending(day).values
        val eaten = intake(day) ?: return "Neúplný deník • zůstatek nelze určit"
        val logged = if (day == start) "Zapsáno ${eaten.kcal} kcal • " else ""
        val kcal = meals.sumOf { it.kcal }
        val delta = goal?.kcal?.let { target ->
            val left = target - eaten.kcal
            when {
                left == kcal -> "odpovídá cíli"
                left > kcal -> "o ${left-kcal} kcal pod cílem $target"
                else -> "o ${kcal.toLong()-left} kcal nad cílem $target"
            }
        } ?: "bez kalorického cíle"
        return "${logged}Plán ≈ $kcal kcal • $delta\nV plánu • bílkoviny ${meals.sumOf { it.protein }} g • sacharidy ${meals.sumOf { it.carbs }} g • tuky ${meals.sumOf { it.fat }} g"
    }
}
