package cz.parma.fit

import java.text.Normalizer

// Match entire terms only. An unrecognised ingredient or condition must not silently pass.
private fun term(value:String)=Normalizer.normalize(value.trim().lowercase(),Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"),"").replace(Regex("\\s+")," ")

private val ingredients=buildMap<String,Set<PantryItem>> {
    fun names(item:PantryItem,vararg terms:String){
        (terms.toList()+item.label).forEach { put(term(it),setOf(item)) }
    }
    names(PantryItem.CHICKEN,"kuře","kuřecí","kuřecí maso")
    names(PantryItem.OIL,"olej")
    names(PantryItem.COTTAGE,"cottage")
    names(PantryItem.SEEDS,"semínka","slunečnice","slunečnicová semínka")
    names(PantryItem.RICE,"rýže","rýži")
    names(PantryItem.CHICKPEAS,"cizrna","cizrnu")
    names(PantryItem.TOMATO,"rajče","rajčata","rajčatům")
    names(PantryItem.POTATO,"brambor","brambory")
    names(PantryItem.CUCUMBER,"okurka","okurky","okurku")
    names(PantryItem.YOGURT,"jogurt","laktóza","laktózu","mléko","mléčné výrobky","intolerance laktózy","mléčná bílkovina")
    names(PantryItem.OATS,"oves","ovesné vločky","vločky")
    names(PantryItem.BANANA,"banán","banány")
    names(PantryItem.APPLE,"jablko","jablka")
    names(PantryItem.EGG,"vejce","vajíčko","vajíčka","vaječný bílek")
    names(PantryItem.RYE,"žito","žitný chléb","chléb","chleba")
    for(word in listOf("lepek","celiakie","gluten","pšenice")) put(term(word),setOf(PantryItem.RYE,PantryItem.OATS))
    put("lusteniny",setOf(PantryItem.LENTILS,PantryItem.CHICKPEAS))
    names(PantryItem.LENTILS,"čočka","čočku")
}

internal data class Restrictions(val items:Set<PantryItem>,val unknown:List<String>) {
    val blocked get()=if(unknown.isEmpty()) items else PantryItem.entries.toSet()
    fun notice()=when {
        unknown.isNotEmpty() -> "Neověřené omezení • "+unknown.joinToString()+". Návrhy a nákup jsou zastavené."
        items.isNotEmpty() -> "Vynechám • "+items.joinToString { it.label }+". Ověř složení a stopy na obalu."
        else -> "Zkontroluj složení výrobků i možné stopy alergenů."
    }
}

internal fun restrictions(text:String):Restrictions {
    val blocked=mutableSetOf<PantryItem>()
    val unknown=mutableListOf<String>()
    for(value in text.split(',', ';','\n').map { it.trim() }.filter { it.isNotEmpty() }) {
        val key=term(value).removePrefix("alergie na ").removePrefix("bez ")
        val mapped=ingredients[key]
        if(mapped==null) unknown.add(value) else blocked.addAll(mapped)
    }
    return Restrictions(blocked,unknown)
}

internal val extraFoods = setOf(PantryItem.CHICKEN, PantryItem.OIL, PantryItem.COTTAGE, PantryItem.SEEDS)

internal val CoreProfile.blocked: Set<PantryItem> get() {
    val medical = excluded + restrictions(customRestrictions).blocked
    val dairy = if (PantryItem.YOGURT in medical) setOf(PantryItem.COTTAGE) else emptySet()
    return medical + dairy + dislikes + (extraFoods - enabledExtras)
}

internal val CoreProfile.canReuseDiary get() =
    excluded.isEmpty() && dislikes.isEmpty() && restrictions(customRestrictions).blocked.isEmpty()
