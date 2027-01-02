package cz.parma.fit

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

// Prepared weights. Keep produce and the protein portion stable while changing the
// side independently. Whole eggs are counted as about 50 g of edible weight.
private val soups=setOf(Dinner.BROCCOLI_SOUP,Dinner.TOMATO_STEW,Dinner.LENTIL_SOUP)
private val portions by lazy {
    Dinner.entries.associateWith { dish ->
        val variants = mutableSetOf<DinnerBatch>()
        if(dish in soups) return@associateWith listOf(DinnerBatch(dish))
        variants.add(DinnerBatch(dish))
        // Preserve the character of each dish. Only the side can grow,
        // never the entire plate, binding ingredients, oil or toppings.
        for (size in listOf(0.85,1.0)) for (side in listOf(0.75,0.9,1.0,1.1,1.2)) {
            val grams = dish.grams.mapValues { (item,g) ->
                fun steps(factor:Double, step:Int, cap:Int) =
                    ((g*factor/step).roundToInt()*step).coerceIn(step,cap)
                when (item) {
                    PantryItem.EGG,PantryItem.TUNA -> g
                    PantryItem.BEEF,PantryItem.PORK,PantryItem.TURKEY,PantryItem.POLLOCK,PantryItem.COD,PantryItem.CHICKEN,PantryItem.SALMON -> steps(size,10,160)
                    PantryItem.COTTAGE -> steps(size,25,200)
                    PantryItem.PASTA -> steps(side,10,230)
                    PantryItem.RICE,PantryItem.POTATO,PantryItem.SWEET_POTATO,PantryItem.BUCKWHEAT -> steps(side,10,260)
                    PantryItem.RYE -> steps(side,10,150)
                    PantryItem.OATS -> steps(minOf(side,1.0),5,75)
                    PantryItem.ONION,PantryItem.GARLIC,PantryItem.PEPPER,PantryItem.OIL -> g
                    PantryItem.SEEDS -> steps(size,5,30)
                    PantryItem.TOMATO,PantryItem.CUCUMBER -> g
                    else -> steps(size,10,220)
                }
            }
            variants.add(DinnerBatch(dish,1,grams))
        }
        variants.toList()
    }
}

