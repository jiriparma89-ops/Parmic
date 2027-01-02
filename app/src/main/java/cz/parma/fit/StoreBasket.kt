package cz.parma.fit

internal const val shopKey = "grocery.store"
internal val stores by lazy {
    offers.values.flatten().map { it.source }.distinct().filter { it!="Grizly" }.sorted()
}
internal fun Map<String,*>.shop()=(get(shopKey) as? String)?.takeIf { it in stores }

internal data class Quote(val store:String, val packs:Map<PantryItem,Shelf>, val missing:Set<PantryItem>, val subtotal:Double) {
    val total get()=subtotal.takeIf { missing.isEmpty() }
    fun label()=if(missing.isEmpty()) "$store • ≈ ${money(subtotal)}"
        else "$store • chybí ${missing.size} cen • pouze část ≈ ${money(subtotal)}"
}

// Compare the same needs at every store. Private prices cannot attest that a
// product is available at any particular retailer. They stay in the user's plan.
internal fun quotes(need:Map<PantryItem,Int>):List<Quote> {
    val required=need.filterValues { it>0 }
    if(required.isEmpty()) return emptyList()
    return stores.map { name ->
        val packs=required.mapNotNull { (food,g) ->
            offers[food].orEmpty().filter { it.source==name }.minByOrNull { it.pack.count(g)*it.czk }?.let { food to it }
        }.toMap()
        Quote(name,packs,required.keys-packs.keys,packs.entries.sumOf { (item,ref) ->
            ref.pack.count(required.getValue(item))*ref.czk
        })
    }.sortedWith(compareBy<Quote> { it.missing.size }.thenBy { it.subtotal })
}

internal fun WeekPlan.shopReport(goals:Map<String,*>):String=buildString {
    appendLine("Stejné množství po odečtu zásob a přebytků z předchozích týdnů aktuálního plánu. Porovnávám katalogové ceny bez osobních cen, dopravy a minima objednávky. Ověř dostupnost, etikety a stopy alergenů.")
    pricedWeeks(baskets(),goals).forEachIndexed { index,need ->
        appendLine("\n${index+1}. týden • ${days.drop(index*7).take(7).size} dní")
        val rows=quotes(need)
        val best=rows.firstOrNull { it.total!=null }
        if(rows.isEmpty()) appendLine("Není co dokoupit.")
        else if(best==null) appendLine("Úplná cena zatím není známá v žádném obchodě.")
        else {
            appendLine("Nejlevnější kompletní nákup • ${best.label()}")
            for((food,ref) in best.packs) {
                val n=ref.pack.count(need.getValue(food))
                appendLine("${food.label} • $n × ${ref.retail} • ${money(n*ref.czk)}")
            }
        }
        for(row in rows) if(row!=best) {
            appendLine(row.label())
            if(row.missing.isNotEmpty()) appendLine("Bez ceny • "+row.missing.joinToString { it.label })
        }
    }
}
