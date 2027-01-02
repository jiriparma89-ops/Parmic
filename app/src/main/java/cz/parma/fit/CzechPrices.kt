package cz.parma.fit

import cz.parma.fit.PantryItem.*
import java.time.LocalDate

// Observation date, not guaranteed validity. Retail weight and the estimated
// yield in the exact state used by DinnerBatch must not be interchanged.
internal const val checkedPrices="1. 1. 2027"
internal data class Shelf(val id:String,val retail:String,val usable:Int,val czk:Double,val dry:Boolean=false,
    val store:String?=null,val link:String?=null,val observed:String=checkedPrices) {
    val source get()=store ?: if(id=="seed") "Grizly" else "Tesco ČR"
    val url get()=link ?: if(id=="seed") "https://www.grizly.cz/grizly-slunecnicova-seminka-loupana-1000-g"
        else "https://nakup.itesco.cz/shop/cs-CZ/products/$id"
    val pack=Pack(usable,czk)
    val label get()="$retail • ${money(czk)} • využitelné ≈ $usable g"
}
internal fun money(value:Double)="%.2f Kč".format(java.util.Locale.forLanguageTag("cs-CZ"),value)
private val original=mapOf(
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
// A loose item uses the order increment quoted by the store. Yield is
// an estimate in recipe units, not a nutritional substitution.
private val moreTesco=mapOf(
    GARLIC to Shelf("212693462","cca 50 g se slupkou",42,7.90,observed="2. 1. 2027"),
    CUCUMBER to Shelf("214829975","1 kus hadovky",300,27.90,observed="2. 1. 2027"),
    BANANA to Shelf("212690126","cca 170 g se slupkou",110,6.82),
    APPLE to Shelf("214948058","cca 150 g s jádřincem",135,5.99),
    SWEET_POTATO to Shelf("212691529","cca 500 g syrové",380,29.95),
    PEPPER to Shelf("105010145","kapie cca 220 g",180,22.38),
    TOMATO to Shelf("105005185","cca 100 g volně",100,8.99),
    CARROT to Shelf("212691581","cca 220 g volně",210,5.45),
    POTATO to Shelf("212781145","cca 250 g volně",210,6.23),
    CHICKEN to Shelf("205389945","cca 250 g syrové volně",187,54.98),
    YOGURT to Shelf("220021246","400 g",400,17.90),
    EGG to Shelf("212430203","6 ks M",300,49.90),
    BLUEBERRY to Shelf("212693585","125 g • před slevou",125,59.90),
    RYE to Shelf("130380457","250 g",250,29.90),
    OIL to Shelf("219037702","750 ml",682,249.90,true)
)
internal val offers by lazy {
    PantryItem.entries.mapNotNull { item ->
        val all=listOfNotNull(original[item],moreTesco[item])+everydayOffers[item].orEmpty()+fishOffers[item].orEmpty()+
            chainOffers[item].orEmpty()+onlineOffers[item].orEmpty()+lidlOffers[item].orEmpty()
        if(all.isEmpty()) null else item to all.distinctBy { it.url to it.retail }
    }.toMap()
}
internal val shelf by lazy { offers.mapValues { it.value.first() } }

internal fun PantryItem.listings(settings:Map<String,*>):List<Shelf> =
    if(listOf("grocery.$name","grocery.pack.$name","grocery.cost.$name").any { !((settings[it] as? String).isNullOrBlank()) }) emptyList()
    else offers[this].orEmpty().let { rows ->
        val shop=settings.shop()
        if(shop==null) rows else rows.filter { it.source==shop }
    }

internal fun PantryItem.reference(settings:Map<String,*>,need:Int=1):Shelf? =
    listings(settings).minByOrNull { it.pack.count(need)*it.czk }

internal fun List<Pack>.checkout(need:Int):Double =
    if(need<=0) 0.0 else minOf { it.count(need)*it.crowns }

internal fun List<Pack>.added(needed:Int,already:Int):Double =
    if(needed<=0) 0.0 else checkout(already+needed)-checkout(already)

internal fun PantryItem.origin(settings:Map<String,*>):String {
    reference(settings)?.let { return "Orientační • ${it.source} • ${it.observed}" }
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
internal fun pricedWeeks(needs:List<Map<PantryItem,Int>>,settings:Map<String,*>,
    remaining:MutableMap<PantryItem,Int> = mutableMapOf()):List<Map<PantryItem,Int>> =
    needs.map { week -> week.mapValues { (item,g) ->
        val available=remaining[item] ?: 0
        val buy=(g-available).coerceAtLeast(0)
        val ref=item.reference(settings,buy)
        remaining[item]=(available-g).coerceAtLeast(0) +
            if(ref?.dry==true) ref.pack.count(buy)*ref.usable-buy else 0
        buy
    } }
internal fun WeekPlan.weekBills(settings:Map<String,*>,menu:Map<LocalDate,Map<MealSlot,DinnerBatch>>) =
    pricedWeeks(baskets(menu),settings).map { basketCost(it,settings) }
