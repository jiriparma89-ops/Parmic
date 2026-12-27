package cz.parma.fit

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal data class KitchenProfile(
    val verified: Set<PantryItem>,
    val favorites: Set<PantryItem>,
    val times: List<LocalTime>,
    val quick: Boolean,
    val economical: Boolean,
    val expires: Map<PantryItem, LocalDate>,
    val recipes: Map<Dinner,DinnerBatch> = emptyMap()
) {
    fun choices() = Dinner.entries.filter { dish ->
        verified.containsAll(dish.grams.keys) && (!quick || dish in setOf(
            Dinner.BOWL, Dinner.SALAD, Dinner.SHIFT_BOX, Dinner.EGG_ROLL,
            Dinner.LENTIL_BOX, Dinner.LENTIL_SPREAD, Dinner.FRUIT_YOGURT))
    }
}

internal data class Plate(val at: LocalDateTime, val shiftDay: LocalDate, val slot: MealSlot, val batch: DinnerBatch) {
    fun detail() = with(batch) {
        "${at.toLocalDate()} ${at.toLocalTime()} • ${slot.label} • ${dish.label} • ${perPlate.values.sum()} g\n" +
            "≈ $kcal kcal • B $protein g • S $carbs g • T $fat g\n" +
            perPlate.entries.joinToString { "${it.key.label} ${it.value} g" } + "\n" + dish.method
    }
}

internal data class Menu(val plates: List<Plate>, val missing: Map<PantryItem,Int>, val notes: Map<LocalDate,String>)

