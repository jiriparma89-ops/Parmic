package cz.parma.fit

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Regions summarize named exercises only. The timer cannot measure muscle activation. */
internal data class BodyFocus(val planned: List<Move>,val recorded: List<Move>) {
    val doneCount get()=planned.count { move -> recorded.any { it.id==move.id } }
    fun regions(items:List<Move>)=items.flatMap { muscleMap(it.id) }.toSet()
    fun labels(items:List<Move>)=items.map { it.muscle }.distinct().joinToString().ifEmpty { "—" }
}

private fun GuidedPlan.knownMoves(skip:Set<Int> = emptySet()) =
    steps.mapIndexedNotNull { i,step ->
        if (i in skip) null else step.moveId?.let { id -> moves.find { it.id==id } }
    }.distinctBy { it.id }

// A movement counts once per day, even with multiple sets or sessions.
// A cardio-only or unconfirmed day has no movement evidence.
internal fun dailyMoves(log:Map<String,*>,today:LocalDate,zone:ZoneId):Map<LocalDate,List<Move>> =
    trainingWindows(log,today,zone,181)
        .filter { it.start.atZone(zone).toLocalDate()==it.session.day }
        .groupBy { it.session.day }
        .mapValues { (_,windows) ->
            windows.flatMap { it.plan.knownMoves(it.session.skippedIndices) }.distinctBy { it.id }
        }.filterValues { it.isNotEmpty() }

internal fun bodyFocus(plan:GuidedPlan?, log:Map<String,*>, date:LocalDate, zone:ZoneId):BodyFocus {
    // weekToday supplies the frozen routine while running. Keep original intervals
    // of a confirmed session on the planned side, even after the daily card resets.
    val windows=trainingWindows(log,date,zone,1).filter { it.session.day==date }
    val planned=(plan?.knownMoves().orEmpty()+windows.flatMap { it.plan.knownMoves() }).distinctBy { it.id }
    val recorded=windows.flatMap { it.plan.knownMoves(it.session.skippedIndices) }.distinctBy { it.id }
    return BodyFocus(planned,recorded)
}

internal fun BodyFocus.details(log:Map<String,*>,date:LocalDate,zone:ZoneId):String = buildString {
    fun describe(items:List<Move>)=items.joinToString("\n") { "• ${it.name} – ${it.muscle}" }.ifBlank { "Bez známých cviků." }
    appendLine("Tyrkysová označuje plán, oranžová dokončené intervaly. Tyrkysový obrys kolem oranžové značí překryv obou.\n")
    appendLine("Dnešní plán\n"+describe(planned))
    appendLine("\nDokončené intervaly podle deníku\n"+describe(recorded))
    appendLine("\nPartie vycházejí ze zaměření cviků. Časovač neověří provedení ani aktivaci svalů. Přeskočené úseky a samotný záznam sportu z hodinek do výsledku nepatří.")
    appendLine("\nPotvrzené sestavy s cviky • 28 dní")
    val stamp=DateTimeFormatter.ofPattern("d. M. HH:mm").withZone(zone)
    append(trainingWindows(log,date,zone).mapNotNull { w ->
        val done=w.plan.knownMoves(w.session.skippedIndices)
        if(done.isEmpty()) null else stamp.format(w.start)+"\n"+describe(done)
    }.joinToString("\n\n").ifBlank { "Bez dostupného záznamu." })
}

internal fun weightLog(metric:Int, date:LocalDate, settings:Map<String,*>,weights:Map<String,*>) : String {
    val stamp=DateTimeFormatter.ofPattern("d. M. yyyy")
    fun kg(number:Double)="%.1f kg".format(java.util.Locale.forLanguageTag("cs-CZ"),number)
    val measurements=weightHistory(weights,date)
    val dates=if(metric==1) settings.keys.filter { it.startsWith("profile.") }
        .mapNotNull { runCatching { LocalDate.parse(it.removePrefix("profile.")) }.getOrNull() }
        .filter { it<=date }.sortedDescending() else measurements.keys.toList()
    return dates.take(28).mapNotNull { day ->
        val p=profileOn(day,settings)
        val line=when(metric){
            0 -> kg(measurements.getValue(day))
            1 -> p?.let { kg(it.targetKg)+" do "+stamp.format(it.deadline) }
            else -> p?.let {
                val value=measurements.getValue(day)
                val difference=value-it.targetKg
                val reached=difference*(it.currentKg-it.targetKg)<=0 && it.currentKg!=it.targetKg
                kg(value)+" → "+kg(it.targetKg)+" • "+if(reached) "splněno" else kg(kotlin.math.abs(difference))
            }
        }
        line?.let { stamp.format(day)+"   "+it }
    }.joinToString("\n").ifBlank { "Bez dostupného záznamu." }
}
