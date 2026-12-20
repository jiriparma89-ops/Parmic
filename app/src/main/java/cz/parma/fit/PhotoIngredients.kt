package cz.parma.fit

import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

private val terms = mapOf(
    "RICE" to setOf("ryze", "ryzi", "rice"),
    "CHICKPEAS" to setOf("cizrna", "cizrny", "cizrnu", "chickpea", "chickpeas"),
    "TOMATO" to setOf("rajce", "rajcata", "rajcat", "tomato", "tomatoes"),
    "POTATO" to setOf("brambor", "brambory", "brambora", "potato", "potatoes"),
    "CUCUMBER" to setOf("okurka", "okurky", "cucumber", "cucumbers"),
    "YOGURT" to setOf("jogurt", "jogurtu", "yogurt", "yoghurt"),
    "OATS" to setOf("vlocky", "oatmeal", "oats"),
    "BANANA" to setOf("banan", "banany", "banana", "bananas")
)

// Text is evidence of a name only, not a portion or preparation method.
internal fun ingredientHints(text: String, labels: List<Pair<String, Float>>): Map<PantryItem, String> {
    val words = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").split(Regex("[^a-z]+")).toSet()
    return buildMap {
        for (item in PantryItem.entries) {
            val names = terms[item.name] ?: continue
            val confidence = labels.filter { (name, score) ->
                name.lowercase(Locale.ROOT) in names && score in 0.65f..1f
            }.maxOfOrNull { it.second }
            if (confidence != null) put(item, "obraz • skóre modelu ${(confidence * 100).roundToInt()} %")
            else if (names.any { it in words }) put(item, "shoda v textu • jistota neznámá")
        }
    }
}

internal class PhotoPortion(val amounts: Map<PantryItem, Int>) {
    init { require(amounts.isNotEmpty() && amounts.values.all { it in 1..5000 }) }
    val description = amounts.entries.joinToString(", ", postfix = " (odhad)") { (item, grams) ->
        "${item.label} $grams g"
    }
    private fun nutrient(value: (PantryItem) -> Double) =
        amounts.entries.sumOf { (item, grams) -> value(item) * grams / 100 }.roundToInt()
    val kcal = nutrient { it.energy.toDouble() }
    val protein = nutrient { it.protein }
    val carbs = nutrient { it.carbs }
    val fat = nutrient { it.fat }

    // Photo suggestions include breakfast recipes as well as dinners.
    // Rank complete recipes first, then by missing grams; never infer stock.
    fun recipes() = Dinner.entries.map { DinnerBatch(it) }.filter { batch ->
        batch.perPlate.keys.any { it in amounts }
    }.sortedBy { shoppingList(listOf(it), amounts).values.sum() }.take(2)
}

// Confirmation belongs to the exact draft shown, including corrections made after recognition.
internal data class PhotoMeal(
    val uri: String, val name: String, val meal: String, val kcal: Double,
    val protein: Double?, val portionGrams: Double
) {
    fun summary() = buildString {
        appendLine("$meal • $name")
        appendLine("Celá porce $portionGrams g • $kcal kcal")
        protein?.let { appendLine("Bílkoviny $it g") }
        append("Zkontroluj, že hodnoty odpovídají celé porci. Úprava hmotnosti je sama nepřepočítá.")
    }
}

internal fun photoGrams(input: String): Double? {
    val value = input.trim().replace(',', '.')
    if (!Regex("""[0-9]{1,5}(\.\d{1,3})?""").matches(value)) return null
    return value.toDoubleOrNull()?.takeIf { it > 0 }
}
