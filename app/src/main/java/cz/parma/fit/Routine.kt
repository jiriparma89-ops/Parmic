package cz.parma.fit

import java.time.LocalDate

internal val focusLabels = listOf("horní část těla", "střed těla", "kondice", "celé tělo")

// A position preference never overrides a knee restriction or an adverse rating.
internal fun allowedMoves(read: (String) -> String?): List<Move> = moves.filter {
    it.safe && read("rating.${it.id}") !in setOf("HARD","PAIN") && when (it.position) {
        "vsedě" -> true
        "vestoje" -> read("standing") == "true"
        "vleže" -> read("lying") == "true"
        else -> false
    }
}

private fun timedMove(move: Move, seconds: Int, round: String): GuidedStep {
    val reps = if (seconds <= 20) 4 else 6
    val band = move.optionalBand?.let { " $it" }.orEmpty()
    return GuidedStep("${move.name} • $round", seconds, "Až ${reps}× pomalu. ${move.how}$band", moveId = move.id)
}

internal fun GuidedStep.replaceWith(move: Move): GuidedStep =
    timedMove(move, seconds, title.substringAfterLast(" • "))

// A conservative local planning rule, not evidence that exercise caused fatigue.
// Only comparable completed 40+20 sessions count. No ratings are inferred from silence.
internal const val REPEATED_MILD = "Po dvou hodinových sestavách na stejném stroji jsi další den hlásil mírnou únavu. Dnes bez rychlých úseků a s delšími pauzami. Zvol tempo, při kterém můžeš pohodlně mluvit."

internal const val EASE_BUILDUP = "Po dvou srovnatelných sestavách na stejném stroji jsi další den hlásil mírnou únavu. Dnes délku nezvyšuji. Cvič lehce a mezi cviky odpočívej 40 sekund."

// Also protect people still building up to a full hour. Match both blocks
// separately, so a long walk or a legacy 48+12 never qualifies as 40+20.
internal fun repeatedMild(day:LocalDate, mode:CoachMode?, mix:Mix, read:(String)->String?):Boolean =
    recentCompletions(day,read)
        .filter { !it.recovery && it.mode==mode && it.mix?.strength==mix.strength && it.mix.cardio==mix.cardio }
        .take(3)
        .count { read("response.${it.day.plusDays(1)}.fatigue")=="MILD" } >= 2

// Only apply to an unstarted mixed proposal. Keep cardio, transition time, and total duration.
// Confirmed history drives rotation so repeatedly opening the app never advances a circuit.
internal fun adaptRoutine(plan:GuidedPlan,day:LocalDate,read:(String)->String?)=adaptRoutine(plan,day,read,null)

