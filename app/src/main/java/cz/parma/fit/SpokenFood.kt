package cz.parma.fit

import java.text.Normalizer
import java.util.Locale

// Grams are editable starting suggestions only. All nutrients come from the same
// reference ingredients and calculation used by the local photo review.
private fun PantryItem.startGrams() = when (this) {
    PantryItem.OATS, PantryItem.EGG -> 50
    PantryItem.RYE -> 60
    PantryItem.BANANA, PantryItem.TOMATO, PantryItem.CUCUMBER -> 100
    PantryItem.POTATO -> 200
    else -> 150
}

private fun spokenIngredient(name: String): PantryItem? = when (name) {
    "banana", "banan", "bananu", "banan bez slupky" -> PantryItem.BANANA
    "jablko", "jablka", "jablek" -> PantryItem.APPLE
    "okurka", "okurky", "okurku" -> PantryItem.CUCUMBER
    "rajce", "rajcata", "rajcat" -> PantryItem.TOMATO
    "varena ryze", "varena bila ryze", "varene ryze", "varene bile ryze" -> PantryItem.RICE
    "varene brambory", "varenych brambor" -> PantryItem.POTATO
    "varena cizrna", "varene cizrny" -> PantryItem.CHICKPEAS
    "varena cocka", "varene cocky" -> PantryItem.LENTILS
    "bily plnotucny jogurt", "plnotucny bily jogurt",
    "bileho plnotucneho jogurtu", "plnotucneho bileho jogurtu" -> PantryItem.YOGURT
    "ovesne vlocky", "ovesnych vlocek" -> PantryItem.OATS
    "vejce natvrdo", "vejce na tvrdo", "vajicko natvrdo" -> PantryItem.EGG
    "zitny chleb", "zitny chleba", "zitneho chleba", "zitneho chlebu" -> PantryItem.RYE
    else -> null
}

private val massFirst = Regex("""([1-9][0-9]{0,3})\s*(?:g|gram|gramy|gramu) (.+)""")
private val massLast = Regex("""(.+) ([1-9][0-9]{0,3})\s*(?:g|gram|gramy|gramu)""")

internal data class SpokenFood(val amounts: Map<PantryItem,Int>, val suggested: Set<PantryItem>) {
    fun review() = PhotoPortion(amounts)
}

// Match every word. Unknown preparation, ml, fractions, repeats or a second
// unrecognized item must never lead to a plausible-looking partial calculation.
internal fun spokenFood(raw: String): SpokenFood? {
    if (raw.length !in 1..220) return null
    val words = Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("""\p{M}+"""), "").trim().removeSuffix(".").replace(Regex("""\s+"""), " ")
    val parts = words.split(Regex(""" a |,\s*"""))
    if (parts.size !in 1..5) return null
    val amounts = linkedMapOf<PantryItem,Int>()
    val suggested = mutableSetOf<PantryItem>()
    for (part in parts) {
        val front = massFirst.matchEntire(part)?.groupValues
        val back = massLast.matchEntire(part)?.groupValues
        val item = spokenIngredient(front?.get(2) ?: back?.get(1) ?: part) ?: return null
        if (item in amounts) return null
        val mass = front?.get(1) ?: back?.get(2)
        if (mass == null) suggested.add(item)
        amounts[item] = mass?.toInt()?.takeIf { it <= 5000 } ?: if (mass == null) item.startGrams() else return null
    }
    return SpokenFood(amounts,suggested)
}
