package cz.parma.fit

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.widget.*
import kotlin.math.roundToInt

// Illustrative editable inputs in whole CZK/kg of the weighed ingredient.
// Do not compare cooked mass to a raw package price or imply a retailer quote.
private val modelPrices=mapOf(
    PantryItem.TUNA to 353, PantryItem.POLLOCK to 306,
    PantryItem.RICE to 24, PantryItem.CHICKPEAS to 55, PantryItem.TOMATO to 65,
    PantryItem.POTATO to 29, PantryItem.CUCUMBER to 55, PantryItem.YOGURT to 65,
    PantryItem.OATS to 43, PantryItem.BANANA to 55, PantryItem.APPLE to 42,
    PantryItem.EGG to 105, PantryItem.RYE to 80, PantryItem.LENTILS to 38,
    PantryItem.CHICKEN to 205, PantryItem.OIL to 290, PantryItem.COTTAGE to 145,
    PantryItem.SEEDS to 100, PantryItem.CARROT to 27, PantryItem.BROCCOLI to 88,
    PantryItem.BUCKWHEAT to 48, PantryItem.BLUEBERRY to 230, PantryItem.SALMON to 575,
    PantryItem.MUSHROOM to 120, PantryItem.SWEET_POTATO to 75, PantryItem.PASTA to 31,
    PantryItem.TURKEY to 248, PantryItem.COD to 285, PantryItem.PEPPER to 99,
    PantryItem.SPINACH to 79, PantryItem.ONION to 30, PantryItem.GARLIC to 170,
    PantryItem.BEEF to 338, PantryItem.PORK to 230,
    PantryItem.PEAS to 69, PantryItem.BULGUR to 22, PantryItem.BEANS to 32,
    PantryItem.CAULIFLOWER to 62, PantryItem.QUARK to 80
)
internal fun groceryGoal(settings:Map<String,*>) =
    (settings["grocery.week"] as? String)?.toIntOrNull()?.takeIf { it in 1..100000 }

private fun PantryItem.price(settings:Map<String,*>) =
    (settings["grocery.$name"] as? String)?.toIntOrNull()?.takeIf { it in 1..100000 } ?: modelPrices.getValue(this)

internal fun groceryCost(missing:Map<PantryItem,Int>,settings:Map<String,*>) =
    missing.entries.sumOf { (item,g) -> item.price(settings)*g.toDouble()/1000 }

internal fun costCzk(batch:DinnerBatch,available:Map<PantryItem,Int>,settings:Map<String,*>) =
    batch.perPlate.entries.sumOf { (item,g) ->
        val shortage=(g*batch.portions-(available[item] ?: 0)).coerceAtLeast(0)
        item.price(settings)*shortage.toDouble()/1000
    }

internal fun WeekPlan.weeklyCosts(settings:Map<String,*>) : List<Double> {
    return weekBills(settings,days.associateWith(::pending))
}

internal fun WeekPlan.costNote(settings:Map<String,*>)=buildString {
    val limit=groceryGoal(settings)
    val weeks=weeklyCosts(settings)
    settings.shop()?.let { shop->
        appendLine("Vybraný obchod • $shop")
        val missing=baskets().flatMap { it.keys }.distinct().filter { food-> offers[food].orEmpty().none { it.source==shop } }
        if(missing.isNotEmpty()) appendLine("Neúplný katalog • v součtu je náhradní odhad nebo vlastní cena pro "+missing.joinToString { it.label })
    }
    appendLine("Dokoupit za celé období ≈ ${weeks.sum().roundToInt()} Kč")
    weeks.forEachIndexed { i,cost ->
        val count=minOf(7,days.size-i*7)
        val allowed=limit?.let { it*count/7.0 }
        append("${i*7+1}.–${i*7+count}. den • ≈ ${cost.roundToInt()} Kč")
        if(allowed!=null) {
            append(" / ${allowed.roundToInt()} Kč")
            if(cost>allowed) append(" • přes limit o ≈ ${kotlin.math.ceil(cost-allowed).toInt()} Kč")
        }
        appendLine()
    }
    append("Po odečtení zásob • vlastní ceny, orientační balení a model za gram. Přes týdny počítám pouze zbytek suchých surovin z katalogu a oleje při dodržení trvanlivosti. Ověř etiketu a skladování. Výběr může kombinovat různé obchody. Doprava a minimální objednávky nejsou zahrnuty.")
}

internal fun Activity.editGrocery(settings:Map<String,*>,applyDraft:(Map<String,String>)->Unit) {
    val form=LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL
        val pad=(resources.displayMetrics.density*18).toInt()
        setPadding(pad,pad,pad,pad)
    }
    fun note(s:String) { form.addView(TextView(this).apply { text=s; textSize=16f }) }
    val fields=linkedMapOf<String,EditText>()
    fun number(key:String,title:String,example:String) {
        note(title)
        fields[key]=EditText(this).apply {
            hint=example
            contentDescription=title
            inputType=InputType.TYPE_CLASS_NUMBER
            setText(settings[key] as? String ?: "")
            form.addView(this)
        }
    }
    number("grocery.week","Limit na 7 dní v Kč","Bez limitu")
    note("Zadej celé Kč za kilogram suroviny ve stavu uvedeném u názvu. Příklad • 120 Kč za 750 g hotového masa odpovídá 160 Kč/kg. Prázdná pole použijí katalog nebo model. Ceny nejsou živé. Vlastní cena má přednost.")
    note("Znáš cenu balení? Doplň obě pole. Balení má přednost před cenou za kilogram. Použij využitelnou hmotnost ve stejném stavu jako v receptu, například po scezení.")
    for(item in PantryItem.entries) {
        number("grocery.${item.name}",item.label,"Vlastní Kč/kg")
        note(item.origin(settings))
        val ref=item.reference(settings)
        note(if(ref==null) "Výchozí model • ${modelPrices.getValue(item)} Kč/kg" else "Příklad balení • ${ref.source} • ${ref.observed}\n${ref.label}\n${ref.url}")
        number("grocery.pack.${item.name}","Balení v g","Volitelně")
        number("grocery.cost.${item.name}","Cena balení v Kč","Volitelně")
    }
    note("Uloží se s plánem. Pro nový výběr jídel použij Navrhnout celé období podle směn.")
    val dialog=AlertDialog.Builder(this).setTitle("Týdenní rozpočet a ceny")
        .setView(ScrollView(this).apply { addView(form) })
        .setPositiveButton("Použít v návrhu",null).setNegativeButton("Zrušit",null).show()
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        val values=fields.mapValues { it.value.text.toString().trim() }
        val invalid=values.entries.firstOrNull { it.value.isNotEmpty() && (it.value.toIntOrNull() ?: 0) !in 1..100000 }
        val partial=PantryItem.entries.firstOrNull {
            values.getValue("grocery.pack.${it.name}").isEmpty()!=values.getValue("grocery.cost.${it.name}").isEmpty()
        }
        if(partial!=null) {
            val prefix=if(values.getValue("grocery.pack.${partial.name}").isEmpty()) "pack" else "cost"
            fields.getValue("grocery.$prefix.${partial.name}").apply { requestFocus(); error="Doplň hmotnost i cenu balení." }
        } else if(invalid!=null) {
            fields.getValue(invalid.key).apply { requestFocus(); error="Zadej 1 až 100 000 nebo nech prázdné." }
        } else {
            dialog.dismiss()
            applyDraft(datedPrices(settings,values.filterValues { it.isNotEmpty() },java.time.LocalDate.now()) + listOfNotNull(settings.shop()?.let { shopKey to it }).toMap())
        }
    }
}
