package cz.parma.fit

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class Pack(val grams:Int,val crowns:Double) {
    fun count(need:Int) = if(need<=0) 0 else (need-1)/grams+1
}
internal fun PantryItem.pack(settings:Map<String,*>,need:Int=1) : Pack? {
    fun read(key:String)=(settings["grocery.$key.$name"] as? String)?.toIntOrNull()?.takeIf{it in 1..100000}
    return reference(settings,need)?.pack ?: Pack(read("pack") ?: return null,read("cost")?.toDouble() ?: return null)
}
internal fun basketCost(needs:Map<PantryItem,Int>,settings:Map<String,*>) =
    needs.entries.sumOf { (item,g) ->
        item.pack(settings,g)?.let { it.count(g)*it.crowns.toDouble() } ?: groceryCost(mapOf(item to g),settings)
    }

// One shopping trip per week. Don't assume an opened package is usable next week.
// Recorded stock remains a separate ledger, reserved once in chronological order.
internal fun WeekPlan.baskets(menus:Map<LocalDate,Map<MealSlot,DinnerBatch>> = days.associateWith(::pending)):
    List<Map<PantryItem,Int>> {
    val pantry=PantryAllocation(stock,expires)
    return days.chunked(7).map { dates ->
        val needs=mutableMapOf<PantryItem,Int>()
        for(day in dates) for(batch in menus[day].orEmpty().values)
            pantry.reserve(day,batch).forEach { (item,g)-> needs[item]=(needs[item] ?: 0)+g }
        needs
    }
}
internal data class Saving(val date:LocalDate,val slot:MealSlot,val old:DinnerBatch,val next:DinnerBatch,
    val before:Double,val after:Double,val target:Double) {
    val saved get()=before.roundToInt()-after.roundToInt()
    fun label()="${date.dayOfMonth}. ${date.monthValue}. • ${slot.label} • −$saved Kč\n${old.dish.label} → ${next.dish.label}"
    fun detail()=label()+"\nTýdenní nákup ≈ ${before.roundToInt()} → ${after.roundToInt()} Kč • cíl ${target.roundToInt()} Kč.\n"+
        "Po odečtení zásob a započtení zadaných balení. Změna porce ${next.kcal-old.kcal} kcal.\n\n"+next.recipeText()
}

// Explicit opt-in. Preserve paired lunches, custom quantities, logged food,
// and daily protein. Never shift a saving to a more expensive following week.
internal fun WeekPlan.cheaperMeals(settings:Map<String,*>,
    menu:Map<LocalDate,Map<MealSlot,DinnerBatch>> = days.associateWith(::pending),
    automatic:Boolean=false):List<Saving> {
    val limit=groceryGoal(settings) ?: return emptyList()
    val prices=weekBills(settings,menu)
    val shop=settings.shop()
    val out=mutableListOf<Saving>()
    for((w,week) in days.chunked(7).withIndex()){
        val target=limit*week.size/7.0
        if(prices[w]<=target) continue
        val used=week.flatMap { menu.getValue(it).values }.map { it.dish }.toSet()
        for(day in week){
            if(automatic && (day==days.first() || MealSlot.entries.any { existing(day,it)!=null })) continue
            val goal=energyPlan(day,settings) ?: continue
            val meals=menu.getValue(day)
            if(meals.size!=4 || intake(day)?.kcal!=0) continue
            val kcal=meals.values.sumOf { it.kcal }
            val protein=meals.values.sumOf { it.protein }
            val carbs=meals.values.sumOf { it.carbs }
            val fat=meals.values.sumOf { it.fat }
            val feedback=opinionScores(settings[mealFeedbackKey],day)
            for((slot,old) in meals) {
                if(slot==MealSlot.LUNCH || slot==afterWorkout(day)?.slot || old.portions!=1 || (existing(day,slot)!=null && old.perPlate!=old.dish.grams)) continue
                val best=options(slot,day).asSequence().filter { b ->
                    (shop==null || b.perPlate.keys.all { food-> offers[food].orEmpty().any { it.source==shop } }) &&
                    b.dish !in used && (feedback[b.dish]?.first ?: MealReason.LIKE)==MealReason.LIKE &&
                    b.perPlate.values.sum()<=slot.massLimit() && abs(b.kcal-old.kcal)<=55 &&
                    kcal-old.kcal+b.kcal in minOf(kcal,goal.kcal*95/100)..goal.kcal &&
                    protein-old.protein+b.protein>=minOf(protein,goal.protein) &&
                    abs(carbs-old.carbs+b.carbs-goal.carbs)<=abs(carbs-goal.carbs)+10 &&
                    abs(fat-old.fat+b.fat-goal.fat)<=abs(fat-goal.fat)+4
                }.mapNotNull { b ->
                    val updated=weekBills(settings,menu+(day to (meals+(slot to b))))
                    if(updated.indices.any { updated[it]>prices[it]+0.001 }) null
                    else Saving(day,slot,old,b,prices[w],updated[w],target).takeIf { it.saved>=2 }
                }.maxByOrNull { it.saved }
                if(best!=null) out+=best
            }
        }
    }
    val sorted=out.sortedByDescending { it.saved }
    return if(automatic) sorted else sorted.take(8)
}

internal fun WeekPlan.weekNeeds(date:LocalDate,draft:Map<LocalDate,Map<MealSlot,DinnerBatch>>,settings:Map<String,*>):Map<PantryItem,Int> {
    val index=((date.toEpochDay()-days.first().toEpochDay())/7).toInt()
    val needs=baskets(draft.filterKeys { it<date })
    val carry=mutableMapOf<PantryItem,Int>()
    pricedWeeks(needs.take(index),settings,carry)
    // Negative demand is still available from a previous dry pack.
    return PantryItem.entries.associateWith { item ->
        (needs[index][item] ?: 0)-(carry[item] ?: 0)
    }
}

internal fun Pack.extraCost(needed:Int,already:Int) =
    (count(already+needed)-count(already))*crowns.toDouble()
