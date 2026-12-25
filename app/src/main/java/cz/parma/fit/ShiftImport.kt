package cz.parma.fit

import java.time.LocalDate
import java.util.Locale

// The fallback OCR path can receive whole lines containing ambiguous marks.
// Only accept one complete pair per line, never a prefix like "D" from "D?".
// Keep a recognizable date even when OCR glues its mark to it or drops a separator.
private val shiftDatePrefix = Regex(
    """^(\d{4}-\d{1,2}-\d{1,2}|\d{1,2}\.\s*\d{1,2}\.(?:\s*\d{4})?)"""
)
private val shiftMark = Regex("""^\s*[,;:\t \-]\s*(.*)$""")

internal fun parseShiftRows(raw: String, year: Int): ShiftTableResult {
    val parsed = linkedMapOf<String, String>()
    val uncertain = linkedSetOf<String>()
    for (line in raw.lineSequence()) {
        val row = line.trim()
        val prefix = shiftDatePrefix.find(row) ?: continue
        val date = prefix.value
        val mark = shiftMark.matchEntire(row.substring(prefix.range.last + 1))?.groupValues?.get(1).orEmpty()
        val day = runCatching {
            val parts = date.trimEnd('.').split('-', '.').map { it.trim().toInt() }
            if ('-' in date) LocalDate.of(parts[0], parts[1], parts[2])
            else LocalDate.of(parts.getOrElse(2) { year }, parts[1], parts[0])
        }.getOrNull()?.toString() ?: continue
        val code = when (mark.lowercase(Locale.ROOT)) {
            "r", "r2", "ranni", "ranní" -> "R"
            "n", "n2", "nocni", "nočni", "nocní", "noční" -> "N"
            "sd" -> "SD"
            "d" -> "D"
            "v", "volno" -> "V"
            else -> null
        }
        if (code == null || day in parsed || day in uncertain) {
            parsed.remove(day)
            uncertain.add(day)
        } else parsed[day] = code
    }
    return ShiftTableResult(parsed, emptySet(), uncertain)
}

internal fun changedShifts(saved: Map<String, String>, proposed: Map<String, String>) =
    proposed.filter { (day, code) -> day in saved && saved[day] != code }

internal fun protectedShiftChanges(
    saved: Map<String,String>, proposed: Map<String,String>, uncertain: Set<String>, emptyLooking: Set<String>
): Set<String> = changedShifts(saved,proposed).keys.intersect(uncertain + emptyLooking)
