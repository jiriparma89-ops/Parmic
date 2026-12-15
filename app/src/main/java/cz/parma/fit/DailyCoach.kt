package cz.parma.fit

import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal data class CoachActivity(val readAt: LocalTime, val hasActivity: Boolean)

internal fun dailyAdvice(
    now: LocalTime, shift: String, previous: String, goal: GoalKind?,
    activity: CoachActivity?, skipped: Boolean, manual: Boolean
): String {
    val clock = DateTimeFormatter.ofPattern("HH:mm")
    val source = activity?.let {
        "Health Connect v ${it.readAt.format(clock)} • " +
            if (it.hasActivity) "aktivita zaznamenána" else "zatím bez záznamu"
    } ?: "Dnešní aktivity nejsou ověřené."
    fun rest(reason: String) = "Regenerační den • $reason\n$source"
    if (skipped) return rest("Dnes sis zvolil odpočinek. Uložené plány zůstávají.")
    if (previous == "N") return rest("Po noční dej přednost spánku.")
    if (shift == "N") return rest("Dnes máš noční 18–06. Šetři síly.")
    if (activity?.hasActivity == true) return rest("Po dnešní aktivitě další trénink nepřidávám.")
    if (manual) return "Dnešní trénink • vlastní plán v tréninkovém deníku. Při únavě nebo bolesti odpočívej.\n$source"
    val earliest = when (shift) {
        "R" -> LocalTime.of(19, 0)
        "SD" -> LocalTime.of(15, 0)
        "V", "D" -> LocalTime.of(10, 0)
        else -> return rest("Chybí dnešní směna. Doplň ji v kalendáři.")
    }
    if (activity == null) return rest("Pro kontrolu zátěže otevři dnešek a obnov údaje.")
    if (now >= LocalTime.of(20, 0)) return rest("Je večer. Zátěž nemusíš dohánět.")
    val reason = when (shift) {
        "R" -> "ranní do 18 h"
        "SD" -> "krátká směna do 14 h"
        else -> "den bez směny"
    }
    val start = if (now > earliest) "teď" else earliest.format(clock)
    val mainMinutes = if (goal == GoalKind.FITNESS && shift in setOf("D", "V")) 6 else 4
    val goalText = goal?.label ?: "bez cíle"
    val caution = if (previous.isBlank()) "Včerejší směna chybí. Po noční odpočívej. " else ""
    return "Dnešní trénink • $start • chůze po rovině ${mainMinutes + 6} min\n" +
        "3 min pomalu, $mainMinutes min lehce v tempu na rozhovor, 3 min zvolna.\n" +
        "Proč: $reason • $goalText. $source.\n" +
        "Spánek a tep nezohledňuji. ${caution}Při nevyspání, únavě nebo bolesti kolene vynech."
}