internal fun extraDishes(slot:MealSlot, packed:Boolean) = when {
    packed -> listOf(
        Dinner.MAIN_TURKEY_STRIPS,Dinner.MAIN_COD_CRUST,Dinner.MAIN_SPINACH_PASTA,
        Dinner.MAIN_COD_TOMATO,Dinner.MAIN_TURKEY_ONION,Dinner.MAIN_SALMON_PASTA,
        Dinner.MAIN_TURKEY_PEPPERS,Dinner.MAIN_COD_SPINACH,Dinner.MAIN_CHICKEN_PAPRIKA,
        Dinner.MAIN_TURKEY_LENTILS,Dinner.MAIN_SALMON_BATAT,Dinner.MAIN_CHICKEN_SKEWERS,
        Dinner.MAIN_MUSHROOM_CAPS,Dinner.MAIN_RICE_CROQUETTES,
        Dinner.BROCCOLI_PASTA,Dinner.CHICKEN_PASTA,Dinner.CHICKEN_BROCCOLI,Dinner.CHICKPEA_CRUMBLE,Dinner.SALMON_BOX,Dinner.CHICKEN_WRAP,
        Dinner.BUCKWHEAT_BOX,Dinner.CHICKEN_BEAN,Dinner.CHICKEN_PATTY,Dinner.SEED_RICE,
        Dinner.CHICKEN_RICE,Dinner.CHICKEN_POTATO,Dinner.CHICKEN_BREAD,Dinner.RICE_CHICKPEA) + newMains
    slot == MealSlot.BREAKFAST -> listOf(
        Dinner.AM_RICE_BAKE,Dinner.AM_TURKEY_TOAST,Dinner.AM_SPINACH_POTATO,
        Dinner.AM_OAT_BASKETS,Dinner.AM_SALMON_BUCKWHEAT,Dinner.AM_SWEET_BOATS,
        Dinner.AM_PAPRIKA_EGGS,Dinner.AM_MUSHROOM_TOAST,
        Dinner.BLUEBERRY_OATS,Dinner.TOMATO_EGGS,Dinner.BANANA_COTTAGE,Dinner.OAT_WRAP,Dinner.BANANA_DRINK,Dinner.BERRY_CREAM,
        Dinner.BUCKWHEAT_CAKES,Dinner.BANANA_BAKE,Dinner.POTATO_PAN,
        Dinner.BERRY_MUESLI,Dinner.BUCKWHEAT_PUDDING,Dinner.CARROT_BOWL,Dinner.MUSHROOM_PAN,
        Dinner.OAT_SEEDS,Dinner.COTTAGE_BREAD,Dinner.OAT_APPLE_SEEDS,Dinner.SAVORY_TOAST,Dinner.COTTAGE_OATS) + newBreakfasts
    slot == MealSlot.SNACK -> listOf(
        Dinner.SN_CARROT_SPREAD,Dinner.SN_BERRY_GLASS,Dinner.SN_TURKEY_PEPPER,
        Dinner.SN_SPINACH_DIP,Dinner.SN_ROAST_BANANA,Dinner.SN_SALMON_CUCUMBER,
        Dinner.SN_FROZEN_BERRY,
        Dinner.BANANA_COTTAGE,Dinner.OAT_CRISPS,Dinner.BANANA_DRINK,Dinner.BERRY_CREAM,
        Dinner.RICE_BALLS,Dinner.EGG_TOMATO,Dinner.LENTIL_SNACK,
        Dinner.CARROT_DIP,Dinner.BERRY_DRINK,Dinner.SWEET_SPREAD,Dinner.APPLE_SEEDS,Dinner.COTTAGE_APPLE,Dinner.COTTAGE_OATS) + newSnacks
    else -> listOf(
        Dinner.MAIN_TURKEY_STRIPS,Dinner.MAIN_COD_CRUST,Dinner.MAIN_SPINACH_PASTA,
        Dinner.MAIN_COD_TOMATO,Dinner.MAIN_TURKEY_ONION,Dinner.MAIN_SALMON_PASTA,
        Dinner.MAIN_TURKEY_PEPPERS,Dinner.MAIN_COD_SPINACH,Dinner.MAIN_CHICKEN_PAPRIKA,
        Dinner.MAIN_TURKEY_LENTILS,Dinner.MAIN_SALMON_BATAT,Dinner.MAIN_CHICKEN_SKEWERS,
        Dinner.MAIN_MUSHROOM_CAPS,Dinner.MAIN_RICE_CROQUETTES,
        Dinner.BROCCOLI_PASTA,Dinner.CHICKEN_PASTA,Dinner.CHICKEN_BROCCOLI,Dinner.SALMON_YOGURT,Dinner.COTTAGE_POTATO,
        Dinner.TOMATO_STEW,Dinner.CHICKPEA_CRUMBLE,
        Dinner.BUCKWHEAT_CAKES,Dinner.STUFFED_SWEET,Dinner.CHICKEN_WRAP,Dinner.FISH_PIE,Dinner.SALMON_BOX,
        Dinner.SALMON_POTATO,Dinner.SALMON_RICE,Dinner.MUSHROOM_RISOTTO,
        Dinner.BUCKWHEAT_BOX,Dinner.SWEET_CHICKEN,Dinner.BROCCOLI_SOUP,Dinner.MUSHROOM_LENTILS,
        Dinner.SALMON_CAKES,Dinner.CHICKEN_BEAN,Dinner.EGG_BAKE,Dinner.CHICKEN_PATTY,Dinner.SEED_RICE,
        Dinner.CHICKEN_RICE,Dinner.CHICKEN_POTATO,Dinner.CHICKEN_BREAD,
        Dinner.RICE_CHICKPEA,Dinner.LENTIL_RICE,Dinner.COTTAGE_BREAD) + newMains
}

