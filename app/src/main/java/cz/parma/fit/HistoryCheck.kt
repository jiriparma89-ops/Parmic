package cz.parma.fit

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.time.LocalDate

// Counts only. The comparison never gets a writable preference store.
internal data class HistoryCheck(
    val version: Long, val meals: Int?, val shifts: Int?, val plans: Int?, val weights: Int?,
    val permissions: Set<String>?
) {
    val readable get() = listOf(meals, shifts, plans, weights).all { it != null }

    fun report(before: HistoryCheck?): String = buildString {
        if (before == null) appendLine("Chybí výchozí stav. Zachování historie zatím nelze porovnat.")
        else appendLine("Kód verze ${before.version} → $version")
        fun row(label: String, old: Int?, current: Int?) {
            val value = when {
                current == null -> "nelze přečíst"
                before == null || old == null -> "$current • bez srovnání"
                current < old -> "$old → $current • zkontroluj úbytek"
                current > old -> "$old → $current • přibyly záznamy"
                current == 0 -> "prázdné v obou verzích"
                else -> "$current • stejný počet"
            }
            appendLine("$label • $value")
        }
        row("Jídla", before?.meals, meals)
        row("Směny", before?.shifts, shifts)
        row("Tréninkové plány", before?.plans, plans)
        row("Vážení", before?.weights, weights)
        appendLine(when {
            permissions == null -> "Oprávnění Health Connect nelze načíst."
            before?.permissions == null -> "Oprávnění Health Connect nelze porovnat."
            else -> (before.permissions - permissions).sorted().joinToString().let {
                if (it.isEmpty()) "Dřívější oprávnění Health Connect zůstala."
                else "Chybějící oprávnění Health Connect • $it"
            }
        })
        append("\nKontrola nic neopravuje. Shoda počtů neověřuje obsah. Změny od uložení souhrnu mohou být úmyslné. Při nesrovnalostech aplikaci neodinstaluj.")
    }
}

private fun parse(raw: Any): Any {
    val tokens = JSONTokener(raw as String)
    val result = tokens.nextValue()
    require(tokens.nextClean() == '\u0000')
    return result
}

private fun date(day: String) = runCatching { LocalDate.parse(day) }.isSuccess

internal fun checkedShifts(raw: Any?): JSONObject? = runCatching {
    val json = parse(raw ?: "{}") as JSONObject
    require(json.keys().asSequence().all { date(it) && json.optString(it) in setOf("R","R2","N","N2","V","SD","D") })
    json
}.getOrNull()

internal fun historyCheck(version: Long, diary: Map<String, *>?, weights: Map<String, *>?, permissions: Set<String>?): HistoryCheck {
    fun count(key: String) = diary?.let {
        runCatching {
            val array = parse(it[key] ?: "[]") as JSONArray
            require((0 until array.length()).all { i -> date(array.getJSONObject(i).getString("day")) })
            array.length()
        }.getOrNull()
    }
    val weightCount = weights?.takeIf { data ->
        data.all { (key, value) ->
            date(key) && (value as? String)?.replace(',', '.')?.toDoubleOrNull()?.let { it > 0 && it < 1000 } == true
        }
    }?.size
    return HistoryCheck(version, count("foods"), diary?.let { checkedShifts(it["shifts"])?.length() },
        count("workouts"), weightCount, permissions)
}
