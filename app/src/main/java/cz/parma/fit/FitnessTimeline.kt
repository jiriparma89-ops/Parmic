package cz.parma.fit

import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class TrainingBlock(val start:LocalDate, val sessions:List<Completion>) {
    val days=sessions.distinctBy { it.day }.size
    val minutes=sessions.sumOf { it.minutes }
    val recovery=sessions.filter { it.recovery }.sumOf { it.minutes }
    val strength=sessions.filterNot { it.recovery }.sumOf {
        it.mix?.strength ?: if(it.mode==CoachMode.STRENGTH) it.minutes else 0
    }
    val cardio=minutes-strength-recovery
    private val fmt=DateTimeFormatter.ofPattern("d. M.")
    val dates="${start.format(fmt)} – ${start.plusDays(6).format(fmt)}"
    fun details()=sessions.joinToString("\n") { entry ->
        val sport=when(entry.mode) {
            CoachMode.WALK -> "Pás / chůze"
            CoachMode.BIKE -> "Kolo"
            CoachMode.STRENGTH -> "Síla"
            else -> "Sestava"
        }
        val mix=entry.mix
        val body=when {
            entry.recovery -> "Regenerace • ${entry.minutes} min"
            mix!=null -> "$sport ${mix.cardio} + síla ${mix.strength} min"
            else -> "$sport • ${entry.minutes} min"
        }
        "${entry.day.format(fmt)}   $body"+(entry.rating?.let { " · ${it.label}" } ?: "")
    }.ifEmpty { "Bez potvrzené sestavy. Pohyb mimo Parmic najdeš v historii aktivit." }
}

internal fun fitnessTimeline(end:LocalDate, guided:Map<String,*>):List<TrainingBlock> {
    val start=end.minusDays(55)
    val raw=confirmedSessions(start,end,guided)
    val legacy=(0L..1L).flatMap { recentCompletions(end.plusDays(1-28*it)) { key->guided[key] as? String } }
    val saved=raw.groupBy { it.day }.flatMap { (day,group)->
        group.map { row ->
            val plan=row.plan
            val minutes=plan.totalSeconds/60
            // A daily rating cannot be assigned to either of two sessions.
            val rating=legacy.singleOrNull { group.size==1 && it.day==day && it.minutes==minutes && it.mode==plan.mode }?.rating
            Completion(day,requireNotNull(plan.mode),minutes,rating,plan.mix?.takeIf { it.total==minutes },plan.activeRecovery)
        }
    }
    val entries=(saved+legacy.filter { old-> saved.none { it.day==old.day } }).sortedBy { it.day }
    return (0L..7L).map { n->
        val from=start.plusWeeks(n)
        TrainingBlock(from,entries.filter { it.day in from..from.plusDays(6) })
    }
}

internal fun List<TrainingBlock>.volumeChange():String {
    val previous=take(4)
    val current=takeLast(4)
    if(current.none { it.minutes>0 }) return "Za posledních 28 dní chybí potvrzený trénink."
    if(listOf(previous,current).any { period-> period.count { it.minutes>0 }<2 })
        return "Ke srovnání potřebuji záznamy alespoň ze dvou týdnů v každém období."
    val delta=current.sumOf { it.minutes }-previous.sumOf { it.minutes }
    return if(delta==0) "Stejný čas jako v předchozích 28 dnech."
        else "O ${kotlin.math.abs(delta)} min ${if(delta>0) "více" else "méně"} než v předchozích 28 dnech."
}
