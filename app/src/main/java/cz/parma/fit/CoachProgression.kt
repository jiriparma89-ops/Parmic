package cz.parma.fit

import java.time.LocalDate

internal enum class Effort(val label: String) {
    EASY("Příliš lehké"), RIGHT("Akorát"), HARD("Příliš těžké")
}

internal data class Completion(val day: LocalDate, val mode: CoachMode, val minutes: Int, val rating: Effort?, val mix: Mix? = null, val recovery:Boolean = false)
internal data class Progression(val minutes: Int, val reason: String)

// Only a confirmed, complete guided session is eligible. A stopped timer, imported
// activity or a stand-alone cooldown cannot masquerade as a completed plan.
internal fun recentCompletions(day: LocalDate, read: (String) -> String?): List<Completion> =
    (1L..28L).mapNotNull { age ->
        val date = day.minusDays(age)
        val raw = read("completed.$date") ?: return@mapNotNull null
        val mode = CoachMode.entries.find { it != CoachMode.AUTO && it.name == raw.substringBefore(':') }
            ?: return@mapNotNull null
        val mix = Mix.parse(read("mix.$date"))
        val minutes = raw.substringAfter(':').toIntOrNull()?.takeIf {
            if (mix == null) it in setOf(8,10,12,14) || mode==CoachMode.STRENGTH && it in setOf(9,11)
            else it == mix.total && mode != CoachMode.STRENGTH
        }
            ?: return@mapNotNull null
        val rating = read("effort.$date")
        Completion(date, mode, minutes, Effort.entries.find { it.name == rating }, mix, read("activeRecovery.$date") == "true")
    }

// A guided session may be the watch session. Never add those totals together.
internal fun withConfirmedMinutes(history: CoachHistory?, completed: List<Completion>): CoachHistory? {
    if (completed.isEmpty()) return history
    val base = history ?: CoachHistory(emptyMap(), emptyMap())
    val minutes = base.minutes.toMutableMap()
    for (record in completed) minutes[record.day] = maxOf(minutes[record.day] ?: 0L, record.minutes.toLong())
    return base.copy(minutes = minutes)
}

internal fun progression(
    day: LocalDate, plan: GuidedPlan, completed: List<Completion>, shift: String,
    goal: GoalKind?, state: CoachRecovery
): Progression? {
    val last = completed.firstOrNull() ?: return null
    val mode = plan.mode ?: return null
    val normal = plan.totalSeconds / 60
    if (last.rating == Effort.HARD && last.day >= day.minusDays(7)) {
        return if (last.day == day.minusDays(1) && (normal <= 8 || last.minutes <= 8))
            Progression(0, "Minule bylo cvičení příliš těžké, dnes raději odpočívej.")
        else Progression(minOf(normal,10), "Minule bylo cvičení příliš těžké. Dnes jen uvolnění bez rychlých úseků.")
    }
    // A short timed circuit counts as load, not a prescription for odd-length guided sets.
    if (last.mix != null || last.minutes % 2 != 0) return null
    // Never override a light fallback, a different exercise or a manually chosen mode.
    if (normal <= 8 || state.mode != CoachMode.AUTO || mode != last.mode) return null
    val recent = last.day >= day.minusDays(7)
    if (recent && last.rating == Effort.RIGHT && last.minutes in 10..normal)
        return Progression(last.minutes, "Minulých ${last.minutes} minut bylo akorát, délku zachovávám.")
    if (recent && last.rating == Effort.EASY && shift in setOf("V","D") && goal == GoalKind.FITNESS) {
        // Going beyond the original 12-minute plan requires two easy sessions.
        val repeatEasy = completed.getOrNull(1)?.let {
            it.mode == mode && it.minutes >= 12 && it.rating == Effort.EASY && it.day >= day.minusDays(14)
        } == true
        val limit = if (repeatEasy && last.minutes >= 12) 14 else normal
        val next = minOf(last.minutes + 2, limit)
        if (next > last.minutes)
            return Progression(next, "Minule to bylo příliš lehké, přidávám dvě minuty bez zvýšení tempa.")
    }
    if (normal > last.minutes + 2)
        return Progression(last.minutes + 2, "Po posledním tréninku přidávám nejvýš dvě minuty.")
    return null
}
