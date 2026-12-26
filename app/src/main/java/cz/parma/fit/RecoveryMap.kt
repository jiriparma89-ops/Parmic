package cz.parma.fit

import java.time.LocalDate
import java.time.format.DateTimeFormatter

// Count confirmed guided sessions only. Never add Health Connect minutes or estimates.
// An older Preview only kept one confirmation per day. Use that as a fallback,
// never as a second confirmation on a day covered by individual snapshots.
internal fun recoveryMap(day: LocalDate, history: CoachHistory?, diary: Map<String,*>,
    guided: Map<String,*>): String {
    data class Row(val day: LocalDate, val minutes: Int, val focus: Int?, val ids: List<String>)
    val start = day.minusDays(27)
    val sessions = guided.entries.mapNotNull { (key,value) ->
        if (!key.startsWith("session.")) return@mapNotNull null
        val id = key.removePrefix("session.").toLongOrNull() ?: return@mapNotNull null
        val session = GuidedSession.decode(value as? String ?: return@mapNotNull null) ?: return@mapNotNull null
        if (session.startedAt != id || session.day !in start..day ||
            session.skippedIndices.isNotEmpty() || session.plan.mode == null) return@mapNotNull null
        id to Row(session.day,session.plan.totalSeconds / 60,session.plan.focus,
            session.plan.steps.mapNotNull { it.moveId }.distinct())
    }.distinctBy { it.first }.map { it.second }
    val legacy = recentCompletions(day.plusDays(1)) { guided[it] as? String }
        .filter { old -> sessions.none { it.day == old.day } }
        .map { old -> Row(old.day,old.minutes, (guided["focus.${old.day}"] as? String)?.toIntOrNull(),
            (guided["moves.${old.day}"] as? String).orEmpty().split(',').distinct()) }
    val rows = (sessions + legacy).groupBy { it.day }.toSortedMap(reverseOrder())
    val fmt = DateTimeFormatter.ofPattern("d. M.")
    val names = moves.associate { it.id to it.name }
    fun duration(min: Long) = "${min / 60} h ${min % 60} min"
    return buildString {
        appendLine("Potvrzené tréninky Parmicu • bez přičítání hodinek")
        for (window in listOf(7,28)) {
            val period = rows.filterKeys { it >= day.minusDays(window-1L) }
            val total = period.values.flatten().sumOf { it.minutes.toLong() }
            appendLine("$window dní • " + if (period.isEmpty()) "bez potvrzení"
                else "aktivní dny ${period.size} • ${duration(total)}")
        }
        if (rows.isEmpty()) {
            append("Po potvrzení dokončeného tréninku tu uvidíš i údaje z následujícího dne.")
            return@buildString
        }
        appendLine()
        appendLine("REAKCE DALŠÍ DEN")
        appendLine("Spánek z Health Connect je horní odhad. Potíže vycházejí z tvých hlášení. Souvislost není důkaz příčiny.")
        for ((date,entries) in rows) {
            val next = date.plusDays(1)
            appendLine()
            val one = entries.singleOrNull()
            val title = one?.focus?.let { focusLabels.getOrNull(it) }
                ?: if (one == null) "počet tréninků ${entries.size} • společná reakce" else "trénink"
            appendLine("${date.format(fmt)} • $title • ${entries.sumOf { it.minutes.toLong() }} min")
            one?.ids?.mapNotNull { names[it] }?.takeIf { it.isNotEmpty() }?.let {
                appendLine(it.joinToString(", "))
            }
            if (next > day) {
                appendLine("Čekám na další den.")
                continue
            }
            val sleep = history?.sleep?.get(next)
            appendLine("Spánek • " + if (sleep == null) "chybí měření" else
                "nejvýše ${duration(sleep)}" + if (sleep < 420) " • pod 7 h" else "")
            val report = diary["response.$next"]
            val signals = listOfNotNull(
                "málo energie".takeIf { report == "LOW" || diary["response.$next.energy"] == "LOW" },
                "únava".takeIf { report == "TIRED" },
                "bolest kolene".takeIf { diary["response.$next.knee"] == "PAIN" }
            )
            appendLine("Hlášení • " + if (signals.isEmpty()) "bez záznamu" else signals.joinToString(", "))
        }
    }.trimEnd()
}
