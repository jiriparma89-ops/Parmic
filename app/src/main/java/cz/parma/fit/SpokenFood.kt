package cz.parma.fit

import java.text.Normalizer
import java.util.Locale

// Grams are editable starting suggestions only. All nutrients come from the same
// reference ingredients and calculation used by the local photo review.
private fun PantryItem.startGrams() = when (this) {
    PantryItem.OIL -> 10
    PantryItem.SEEDS -> 20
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

internal data class DictatedPart(val label: String, val size: Int, val unit: String, val kcal: Double,
    val protein: Double?, val source: String, val suggested: Boolean) {
    val name get() = "$label $size $unit"
    val line get() = "$name" + (if (suggested) " (návrh)" else "") +
        " • ${decimal(kcal)} kcal • " + (protein?.let { "${decimal(it)} g bílkovin" } ?: "bílkoviny neznámé") + " • $source"
}

private fun decimal(value: Double) = java.math.BigDecimal.valueOf(value)
    .setScale(2,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

internal fun List<DictatedPart>.combined() = FoodPortion(joinToString(", ",postfix = " (odhad)") { it.name },
    decimal(sumOf { it.kcal }), if (any { it.protein == null }) null else decimal(sumOf { requireNotNull(it.protein) }))

private fun plain(raw: String) = Normalizer.normalize(raw.lowercase(Locale.ROOT),Normalizer.Form.NFD)
    .replace(Regex("""\p{M}+"""), "").trim().removeSuffix(".").replace(Regex("""\s+"""), " ")

// Reuse only a known amount from the diary and only if all matching rows agree.
// A historical serving is never treated as a verified per-100 g value.
private val productLabel = Regex("""(.+) • ([1-9][0-9]{0,3}) (g|ml) \(Open Food Facts\)""")
private fun diaryParts(raw: String?): List<DictatedPart> = runCatching {
    val rows = org.json.JSONArray(raw ?: "[]")
    (0 until rows.length()).mapNotNull { i ->
        val row = rows.optJSONObject(i) ?: return@mapNotNull null
        val name = row.opt("name") as? String ?: return@mapNotNull null
        val off = productLabel.matchEntire(name)?.groupValues
        val size = off?.get(2)?.toInt() ?: row.optString("portionGrams").toDoubleOrNull()
            ?.takeIf { it in 1.0..5000.0 && it == it.toInt().toDouble() }?.toInt() ?: return@mapNotNull null
        val kcal = mealNumber(row.optString("kcal"))?.takeIf { it <= size*10 } ?: return@mapNotNull null
        val protein = mealNumber(row.optString("protein"))?.takeIf { !row.optBoolean("proteinMissing") && it <= size }
        DictatedPart(off?.get(1) ?: name,size,off?.get(3) ?: "g",kcal,protein,"z deníku • ověř podle obalu",true)
    }.distinct()
}.getOrDefault(emptyList())

private fun matchPart(part: String, saved: List<DictatedPart>): DictatedPart? {
    val front = massFirst.matchEntire(part)?.groupValues
    val back = massLast.matchEntire(part)?.groupValues
    val name = front?.get(2) ?: back?.get(1) ?: part
    val requested = (front?.get(1) ?: back?.get(2))?.toInt()
    if (requested != null && requested > 5000) return null
    val recipe = Dinner.entries.singleOrNull { plain(it.label) == name }
    if (recipe != null) {
        val standard = recipe.grams.values.sum()
        val size = requested ?: standard
        fun nutrient(value: (PantryItem) -> Double) =
            recipe.grams.entries.sumOf { (item,g) -> value(item) * g / 100 } * size / standard
        return DictatedPart(recipe.label,size,"g",nutrient { it.energy.toDouble() },nutrient { it.protein },
            "recept Parmic • USDA, hmotnost surovin bez přidané vody",requested == null)
    }
    val item = spokenIngredient(name) ?: PantryItem.entries.singleOrNull { plain(it.label) == name }
    if (item != null) {
        val size = requested ?: item.startGrams()
        return DictatedPart(item.label,size,"g",item.energy*size/100.0,item.protein*size/100,
            "USDA SR Legacy",requested == null)
    }
    return saved.singleOrNull { plain(it.label) == name &&
        (requested == null || it.size == requested && it.unit == "g") }?.copy(suggested = requested == null)
}

// Prefer the longest full name. "a" also occurs inside recipe names.
// Do not accept partial or duplicate matches. One joined draft, one diary write.
internal fun dictatedParts(raw: String, foods: String? = null): List<DictatedPart>? {
    if (raw.length !in 1..220) return null
    val saved = diaryParts(foods)
    val chunks = plain(raw).split(Regex("""[,;]\s*"""))
    if (chunks.size !in 1..8) return null
    val result = mutableListOf<DictatedPart>()
    for (chunk in chunks) {
        val words = chunk.split(" a ")
        if (words.size !in 1..16 || words.any { it.isBlank() }) return null
        var start = 0
        while (start < words.size) {
            var end = words.size
            var next: DictatedPart? = null
            while (end > start) {
                next = matchPart(words.subList(start,end).joinToString(" a "),saved)
                if (next != null) break
                end--
            }
            val item = next ?: return null
            if (result.size >= 8 || result.any { it.label == item.label }) return null
            result.add(item)
            start = end
        }
    }
    return result
}

internal fun spokenEan(raw: String): String? =
    plain(raw).removePrefix("ean ").replace(" ","").takeIf { validEan(it) }
