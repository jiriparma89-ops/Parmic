package cz.parma.fit

/** Show a measurement only after continuity is established, even during reconnection. */
internal data class PulseDisplay(val value: Int?, val zone: Int?, val description: String)

internal fun displayPulse(sample: LiveSample?, now: Long, paused: Boolean, target: IntRange?,
    status: String): PulseDisplay {
    if (paused) return PulseDisplay(null, null, "Pauza • tep se nesleduje")
    val band = target?.let { "\nCíl ${it.first}–${it.last} tep/min" }.orEmpty()
    if (sample == null || !sample.continuous(now)) {
        val message = sample?.let { "ANT+ • ${it.quality(now)}" } ?: status
        return PulseDisplay(null, null, message + band)
    }
    val zone = when {
        target == null -> null
        sample.bpm < target.first -> 0
        sample.bpm > target.last -> 2
        else -> 1
    }
    return PulseDisplay(sample.bpm, zone, "ŽIVĚ • ANT+\n${pulseBand(sample.bpm,target)}$band")
}
