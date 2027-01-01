package cz.parma.fit

import java.time.LocalDate

internal enum class MealSlot(val label: String, val diaryIndex: Int) {
    BREAKFAST("Snídaně", 0), SNACK("Svačina", 1), LUNCH("Oběd", 2), DINNER("Večeře", 3);

    // Keep the original ISO date key so existing dinners (including custom grams) survive.
    fun key(day: LocalDate) = if (this == DINNER) day.toString() else "$name.$day"
}

internal class WeekPlan(private val start: LocalDate, settings: Map<String, *>,
    private val todayIntake: MealIntake? = MealIntake(0, emptySet()),
    private val shifts: Map<LocalDate,String> = emptyMap(),
    private val withSnack: Boolean = false, private val workout: WorkoutMeal? = null,
    private val horizon: Int = 7,
    private val datedIntake:Map<LocalDate,MealIntake?> = emptyMap(),
    private val hasProfile:Boolean = false,
    avoidDishes:(LocalDate)->Set<Dinner> = { emptySet() },
    excluded: (LocalDate) -> Set<PantryItem>? = { emptySet() }) {
    // Per projection, never process a long diary once for every candidate.
    private var diarySnapshot:String?=null
    private var logged=emptyMap<Dinner,Set<LocalDate>>()
    fun knownUses(raw:Any?):Map<Dinner,Set<LocalDate>> {
        val diary=raw as? String ?: return emptyMap()
        if(diary!=diarySnapshot){
            logged=loggedRecipes(diary,start)
            diarySnapshot=diary
        }
        return logged
    }
    private val dates = (0 until horizon.also { require(it in 1..31) }).map { start.plusDays(it.toLong()) }
    private val restrictions = dates.associateWith { excluded(it)?.toSet() }
    private val disliked=dates.associateWith { avoidDishes(it).toSet() }
    fun permits(day: LocalDate, batch: DinnerBatch) = batch.allowedFor(restrictions[day],disliked[day].orEmpty()) &&
        (batch.dish != Dinner.TRAINING_RICE || afterWorkout(day)?.choices?.contains(batch.dish)==true)
    private fun fitsSlot(day: LocalDate, slot: MealSlot, batch: DinnerBatch) =
        permits(day,batch) && (batch.dish != Dinner.TRAINING_RICE || afterWorkout(day)?.slot == slot)
    val blocked = mutableSetOf<String>()
    private val saved = mutableSetOf<String>()
    fun existing(day:LocalDate,slot:MealSlot) = this[day][slot]?.takeIf {
        slot.key(day) in saved && permits(day,it)
    }
    fun afterWorkout(day: LocalDate) = workout?.takeIf { day == start }
    fun schedule(day: LocalDate) = when (shifts[day]) {
        "R", "R2" -> "Ranní • svačina a oběd do práce"
        "SD" -> "Krátká do 14 h • svačina s sebou"
        "N", "N2" -> "Noční • večeře a svačina do práce"
        "D" -> "Dovolená • jídla doma"
        "V" -> "Volno • jídla doma"
        else -> "Směna nezadaná • běžný režim"
    }

    fun intake(day: LocalDate) = when {
        day in datedIntake -> datedIntake[day] // null means unverified, never zero
        day == start -> todayIntake
        else -> MealIntake(0, emptySet())
    }
    fun pending(day: LocalDate) = (this[day] - intake(day)?.recorded.orEmpty()).filterValues { permits(day,it) }

    val expires = stockExpiry(settings).toMutableMap()
    fun stockOn(day: LocalDate) = stock.mapValues { (item,g) ->
        if (day > (expires[item] ?: LocalDate.MAX)) 0 else g
    }

    var length = ((settings["monthDays"] as? String)?.toIntOrNull() ?: settings["days"] as? Int ?: 3).coerceIn(1,horizon)
        set(value) {
            require(value in 1..horizon)
            field = value
        }

    val stock = PantryItem.entries.associateWith {
        val raw = settings[it.name] ?: 0
        require(raw is Int && raw in 0..100000)
        raw
    }.toMutableMap()

    private val slots = dates.withIndex().associate { (offset,date) ->
        val meals = linkedMapOf<MealSlot,DinnerBatch>()
        for (slot in MealSlot.entries) {
            val key = slot.key(date)
            if (slot == MealSlot.SNACK && !withSnack && key !in settings) continue
            val raw = settings[key]
            if (raw != null) {
                val batch = requireNotNull(DinnerBatch.decode(raw as String))
                if (fitsSlot(date,slot,batch)) {
                    meals[slot] = batch
                    saved.add(key)
                    continue
                }
                blocked.add(key)
            }
            val all = options(slot,date)
            if (all.isEmpty()) continue
            val choices = all.filterNot { it.dish in setOf(
                Dinner.LENTIL_SOUP, Dinner.LENTIL_SPREAD, Dinner.APPLE_RICE,
                Dinner.EGG_ROLL, Dinner.BANANA_CUP, Dinner.LENTIL_BOX, Dinner.TRAINING_RICE) }.ifEmpty { all }
            val shift = if (slot == MealSlot.DINNER) 1 else 0
            meals[slot] = choices[(offset + shift) % choices.size]
        }
        date to meals
    }

    val days get() = slots.keys.take(length)
    operator fun get(day: LocalDate) = slots.getValue(day)

    fun packed(date:LocalDate,slot:MealSlot) =
        (shifts[date] in setOf("R","R2","SD") && slot == MealSlot.LUNCH) ||
        (shifts[date] in setOf("N","N2") && slot == MealSlot.DINNER)

    // A soft preference only. Longer preparation is better than skipping a safe meal.
    internal fun prepTarget(day: LocalDate, slot: MealSlot): Int = when {
        packed(day,slot) -> 15
        slot == MealSlot.SNACK && shifts[day] in setOf("R","R2","SD","N","N2") -> 10
        slot == MealSlot.BREAKFAST && shifts[day] in setOf("R","R2","SD") -> 10
        else -> 30
    }

    fun options(slot: MealSlot, day: LocalDate = start): List<DinnerBatch> {
        val packed = packed(day,slot)
        val choices = when {
            packed -> listOf(Dinner.SHIFT_BOX, Dinner.EGG_SALAD, Dinner.SALAD)
            slot == MealSlot.BREAKFAST -> listOf(Dinner.OAT_BOWL, Dinner.FRUIT_YOGURT, Dinner.APPLE_OATS, Dinner.EGG_SPREAD, Dinner.APPLE_RICE, Dinner.BANANA_CUP)
            slot == MealSlot.SNACK -> listOf(Dinner.APPLE_CUP, Dinner.EGG_SPREAD, Dinner.LENTIL_SPREAD, Dinner.BANANA_CUP, Dinner.EGG_ROLL)
            else -> suggestDinners(stock).map { it.dish } + listOf(Dinner.LENTIL_BOX, Dinner.TRAINING_RICE)
        }
        val restricted = restrictions[day] ?: return emptyList()
        val alternate = when {
            !hasProfile && restricted.isEmpty() -> emptyList()
            packed && PantryItem.YOGURT in restricted -> listOf(Dinner.POTATO_BOX,Dinner.LENTIL_RICE_BOX,Dinner.CHICKPEA_POTATO_BOX)
            slot == MealSlot.BREAKFAST -> listOf(Dinner.FRUIT_RICE,Dinner.CHICKPEA_DIP,
                Dinner.BANANA_PANCAKES,Dinner.SAVORY_OATS,Dinner.BREAKFAST_PAN,Dinner.APPLE_PORRIDGE)
            slot == MealSlot.SNACK -> listOf(Dinner.CHICKPEA_DIP,Dinner.FRUIT_RICE,
                Dinner.CHICKPEA_CAKES,Dinner.LENTIL_CUP,Dinner.RICE_BANANA,Dinner.CHICKPEA_APPLE)
            else -> listOf(Dinner.POTATO_BOX,Dinner.BOWL,Dinner.SAVORY_OATS,Dinner.LENTIL_RICE_BOX,Dinner.CHICKPEA_POTATO_BOX)
        }
        val extras = if (restricted.isEmpty() && !hasProfile) emptyList() else extraDishes(slot,packed)
        val economical = if (hasProfile && (slot==MealSlot.LUNCH || slot==MealSlot.DINNER)) valueMains else emptySet()
        val allowed = (choices + alternate + extras + economical).distinct().map { DinnerBatch(it) }.filter { fitsSlot(day,slot,it) }
        val portable = if (packed) allowed.filterNot { it.dish == Dinner.BOWL } else allowed
        return portable.ifEmpty { allowed }.sortedBy { shoppingList(listOf(it),stock).values.sum() }
    }

    // One recipe, two dated batches. Replacing tomorrow never doubles today's intake.
    fun nextDayBatch(day: LocalDate, slot: MealSlot): DinnerBatch? {
        val next = day.plusDays(1)
        if (day !in days || next !in days || slot !in setOf(MealSlot.LUNCH, MealSlot.DINNER)) return null
        val portions = pending(next)[slot]?.portions ?: return null
        return pending(day)[slot]?.takeIf { permits(next,it) }?.copy(portions = portions)
    }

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
        val others = days.associateWith { date ->
            pending(date).filterKeys { date != day || it != slot }.values
        }
        val remaining = stockOn(day).mapValues { (item, grams) ->
            val used = others.filterKeys { it <= (expires[item] ?: LocalDate.MAX) }.values.flatten()
            (grams - used.sumOf { (it.perPlate[item] ?: 0) * it.portions }).coerceAtLeast(0)
        }
        return options(slot,day).filter { it.dish != current.dish }
            .map { it.copy(portions = current.portions) }
            // Keep an explicit manual fallback if even half a plate exceeds the budget.
            .map { batch -> limit?.let { batch.forBudget(it) } ?: batch }
            .map { it to shoppingList(listOf(it), remaining).values.sum() }
            .sortedWith(compareBy({ limit != null && it.first.kcal > limit }, { it.second }))
    }

    // A prospective swap shares the very same pantry as the rest of the draft.
    fun missingAfterSwap(day: LocalDate, slot: MealSlot, candidate: DinnerBatch): Map<PantryItem,Int> {
        require(day in days && permits(day,candidate) && pending(day)[slot]?.portions == candidate.portions)
        return datedShopping(days.associateWith { date ->
            pending(date).map { (key,batch) -> if (day == date && slot == key) candidate else batch }
        }, stock, expires)
    }

    // Display total demand alongside the editable stock. The target stays
    // valid as quantities change, unlike a snapshot of the current shortage.
    fun pantryTargets(): Map<PantryItem,Int> {
        val needed = shoppingList(days.flatMap { pending(it).values }, emptyMap())
        return stock.keys.sortedBy { item ->
            val grams = needed[item] ?: 0
            when {
                grams > stock.getValue(item) -> 0
                grams > 0 -> 1
                else -> 2
            }
        }.associateWith { needed[it] ?: 0 }
    }

    fun missing() = datedShopping(days.associateWith { pending(it).values.toList() }, stock, expires)

    fun savedMeals(): Map<String,String> = buildMap {
        for (day in days) for ((slot,batch) in this@WeekPlan[day]) {
            require(permits(day,batch))
            put(slot.key(day),batch.encode())
        }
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

// A checkmark applies to the displayed quantity only. No inventory writes.
internal class ShoppingChecks {
    private val picked = mutableMapOf<PantryItem,Int>()
    fun mark(item: PantryItem, grams: Int, checked: Boolean) {
        if (checked) picked[item] = grams else picked.remove(item)
    }
    fun reconcile(missing: Map<PantryItem,Int>): Set<PantryItem> {
        picked.entries.removeAll { (item, grams) -> missing[item] != grams }
        return picked.keys.toSet()
    }
}
