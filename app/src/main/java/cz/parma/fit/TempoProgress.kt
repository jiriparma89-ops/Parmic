package cz.parma.fit

import java.time.LocalDate

// Adjust time at conversational tempo only after the day planner permits it.
// No speed, resistance, personal pulse range or total duration is increased.
internal const val TEMPO_PROGRESS = "Rozvoj tempa"
internal data class TempoProgress(val minutes:Int,val matched:Int,val machine:String,val stale:Boolean) {
    val note get() = "$TEMPO_PROGRESS • $machine • " +
        (if(stale) "Za posledních 14 dní chybí dobře hodnocená intervalová hodina. "
        else "Dokončené intervalové hodiny za 28 dní s hodnocením akorát či lehké bez hlášených potíží • $matched. ") +
        "Čtyřikrát $minutes min svižně a ${8-minutes} min volně. Nezrychluj, mluv v celých větách."
}

internal fun tempoProgress(asOf:LocalDate,mode:CoachMode?,read:(String)->String?):TempoProgress? {
    val machine=when(mode) {
        CoachMode.WALK -> "pás"
        CoachMode.BIKE -> "kolo"
        else -> return null
    }
    val sessions=recentCompletions(asOf,read).filter {
        !it.recovery && it.minutes==60
    }
    if(sessions.isEmpty()) return null
    // A recovery warning ends the current run. An unrated day earns no credit.
    val rated=sessions.asSequence().filter { it.mode==mode }
        .takeWhile { it.rating!=Effort.HARD && reportedSymptoms(it.day.plusDays(1),read).isEmpty() }
        .filter { it.mix?.cardio==40 && it.mix.strength==20 && read("cardioStyle.${it.day}")=="interval" && it.rating in setOf(Effort.RIGHT,Effort.EASY) }
        .map { it.day }.toList()
    val latest=rated.firstOrNull()
    val minutes=when {
        latest==null || latest<asOf.minusDays(14) -> 2
        rated.size>=3 && rated.last()<=latest.minusDays(14) -> 5
        rated.size>=2 && rated.last()<=latest.minusDays(7) -> 4
        else -> 3
    }
    return TempoProgress(minutes,rated.size,machine,latest!=null && latest<asOf.minusDays(14))
}