// Compare recipes independently of the portion variants considered by the search.
private val mains=setOf(PantryItem.BEANS,PantryItem.BEEF,PantryItem.PORK,PantryItem.TURKEY,PantryItem.POLLOCK,PantryItem.TUNA,PantryItem.COD,PantryItem.CHICKEN,PantryItem.SALMON,PantryItem.CHICKPEAS,PantryItem.LENTILS)
private val affordableProteins=setOf(PantryItem.CHICKEN,PantryItem.TURKEY,PantryItem.PORK,PantryItem.POLLOCK,PantryItem.TUNA,PantryItem.COD)
private val proteinSources = setOf(PantryItem.QUARK, PantryItem.BEANS, PantryItem.BEEF,PantryItem.PORK,PantryItem.POLLOCK,PantryItem.TUNA,PantryItem.COD,PantryItem.TURKEY,PantryItem.CHICKEN, PantryItem.SALMON, PantryItem.EGG,
    PantryItem.COTTAGE, PantryItem.YOGURT, PantryItem.CHICKPEAS, PantryItem.LENTILS)
private val sides = setOf(PantryItem.BULGUR, PantryItem.OATS, PantryItem.BUCKWHEAT, PantryItem.POTATO,
    PantryItem.SWEET_POTATO, PantryItem.RICE, PantryItem.RYE, PantryItem.PASTA)
private fun PantryItem.family() = when(this) {
    PantryItem.TURKEY -> PantryItem.CHICKEN
    PantryItem.POLLOCK,PantryItem.TUNA,PantryItem.COD -> PantryItem.SALMON
    else -> this
}

// Compare the main ingredients, so a spoon of yoghurt or oats used as
// a binder doesn't prevent an otherwise different dinner.
private val mainPairCost = Dinner.entries.associateWith { dish ->
    val main = dish.grams.filterKeys { it in proteinSources }.maxByOrNull { (item,g) -> item.protein * g }?.key?.family()
    val side = dish.grams.filterKeys { it in sides }.maxByOrNull { (item,g) -> item.carbs * g }?.key
    Dinner.entries.associateWith { other ->
        (if (main != null && other.grams.keys.any { it.family()==main }) 420 else 0) +
            (if (side != null && (other.grams[side] ?: 0)>=60) 360 else 0)
    }
}
private val varietyCost = Dinner.entries.associateWith { dish ->
    val protein = dish.grams.filterKeys { it in proteinSources }.maxByOrNull { (item,g) -> item.protein * g }?.key
    val side = dish.grams.filterKeys { it in sides }.maxByOrNull { (item,g) -> item.carbs * g }?.key
    Dinner.entries.associateWith { other ->
        (if (protein != null && protein in other.grams) 42 else 0) +
            (if (side != null && side in other.grams) 26 else 0)
    }
}

private data class Combination(val plates:List<DinnerBatch> = emptyList(), val kcal:Int=0,
    val protein:Int=0,val fat:Int=0,val carbs:Int=0,val penalty:Double=0.0,val score:Double=0.0, val spend:Double=0.0)

internal fun MealSlot.massLimit() = when(this) {
    MealSlot.BREAKFAST -> 460
    MealSlot.SNACK -> 350
    else -> 580
}

internal fun WeekPlan.balancedDay(date:LocalDate, settings:Map<String,*>, earlier:List<DinnerBatch>,
    minutes:Int, previous:Map<MealSlot,DinnerBatch>,box:DinnerBatch?=null, allowance:Double?=null,draft:Map<LocalDate,Map<MealSlot,DinnerBatch>> = emptyMap()):Map<MealSlot,DinnerBatch> =
    selectDay(date,settings,earlier,minutes,previous,box,closeGap=false,allowance=allowance,draft=draft)

