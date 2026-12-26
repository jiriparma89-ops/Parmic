package cz.parma.fit

// Continuity of incoming beats only. No claim about sensor accuracy or heart rhythm.
private const val MAX_BEAT_GAP = 2500L

internal data class LiveSample(val bpm: Int, val beat: Long, val at: Long, val since: Long = at) {
    fun continuous(now: Long) = now-at in 0L..MAX_BEAT_GAP && at-since >= 3000L
    fun quality(now: Long) = when {
        !fresh(now) -> "bez signálu"
        now-at > MAX_BEAT_GAP -> "mezera v přenosu"
        continuous(now) -> "souvislý přenos"
        else -> "ověřuji přenos"
    }
    fun fresh(now: Long) = now-at in 0L until 5000L
}

// No storage and no fallback to Health Connect. Repeated ANT packets for the same
// heartbeat must never extend its lifetime. All times use elapsedRealtime.
internal class LivePulse {
    private var last: LiveSample? = null
    private var lastBeat: Long? = null
    fun sample(now: Long) = last?.takeIf { it.fresh(now) }
    fun clear() { last = null; lastBeat = null }
    fun accept(bpm: Int, beat: Long, received: Long, live: Boolean, buffered: Boolean) {
        val previous = last
        if (previous != null && previous.at > received) return
        if (!live || buffered || bpm !in 1..250 || beat < 0) {
            last = null
            return
        }
        if (beat == lastBeat) return
        lastBeat = beat
        val since = if (previous != null && received - previous.at in 1L..MAX_BEAT_GAP) previous.since else received
        last = LiveSample(bpm,beat,received,since)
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

    // Keep actual signal loss distinct from interrupted or just-started measurement.
    fun during(now: Long, pulse: LivePulse, session: GuidedSession, main: Boolean): String? {
        val sample = pulse.sample(now)
        val target = session.cardioTarget(now)?.takeIf { sample?.continuous(now) == true }
        return poll(now,sample,target,main,session.plan.mode)
    }

    fun poll(now: Long, raw: LiveSample?, target: IntRange?, main: Boolean, mode: CoachMode? = null): String? {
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
        if (current == 0) return null
        // Elapsed wall time cannot turn a missing beat into six seconds of evidence.
        if (!lost) {
            val observed = sample ?: return null
            if (mode != null) since = maxOf(since, observed.since + 3000L)
            if (observed.at - since < 6000L) return null
        }
        if (lastAlert[current]?.let { now-it < 60000L } == true) return null
        lastAlert[current] = now
        return when (current) {
            1 -> when {
                sample != null && sample.at-since >= 66000L -> "Tep je stále nad cílem. Bezpečně zastav a dej si pauzu. Časovač zastavíš tlačítkem Pozastavit."
                mode == CoachMode.BIKE -> "Tep je nad cílem. Zpomal a sniž odpor kola. Při potížích zastav."
                mode == CoachMode.WALK -> "Tep je nad cílem. Zpomal chůzi a sniž sklon pásu. Při potížích zastav."
                else -> "Tep je nad cílovou zónou. Zpomal, při potížích zastav."
            }
            -1 -> "Tep je pod cílovou zónou. Drž pohodlné tempo."
            else -> "Živý tep není dostupný. Řiď se pocitem."
        }
    }
}
