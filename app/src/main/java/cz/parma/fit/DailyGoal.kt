package cz.parma.fit

import java.time.LocalDate
import kotlin.math.roundToInt

internal enum class GoalKind(val label: String) {
    MAINTAIN("Udržovat hmotnost"), LOSE("Zhubnout"), GAIN("Přibrat"),
    FITNESS("Zlepšit kondici"), REGULARITY("Pravidelný pohyb")
}

internal data class DailyGoal(val kind: GoalKind, val kcal: Int?) {
    fun encode() = kind.name + ":" + (kcal ?: "")

    companion object {
        const val PREFIX = "dailyGoal."
        const val PAUSED = "paused"

        // Each change takes effect on its local calendar day. A pause also ends the previous goal.
        fun on(day: LocalDate, settings: Map<String, *>): DailyGoal? {
            profileOn(day,settings)?.let { p ->
                return energyPlan(day,settings)?.let { DailyGoal(p.kind,it.kcal) }
            }
            val change = settings.keys.asSequence().filter { it.startsWith(PREFIX) }
                .mapNotNull { runCatching { LocalDate.parse(it.removePrefix(PREFIX)) }.getOrNull() }
                .filter { it <= day }.maxOrNull() ?: return null
            val raw = settings[PREFIX + change] as? String ?: return null
            if (raw == PAUSED || ':' !in raw) return null
            val kind = GoalKind.entries.find { it.name == raw.substringBefore(':') } ?: return null
            val amount = raw.substringAfter(':')
            val kcal = if (amount.isBlank()) null else parseBudget(amount) ?: return null
            return DailyGoal(kind, kcal)
        }
    }
}

internal fun parseBudget(text: String) = text.trim().toIntOrNull()?.takeIf { it in 1..99999 }

internal fun mealNumber(text: String) = text.trim().replace(',', '.').toDoubleOrNull()
    ?.takeIf { it.isFinite() && it >= 0 && it <= Int.MAX_VALUE }

internal fun DailyGoal.summaryForDay(intake: List<Double?>): String {
    val target = kcal ?: return kind.label + " • bez kalorického cíle"
    val title = "${kind.label} • cíl $target kcal"
    if (intake.isEmpty()) return "$title\nZatím žádná zapsaná jídla."
    val logged = diaryTotal(intake) ?: return "$title\nChybí údaje o příjmu. Zůstatek nelze určit."
    val balance = when {
        logged > target -> "nad cílem o ${logged - target} kcal"
        logged < target -> "zbývá ${target - logged} kcal"
        else -> "cíl naplněn"
    }
    return "$title\nZapsáno $logged kcal • $balance"
}

// Round only once, after validating all records for the selected period.
internal fun diaryTotal(values: List<Double?>): Int? {
    var total = 0.0
    for (value in values) {
        if (value == null || !value.isFinite() || value < 0) return null
        total += value
        if (total > Int.MAX_VALUE) return null
    }
    return total.roundToInt()
}
