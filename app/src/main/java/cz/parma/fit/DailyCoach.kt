package cz.parma.fit

import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal data class CoachActivity(val readAt: LocalTime, val hasActivity: Boolean,
    val sleep: CoachSleep? = null,
    val latestPulse: List<WorkoutPulse> = emptyList(),
    val latestLabel: String? = null,
    val walking: Boolean = false,
    val singleCompletedMinutes: Long? = null
)

internal fun dailyAdvice(
    now: LocalTime, shift: String, previous: String, goal: GoalKind?,
    activity: CoachActivity?, skipped: Boolean, manual: Boolean,
    recovery: CoachRecovery = CoachRecovery(),
    manualSummary: String? = null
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
    if (previous == "N" || previous == "N2") return rest("Po noční dej přednost spánku.")
    if (shift == "N" || shift == "N2") return rest("Dnes máš noční 18–06. Šetři síly.")
    val walked = activity?.hasActivity == true
    if (walked && activity != null) {
        // Only a single brief, completed walk can leave a reduced session.
        // Overlaps, ongoing exercise, unknown duration or missing pulse stay on the rest path.
        if (!activity.walking || (activity.singleCompletedMinutes ?: 0L) !in 1L..9L)
            return rest("Po dnešní aktivitě další trénink nepřidávám.")
        val target = recovery.target ?: return rest("Pro srovnání po chůzi chybí vlastní tepové rozmezí.")
        if (activity.latestPulse.distinctBy { it.time }.size < 2)
            return rest("Pro srovnání po chůzi chybí dost vzorků tepu.")
        if (activity.latestPulse.any { it.bpm > target.last })
            return rest("Při chůzi byl naměřen tep nad vlastní horní hranicí. Dnes už zátěž nepřidávám.")
        if (sleep == null || sleep.upperMinutes < 420 || previous.isBlank() || manual)
            return rest("Po chůzi už další cvičení nepřidávám.")
    }
    // A short recorded interval is a reason for caution. A longer one never proves readiness.
    if (sleep != null && sleep.upperMinutes < 360) return rest("Krátký záznam spánku pod 6 h. Údaje mohou být neúplné.")
    if (manual && recovery.mode == CoachMode.AUTO && !recovery.shorter)
        return "Dnešní trénink • vlastní plán • ${manualSummary ?: "viz deník"}. Při únavě nebo bolesti odpočívej.\n$source\n$sleepText"
    val chosen = recovery.mode != CoachMode.AUTO
    val todayShift = if (shift == "R2") "R" else shift
    val earliest = when (todayShift) {
        "R" -> LocalTime.of(19, 0)
        "SD" -> LocalTime.of(15, 0)
        "V", "D" -> LocalTime.of(10, 0)
        else -> if (chosen) null else return rest("Chybí dnešní směna. Doplň ji v kalendáři.")
    }
    if (activity == null && !chosen) return rest("Pro kontrolu zátěže otevři dnešek a obnov údaje.")
    if (now >= LocalTime.of(20, 0)) return rest("Je večer. Zátěž nemusíš dohánět.")
    val reason = when (todayShift) {
        "R" -> "ranní do 18 h"
        "SD" -> "krátká směna do 14 h"
        "D", "V" -> "den bez směny"
        else -> "směna chybí"
    }
    val start = when {
        earliest == null || activity == null -> "ruční volba • čas zvol podle směny a skutečné zátěže"
        now > earliest -> "teď"
        else -> earliest.format(clock)
    }
    val mode = when {
        chosen -> recovery.mode
        todayShift == "R" -> CoachMode.STRENGTH
        shift == "SD" -> CoachMode.BIKE
        else -> CoachMode.WALK
    }
    val reduce = when {
        earliest == null || activity == null -> "chybí podklady"
        walked -> "po krátké chůzi"
        recovery.shorter -> "na tvé přání"
        sleep != null && sleep.upperMinutes < 420 -> "záznam spánku pod 7 h"
        todayShift == "R" -> "po dlouhé směně"
        else -> null
    }
    val mainMinutes = when {
        reduce != null -> 2
        goal == GoalKind.FITNESS && shift in setOf("D", "V") -> 6
        else -> 4
    }
    val goalText = goal?.label ?: "bez cíle"
    val caution = if (previous.isBlank()) "Včerejší směna chybí. Po noční odpočívej. " else ""
    val intensity = recovery.target?.takeIf { mode == CoachMode.WALK }?.let {
        "Vlastní rozmezí pro chůzi ${it.first}–${it.last} tep/min. Bez živého měření. Tep nedoháněj."
    } ?: "Bez cílového tepu. Měl bys zvládat celé věty."
    val pace = if (reduce != null || sleep == null) "velmi lehce" else "lehce"
    val adjustment = reduce?.let { " • zkráceno $it" }.orEmpty()
    val note = if (manual) "Návrh místo plánu v deníku, ne navíc. " else ""
    return "Dnešní trénink • $start • ${mode.title} ${mainMinutes + 6} min\n" +
        "3 min pozvolné zahřátí, $mainMinutes min $pace ${mode.movement}, 3 min zklidnění.\n" +
        "${note}Proč: $reason • $goalText$adjustment. $source$feedback\n" +
        "$sleepText\n$intensity ${caution}Při nevyspání, únavě nebo bolesti kolene vynech."
}
