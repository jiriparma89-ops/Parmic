package cz.parma.fit

import java.time.LocalDate

internal fun alternateDevice(last: CoachMode?) =
    if (last == CoachMode.WALK) CoachMode.BIKE else CoachMode.WALK

internal data class Mix(val cardio: Int, val strength: Int, val variant: Int) {
    val total get() = cardio + strength
    fun encode() = "$cardio:$strength:$variant"
    companion object {
        fun parse(raw: String?): Mix? {
            val parts = raw?.split(':') ?: return null
            if (parts.size != 3) return null
            val (c,s,v) = parts.map { it.toIntOrNull() ?: return null }
            return if (c in 8..40 && (s in 4..12 step 2 || s in 14..20 step 2 && c == 40) && v in 0..1) Mix(c,s,v) else null
        }
    }
}

internal fun mixedPlan(start: String, mode: CoachMode, mix: Mix, easy: Boolean, note: String): GuidedPlan {
    val cardio = if (mode == CoachMode.BIKE) "Spinning" else "Pás"
    val variant = if (mix.variant == 0) "A" else "B"
    return GuidedPlan("$start • $cardio ${mix.cardio} min + kalistenika $variant ${mix.strength} min",
        mixedSteps(mode,mix.cardio,mix.strength,mix.variant,easy), note, mode, mix, easy = easy)
}

// Advance at most one two-minute step after two confirmed sessions at this level.
// Never use projected days, a timer alone or two copies of a watch workout as evidence.
internal fun nextMix(day: LocalDate, shift: String, base: Int, completed: List<Completion>,
    history: CoachHistory?, reduced: Boolean, read: (String) -> String?): Mix {
    val recent = completed.filter { it.mix != null && it.day >= day.minusDays(14) }
    fun poor(c: Completion) = c.rating == Effort.HARD ||
        read("response.${c.day.plusDays(1)}.knee") == "PAIN" ||
        read("response.${c.day.plusDays(1)}") in setOf("TIRED","LOW") ||
        history?.sleep?.get(c.day.plusDays(1))?.let { it < 420 } == true
    val previous = recent.firstOrNull()
    val next = 1 - (previous?.mix?.variant ?: 1)
    val adverse = recent.filter(::poor)
    val variant = if (adverse.count { it.mix?.variant == next } >= 2 &&
        adverse.none { it.mix?.variant != next }) 1-next else next
    val initial = base.coerceIn(8,12) + 4
    val last = previous?.minutes ?: initial
    val familiar = recent.take(2).size == 2 && recent.take(2).all {
        it.minutes >= last && !poor(it) &&
            (it.rating != null || history?.sleep?.get(it.day.plusDays(1))?.let { m -> m >= 420 } == true)
    }
    val normal = when {
        previous == null -> initial
        poor(previous) || reduced -> last - 2
        previous.day < day.minusDays(7) -> minOf(initial,last)
        familiar && shift in setOf("D","V") -> last + 2
        else -> last
    }
    val limit = when (shift) {
        "R","R2" -> 12
        "SD" -> 24
        else -> 52
    }
    val legacy = completed.firstOrNull()?.takeIf { it.mix == null && it.day >= day.minusDays(7) }
    val total = minOf(normal,limit, legacy?.let { it.minutes + 2 } ?: 52).coerceIn(12,52)
    val strength = when {
        total >= 50 -> 12
        total >= 40 -> 10
        total >= 32 -> 8
        total >= 22 -> 6
        else -> 4
    }
    // A longer first cardio session from Garmin does not qualify as strength practice.
    val strengthLimit = previous?.mix?.let { it.strength + if (total > last) 2 else 0 } ?: 12
    val work = minOf(strength,strengthLimit)
    return Mix(total-work,work,variant)
}

// Gross MET estimate for the whole hour including rests. Never credited as measured energy.
internal fun GuidedPlan.energyEstimate(kg: Double?): String {
    val low = if (easy) 2.5 else 3.0
    val high = if (easy) 3.5 else 4.5
    val energy = if (kg == null) "$low–$high kcal/kg" else
        "${(kg*low).toInt()}–${(kg*high).toInt()} kcal při $kg kg"
    return "Hrubý odhad za hodinu včetně pauz • $energy. Skutečný výdej se může lišit."
}
