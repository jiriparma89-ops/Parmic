package cz.parma.fit

/** Show a measurement only after continuity is established, even during reconnection. */
internal data class PulseDisplay(val value: Int?, val zone: Int?, val description: String)

internal fun displayPulse(sample: LiveSample?, now: Long, paused: Boolean, target: IntRange?,
    status: String, ceilingOnly:Boolean=false): PulseDisplay {
    if (paused) return PulseDisplay(null, null, "Pauza • tep se nesleduje")
    val band = target?.let { if(ceilingOnly) "\nNejvýše ${it.last} tep/min" else "\nCíl ${it.first}–${it.last} tep/min" }.orEmpty()
    if (sample == null || !sample.continuous(now)) {
        val message = sample?.let { "ANT+ • ${it.quality(now)}" } ?: status
        return PulseDisplay(null, null, message + band)
    }
    val zone = when {
        target == null -> null
        ceilingOnly -> if(sample.bpm > target.last) 2 else null
        sample.bpm < target.first -> 0
        sample.bpm > target.last -> 2
        else -> 1
    }
    val label=if(ceilingOnly && zone==null) "Zvolna, tep nedoháněj" else pulseBand(sample.bpm,target)
    return PulseDisplay(sample.bpm, zone, "ŽIVĚ • ANT+\n$label$band")
}