private fun WeekPlan.selectDay(date:LocalDate, settings:Map<String,*>, earlier:List<DinnerBatch>,
    minutes:Int, previous:Map<MealSlot,DinnerBatch>,box:DinnerBatch?, closeGap:Boolean, otherThan:Dinner?=null, allowance:Double?=null,draft:Map<LocalDate,Map<MealSlot,DinnerBatch>> = emptyMap()):Map<MealSlot,DinnerBatch> {
    val profile = profileOn(date,settings) ?: return emptyMap()
    val opinions=opinionScores(settings[mealFeedbackKey],date)
    val uses=if(opinions.values.any { it.first==MealReason.LIKE }) knownUses(settings["foods"]) else emptyMap()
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
    // Cache reference/user prices outside the candidate loop. The penalty
    // remains soft: an impossible financial goal must not remove meals.
    val shop=settings.shop()
    val unpriced=if(shop==null) emptySet() else PantryItem.entries.filterTo(mutableSetOf()) { food ->
        offers[food].orEmpty().none { it.source==shop }
    }
    val packs=if(allowance==null && shop==null && settings.keys.none { it.startsWith("grocery.pack.") }) emptyMap() else PantryItem.entries.mapNotNull { item->item.pack(settings)?.let { pack-> item to item.listings(settings).map { it.pack }.ifEmpty { listOf(pack) } } }.toMap()
    val bought=if(packs.isEmpty()) emptyMap() else weekNeeds(date,draft,settings)
    val prices=if(allowance==null && packs.isEmpty()) null else PantryItem.entries.associateWith {
        groceryCost(mapOf(it to 1000),settings)/1000.0
    }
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
        val saved = existing(date,slot)?.takeUnless { it.dish==Dinner.COLD_SOUP || it.dish==Dinner.CHICKEN_OATS }
        val recovery = afterWorkout(date)?.slot == slot
        val fixed = if(slot==MealSlot.LUNCH) saved ?: box else null
        val options = (if (fixed!=null) listOf(fixed) else options(slot,date)).map { it.dish }.toMutableSet()
        if(allowance==null && packs.isEmpty() && fixed==null) options.removeAll(valueMains)
        if (slot==MealSlot.LUNCH && otherThan!=null)
            options.removeAll { it==otherThan || !it.canPackTwice() }
        // Preserve logged or explicitly saved meals. Prefer a complete store
        // basket without treating an unknown price as a free ingredient.
        if(fixed==null && saved==null && shop!=null) {
            val covered=options.filter { meal->meal.grams.all { (item,g) ->
                item !in unpriced || g*original.portions<=available.getValue(item)
            } }
            if(covered.isNotEmpty()) options.retainAll(covered.toSet())
        }
        if(fixed==null && saved==null && earlier.takeLast(24).any { PantryItem.TUNA in it.perPlate })
            options.removeAll { PantryItem.TUNA in it.grams }
        saved?.let { options.add(it.dish) }
        val blocked = profile.blocked
        val liked = profile.preferred
        val avoided=profile.avoidedDishes
        val time = prepTarget(date,slot)
        val yesterday = previous[slot]?.dish
        val candidates = options.filter { dish -> dish !in avoided && dish.grams.keys.none { it in blocked } }.flatMap { dish ->
            val reuse=repeatedUse(uses[dish],date)
            val custom = saved?.takeIf { it.dish == dish }
            val variants = (fixed ?: custom)?.let { listOf(it) } ?: portions.getValue(dish)
            val repeat = earlier.takeLast(24).count { it.dish==dish }
            // Retain a short cool-down and balance recipe frequency over the whole horizon.
            val frequency = earlier.count { it.dish==dish }
            // Rotate the main ingredient as well as the recipe name.
            val main = listOf(PantryItem.BEEF,PantryItem.PORK,PantryItem.TURKEY,PantryItem.POLLOCK,PantryItem.TUNA,PantryItem.COD,PantryItem.SALMON,PantryItem.CHICKEN,PantryItem.CHICKPEAS,
                PantryItem.LENTILS,PantryItem.BEANS,PantryItem.QUARK,PantryItem.EGG).firstOrNull { it in dish.grams }
            val repeats = if(main==null) 0 else earlier.takeLast(24).count { main in it.perPlate }
            // Keep protein rotation even in the second pass that narrows the energy gap.
            val rotation = when(main) {
                PantryItem.SALMON,PantryItem.POLLOCK,PantryItem.TUNA,PantryItem.COD -> (repeats-1).coerceAtLeast(0)*540 + if (slot==MealSlot.LUNCH && repeats>0 && dish.canPackTwice()) 210 else 0
                PantryItem.CHICKPEAS, PantryItem.LENTILS -> (repeats-1).coerceAtLeast(0)*130
                else -> (repeats-3).coerceAtLeast(0)*160
            }
            // One premium cooking can supply two portions. Retain the second
            // packed portion, then prefer poultry, lean pork and white fish.
            val premium = main==PantryItem.SALMON || main==PantryItem.BEEF
            val economy = when {
                allowance==null || fixed!=null || custom!=null || main==null || available.getValue(main)>=dish.grams.getValue(main) -> 0
                premium && repeats>=2 -> 360
                premium && repeats==1 && slot==MealSlot.LUNCH && dish.canPackTwice() -> 190
                premium -> 85
                main in affordableProteins && repeats==0 -> -65
                else -> 0
            }
            val repeatedSide = (slot==MealSlot.LUNCH || slot==MealSlot.BREAKFAST) && fixed==null && yesterday!=null &&
                sides.any { (dish.grams[it] ?: 0)>=70 && (yesterday.grams[it] ?: 0)>=70 }
            val simpleSnack = slot==MealSlot.SNACK && dish in setOf(Dinner.BANANA_COTTAGE,
                Dinner.BERRY_CREAM,Dinner.BANANA_CUP,Dinner.BANANA_DRINK,Dinner.COTTAGE_APPLE)
            val bonus = when {
                custom != null -> 300.0
                fixed != null -> 0.0
                else -> -repeat*220.0 - frequency*85.0 -
                    (dish.prepMinutes-time).coerceAtLeast(0)*(if(packed(date,slot)) 10.0 else 4.0) -
                    (yesterday?.let { varietyCost.getValue(dish).getValue(it) } ?: 0)
            } + (if (dish.grams.keys.any { it in liked }) 35 else 0) +
                (if(simpleSnack) 100 else 0) - (if(custom==null && fixed==null) rotation else 0) +
                (if(slot==MealSlot.LUNCH && dish.canPackTwice() && saved==null) (if(closeGap) 170 else 380) else 0) -
                (if(repeatedSide) (if(slot==MealSlot.BREAKFAST) 120 else 325) else 0)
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
                    val learned = if(custom!=null || fixed!=null) 0 else opinions[dish]?.mealBonus(b,
                        b.perPlate.any { (item,g) -> available.getValue(item)<g*b.portions },reuse) ?: 0
                    // Avoid consuming expensive ingredients every day just because
                    // the current pack was paid for earlier in the week.
                    val replacement = if((allowance==null && shop==null) || prices==null) 0.0 else b.perPlate.entries.sumOf { (item,g) ->
                        val rate=packs[item]?.minOf { it.crowns/it.grams } ?: prices.getValue(item)
                        rate*(g-available.getValue(item)).coerceAtLeast(0)
                    }
                    b to (abs(ideal-b.kcal)*0.28 + fuel - bonus - supply - learned + economy + replacement*(if(allowance==null) 1.4 else 4.0))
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
            val pairCost = if (slot==MealSlot.DINNER || slot==MealSlot.LUNCH) {
                val index=planned.indexOfFirst { it==MealSlot.LUNCH || it==MealSlot.DINNER }
                if (index<0) 0 else mainPairCost.getValue(b.dish).getValue(state.plates[index].dish)
            } else 0
            val penalty = state.penalty + cost + pairCost + state.plates.sumOf {
                if (it.dish == b.dish) 1500 else costs.getValue(it.dish) +
                    (if (it.perPlate.keys.any { food -> food in b.perPlate && food in mains }) 200 else 0)
            }
            // Logged meals may lack macros. Only assess the share proposed here.
            val shortfall = when {
                !closeGap -> 0.0
                cumulative==total -> (remaining-energy-60).coerceAtLeast(0)*6.0
                else -> (target-energy-60).coerceAtLeast(0.0)*1.5
            }
            // Reserve each gram once even when two meals use the same stock.
            val spend = if(prices==null) 0.0 else state.spend + b.perPlate.entries.sumOf { (item,g) ->
                val initial=available.getValue(item)
                val used=if(initial==0 && item !in packs) 0 else state.plates.sumOf { (it.perPlate[item] ?: 0)*it.portions }
                val buy=(g*b.portions-(initial-used).coerceAtLeast(0)).coerceAtLeast(0)
                packs[item]?.added(buy,(bought[item] ?: 0)+(used-initial).coerceAtLeast(0))
                    ?: (buy*prices.getValue(item))
            }
            val money = if(allowance==null) (spend*1.6).coerceAtMost(600.0) else
                spend*2.0 + (spend-allowance*cumulative/100).coerceAtLeast(0.0)*1.5
            val priceWeight = if(closeGap && allowance!=null) 0.35 else 1.0
            val score = shortfall + penalty + money*priceWeight + abs(target-energy)*(if (cumulative==total) 1.8 else 0.55) +
                abs(goal.protein*share-protein)*2.8 + abs(goal.fat*share-fat)*2.6 +
                abs(goal.carbs*share-carbs)*0.8
            next.add(Combination(state.plates+b,energy,protein,fat,carbs,penalty,score,spend))
        }
        if (next.isEmpty()) continue
        val ranked=next.sortedBy { it.score }
        // Keep alternatives for the evening shift until dinner is scored.
        beam = if(slot==MealSlot.LUNCH) (ranked.take(16)+ranked.distinctBy { it.plates.last().dish }.take(10)).distinct()
            else ranked.take(if(slot==MealSlot.DINNER) 96 else 16)
        planned.add(slot)
    }
    // With no diary entries we can judge the whole day's nutrient balance.
    // Compare realistic menus within one small energy step of the leading
    // choice. Keep the existing restrictions, shift, stock and rotation costs.
    val leader=beam.first()
    val imbalanced = leader.fat*4 < goal.fat*3 || leader.carbs*10 > goal.carbs*11 ||
        leader.protein*10 < goal.protein*9
    fun Combination.repeated()=plates.indices.count { planned[it]!=MealSlot.LUNCH &&
        plates[it].dish==previous[planned[it]]?.dish }
    val best=if (!imbalanced || planned.size!=4 || eaten.kcal!=0 || planned.any { existing(date,it)!=null }) leader
        else beam.filter { it.kcal >= leader.kcal-40 && it.repeated()<=leader.repeated() }.minBy { menu ->
            menu.score + 2.0 * (
                9*abs(goal.fat-menu.fat) +
                4*(goal.protein-menu.protein).coerceAtLeast(0) +
                4*abs(goal.carbs-menu.carbs))
        }
    val result = planned.zip(best.plates).toMap().toMutableMap()
    fun requiresPack(item:PantryItem,extra:Int):Boolean {
        val pack=packs[item] ?: return false
        val used=result.values.sumOf { (it.perPlate[item] ?: 0)*it.portions }
        val availableG=available.getValue(item)
        val shortage=(used-availableG).coerceAtLeast(0)
        return pack.added((extra+used-availableG).coerceAtLeast(0)-shortage,(bought[item] ?: 0)+shortage)>0
    }
    // Close a small residual with one practical increment of a side, never by
    // scaling every ingredient or enlarging an already full plate.
    var gap = remaining - best.kcal
    // A small spoon of an existing oil can address low fat before adding
    // more starch. Never change a saved recipe, packed lunch or logged meal.
    if (gap>=44 && eaten.kcal==0 && best.fat+5<=goal.fat && planned.size==4) {
        for (slot in listOf(MealSlot.DINNER,MealSlot.BREAKFAST)) {
            val plate=result[slot] ?: continue
            val oil=plate.perPlate[PantryItem.OIL] ?: continue
            if (existing(date,slot)!=null || oil>10 || plate.perPlate.values.sum()+5>slot.massLimit()) continue
            val adjusted=plate.copy(perPlate=plate.perPlate+(PantryItem.OIL to oil+5))
            val cost=adjusted.kcal-plate.kcal
            if (cost in 1..gap && !requiresPack(PantryItem.OIL,5*plate.portions)) {
                result[slot]=adjusted
                gap-=cost
                break
            }
        }
    }
    if (gap in 5..60) for (slot in planned.asReversed()) {
        val batch = result.getValue(slot)
        if ((slot==MealSlot.LUNCH && box!=null) || existing(date,slot) != null || batch.dish in soups) continue
        val item = batch.perPlate.keys.firstOrNull {
            it == PantryItem.RICE || it == PantryItem.POTATO || it == PantryItem.PASTA
        } ?: continue
        val ceiling = minOf(if(item==PantryItem.PASTA) 230 else 260,batch.dish.grams.getValue(item)*12/10)
        val extra = minOf(ceiling-batch.perPlate.getValue(item),30,slot.massLimit()-batch.perPlate.values.sum(),gap*100/item.energy)/5*5
        if (extra <= 0 || requiresPack(item,extra*batch.portions)) continue
        val updated = batch.copy(perPlate=batch.perPlate + (item to batch.perPlate.getValue(item)+extra))
        if (updated.kcal-batch.kcal in 1..gap) {
            result[slot] = updated
            break
        }
    }
    // When sides have reached their practical limit, the remaining quarter
    // of a 200 g cottage tub can round out a cold snack. Never change a
    // saved portion, a cooked recipe, or a meal with incomplete intake.
    val snack=result[MealSlot.SNACK]
    val cottage=snack?.perPlate?.get(PantryItem.COTTAGE)
    if (snack!=null && cottage!=null && cottage<=150 && existing(date,MealSlot.SNACK)==null &&
        planned.size==4 && eaten.kcal==0 && snack.portions==1 &&
        snack.dish in setOf(Dinner.COTTAGE_APPLE,Dinner.BANANA_COTTAGE,Dinner.BERRY_CREAM) &&
        snack.perPlate.values.sum()+50<=MealSlot.SNACK.massLimit() &&
        result.values.sumOf { it.fat }+2<=goal.fat &&
        result.values.sumOf { it.protein }<goal.protein*1.15) {
        val rounded=snack.copy(perPlate=snack.perPlate+(PantryItem.COTTAGE to cottage+50))
        if (!requiresPack(PantryItem.COTTAGE,50) && rounded.kcal-snack.kcal in 1..(remaining-result.values.sumOf { it.kcal }))
            result[MealSlot.SNACK]=rounded
    }
    // A rotation preference must not silently add a second large deficit.
    // Retry once within the same limits, leaving logged and saved meals alone.
    if (!closeGap && gap > 100 && slots.keys.none { existing(date,it)!=null }) {
        val closer = selectDay(date,settings,earlier,minutes,previous,box,closeGap=true,otherThan=otherThan,allowance=allowance,draft=draft)
        if (closer.keys == slots.keys && closer.values.sumOf { it.kcal } > result.values.sumOf { it.kcal }) return closer
    }
    return result
}