internal fun adaptRoutine(plan: GuidedPlan, day: LocalDate, read: (String) -> String?, phase:TrainingPhase?, rotationOffset:Int = 0, priorStyle:String?=previousStyle(day,plan.mode,read), evidenceDay:LocalDate=day): GuidedPlan {
    val mix = plan.mix ?: return plan
    if (plan.focus != null || plan.steps.size < 5 || plan.totalSeconds != mix.total * 60) return plan
    val dates = (1L..28L).map { day.minusDays(it) }
        .filter { (read("focus.$it")?.toIntOrNull() ?: -1) in 0..3 }
    val last = dates.firstOrNull()
    val next = ((last?.let { read("focus.$it")?.toIntOrNull() } ?: -1) + 1 + rotationOffset) % 4
    fun ids(date: LocalDate) = read("moves.$date").orEmpty().split(',').toSet()
    fun knee(date: LocalDate) = read("response.${date.plusDays(1)}.knee") == "PAIN"
    fun difficult(date: LocalDate) = knee(date) || read("effort.$date") == "HARD" ||
        read("response.${date.plusDays(1)}") in setOf("LOW","TIRED")
    val recent = dates.filter { it >= day.minusDays(7) }
    val adverse = recent.filter(::difficult).flatMap(::ids).toSet()
    val useCount = dates.flatMap(::ids).groupingBy { it }.eachCount()
    val kneeConcern = recent.any(::knee)
    val easeAfterFeedback = !kneeConcern && repeatedMild(day,plan.mode,mix,read)
    val light = easeAfterFeedback || phase==TrainingPhase.BASE || phase==TrainingPhase.RECOVERY || plan.easy || kneeConcern || recent.firstOrNull()?.let(::difficult) == true

    // A single posture for the entire block avoids timed chair/floor transfers.
    // Prefer movements in the next focus. If restricted, fill from the same posture.
    val byPosition = allowedMoves(read).filter { it.id !in adverse && (!light || it.position == "vsedě") }
        .groupBy { it.position }.values.filter { it.size >= 2 }
    val previousPose = last?.let { date ->
        val previousIds = ids(date)
        moves.firstOrNull { it.id in previousIds }?.position
    }
    val positions = listOf("vsedě","vestoje","vleže")
    val rotation = (positions.indexOf(previousPose) + 1) % positions.size
    val pool = byPosition.maxByOrNull { group ->
        val distance = (positions.indexOf(group.first().position) - rotation + positions.size) % positions.size
        (if (group.any { it.focus == next }) 10 else 0) - distance
    } ?: return GuidedPlan("Odpočinek • omezený výběr",emptyList(),
        "Po zohlednění omezení a hodnocení nezbývá vhodná dvojice cviků. Dnes odpočívej.")
    val ordered = pool.sortedWith(compareBy<Move> { (it.focus - next + 4) % 4 }
        .thenBy { if (read("rating.${it.id}") in setOf("RIGHT","EASY")) 0 else 1 }
        .thenBy { useCount[it.id] ?: 0 })
    // Start with the preferred focus, then alternate muscle groups within the same posture.
    val selected = if (mix.strength != 20) ordered.take(2) else {
        val groups = ordered.groupBy { it.focus }.values.map { group ->
            if (mix.variant == 0) group else group.drop(1) + group.take(1)
        }
        val circuit = (0 until groups.maxOf { it.size })
            .flatMap { i -> groups.mapNotNull { it.getOrNull(i) } }.take(6)
        // Keep the focus and posture. Never add back a painful or rejected movement.
        val option = ordered.firstOrNull { it.optionalBand != null }
        if (option != null && circuit.none { it.optionalBand != null })
            circuit.dropLast(1) + option else circuit
    }
    val focus = selected.first().focus
    val position = selected.first().position
    val transition = when (position) {
        "vestoje" -> "Postav se u pevné opory na neklouzavé ploše. Při nestabilitě skonči."
        "vleže" -> "Přejdi bezpečně na podložku bez klekání. Pokud to nejde bez bolesti, skonči."
        else -> plan.steps[3].description
    }
    val workMinutes = mix.strength - 2
    val tabata = phase==null && mix.strength != 20 && !light && workMinutes >= 4 && read("tabata") == "true"
    val intervals = !light && phase!=TrainingPhase.STRENGTH && priorStyle!="interval"
    // A second low-intensity pattern varies both devices without authorising hard intervals.
    val technique = light && next >= 2 && phase != TrainingPhase.RECOVERY && !kneeConcern && priorStyle!="interval"
    // Vary the length, never the prescribed speed or the upper heart limit.
    // The projected circuit can rotate the pattern but cannot unlock intervals.
    val dose = if(intervals && mix.strength==20) tempoProgress(evidenceDay,plan.mode,read) else null
    val wave = intervals && mix.strength==20 && next>=2 && (dose==null || dose.minutes==5)
    val steps = buildList {
        if (mix.strength == 20 && plan.mode!=null) {
            addAll(hourCardio(plan.mode,intervals,technique,wave,dose?.minutes ?: 5))
        } else if ((phase!=null || easeAfterFeedback) && plan.mode!=null) {
            addAll(mixedSteps(plan.mode,mix.cardio,mix.strength,mix.variant,true).take(3))
        } else addAll(plan.steps.take(3))
        add(plan.steps[3].copy(description = transition))
        fun interval(index: Int, rounds: Int, work: Int, pause: Int, label: String) {
            val round = "$label ${index + 1}/$rounds"
            add(timedMove(selected[index % selected.size],work,round))
            add(GuidedStep("Pauza • $round",pause,"Odpočívej $position, dýchej volně."))
        }
        // One optional 4-minute timing block, always at conversational effort.
        if (tabata) repeat(8) { interval(it,8,20,10,"Tabata") }
        val remaining = workMinutes - if (tabata) 4 else 0
        val work = if (light || tabata || phase==TrainingPhase.CARDIO) 20 else if (phase==TrainingPhase.STRENGTH) 25 else 30
        repeat(remaining) {
            if (mix.strength == 20 && remaining % selected.size == 0) {
                val series = it / selected.size + 1
                interval(it % selected.size,selected.size,work,60-work,"série $series/${remaining / selected.size}, cvik")
            } else interval(it,remaining,work,60-work,"kolo")
        }
        add(if (position == "vsedě") plan.steps.last() else plan.steps.last().copy(
            description = "Zůstaň $position, uvolni ramena a dýchej klidně. Potom pomalu přejdi do sedu s oporou."))
    }
    val format = when {
        tabata -> "Tabata 8 × 20/10 s jen v lehkém tempu. Necvič na maximum."
        light && phase!=null -> "Lehká varianta • 20 s pohybu a 40 s pauzy."
        phase==TrainingPhase.CARDIO -> "Vytrvalost • cviky 20 s a 40 s pauzy."
        phase==TrainingPhase.STRENGTH -> "Síla • 25 s pohybu a 35 s pauzy."
        light -> "Velmi lehce, 20 s pohybu a 40 s pauzy."
        else -> "Lehce, 30 s pohybu a 30 s pauzy."
    }
    val block=phase?.let { "Týden • ${it.label}. " }.orEmpty()
    val caution = if (easeAfterFeedback && mix.strength!=20) "$EASE_BUILDUP " else if (easeAfterFeedback) "$REPEATED_MILD " else if (kneeConcern) "Po nedávné sestavě jsi hlásil bolest kolene. Dnes kalistenika vsedě bez tehdejších cviků. " else ""
    val style=when {
        mix.strength!=20 -> ""
        technique -> "Technika bez zvyšování intenzity • čtyřikrát šest minut lehce a dvě minuty volně. "
        wave -> WAVE_NOTE
        dose!=null -> "\n${dose.note}\n"
        intervals -> "Střídání tempa • čtyři úseky po pěti minutách s volnější jízdou nebo chůzí. "
        priorStyle=="interval" -> "Po intervalech na stejném stroji dnes rovnoměrná vytrvalost. "
        else -> "Souvislé lehké kardio pro vytrvalost. "
    }
    val heading=if(easeAfterFeedback) plan.title.replace(TrainingLoad.TEMPO.label,TrainingLoad.LIGHT.label)
        else if(intervals) plan.title else plan.title.replace(TrainingLoad.TEMPO.label,"Vytrvalost")
    return plan.copy(title = heading.substringBefore(" + ") + " + ${focusLabels[focus]} $position ${mix.strength} min",
        steps = steps, focus = focus, easy = light, note = "$block$style$caution$format Při bolesti skonči.\n${plan.note}")
}

