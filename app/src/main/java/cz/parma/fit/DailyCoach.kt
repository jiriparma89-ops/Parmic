package cz.parma.fit

import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal data class CoachActivity(val readAt: LocalTime, val hasActivity: Boolean,
    val sleep: CoachSleep? = null,
    val latestPulse: List<WorkoutPulse> = emptyList(),
    val latestLabel: String? = null,
    val walking: Boolean = false
)

internal fun dailyAdvice(
    now: LocalTime, shift: String, previous: String, goal: GoalKind?,
    activity: CoachActivity?, skipped: Boolean, manual: Boolean,
    recovery: CoachRecovery = CoachRecovery()
): String {
    val clock = DateTimeFormatter.ofPattern("HH:mm")
    val source = activity?.let {
        "Health Connect v ${it.readAt.format(clock)} • " +
            if (it.hasActivity) "aktivita zaznamenána" else "zatím bez záznamu"
    } ?: "Dnešní aktivity nejsou ověřené."
    val sleep = activity?.sleep
    val sleepText = sleep?.let {
        "Nejdelší dnešní záznam po odečtení známého bdění • nejvýše ${it.upperMinutes / 60} h ${it.upperMinutes % 60} min (${it.source})."
    } ?: "Spánek pro dnešek není ověřený."
    val feedback = activity?.latestLabel?.let { label ->
        "\n$label • " + pulseFeedback(activity.latestPulse, if (activity.walking) recovery.target else null)
    }.orEmpty()
    fun rest(reason: String) = "Regenerační den • $reason\n$source$feedback\n$sleepText"
    if (recovery.pain) return rest("Kvůli bolesti kolene vynech zátěž. Vhodný návrat prober s fyzioterapeutem.")
    if (recovery.tired) return rest("Hlásíš únavu nebo nevyspání. Dej přednost odpočinku.")
    if (skipped) return rest("Dnes sis zvolil odpočinek. Uložené plány zůstávají.")
    if (previous == "N") return rest("Po noční dej přednost spánku.")
    if (shift == "N") return rest("Dnes máš noční 18–06. Šetři síly.")
    if (activity?.hasActivity == true) return rest("Po dnešní aktivitě další trénink nepřidávám.")
    // A short recorded interval is a reason for caution. A longer one never proves readiness.
    if (sleep != null && sleep.upperMinutes < 360) return rest("Krátký záznam spánku pod 6 h. Údaje mohou být neúplné.")
    if (manual) return "Dnešní trénink • vlastní plán v tréninkovém deníku. Při únavě nebo bolesti odpočívej.\n$source\n$sleepText"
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
    val intensity = recovery.target?.let {
        "Vlastní rozmezí pro chůzi ${it.first}–${it.last} tep/min. Bez živého měření. Tep nedoháněj."
    } ?: "Bez cílového tepu. Měl bys zvládat celé věty."
    return "Dnešní trénink • $start • chůze po rovině ${mainMinutes + 6} min\n" +
        "3 min pomalu, $mainMinutes min lehce v tempu na rozhovor, 3 min zvolna.\n" +
        "Proč: $reason • $goalText. $source.\n" +
        "$sleepText\n$intensity ${caution}Při nevyspání, únavě nebo bolesti kolene vynech."
}
