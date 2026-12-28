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
            val tip = if(left>=14 && step.description.isNotBlank()) session.plan.spokenAdvice(step) else ""
            return TrainingCue(index, left, if(tip.isBlank()) speech else "$speech $tip")
        }
        elapsed -= step.seconds
    }
    return TrainingCue(steps.size,0,"Konec tréninku. Potvrď dokončení.")
}
