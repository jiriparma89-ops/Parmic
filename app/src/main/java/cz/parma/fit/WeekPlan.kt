package cz.parma.fit

import java.time.LocalDate

internal enum class MealSlot(val label: String, val diaryIndex: Int) {
    BREAKFAST("Snídaně", 0), LUNCH("Oběd", 2), DINNER("Večeře", 3);

    // Keep the original ISO date key so existing dinners (including custom grams) survive.
    fun key(day: LocalDate) = if (this == DINNER) day.toString() else "$name.$day"
}

internal class WeekPlan(private val start: LocalDate, settings: Map<String, *>) {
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

    fun missing() = shoppingList(days.flatMap { this[it].values }, stock)

    fun savedMeals(): Map<String,String> = buildMap {
        for (day in days) for ((slot,batch) in this@WeekPlan[day]) put(slot.key(day),batch.encode())
    }

    // One plate per person and meal, even when shopping for a larger batch.
    fun summary(day: LocalDate, goal: DailyGoal?): String {
        val meals = this[day].values
        val kcal = meals.sumOf { it.kcal }
        val delta = goal?.kcal?.let { target ->
            when {
                target == kcal -> "odpovídá cíli"
                target > kcal -> "o ${target-kcal} kcal pod cílem $target"
                else -> "o ${kcal-target} kcal nad cílem $target"
            }
        } ?: "bez kalorického cíle"
        return "Plán ≈ $kcal kcal • $delta\nBílkoviny ${meals.sumOf { it.protein }} g • sacharidy ${meals.sumOf { it.carbs }} g • tuky ${meals.sumOf { it.fat }} g"
    }
}
