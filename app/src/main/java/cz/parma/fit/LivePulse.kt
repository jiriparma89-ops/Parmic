package cz.parma.fit

internal data class LiveSample(val bpm: Int, val beat: Long, val at: Long) {
    fun fresh(now: Long) = now-at in 0L until 5000L
}

// No storage and no fallback to Health Connect. Repeated ANT packets for the same
// heartbeat must never extend its lifetime. All times use elapsedRealtime.
internal class LivePulse {
    private var last: LiveSample? = null
    fun sample(now: Long) = last?.takeIf { it.fresh(now) }
    fun clear() { last = null }
    fun accept(bpm: Int, beat: Long, received: Long, live: Boolean, buffered: Boolean) {
        if (!live || buffered || bpm !in 1..250 || beat < 0) return clear()
        val previous = last
        if (previous != null && (previous.beat == beat || previous.at > received)) return
        last = LiveSample(bpm,beat,received)
    }
}

internal fun pulseBand(bpm: Int, target: IntRange?) = when {
    target == null -> "bez cílové zóny"
    bpm > target.last -> "nad zónou"
    bpm < target.first -> "pod zónou"
    else -> "v zóně"
}

internal fun GuidedSession.cardioTarget(now: Long): IntRange? {
    if (paused || plan.mode !in listOf(CoachMode.WALK,CoachMode.BIKE)) return null
    val time = elapsed(now)
    return plan.target?.takeIf { time < (plan.mix?.cardio?.times(60) ?: plan.totalSeconds) }
}

internal class PulseAlerts {
    private var seen = false
    private var level = 0
    private var since = 0L
    private val lastAlert = mutableMapOf<Int,Long>()

    fun poll(now: Long, raw: LiveSample?, target: IntRange?, main: Boolean): String? {
        val sample = raw?.takeIf { it.fresh(now) }
        val lost = seen && sample == null
        seen = sample != null
        val current = when {
            lost -> 2
            target == null || sample == null -> 0
            sample.bpm > target.last -> 1
            main && sample.bpm < target.first -> -1
            else -> 0
        }
        if (current != level) { level = current; since = now }
        if (current == 0 || (!lost && now-since < 6000L)) return null
        if (lastAlert[current]?.let { now-it < 60000L } == true) return null
        lastAlert[current] = now
        return when (current) {
            1 -> "Tep je nad cílovou zónou. Zpomal, při potížích zastav."
            -1 -> "Tep je pod cílovou zónou. Drž pohodlné tempo."
            else -> "Živý tep není dostupný. Řiď se pocitem."
        }
    }
}