// Preserve approved movements and posture when the day becomes more demanding.
internal fun GuidedPlan.easyHour(): GuidedPlan? {
    if (mix?.strength != 20 || mode == null || focus == null) return null
    if (easy) return this
    if (steps.any { step -> step.moveId != null && moves.none { it.id == step.moveId && it.position == "vsedě" } }) return null
    val transition = intervalIndex(2400)
    val slow = hourCardio(mode,false)
    val circuit = steps.drop(transition).map { step ->
        when {
            step.moveId != null -> timedMove(moves.first { it.id == step.moveId },20,step.title.substringAfterLast(" • "))
            step.title.startsWith("Pauza") -> step.copy(seconds=40)
            else -> step
        }
    }
    return copy(steps=slow + circuit,easy=true,title=title.replace(TrainingLoad.TEMPO.label,TrainingLoad.LIGHT.label),
        note=note.lines().filterNot { it.startsWith(TEMPO_PROGRESS) }.joinToString("\n").replace(WAVE_NOTE,"Souvislé lehké kardio pro vytrvalost. ").replace("Střídání tempa • čtyři úseky po pěti minutách s volnější jízdou nebo chůzí. ","Souvislé lehké kardio pro vytrvalost. ").replace("Síla • 25 s pohybu a 35 s pauzy.","Lehká varianta • 20 s pohybu a 40 s pauzy.").replace("Lehce, 30 s pohybu a 30 s pauzy.","Velmi lehce, 20 s pohybu a 40 s pauzy."))
}
