package cz.parma.fit

import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode

internal fun validEan(code: String): Boolean {
    if (code.length !in listOf(8, 13) || code.any { it !in '0'..'9' } || code.all { it == '0' }) return false
    return code.reversed().mapIndexed { index, c ->
        c.digitToInt() * (if (index % 2 == 0) 1 else 3)
    }.sum() % 10 == 0
}

// OFF v2 _100g is normalized per 100 g OR 100 ml; it does not identify which.
internal enum class PortionBasis(val unit: String, val hint: String) {
    MASS("g", "Hmotnost porce (g)"),
    VOLUME("ml", "Objem porce (ml)")
}

internal data class FoodPortion(val name: String, val kcal: String, val protein: String?)

internal class FoodProduct(val name: String, val kcal: Double, val protein: Double?) {
    fun portion(input: String, basis: PortionBasis?): FoodPortion? {
        if (basis == null) return null
        val raw = input.trim().replace(',', '.')
        if (!Regex("""[0-9]{1,5}(\.[0-9]{1,3})?""").matches(raw)) return null
        val amount = raw.toBigDecimal()
        if (amount.signum() <= 0) return null
        fun scale(value: Double) = BigDecimal.valueOf(value).multiply(amount).movePointLeft(2)
            .setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        return FoodPortion("$name • ${amount.stripTrailingZeros().toPlainString()} ${basis.unit} (Open Food Facts)",
            scale(kcal), protein?.let(::scale))
    }
}

internal fun foodProduct(name: String, kcal: Double?, protein: Double?): FoodProduct? {
    if (name.isBlank() || kcal == null || kcal !in 0.0..1000.0) return null
    return FoodProduct(name.trim(), kcal, protein?.takeIf { it in 0.0..100.0 })
}

// Only a valid response for the requested product may proceed to the unit dialog.
internal fun lookupResponse(code: String, result: JSONObject): FoodProduct? {
    if (!validEan(code) || result.optInt("status", 0) != 1) return null
    val product = result.optJSONObject("product") ?: return null
    // Reject contradictory identifiers even if the outer response matches.
    val identifiers = listOf(result.opt("code"), product.opt("code"))
        .filter { it != null && it != JSONObject.NULL }
    if (identifiers.isEmpty() || identifiers.any { it !is String || it != code }) return null
    val nutrients = product.optJSONObject("nutriments") ?: return null
    val name = listOf("product_name_cs", "product_name")
        .mapNotNull { product.opt(it) as? String }.firstOrNull { it.isNotBlank() } ?: return null
    return foodProduct(name, nutrients.optDouble("energy-kcal_100g"), nutrients.optDouble("proteins_100g"))
}

internal data class FoodDraft(
    val name: String, val energy: String, val protein: String, val photo: String, val weight: String
) {
    val hasValues get() = listOf(name, energy, protein, weight).any { it.isNotBlank() }
    fun acceptsLookup(current: FoodDraft, replace: Boolean) = current == this && (!hasValues || replace)
}
