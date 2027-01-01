package cz.parma.fit

internal data class TrainingCue(val index: Int, val left: Int, val speech: String)

// Look up the current interval from elapsed realtime, never by counting callbacks.
// A delayed wakeup skips expired cues instead of announcing stale instructions.
internal fun trainingCue(session: GuidedSession, now: Long): TrainingCue? {
    if (session.paused) return null
    val steps = session.plan.steps
    fun GuidedStep.spoken() = title.substringAfter("·").substringBefore("•").trim()
    var elapsed = session.elapsed(now)
    for ((index, step) in steps.withIndex()) {
        if (elapsed < step.seconds) {
            val left = step.seconds - elapsed
            val pause = step.spoken().startsWith("Pauza", ignoreCase = true)
            val next = steps.getOrNull(index + 1)?.spoken()
            val seconds = if (left % 60 == 0) "${left / 60} min." else "$left s."
            val speech = when {
                pause && next != null -> "Konec. Pauza $seconds Pak $next."
                pause -> "Konec. Pauza $seconds"
                else -> "${step.spoken()}. $seconds"
            }
            val tip = if (pause || left < 14 || step.description.isBlank()) "" else session.plan.intervalAdvice(step,left)
            // The interval cursor jumps on skip. Announce the upcoming ordinal
            // rather than claiming that all preceding exercises were completed.
            val progress=if(pause && left>=20 && steps.getOrNull(index+1)?.moveId!=null) {
                val total=steps.count { it.moveId!=null }
                val ordinal=1+steps.take(index).count { it.moveId!=null }
                val remaining=steps.drop(index+1).sumOf { it.seconds }+left
                val minutes=remaining/60
                if(total>=6 && ordinal in setOf(7,13,total)) {
                    val time=if(minutes>=2) " Do konce asi $minutes min." else ""
                    " Následuje cvik $ordinal z $total.$time"
                } else ""
            } else ""
            val message=if(tip.isBlank()) speech else "$speech $tip"
            val check=if(step.cardio==CardioPhase.FLOAT && left>=30) {
                when(steps.getOrNull(index+1)?.cardio) {
                    CardioPhase.TEMPO -> " Další úsek jen bez bolesti a pokud zvládáš mluvit v celých větách. Jinak zůstaň u lehkého tempa. Při bolesti zastav."
                    CardioPhase.COOL -> " Dál už nezrychluj. Následuje zklidnění."
                    else -> ""
                }
            } else ""
            return TrainingCue(index,left,message+progress+check)
        }
        elapsed -= step.seconds
    }
    return TrainingCue(steps.size,0,"Konec tréninku. Potvrď dokončení.")
}

// Read the frozen interval, including substitutions. Never resolve a newer
// exercise from the catalogue while a saved session is in progress.
private fun GuidedPlan.intervalAdvice(step: GuidedStep, left: Int): String {
    val brief = spokenAdvice(step)
    if (left < 20) return brief
    if (step.moveId != null) {
        // A timed move starts with its rep limit. Add one complete technique
        // sentence, keeping optional band setup out of short work intervals.
        val technique = step.description.removePrefix(brief).trim().substringBefore(". ")
        return if (technique.isNotBlank() && !technique.startsWith("Volitelně") && technique.length <= 90)
            "$brief ${technique.trimEnd('.')}." else brief
    }
    if (left >= 30 && step.cardio == CardioPhase.TEMPO)
        return "$brief Pokud nezvládáš celé věty, zpomal. Při bolesti zastav."
    if (left >= 30 && step.cardio == CardioPhase.COOL)
        return if (mode == CoachMode.BIKE) "Uber odpor. $brief" else "Sniž sklon na nulu. $brief"
    if (step.cardio != CardioPhase.WARM && step.cardio != CardioPhase.STEADY) return brief
    val knee = if (step.cardio == CardioPhase.WARM) "Při bolesti kolene zastav." else ""
    if (left < 30) return listOf(knee,brief).joinToString(" ").trim()
    // Announce only a speed already prescribed for this exact phase. Keep
    // the existing talk-test and heart-rate ceiling even in a light session.
    val pace = step.description.split(". ").firstOrNull {
        "otáček za minutu" in it || "km/h" in it
    }?.trimEnd('.')?.replace("–"," až ")?.replace("km/h","kilometry za hodinu")
        ?.replace("0 %","nula procent")
    // The four easy technique segments share a pace but have different
    // posture cues. Speak the actual sentence saved with this interval.
    val focus = if (step.title.startsWith("Technika •") && step.cardio == CardioPhase.STEADY)
        step.description.split(". ").getOrNull(1)?.takeIf { it.length in 5..65 }?.let { " $it." }.orEmpty()
    else ""
    return if (step.cardio == CardioPhase.WARM)
        listOfNotNull(knee,brief,pace?.let { "$it." }).joinToString(" ")
    else if (pace != null) "$brief $pace.$focus" else brief
}
