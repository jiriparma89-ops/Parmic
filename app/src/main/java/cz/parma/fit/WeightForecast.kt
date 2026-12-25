package cz.parma.fit

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

internal sealed class WeightForecast {
    object Sparse : WeightForecast()
    object InvalidTarget : WeightForecast()
    object Unstable : WeightForecast()
    object NearTarget : WeightForecast()
    object TooFar : WeightForecast()
    data class Weeks(val from: Int, val to: Int) : WeightForecast()

    fun explanation(): String = when (this) {
        InvalidTarget -> "Cílová hmotnost není platná. Oprav nastavení cíle."
        Sparse -> "Odhad není dostupný. Potřebujeme aspoň 4 vážení v každém ze 4 posledních sedmidenních období."
        Unstable -> "Týdenní průměry se nepřibližují k cíli dostatečně rovnoměrně. Odhad zatím neuvádíme."
        NearTarget -> "Poslední týdenní průměr je do 0,2 kg od cíle. Běžné kolísání může být větší."
        TooFar -> "Výhled by přesáhl půl roku. Na tak dlouho tempo neodhadujeme."
        is Weeks -> (if (from == 1 && to == 1) "Orientačně během prvního týdne" else if (from == to) "Orientačně: $from týdnů" else "Orientačně za $from–$to týdnů") +
            ", pokud bude pokračovat tempo posledních 4 týdnů. " +
            "Rozmezí vychází z nejrychlejší a nejpomalejší změny týdenních průměrů s rezervou 25 %. " +
            "Je to ilustrace možného vývoje, ne doporučení ani záruka."
    }
}

// Conservative scenarios, not a statistical confidence interval or a prescribed rate.
internal fun weightForecast(history: Map<LocalDate, Double>, today: LocalDate, targetKg: Double): WeightForecast {
    if (!targetKg.isFinite() || targetKg <= 0.0 || targetKg >= 1000.0) return WeightForecast.InvalidTarget
    val means = (0..3).map { week ->
        val sample = (0..6).mapNotNull { day -> history[today.minusDays(week * 7L + day)]?.takeIf { it.isFinite() && it > 0.0 && it < 1000.0 } }
        if (sample.size < 4) return WeightForecast.Sparse
        sample.average()
    }
    val gap = targetKg - means.first()
    if (abs(gap) <= 0.2 + 1e-9) return WeightForecast.NearTarget
    val rates = means.zipWithNext { newer, older -> if (gap > 0) newer - older else older - newer }
    val slow = rates.min()
    val fast = rates.max()
    if (slow < 0.05 || fast > slow * 2 || fast > means.first() * 0.01) return WeightForecast.Unstable
    val upper = ceil(abs(gap) / (slow * 0.75)).toInt()
    if (upper > 26) return WeightForecast.TooFar
    val lower = floor(abs(gap) / (fast * 1.25)).toInt().coerceAtLeast(1)
    return WeightForecast.Weeks(lower, upper)
}
