package cz.parma.fit

import cz.parma.fit.PantryItem.*
import java.time.LocalDate

// Observation date, not guaranteed validity. Retail weight and the estimated
// yield in the exact state used by DinnerBatch must not be interchanged.
internal const val checkedPrices="1. 1. 2027"
internal data class Shelf(val id:String,val retail:String,val usable:Int,val czk:Double,val dry:Boolean=false) {
    val source get()=if(id=="seed") "Grizly" else "Tesco ČR"
    val url get()=if(id=="seed") "https://www.grizly.cz/grizly-slunecnicova-seminka-loupana-1000-g"
        else "https://nakup.itesco.cz/shop/cs-CZ/products/$id"
    val pack=Pack(usable,czk)
    val label get()="$retail • ${money(czk)} • využitelné ≈ $usable g"
}
internal fun money(value:Double)="%.2f Kč".format(java.util.Locale.forLanguageTag("cs-CZ"),value)
internal val shelf=mapOf(
    RICE to Shelf("100501435","1 kg suché",2500,29.90,true),
    CHICKPEAS to Shelf("100547244","500 g suché",1100,33.90,true),
    TOMATO to Shelf("212691635","1 kg",1000,79.90),
    POTATO to Shelf("212781787","2 kg syrové",1700,49.90),
    YOGURT to Shelf("220021247","150 g",150,6.90),
    OATS to Shelf("100501440","500 g",500,11.90,true),
    EGG to Shelf("219279706","10 ks M",500,59.90),
    RYE to Shelf("220357631","450 g",450,26.90),
    LENTILS to Shelf("100547234","500 g suché",1150,33.90,true),
    CHICKEN to Shelf("218436742","500 g syrové",375,114.90),
    OIL to Shelf("219259234","500 ml",455,169.90,true),
    COTTAGE to Shelf("211249325","150 g",150,32.90),
    SEEDS to Shelf("seed","1 kg",1000,69.0,true),
    CARROT to Shelf("212692151","1 kg",950,24.90),
    BROCCOLI to Shelf("212974837","500 g syrové",350,39.90),
    BUCKWHEAT to Shelf("100501316","500 g suché",1250,24.90,true),
    BLUEBERRY to Shelf("220170170","125 g",125,79.90),
    SALMON to Shelf("105000935","200 g filet s kůží",140,107.80),
    MUSHROOM to Shelf("213815122","250 g syrové",175,39.90),
    PASTA to Shelf("100268031","500 g suché",1100,22.90,true),
    TURKEY to Shelf("120544268","400 g syrové",300,109.90),
    SPINACH to Shelf("100579708","450 g mražený",340,24.90),
    ONION to Shelf("212692038","1 kg",900,24.90),
    BEEF to Shelf("120843968","500 g syrové",375,159.90),
    PORK to Shelf("218361471","400 g syrové",300,103.96)
)
internal fun PantryItem.reference(settings:Map<String,*>):Shelf? =
    if(listOf("grocery.$name","grocery.pack.$name","grocery.cost.$name").any { !((settings[it] as? String).isNullOrBlank()) }) null else shelf[this]

internal fun PantryItem.origin(settings:Map<String,*>):String {
    reference(settings)?.let { return "Orientační • ${it.source} • $checkedPrices" }
    return if(pack(settings)!=null || settings["grocery.$name"]!=null)
        "Vlastní cena • "+(settings["grocery.date.$name"] as? String ?: "datum nezadané")
    else "Model Parmicu • bez ověřené ceny obchodu"
}

internal fun datedPrices(previous:Map<String,*>,values:Map<String,String>,date:LocalDate)=values.toMutableMap().apply {
    for(item in PantryItem.entries) {
        val keys=listOf("grocery.${item.name}","grocery.pack.${item.name}","grocery.cost.${item.name}")
        val key="grocery.date.${item.name}"
        if(keys.any { it in values }) {
            if(keys.any { values[it]!=previous[it] }) put(key,date.toString())
            else (previous[key] as? String)?.let { put(key,it) }
        }
    }
}

// Carry only unused shelf-stable retail ingredients. Never create a cooked
// leftover in the pantry, or assume an opened chilled package lasts a month.
internal fun pricedWeeks(needs:List<Map<PantryItem,Int>>,settings:Map<String,*>):List<Map<PantryItem,Int>> {
    val remaining=mutableMapOf<PantryItem,Int>()
    return needs.map { week -> week.mapValues { (item,g) ->
        val ref=item.reference(settings)
        if(ref?.dry!=true) g else {
            val available=remaining[item] ?: 0
            val buy=(g-available).coerceAtLeast(0)
            remaining[item]=available+ref.pack.count(buy)*ref.usable-g
            buy
        }
    } }
}
internal fun WeekPlan.weekBills(settings:Map<String,*>,menu:Map<LocalDate,Map<MealSlot,DinnerBatch>>) =
    pricedWeeks(baskets(menu),settings).map { basketCost(it,settings) }
