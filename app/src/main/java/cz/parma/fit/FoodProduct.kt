package cz.parma.fit

import java.math.BigDecimal
import java.math.RoundingMode

internal fun validEan(code: String): Boolean {
    if (code.length !in listOf(8, 13) || code.any { it !in '0'..'9' } || code.all { it == '0' }) return false
    return code.reversed().mapIndexed { index, c ->
        c.digitToInt() * (if (index % 2 == 0) 1 else 3)
    }.sum() % 10 == 0
}

internal data class FoodPortion(val name: String, val kcal: String, val protein: String?)

internal class FoodProduct(val name: String, val kcal: Double, val protein: Double?) {
    fun portion(input: String): FoodPortion? {
        val raw = input.trim().replace(',', '.')
        if (!Regex("""[0-9]{1,5}(\.[0-9]{1,3})?""").matches(raw)) return null
        val grams = raw.toBigDecimal()
        if (grams.signum() <= 0) return null
        fun scale(value: Double) = BigDecimal.valueOf(value).multiply(grams).movePointLeft(2)
            .setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        return FoodPortion("$name • ${grams.stripTrailingZeros().toPlainString()} g (Open Food Facts)",
            scale(kcal), protein?.let(::scale))
    }
}

internal fun foodProduct(name: String, kcal: Double?, protein: Double?): FoodProduct? {
    if (name.isBlank() || kcal == null || kcal !in 0.0..1000.0) return null
    return FoodProduct(name.trim(), kcal, protein?.takeIf { it in 0.0..100.0 })
}
