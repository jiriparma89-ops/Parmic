package cz.parma.fit

import java.time.LocalDate

internal data class Mix(val cardio: Int, val strength: Int, val variant: Int) {
    val total get() = cardio + strength
    fun encode() = "$cardio:$strength:$variant"
    companion object {
        fun parse(raw: String?): Mix? {
            val parts = raw?.split(':') ?: return null
            if (parts.size != 3) return null
            val (c,s,v) = parts.map { it.toIntOrNull() ?: return null }
            return if (c in 8..48 && (s in 4..12 step 2 || c == 40 && s in 14..20 step 2) && v in 0..1) Mix(c,s,v) else null
        }
    }
}

internal fun mixedPlan(start: String, mode: CoachMode, mix: Mix, easy: Boolean, note: String): GuidedPlan {
    val cardio = if (mode == CoachMode.BIKE) "Spinning" else "Pás"
    val variant = if (mix.variant == 0) "A" else "B"
    val time = if (mix.total == 60) "$start • 60 min" else start
    return GuidedPlan("$time • $cardio ${mix.cardio} min + kalistenika $variant ${mix.strength} min",
        mixedSteps(mode,mix.cardio,mix.strength,mix.variant,easy), note, mode, mix, easy = easy)
}

// A declared combined duration is a starting point, never evidence of a completed session.
// Keep previous 48 + 12 snapshots readable. New hours include the warm-up in 40 minutes.
internal fun capacityMix(minutes: Int, shift: String, variant: Int, strengthLimit: Int = 12): Mix {
    if (minutes >= 60 && shift in setOf("V","D","R","R2","SD") && strengthLimit >= 12) return Mix(40,20,variant)
    val total = minOf(minutes, when (shift) {
        "R", "R2" -> 12
        "SD" -> 24
        "V", "D" -> 60
        else -> 12
    }).coerceAtLeast(12)
    val strength = minOf(strengthLimit, when {
        total >= 50 -> 12
        total >= 40 -> 10
        total >= 32 -> 8
        total >= 22 -> 6
        else -> 4
    })
    return Mix(minOf(48,total-strength),strength,variant)
}

// A former short preset is evidence of load, not a new test of maximum capacity.
// Require an independently confirmed hour. An unrated timer alone never unlocks it.
internal fun knownHourAfterPreset(day:LocalDate, capacity:Int?, completed:List<Completion>,
    history:CoachHistory?, read:(String)->String?):Boolean {
    if (capacity!=60 || (completed.firstOrNull()?.minutes ?: 0) !in 8..16) return false
    return completed.filter { it.day >= day.minusDays(7) }.none { c ->
        val next=c.day.plusDays(1)
        c.rating==Effort.HARD || read("response.$next.knee")=="PAIN" ||
            read("response.$next") in setOf("TIRED","LOW") || read("response.$next.energy")=="LOW" ||
            history?.sleep?.get(next)?.let { it < 420 } == true
    }
}

// Advance at most one two-minute step after two confirmed sessions at this level.
// Never use projected days, a timer alone or two copies of a watch workout as evidence.
internal fun nextMix(day: LocalDate, shift: String, base: Int, completed: List<Completion>,
    history: CoachHistory?, reduced: Boolean, capacity: Int?, read: (String) -> String?, mode:CoachMode): Mix {
    val recent = completed.filter { it.mix != null && it.day >= day.minusDays(14) }
    fun poor(c: Completion) = c.rating == Effort.HARD ||
        read("response.${c.day.plusDays(1)}.knee") == "PAIN" ||
        read("response.${c.day.plusDays(1)}") in setOf("TIRED","LOW") ||
        read("response.${c.day.plusDays(1)}.energy")=="LOW" ||
        history?.sleep?.get(c.day.plusDays(1))?.let { it < 420 } == true
    val previous = recent.firstOrNull()
    val next = 1 - (previous?.mix?.variant ?: 1)
    val adverse = recent.filter(::poor)
    val variant = if (adverse.count { it.mix?.variant == next } >= 2 &&
        adverse.none { it.mix?.variant != next }) 1-next else next
    val initial = base.coerceIn(8,12) + 4
    if (completed.isEmpty() && !reduced && capacity != null && capacity >= 12)
        return capacityMix(capacity,shift,variant)
    val last = previous?.minutes ?: initial
    val familiar = recent.take(2).size == 2 && recent.take(2).all {
        it.minutes >= last && !poor(it) &&
            (it.rating != null || history?.sleep?.get(it.day.plusDays(1))?.let { m -> m >= 420 } == true)
    }
    val hold = previous?.mix?.let { repeatedMild(day,mode,it,read) } == true
    val normal = when {
        previous == null -> initial
        poor(previous) || reduced -> last - 2
        previous.day < day.minusDays(7) -> minOf(initial,last)
        familiar && !hold && shift in setOf("D","V") -> last + 2
        else -> last
    }
    val legacy = completed.firstOrNull()?.takeIf { it.mix == null && it.day >= day.minusDays(7) }
    val ceiling = capacity?.takeIf { it >= 12 } ?: if (previous?.mix?.total == 60) 60 else 52
    val total = minOf(normal,ceiling,legacy?.let { it.minutes + 2 } ?: ceiling)
    if (hold && previous?.mix != null && previous.minutes == total &&
        (shift in setOf("V","D") || total==60 && shift in setOf("R","R2","SD")))
        return previous.mix.copy(variant=variant)
    // A longer first cardio session from Garmin does not qualify as strength practice.
    val strengthLimit = previous?.mix?.let { it.strength + if (total > last) 2 else 0 } ?: 12
    return capacityMix(total,shift,variant,strengthLimit)
}
// Gross MET estimate for the whole hour including rests. Never credited as measured energy.
internal fun GuidedPlan.energyEstimate(kg: Double?): String {
    val low = if (easy) 2.5 else 3.0
    val high = if (easy) 3.5 else 4.5
    val energy = if (kg == null) "$low–$high kcal/kg" else
        "${(kg*low).toInt()}–${(kg*high).toInt()} kcal při $kg kg"
    return "Hrubý odhad za hodinu včetně pauz • $energy. Skutečný výdej se může lišit."
}

internal fun alternateDevice(last: CoachMode?) =
    if (last == CoachMode.WALK) CoachMode.BIKE else CoachMode.WALK

internal fun readyForTempo(day: LocalDate, completed: List<Completion>) =
    completed.take(2).count { it.minutes >= 60 && it.day >= day.minusDays(14) &&
        it.rating in setOf(Effort.RIGHT,Effort.EASY) } == 2
