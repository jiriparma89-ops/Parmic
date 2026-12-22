package cz.parma.fit

import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

internal data class ShiftOcrToken(val word:String,val x:Float,val y:Float,val h:Float)
internal data class ShiftTableResult(
    val confirmedCodes:Map<String,String>,
    val emptyLookingCells:Set<String>,
    val uncertainCells:Set<String>
)

private val monthNumbers=listOf("LEDEN","UNOR","BREZEN","DUBEN","KVETEN","CERVEN",
    "CERVENEC","SRPEN","ZARI","RIJEN","LISTOPAD","PROSINEC").withIndex()
    .associate { (index,name) -> name to index+1 }

private fun asciiWords(raw:String)=Regex("[A-Z]+").findAll(
    Normalizer.normalize(raw.uppercase(Locale.ROOT),Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"),"")
).map { it.value }

private fun codeOf(word:String)=when(word) {
    "R","R2" -> "R"
    "N","N2" -> "N"
    "SD","D","V" -> word
    else -> null
}

// Join split OCR marks only within one date column. Consume both fragments
// so that the D in an S + D pair cannot also become a vacation day.
private fun combineShiftFragments(marks:List<ShiftOcrToken>):List<ShiftOcrToken> {
    val pending=marks.sortedBy { it.x }.toMutableList()
    return buildList {
        while(pending.isNotEmpty()) {
            val left=pending.removeAt(0)
            if(left.word !in listOf("R","N","S")) {
                add(left)
                continue
            }
            val index=pending.indexOfFirst {
                abs(it.y-left.y)<left.h*.65f && it.x>left.x && it.x-left.x<left.h*2.7f
            }
            val right=pending.getOrNull(index)
            if(right!=null && left.word+right.word in listOf("R2","N2","SD")) {
                pending.removeAt(index)
                add(left.copy(word=left.word+right.word,x=(left.x+right.x)/2f))
            } else add(left)
        }
    }
}

// The OCR engine supplies text boxes, not reliable evidence of an empty cell.
internal fun parseShiftOcrTable(tokens:List<ShiftOcrToken>, raw:String, fallback:LocalDate):ShiftTableResult? {
    if(tokens.isEmpty()) return null
    val dates=tokens.mapNotNull { item ->
        val number=item.word.toIntOrNull()
        if(number!=null && number in 1..31) number to item else null
    }
    if(dates.size<8) return null
    // Search the densest single row of day numbers. Repeated numeric
    // hour values elsewhere in the image are rejected by sequence order.
    var best:List<Pair<Int,ShiftOcrToken>> = emptyList()
    for(candidate in dates) {
        val row=dates.filter {
            kotlin.math.abs(it.second.y-candidate.second.y)<candidate.second.h*.85f
        }.sortedBy { it.second.x }
        // A duplicated or reversed day label makes the column mapping ambiguous.
        // Fall back to manual review rather than attaching shifts to the wrong date.
        if(row.zipWithNext().any { (a,b) -> b.first<=a.first }) continue
        val increasing=row.zipWithNext().count { (a,b) -> b.first==a.first+1 }
        if(increasing>=8 && row.size>best.size) best=row
    }
    if(best.size<10) return null
    val days=best.sortedBy { it.second.x }
    val headerY=days.map { it.second.y }.sorted()[days.size/2]
    val medianHeight=days.map { it.second.h }.sorted()[days.size/2].coerceAtLeast(8f)
    val spacing=days.zipWithNext().map { (a,b) -> b.second.x-a.second.x }.filter { it>0 }.sorted()
    val typical=spacing.getOrNull(spacing.size/2) ?: medianHeight*3f
    fun column(token:ShiftOcrToken):Int? {
        val nearest=days.minByOrNull { abs(it.second.x-token.x) } ?: return null
        return nearest.first.takeIf { abs(token.x-nearest.second.x)<=typical*.48f }
    }

    val belowHeader=tokens.filter {
        it.y>headerY+medianHeight*.6f && it.y<headerY+medianHeight*5.5f && column(it)!=null
    }
        .groupBy { column(it) }.values.flatMap { combineShiftFragments(it) }
    // Choose the first work/off row using non-vacation anchors. A row containing
    // only D has no reliable identity; don't silently jump over it to another row.
    val anchors=belowHeader.filter { codeOf(it.word)!=null && it.word!="D" }
    val rowY=anchors.minOfOrNull { it.y } ?: return null
    val rowTolerance=medianHeight*.8f
    if(belowHeader.any { it.word=="D" && it.y<rowY-rowTolerance }) return null
    val firstRow=belowHeader.filter { abs(it.y-rowY)<=rowTolerance }
    val months=asciiWords(raw).mapNotNull { monthNumbers[it] }.distinct().toList()
    val years=Regex("(?<![0-9])20[0-9]{2}(?![0-9])").findAll(raw)
        .map { it.value.toInt() }.distinct().toList()
    if(months.size>1 || years.size>1) return null
    val month=LocalDate.of(years.firstOrNull() ?: fallback.year,months.firstOrNull() ?: fallback.monthValue,1)
    val cells=firstRow.groupBy { column(it) }
    val recognized=linkedMapOf<String,String>()
    val emptyLooking=linkedSetOf<String>()
    val uncertain=linkedSetOf<String>()
    for((day,_) in days) {
        if(day>month.lengthOfMonth()) continue
        val date=month.withDayOfMonth(day).toString()
        // A missing OCR date label is not evidence of a free day. Include it
        // in manual review instead of silently omitting it from the month.
        if(day !in cells) {
            emptyLooking.add(date)
            continue
        }
        val marks=cells[day]
        // Multiple marks in one cell may indicate overlapping rows or duplicate OCR.
        // Even identical codes need review; split SD/R2/N2 were already combined.
        val code=marks.orEmpty().singleOrNull()?.let { codeOf(it.word) }
        if(code!=null) recognized[date]=code else uncertain.add(date)
    }
    if(recognized.size<3) return null
    // Only gaps inside the visible header are known to be missing labels.
    val visibleDays=days.map { it.first }.toSet()
    for(day in days.first().first..minOf(days.last().first,month.lengthOfMonth())) {
        if(day !in visibleDays) uncertain.add(month.withDayOfMonth(day).toString())
    }
    return ShiftTableResult(recognized,emptyLooking,uncertain)
}

internal fun optionalFreeDates(candidates:Set<String>, alreadySaved:Set<String>, editedDates:Set<String>) =
    (candidates - alreadySaved - editedDates).sorted()