// A complete two-day draft can be revised before either day is displayed.
// Do not revisit today's plan, partial logs or an explicit choice.
private typealias Menu = Map<MealSlot,DinnerBatch>
internal fun WeekPlan.refinePair(first:LocalDate, left:Menu, right:Menu,
    settings:Map<String,*>, training:Map<LocalDate,Int>, prior:List<DinnerBatch>,
    yesterday:Menu, draft:Map<LocalDate,Menu> = emptyMap()):Pair<Menu,Menu>? {
    val second=first.plusDays(1)
    val lunch=MealSlot.LUNCH
    val current=left[lunch] ?: return null
    if (right[lunch]!=current || !current.dish.canPackTwice() || current.portions!=1) return null
    if (first==days.first() || left.size!=4 || right.size!=4) return null
    if (listOf(first,second).any { d -> intake(d)?.kcal!=0 || MealSlot.entries.any { existing(d,it)!=null } }) return null
    // A future profile revision must not alter a plan preceding its effective date.
    if (listOf("profile.","profileTrend.","budgetAdjustment.").any { "$it$second" in settings }) return null
    val a=energyPlan(first,settings) ?: return null
    val b=energyPlan(second,settings) ?: return null
    fun loss(menu:Menu,target:EnergyPlan):Int {
        val meals=menu.values
        val error=2*abs(target.kcal-meals.sumOf { it.kcal }) +
            4*abs(target.protein-meals.sumOf { it.protein }) +
            4*abs(target.carbs-meals.sumOf { it.carbs }) +
            9*abs(target.fat-meals.sumOf { it.fat })
        return error
    }
    fun maxFishPortions(x:Menu,y:Menu) = listOf(PantryItem.SALMON,PantryItem.POLLOCK,PantryItem.TUNA,PantryItem.COD).maxOf { fish ->
        (prior.takeLast(16)+x.values+y.values).count { fish in it.perPlate }
    }
    val firstLoss=loss(left,a)
    val secondLoss=loss(right,b)
    val repeated=maxFishPortions(left,right)
    val allowance=groceryAllowance(first,draft,settings)
    fun pairCost(x:Menu,y:Menu):Double {
        if(allowance==null) return 0.0
        val before=draft.filterKeys { it<first }
        fun bill(m:Map<LocalDate,Menu>)=weekBills(settings,m).sum()
        return bill(before+(first to x)+(second to y))-bill(before)
    }
    val currentCost=pairCost(left,right)
    if(maxOf(firstLoss,secondLoss)<320 && repeated<3 && (allowance==null || currentCost<=2*allowance)) return null
    // Bound the extra work to one alternative complete pair. Re-run both
    // searches, reserving the proposed first day's stock only in this branch.
    val x=selectDay(first,settings,prior,training[first] ?: 0,yesterday,null,false,current.dish,allowance,draft)
    val box=x[lunch] ?: return null
    if (x.size!=4 || !box.dish.canPackTwice() || box.portions!=1 || !permits(second,box) ||
        options(lunch,second).none { it.dish==box.dish }) return null
    val y=balancedDay(second,settings,prior+x.values,training[second] ?: 0,x,box,
        groceryAllowance(second,draft+(first to x),settings),draft+(first to x))
    if(y.size!=4 || y[lunch]!=box) return null
    fun repeats(x:Menu,y:Menu)=x.keys.count { it!=lunch && x[it]?.dish==y[it]?.dish }
    if (repeats(x,y)>repeats(left,right) || maxFishPortions(x,y)>repeated) return null
    fun acceptable(new:Menu,old:Menu,target:EnergyPlan,oldLoss:Int):Boolean {
        val kcal=new.values.sumOf { it.kcal }
        return kcal<=target.kcal && kcal>=old.values.sumOf { it.kcal }-40 &&
            loss(new,target)<=oldLoss+40
    }
    if (!acceptable(x,left,a,firstLoss) || !acceptable(y,right,b,secondLoss)) return null
    val saving=firstLoss+secondLoss-loss(x,a)-loss(y,b) + 180*((repeated-2).coerceAtLeast(0)-(maxFishPortions(x,y)-2).coerceAtLeast(0))
    val cheaper=currentCost-pairCost(x,y)
    return if(saving+cheaper*4>40 && (allowance==null || currentCost<=2*allowance || cheaper>=0)) x to y else null
}