internal fun personalMenu(start: LocalDate, settings: Map<String,*>, profile: KitchenProfile,
    stock: Map<PantryItem,Int>, shifts: Map<LocalDate,String>,
    overrides: Map<Pair<LocalDate,MealSlot>,Dinner> = emptyMap(),
    workouts: Map<LocalDate,LocalTime> = emptyMap()): Menu {
    val available = stock.toMutableMap()
    val missing = mutableMapOf<PantryItem,Int>()
    val plates = mutableListOf<Plate>()
    val notes = mutableMapOf<LocalDate,String>()
    val choices = profile.choices()
    val slots = listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)
        .filter { it != MealSlot.SNACK || profile.times.size == 4 }
    val weights = mapOf(MealSlot.BREAKFAST to 25, MealSlot.LUNCH to 32, MealSlot.SNACK to 15, MealSlot.DINNER to 28)
    val nights = setOf("N","N2")
    for (offset in 0L..29L) {
        val date = start.plusDays(offset)
        val prev = date.minusDays(1)
        val target = DailyGoal.on(date,settings)?.kcal
        val intake = MealIntake.read(date,settings["foods"],true)
        if (target == null || intake == null) {
            notes[date] = "Zkontroluj společný cíl a záznamy příjmu."
            continue
        }
        profile.expires.filterValues { it < date }.keys.forEach { available.remove(it) }
        var left = target - intake.kcal
        val macros = macroBudget(target)
        var protein = 0
        var fat = 0
        var carbs = 0
        if (left <= 0) {
            notes[date] = "Cíl $target • zapsáno ${intake.kcal} kcal • další jídla nenavrhuji."
            continue
        }
        val night = shifts[prev] in nights
        val times = when (shifts[date]) {
            "R","R2" -> listOf(5,12,16,19)
            "SD" -> listOf(5,11,14,18)
            "N","N2" -> listOf(10,15,17,21)
            else -> null
        }
        val schedule = slots.mapIndexed { i, slot ->
            val t = when {
                night && slot == MealSlot.SNACK -> LocalTime.of(2,0)
                night && slot == MealSlot.BREAKFAST -> LocalTime.of(if (slots.size == 3) 2 else 10,0)
                times != null -> LocalTime.of(times[weights.keys.indexOf(slot)],0)
                else -> profile.times[i]
            }
            val end = workouts[date]
            val adjusted = if (slot == MealSlot.DINNER && end != null && end >= t && end.hour < 23)
                end.plusMinutes(15) else t
            slot to adjusted
        }.filter { it.first !in intake.recorded }.sortedBy { it.second }
        val recovery = workouts[date]?.let { end -> schedule.firstOrNull { it.second >= end }?.first }
        for ((i,entry) in schedule.withIndex()) {
            val (slot,time) = entry
            val limit = left * weights.getValue(slot) / schedule.drop(i).sumOf { weights.getValue(it.first) }
            val requested = overrides[date to slot]
            val previous = plates.find { it.at.toLocalDate() == prev && it.slot == slot }
            val packed = (slot == MealSlot.LUNCH && shifts[date] in setOf("R","R2","SD")) ||
                (slot == MealSlot.DINNER && shifts[date] in nights)
            val light = setOf(Dinner.OAT_BOWL,Dinner.FRUIT_YOGURT,Dinner.APPLE_OATS,Dinner.APPLE_CUP,
                Dinner.BANANA_CUP,Dinner.EGG_ROLL,Dinner.EGG_SPREAD,Dinner.LENTIL_SPREAD,Dinner.APPLE_RICE)
            val candidates = choices.mapNotNull { dish ->
                val custom = profile.recipes[dish]?.takeIf { it.dish == dish }
                if (custom == null) DinnerBatch(dish).forBudget(limit)
                else custom.fitPortion(limit)
            }
            fun shortage(b: DinnerBatch) = shoppingList(listOf(b),available).values.sum()
            // Compare cumulative deviations. Logged meals have no complete fat/carb data.
            fun deviation(b: DinnerBatch): Int {
                val share = (target - intake.kcal - left + b.kcal).toDouble() / target
                return ((kotlin.math.abs(macros.protein * share - protein - b.protein) * 4 +
                    kotlin.math.abs(macros.fat * share - fat - b.fat) * 9 +
                    kotlin.math.abs(macros.carbs * share - carbs - b.carbs) * 4) / 40).toInt()
            }
            val batch = candidates.minWithOrNull(compareBy<DinnerBatch>(
                { it.dish != requested },
                { packed && it.dish !in setOf(Dinner.SHIFT_BOX,Dinner.LENTIL_BOX,Dinner.EGG_ROLL,Dinner.SALAD) },
                { !packed && (it.dish in light) != (slot == MealSlot.BREAKFAST || slot == MealSlot.SNACK) },
                { if (offset % 2 == 1L && slot == MealSlot.LUNCH) it.dish != previous?.batch?.dish else false },
                { plates.takeLast(3).any { p -> p.batch.dish == it.dish } },
                { if (slot == recovery) -it.protein else 0 },
                { shortage(it) > 0 },
                { plates.count { p -> p.batch.dish == it.dish } },
                { it.dish !in profile.recipes },
                { it.dish.grams.keys.none(profile.favorites::contains) },
                { if (profile.economical) shortage(it) else 0 },
                { (limit - it.kcal) / 20 },
                { deviation(it) },
                { limit - it.kcal }
            )) ?: continue
            protein += batch.protein
            fat += batch.fat
            carbs += batch.carbs
            left -= batch.kcal
            val owner = if (night && time.hour < 6) prev else date
            plates.add(Plate(date.atTime(time),owner,slot,batch))
            batch.perPlate.forEach { (item,g) ->
                val rest = (available[item] ?: 0) - g
                available[item] = rest.coerceAtLeast(0)
                if (rest < 0) missing[item] = (missing[item] ?: 0) - rest
            }
        }
        notes[date] = "Cíl $target • zapsáno ${intake.kcal} • návrh ${target-intake.kcal-left} • rozdíl $left kcal\nNávrh B/S/T $protein/$carbs/$fat g • cíl ${macros.protein}/${macros.carbs}/${macros.fat} g" +
            if (intake.kcal > 0) "\nMakra zapsaných jídel nejsou úplná. Porovnání zahrnuje jen návrh." else ""
    }
    return Menu(plates,missing,notes)
}


// A saved recipe specifies proportions. Only the new proposal is scaled.
private fun DinnerBatch.fitPortion(limit: Int): DinnerBatch? {
    if (kcal <= 0 || limit <= 0) return null
    if (kcal == limit) return this
    val scale = minOf(2.0,limit.toDouble()/kcal)
    if (scale < 0.5) return null
    val grams = perPlate.mapValues { (_,g) -> (g * scale).toInt().coerceIn(1,5000) }
    return DinnerBatch(dish,1,grams).takeIf { it.kcal in 1..limit }
}


internal fun stockUse(batch: DinnerBatch, stock: Map<PantryItem,Int>) =
    batch.perPlate.mapValues { (item,g) -> minOf(g,stock[item] ?: 0) }.filterValues { it > 0 }
