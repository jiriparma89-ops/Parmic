package cz.parma.fit

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

// Prepared weights. Keep produce and the protein portion stable while changing the
// side independently. Whole eggs are counted as about 50 g of edible weight.
private val portions by lazy {
    Dinner.entries.associateWith { dish ->
        val variants = mutableSetOf<DinnerBatch>()
        if (dish == Dinner.BOWL) variants.add(DinnerBatch(dish,1,mapOf(PantryItem.RICE to 260,PantryItem.CHICKPEAS to 220,PantryItem.TOMATO to 100)))
        if (dish == Dinner.POTATO_BOX) variants.add(DinnerBatch(dish,1,mapOf(PantryItem.POTATO to 140,
            PantryItem.CUCUMBER to 60, PantryItem.LENTILS to 170, PantryItem.CHICKPEAS to 210)))
        for (size in listOf(0.75,1.0,1.2)) for (side in listOf(0.65,0.85,1.0,1.2,1.4)) {
            val grams = dish.grams.mapValues { (item,g) ->
                fun steps(factor:Double, step:Int, cap:Int) =
                    ((g*factor/step).roundToInt()*step).coerceIn(step,cap)
                when (item) {
                    PantryItem.EGG -> steps(size,50,100)
                    PantryItem.CHICKEN,PantryItem.SALMON -> steps(size,10,160)
                    PantryItem.COTTAGE -> steps(size,25,200)
                    PantryItem.RICE,PantryItem.POTATO,PantryItem.SWEET_POTATO,PantryItem.BUCKWHEAT -> steps(side,10,260)
                    PantryItem.RYE -> steps(side,10,150)
                    PantryItem.OATS -> steps(side,5,90)
                    PantryItem.OIL -> steps(size,5,20)
                    PantryItem.SEEDS -> steps(size,5,30)
                    PantryItem.TOMATO,PantryItem.CUCUMBER -> steps(1.0,10,140)
                    else -> steps(size,10,220)
                }
            }
            variants.add(DinnerBatch(dish,1,grams))
        }
        variants.toList()
    }
}

internal fun extraDishes(slot:MealSlot, packed:Boolean) = when {
    packed -> listOf(Dinner.CHICKPEA_CRUMBLE,Dinner.SALMON_BOX,Dinner.CHICKEN_WRAP,
        Dinner.BUCKWHEAT_BOX,Dinner.CHICKEN_BEAN,Dinner.CHICKEN_PATTY,Dinner.SEED_RICE,
        Dinner.CHICKEN_RICE,Dinner.CHICKEN_POTATO,Dinner.CHICKEN_BREAD,Dinner.RICE_CHICKPEA)
    slot == MealSlot.BREAKFAST -> listOf(Dinner.OAT_WRAP,Dinner.BANANA_DRINK,Dinner.BERRY_CREAM,
        Dinner.BUCKWHEAT_CAKES,Dinner.BANANA_BAKE,Dinner.POTATO_PAN,Dinner.CHICKEN_OATS,
        Dinner.BERRY_MUESLI,Dinner.BUCKWHEAT_PUDDING,Dinner.CARROT_BOWL,Dinner.MUSHROOM_PAN,
        Dinner.OAT_SEEDS,Dinner.COTTAGE_BREAD,Dinner.OAT_APPLE_SEEDS,Dinner.SAVORY_TOAST,Dinner.COTTAGE_OATS)
    slot == MealSlot.SNACK -> listOf(Dinner.OAT_CRISPS,Dinner.BANANA_DRINK,Dinner.BERRY_CREAM,
        Dinner.RICE_BALLS,Dinner.EGG_TOMATO,Dinner.LENTIL_SNACK,
        Dinner.CARROT_DIP,Dinner.BERRY_DRINK,Dinner.SWEET_SPREAD,Dinner.APPLE_SEEDS,Dinner.COTTAGE_APPLE,Dinner.COTTAGE_OATS)
    else -> listOf(Dinner.TOMATO_STEW,Dinner.CHICKPEA_CRUMBLE,Dinner.COLD_SOUP,
        Dinner.BUCKWHEAT_CAKES,Dinner.STUFFED_SWEET,Dinner.CHICKEN_WRAP,Dinner.FISH_PIE,Dinner.SALMON_BOX,
        Dinner.SALMON_POTATO,Dinner.SALMON_RICE,Dinner.MUSHROOM_RISOTTO,
        Dinner.BUCKWHEAT_BOX,Dinner.SWEET_CHICKEN,Dinner.BROCCOLI_SOUP,Dinner.MUSHROOM_LENTILS,
        Dinner.SALMON_CAKES,Dinner.CHICKEN_BEAN,Dinner.EGG_BAKE,Dinner.CHICKEN_PATTY,Dinner.SEED_RICE,
        Dinner.CHICKEN_RICE,Dinner.CHICKEN_POTATO,Dinner.CHICKEN_BREAD,
        Dinner.RICE_CHICKPEA,Dinner.LENTIL_RICE,Dinner.COTTAGE_BREAD)
}

