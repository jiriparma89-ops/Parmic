package cz.parma.fit

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class WidgetSummary(val date: String, val steps: String, val time: String, val shift: String, val load: String = "")

internal fun widgetSummary(
    now: Instant, zone: ZoneId, code: String?, total: Long, readAt: Instant, readZone: String?, showLoad: Boolean = false, heavy: Boolean = false
): WidgetSummary {
    val day = now.atZone(zone).toLocalDate()
    val stamp = readAt.atZone(zone)
    val available = readZone == zone.id && total >= 0 && readAt <= now && stamp.toLocalDate() == day
    val shift = when (code) {
        "R", "R2" -> "Ranní 06–18"
        "N", "N2" -> "Noční 18–06"
        "SD" -> "Krátká 06–14"
        "D" -> "Dovolená"
        "V" -> "Volno"
        else -> "Směna nezadaná"
    }
    return WidgetSummary(
        "Parmic • " + day.format(DateTimeFormatter.ofPattern("d. M. yyyy")),
        if (available) "$total kroků" else "Kroky bez údajů",
        when {
            !available -> "Otevři denní přehled"
            java.time.Duration.between(readAt, now).toMinutes() >= 60 ->
                "Starší údaj • načteno " + stamp.format(DateTimeFormatter.ofPattern("HH:mm"))
            else -> "Načteno " + stamp.format(DateTimeFormatter.ofPattern("HH:mm"))
        },
        shift,
        when {
            !showLoad -> ""
            heavy -> "Zátěž • náročný den"
            !available -> "Zátěž • bez údajů"
            java.time.Duration.between(readAt,now).toMinutes() >= 60 -> "Zátěž • obnov kroky"
            total < 12000 -> "Zátěž • pod 12 tis. kroků"
            else -> "Zátěž • " + loadBand(Movement(total),null,false).lowercase()
        }
    )
}

// A query yields an absolute total, including any downward correction by Health Connect.
// Two activities can finish in reverse order. A future cache stamp can mean a clock reset.
internal data class WidgetSteps(val total: Long?, val readAt: Instant, val zone: String) {
    fun refreshedBy(incoming: WidgetSteps, now: Instant): WidgetSteps =
        when {
            // A malformed result must not replace a usable total.
            incoming.readAt > now || incoming.total?.let { it < 0 } == true -> this
            // A late query from the previous timezone must not undo newer data.
            readAt <= now && incoming.readAt < readAt -> this
            else -> incoming
        }
}
