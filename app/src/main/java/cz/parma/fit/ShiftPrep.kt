package cz.parma.fit

import java.time.LocalDate

internal data class ShiftPrep(val slot: MealSlot, val boxes: Map<LocalDate,DinnerBatch>,
    val missing: Map<PantryItem,Int>) {
    val portions get() = boxes.values.sumOf { it.portions }
    val ingredients get() = shoppingList(boxes.values.toList(),emptyMap())
}

// Suggest a shared recipe only for adjacent shifts of the same kind.
// Reserve other meals and keep separate daily goals, plate sizes and shopping counts.
internal fun WeekPlan.shiftPrep(shifts: Map<LocalDate,String>, goal: (LocalDate) -> DailyGoal?): ShiftPrep? {
    fun slot(day: LocalDate) = when (shifts[day]) {
        "R", "R2" -> MealSlot.LUNCH
        "N", "N2" -> MealSlot.DINNER
        "SD" -> MealSlot.SNACK
        else -> null
    }
    for (pair in days.windowed(2)) {
        val key = slot(pair.first()) ?: continue
        if (slot(pair.last()) != key || pair.any { afterWorkout(it)?.slot == key }) continue
        val limits = pair.associateWith { replacementBudget(it,key,goal(it)) }
        val candidates = options(key,pair.first()).mapNotNull { recipe ->
            val boxes = pair.associateWith { date ->
                if (!permits(date,recipe)) return@mapNotNull null
                val budget = limits[date] ?: return@mapNotNull null
                val count = pending(date).getValue(key).portions
                val base = recipe.copy(portions = count)
                if (base.kcal <= budget) base else base.forBudget(budget) ?: return@mapNotNull null
            }
            val all = days.flatMap { date ->
                pending(date).map { (index, current) -> if (index == key) boxes[date] ?: current else current }
            }
            ShiftPrep(key,boxes,shoppingList(all,stock))
        }
        candidates.minByOrNull { it.missing.values.sum() }?.let { return it }
    }
    return null
}