// Compare recipes independently of the portion variants considered by the search.
private val proteinSources = setOf(PantryItem.CHICKEN, PantryItem.SALMON, PantryItem.EGG,
    PantryItem.COTTAGE, PantryItem.YOGURT, PantryItem.CHICKPEAS, PantryItem.LENTILS)
private val sides = setOf(PantryItem.OATS, PantryItem.BUCKWHEAT, PantryItem.POTATO,
    PantryItem.SWEET_POTATO, PantryItem.RICE, PantryItem.RYE)
private val varietyCost = Dinner.entries.associateWith { dish ->
    val protein = dish.grams.filterKeys { it in proteinSources }.maxByOrNull { (item,g) -> item.protein * g }?.key
    val side = dish.grams.filterKeys { it in sides }.maxByOrNull { (item,g) -> item.carbs * g }?.key
    Dinner.entries.associateWith { other ->
        (if (protein != null && protein in other.grams) 42 else 0) +
            (if (side != null && side in other.grams) 26 else 0)
    }
}

private data class Combination(val plates:List<DinnerBatch> = emptyList(), val kcal:Int=0,
    val protein:Int=0,val fat:Int=0,val carbs:Int=0,val penalty:Double=0.0,val score:Double=0.0)

private fun MealSlot.massLimit() = when(this) {
    MealSlot.BREAKFAST -> 460
    MealSlot.SNACK -> 350
    else -> 580
}

internal fun WeekPlan.balancedDay(date:LocalDate, settings:Map<String,*>, earlier:List<DinnerBatch>,
    minutes:Int, previous:Map<MealSlot,DinnerBatch>):Map<MealSlot,DinnerBatch> =
    selectDay(date,settings,earlier,minutes,previous,closeGap=false)

