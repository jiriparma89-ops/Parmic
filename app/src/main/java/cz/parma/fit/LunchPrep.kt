package cz.parma.fit

import java.time.LocalDate

// Only packable meals. Rice has a shorter safe holding time which isn't
// guaranteed between two different shift schedules.
private val boxRecipes by lazy {
    (extraDishes(MealSlot.LUNCH,true) + valueMains + listOf(Dinner.POTATO_BOX,Dinner.CHICKPEA_POTATO_BOX))
        .filterNot { PantryItem.RICE in it.grams }.toSet()
}
internal fun Dinner.canPackTwice() = this in boxRecipes

internal data class LunchPrep(val first:LocalDate,val portion:DinnerBatch) {
    val cooking get() = portion.copy(portions=2)
    fun label(date:LocalDate) = if(date==first) "Uvař 2 porce • druhou na zítřek"
        else "Pokud jsi včera vařil dvě porce, použij druhou"
    fun storage() = "Pro zachování plánu na zítra použij „Uložit plán a zásoby“. Druhou porci odděl čistým náčiním. Do 2 hodin zchlaď a ulož do lednice do 5 °C. "+
        "Přepravuj v chladu a sněz do 48 hodin od přípravy. Ohřívej jen jednou, důkladně v celém objemu. "+
        "Při nejistém skladování zbytek nepoužij."
    fun detail(date:LocalDate) = label(date)+"\n"+storage()+"\n\n"+
        (if(date==first) cooking else portion).recipeText()
}

// Derive from the current proposal after edits. Neither the double batch
// nor yesterday's leftovers become another food diary or shopping entry.
internal fun lunchPreps(days:List<LocalDate>, lunch:(LocalDate)->DinnerBatch?):Map<LocalDate,LunchPrep> = buildMap {
    for((a,b) in days.zipWithNext()) {
        if(a in this || b!=a.plusDays(1)) continue
        val plate=lunch(a) ?: continue
        if(plate.portions!=1 || !plate.dish.canPackTwice() || plate!=lunch(b)) continue
        val prep=LunchPrep(a,plate)
        put(a,prep)
        put(b,prep)
    }
}