private fun WeekPlan.selectDay(date:LocalDate, settings:Map<String,*>, earlier:List<DinnerBatch>,
    minutes:Int, previous:Map<MealSlot,DinnerBatch>, closeGap:Boolean):Map<MealSlot,DinnerBatch> {
    val profile = profileOn(date,settings) ?: return emptyMap()
    val goal = energyPlan(date,settings) ?: return emptyMap()
    val eaten = intake(date) ?: return emptyMap()
    val remaining = goal.kcal - eaten.kcal
    if (remaining <= 0) return emptyMap()
    val active = minutes >= 20
    val slots = pending(date)
    val available = stockOn(date).toMutableMap()
    earlier.forEach { batch -> batch.perPlate.forEach { (item,g) ->
        available[item] = (available.getValue(item)-g*batch.portions).coerceAtLeast(0)
    } }
    // Move part of the existing allowance to the snack on training days.
    fun weight(slot:MealSlot) = when(slot) {
        MealSlot.BREAKFAST -> 25
        MealSlot.SNACK -> if (active) 18 else 14
        MealSlot.LUNCH -> if (active) 30 else 32
        MealSlot.DINNER -> if (active) 27 else 29
    }
    val total = slots.keys.sumOf(::weight)
    var cumulative = 0
    var beam = listOf(Combination())
    val planned = mutableListOf<MealSlot>()
    for ((slot,original) in slots) {
        val ideal = remaining.toDouble()*weight(slot)/total
        cumulative += weight(slot)
        val target = remaining.toDouble()*cumulative/total
        val share = target/goal.kcal
        val saved = existing(date,slot)
        val recovery = afterWorkout(date)?.slot == slot
        val paired = if (packed(date,slot) && packed(date.minusDays(1),slot)) previous[slot]?.dish else null
        val options = options(slot,date).map { it.dish }.toMutableSet()
        saved?.let { options.add(it.dish) }
        val blocked = profile.blocked
        val liked = profile.preferred
        val avoided=profile.avoidedDishes
        val time = prepTarget(date,slot)
        val yesterday = previous[slot]?.dish
        val candidates = options.filter { dish -> dish !in avoided && dish.grams.keys.none { it in blocked } }.flatMap { dish ->
            val custom = saved?.takeIf { it.dish == dish }
            val variants = if (custom != null) listOf(custom) else portions.getValue(dish)
            val repeat = earlier.takeLast(12).count { it.dish==dish }
            // Retain a short cool-down and balance recipe frequency over the whole horizon.
            val frequency = earlier.count { it.dish==dish }
            val bonus = when {
                custom != null -> 300.0
                paired == dish && repeat == 1 -> 85.0
                else -> -repeat*112.0 - frequency*46.0 -
                    (dish.prepMinutes-time).coerceAtLeast(0)*4.0 -
                    (yesterday?.let { varietyCost.getValue(dish).getValue(it) } ?: 0)
            } + (if (dish.grams.keys.any { it in liked }) 16 else 0)
            variants.filter { it.perPlate.values.sum() <= slot.massLimit() && it.kcal <= remaining }
                .map { batch ->
                    val b = if (batch.portions==original.portions) batch else batch.copy(portions=original.portions)
                    val supply = b.perPlate.entries.sumOf { (item,g) ->
                        val usable = minOf(g,available.getValue(item))
                        usable * (if ((expires[item] ?: LocalDate.MAX) <= date.plusDays(2)) 0.25 else 0.08)
                    }
                    val fuel = if (active && slot==MealSlot.SNACK) {
                        // Keep the training snack close to its share even when a larger dinner fits.
                        val snackTarget = minOf(ideal, goal.kcal * 0.18)
                        abs(b.kcal-snackTarget)*2.0 + abs(b.carbs-45)*1.5 + abs(b.protein-16)*2
                    }
                        else if (recovery) (30-b.protein).coerceAtLeast(0)*4.0 else 0.0
                    b to (abs(ideal-b.kcal)*0.28 + fuel - bonus - supply)
                }.sortedBy { it.second }.take(4)
        }
        if (candidates.isEmpty()) continue
        val next = mutableListOf<Combination>()
        for (state in beam) for ((b,cost) in candidates) {
            val energy = state.kcal+b.kcal
            if (energy > remaining) continue
            val protein = state.protein+b.protein
            val fat = state.fat+b.fat
            val carbs = state.carbs+b.carbs
            val costs = varietyCost.getValue(b.dish)
            val penalty = state.penalty + cost + state.plates.sumOf {
                if (it.dish == b.dish) 180 else costs.getValue(it.dish)
            }
            // Logged meals may lack macros. Only assess the share proposed here.
            val shortfall = when {
                !closeGap -> 0.0
                cumulative==total -> (remaining-energy-60).coerceAtLeast(0)*6.0
                else -> (target-energy-60).coerceAtLeast(0.0)*1.5
            }
            val score = shortfall + penalty + abs(target-energy)*(if (cumulative==total) 1.8 else 0.55) +
                abs(goal.protein*share-protein)*2.8 + abs(goal.fat*share-fat)*2.6 +
                abs(goal.carbs*share-carbs)*0.8
            next.add(Combination(state.plates+b,energy,protein,fat,carbs,penalty,score))
        }
        if (next.isEmpty()) continue
        beam = next.sortedBy { it.score }.take(16)
        planned.add(slot)
    }
    val best = beam.first()
    val result = planned.zip(best.plates).toMap().toMutableMap()
    // Close a small residual with one practical increment of a side, never by
    // scaling every ingredient or enlarging an already full plate.
    val gap = remaining - best.kcal
    if (gap in 5..60) for (slot in planned.asReversed()) {
        val batch = result.getValue(slot)
        if (existing(date,slot) != null) continue
        val item = batch.perPlate.keys.firstOrNull {
            it == PantryItem.RICE || it == PantryItem.POTATO || it == PantryItem.RYE || it == PantryItem.OATS
        } ?: continue
        val extra = minOf(30,slot.massLimit()-batch.perPlate.values.sum(),gap*100/item.energy)/5*5
        if (extra <= 0) continue
        val updated = batch.copy(perPlate=batch.perPlate + (item to batch.perPlate.getValue(item)+extra))
        if (updated.kcal-batch.kcal in 1..gap) {
            result[slot] = updated
            break
        }
    }
    // A rotation preference must not silently add a second large deficit.
    // Retry once within the same limits, leaving logged and saved meals alone.
    if (!closeGap && gap > 100 && slots.keys.none { existing(date,it)!=null }) {
        val closer = selectDay(date,settings,earlier,minutes,previous,closeGap=true)
        if (closer.keys == slots.keys && closer.values.sumOf { it.kcal } > best.kcal) return closer
    }
    return result
}
